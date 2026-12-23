---
description: "How Config Overhauled 2.0.0 handles scope authority, transactional ConfigEditSession commits, atomic ConfigBatchUpdateRequestPacket sync, and Fabric/Forge/NeoForge transport."
---

# Synchronization & Network Protocol

Config Overhauled 2.0.0 enforces strict server authority over `GLOBAL` and `LEVEL` configurations while keeping client-side GUI editing smooth, previewable, and atomic across Fabric, Forge, and NeoForge.

---

## Scope Authority & State Isolation

Each `Property<T>` internally separates its **local disk state** from its **synchronized runtime state**:

* **`ConfigScope.CLIENT`:** Never transmitted over the network. Always reads and writes directly to `config/<modId>/<containerId>-client.toml`.
* **`ConfigScope.GLOBAL`:** Loaded on startup on both client and server (`config/<modId>/<containerId>-global.toml`). While connected to a remote server, the server's values override the client's runtime values in memory without corrupting the client's local disk file.
* **`ConfigScope.LEVEL`:** Attached dynamically when a world/server starts (`<world>/serverconfig/<modId>/<containerId>-level.toml`) and detached when it stops. Locked on the Main Menu because no world is loaded.

---

## Transactional Editing with `ConfigEditSession`

In 2.0.0, editing widgets in a `ConfigScreen` does **not** immediately write to disk or dispatch per-property packets. Instead, every edit is staged in the screen's `ConfigEditSession`:

```java
ConfigEditSession session = screen.getEditSession();

// Stage a candidate draft (if equal to committed value, removes the draft automatically)
session.stage(property, candidateValue);

// Preview staged drafts transparently inside a scoped client thread overlay
session.runScoped(() -> {
    // AbstractProperty#get() checks ConfigEditSession.resolveActiveStagedValue(this)
    // so dynamic dependent bounds and tooltips reflect uncommitted drafts immediately!
    int previewMax = MAX_SPAWN_Y.get();
});

// Always read the true committed runtime value, bypassing any active overlay
int committed = ConfigEditSession.readCommitted(MAX_SPAWN_Y);
```

### Why Scoped Thread-Local Overlays Matter
* **Live Dynamic-Bound Preview:** When a user edits an anchor property (e.g., `MIN_SPAWN_Y`), dependent numeric widgets (`MAX_SPAWN_Y` using `.min(() -> MIN_SPAWN_Y.get() + 8)`) immediately re-evaluate their valid range inside `session.runScoped(...)`.
* **Zero Gameplay Leakage:** Because the overlay is strictly thread-local and scoped to GUI evaluation, integrated-server and gameplay threads continue reading committed values until the player explicitly clicks **Save**.

---

## Packet Specification (2.0.0 Protocol)

Config Overhauled 2.0.0 uses **two** unified payload types (replacing the legacy 1.x single-property `ConfigUpdateRequestPacket`):

### 1. Server -> Client: `ConfigSyncPacket`
* **Channel / Type ID:** `config_overhauled:sync`
* **Payload Fields:** `(String modId, CompoundTag configData)`
* **Purpose:** Synchronizes authoritative `GLOBAL` and `LEVEL` property values from the server to clients.
* **Encoding:** Each property encodes its value via `property.encodeValueToNbt()` keyed by `property.getUniqueId()` (`<configId>.<category>.<groupPath>.<property>`).
* **When Sent:**
  * **Full Sync on Player Join:** `ServerEventHandler.onPlayerJoin` encodes all non-`CLIENT` properties per registered `ConfigManager` asynchronously off-thread, then transmits `ConfigSyncPacket` back on the server thread.
  * **Delta Broadcast on Operator Update:** When an operator saves a batch update, the server broadcasts a delta `ConfigSyncPacket` containing only the changed properties to all connected players.

### 2. Client -> Server: `ConfigBatchUpdateRequestPacket`
* **Channel / Type ID:** `config_overhauled:batch_update_request`
* **Payload Fields:** `(String modId, String configId, CompoundTag updates)`
* **Purpose:** Atomically commits all staged server-scoped (`GLOBAL` / `LEVEL`) changes for a single `(modId, configId)` container when a player clicks **Save** (or **Save All**) in-game.
* **Mirrored Properties:** When saving edits that include cross-mod or cross-container mirrored properties, the client groups staged updates by each canonical property's owning `(modId, configId)` and dispatches one atomic batch packet per owning container.

---

## Server-Side Validation & Anchor-First Ordering

When `ServerPayloadHandler.handleBatchUpdateRequestPacket(...)` receives a `ConfigBatchUpdateRequestPacket`, it executes a strict multi-step pipeline on the server thread:

1. **Permission Verification:** Checks:
   ```java
   sender.permissions().hasPermission(Permissions.COMMANDS_ADMIN)
       || server.isSingleplayerOwner(sender.nameAndId())
   ```
   Non-operator clients on multiplayer servers are rejected immediately with a warning log.
2. **Container Resolution & Scope Filtering:** Resolves the target `ConfigManager` and `ConfigContainer` by `(modId, configId)` and rejects any `CLIENT`-scoped properties.
3. **Topological Anchor-First Ordering:** Sorts the incoming updates so **static/anchor properties apply before dynamically bounded properties**. This guarantees that if an operator edits both `MIN_SPAWN_Y` and `MAX_SPAWN_Y` in one session, `MIN_SPAWN_Y` updates first so `MAX_SPAWN_Y` validates against the new lower bound rather than failing against the stale one.
4. **Authoritative Application & Single Disk Flush:** Applies each update via `property.acceptAuthoritativeUpdate(tag)`, collects dirty scopes, and calls `container.saveScope(scope)` **once per dirty scope** (avoiding redundant disk writes).
5. **Delta Broadcast:** Encodes the accepted post-coercion values into a single delta `ConfigSyncPacket` and broadcasts it to all connected clients.

---

## Lifecycle Hooks Across Join, Update & Disconnect

| Event | Handler | Property Lifecycle Method Invoked |
| :--- | :--- | :--- |
| Server starting | `ServerEventHandler` | `manager.attachServerConfig(server)` loads `<world>/serverconfig/<modId>/*-level.toml` |
| Player joins server | `ServerEventHandler.onPlayerJoin` | Encodes non-`CLIENT` properties -> sends `ConfigSyncPacket` -> client calls `property.onSync(serverValue)` |
| Operator saves in-game | `ServerPayloadHandler` | Server calls `property.acceptAuthoritativeUpdate(tag)` -> saves dirty scope -> broadcasts delta `ConfigSyncPacket` -> clients call `property.onSync(serverValue)` |
| Client disconnects | `ClientEventHandler.onClientDisconnect` | Calls `property.onDisconnect()` on every property: restores local `diskValue`, fires change listeners if reverted, and removes dynamic `LEVEL` properties |
| Server stopping | `ServerEventHandler` | `manager.detachServerConfig()` closes `LEVEL` files and calls `property.onServerDetach()` so static `LEVEL` properties reset cleanly to `defaultValue()` before the next world loads |

---

## Multi-Loader Network Transport Wiring

Config Overhauled registers and bridges both packets automatically across all three loaders—dependent mods never need to register packets themselves:

{% tabs %}
{% tab title="Fabric" %}
* Registers `ConfigSyncPacket.TYPE` via `PayloadTypeRegistry.clientboundPlay()` and `ConfigBatchUpdateRequestPacket.TYPE` via `PayloadTypeRegistry.serverboundPlay()`.
* Server handler registered via `ServerPlayNetworking.registerGlobalReceiver(...)`.
* Client handler registered via `ClientPlayNetworking.registerGlobalReceiver(...)` in `FabricClient`.
{% endtab %}

{% tab title="Forge" %}
* Registers a dedicated `SimpleChannel` named `config_overhauled:main` with **network protocol version `2`** in `ForgeNetworkRegistration`.
* Encodes/decodes both `ConfigSyncPacket` and `ConfigBatchUpdateRequestPacket` via their shared `StreamCodec` definitions and dispatches on the main thread via `enqueueWork`.
{% endtab %}

{% tab title="NeoForge" %}
* Subscribes to `RegisterPayloadHandlersEvent` in `NeoForgeNetworkRegistration`, acquiring a `PayloadRegistrar` scoped to `config_overhauled`.
* Registers `playToClient(ConfigSyncPacket.TYPE, ...)` and `playToServer(ConfigBatchUpdateRequestPacket.TYPE, ...)`.
{% endtab %}
{% endtabs %}