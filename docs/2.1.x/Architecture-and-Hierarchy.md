---
description: "Understand Config Overhauled 2.0.0's 5-tier structural tree, multi-config containers, recursive sub-groups, operational scopes, TOML disk layout, and automatic 1.x migration."
---

# Architecture & Hierarchy

Config Overhauled 2.0.0 models every mod's configuration as a deterministic **5-tier hierarchy**. This tree simultaneously drives TOML file partitioning, in-game GUI tabs and indentation, localization keys, deep-linkable manifest paths, and server-to-client synchronization.

---

## The 5-Tier Structural Hierarchy

```text
ConfigManager (<modId>)
 ├── ConfigContainer ("main" — implicit primary container)
 │    └── Category (<categoryId>)                     -> UI Tab
 │         └── Group (<groupId>)                      -> Top-Level Section Header (depth 0)
 │              ├── Property<T> (<resourceName>)      -> Editable Option Row
 │              └── Group (<subGroupId>)              -> Nested Sub-Group (depth 1..N)
 │                   └── Property<T> (<resourceName>) -> Indented Option Row
 └── ConfigContainer (<subConfigId> — optional named sub-config)
      └── Category -> Group -> [Sub-Group...] -> Property<T>
```

### 1. `ConfigManager`
The top-level controller bound to a single `modId`, created and retrieved globally via `ConfigRegistry.getOrCreateManager(modId)`. It coordinates:
* One implicit primary container (`"main"`, accessible via `manager.mainConfig()`) plus any number of named sub-configs.
* Lifecycle I/O (`init()`, `load()`, `save()`, `saveAll()`, `attachServerConfig(...)`, `detachServerConfig()`).
* Landing-page metadata (`withIntroduction(...)`, `setModIcon(...)`, `setLandingPageEnabled(...)`).
* Screen creation (`createScreen(parent)`) and automatic platform registration (`setAutoRegisterScreen(boolean)`).

### 2. `ConfigContainer` (Main Config & Named Sub-Configs)
Each `ConfigContainer` is an independent configuration document set with its own categories, groups, properties, and scope-partitioned TOML files.
* **Single-config mods** never need to reference `ConfigContainer` directly: calling `manager.define("general").asCategory()` automatically registers the category inside `manager.mainConfig()`.
* **Multi-config mods** declare named sub-configs via `manager.define("combat").asSubConfig()`. Declaring at least one sub-config automatically activates the [Landing Page](Landing-Page-and-Manifests.md) so players can pick which config document to edit.

```java
// Implicit "main" container
Category general = MANAGER.define("general").asCategory();

// Named sub-config container ("combat") -> config/mymod/combat-*.toml
ConfigContainer combat = MANAGER.define("combat").asSubConfig();
Category weapons = combat.define("weapons").asCategory();
```

{% hint style="info" %}
Passing `"main"` (`ConfigContainer.MAIN_ID`) to `manager.define("main").asSubConfig()` returns `manager.mainConfig()` rather than creating a duplicate container.
{% endhint %}

### 3. `Category`
Represents a major organizational domain within a `ConfigContainer`. Each `Category` renders as a navigation tab at the top of the configuration screen and acts as the top-level TOML table namespace.

### 4. `Group` & Recursive Sub-Groups
Groups divide a `Category` into labeled sections. In 2.0.0, **groups can nest recursively to arbitrary depth** using `group.define(subId).asSubGroup()`:

```java
Category weapons = combat.define("weapons").asCategory();
Group swords = weapons.define("swords").asGroup();                // depth 0, groupPath() = "swords"
Group criticals = swords.define("criticals").asSubGroup();        // depth 1, groupPath() = "swords.criticals"
Group modifiers = criticals.define("modifiers").asSubGroup();     // depth 2, groupPath() = "swords.criticals.modifiers"
```

Useful inspection methods on `Group`:
* `group.parentGroup()` — `Optional.empty()` for top-level groups, or `Optional<Group>` for nested sub-groups.
* `group.depth()` — Zero-based nesting depth (`0` for top-level, `1` for direct sub-group, etc.).
* `group.groupPath()` — Dot-delimited path relative to the owning `Category` (e.g., `"swords.criticals"`).
* `group.subGroups()` — Immutable snapshot of direct child sub-groups in declaration order.
* `group.properties()` / `group.ownedProperties()` / `group.mirroredProperties()` — Direct properties in declaration order (see [Cross-Mod Property Mirroring](Property-Mirroring.md)).

### 5. `Property<T>`
The leaf data node holding a typed configuration value, default value, `Codec<T>`, `ConfigScope`, validation rules, TOML comment, optional label `Style`, and reactive change listeners.

---

## Identifier Naming Rules & Path Formats

Container IDs, category IDs, and group IDs are validated against **`[a-z0-9_-]+`** (lowercase ASCII letters, digits, underscores, and hyphens). Dots are reserved as structural path separators.

| Method | Format | Example |
| :--- | :--- | :--- |
| `property.resourceName()` | `<property>` | `crit_multiplier` |
| `group.groupPath()` | `<group>[.<subGroup>...]` | `swords.criticals` |
| `property.configPath()` | `<category>.<groupPath>.<property>` | `weapons.swords.criticals.crit_multiplier` |
| `property.getUniqueId()` | `<configId>.<category>.<groupPath>.<property>` | `combat.weapons.swords.criticals.crit_multiplier` |

---

## Operational Scopes (`ConfigScope`)

Every property is permanently assigned one of three scopes during declaration. Scopes determine where the value is stored on disk, whether it synchronizes across the network, and who is allowed to edit it in-game.

| Scope | Builder Method | Disk Location | Network Sync | Editable In-Game By |
| :--- | :--- | :--- | :--- | :--- |
| `ConfigScope.CLIENT` | `.clientSide()` | `config/<modId>/<containerId>-client.toml` | Never (client-only) | Any player, anywhere |
| `ConfigScope.GLOBAL` | `.globalSide()` | `config/<modId>/<containerId>-global.toml` | Server -> Clients on join & update | Main menu (local file), singleplayer host, or server operators (OP) |
| `ConfigScope.LEVEL` | `.levelSide()` | `<world>/serverconfig/<modId>/<containerId>-level.toml` | Server -> Clients on join & update | Singleplayer host or server operators (OP) while in-world; locked on Main Menu |

{% hint style="warning" %}
**Dedicated Server Safety for `CLIENT` Properties:**
`CLIENT`-scoped properties can still be safely declared in your shared `:common` config class—they hold their default value in memory on dedicated servers and skip client disk I/O. However, never reference client-only Minecraft classes (such as `Screen`, `Minecraft`, or `KeyBindHelper`) inside `:common` static initializers.
{% endhint %}

---

## TOML Disk Layout & Lazy File Creation

Each `ConfigContainer` partitions its properties by scope into separate TOML files:

```text
.minecraft/
 ├── config/
 │    └── mymod/
 │         ├── main-client.toml        # main container CLIENT properties
 │         ├── main-global.toml        # main container GLOBAL properties
 │         ├── combat-client.toml      # "combat" sub-config CLIENT properties
 │         └── combat-global.toml      # "combat" sub-config GLOBAL properties
 └── saves/
      └── MyWorld/
           └── serverconfig/
                └── mymod/
                     ├── main-level.toml    # main container LEVEL properties
                     └── combat-level.toml  # "combat" sub-config LEVEL properties
```

### Lazy Scope File Allocation
Config Overhauled **only creates a scope TOML file on disk if that file already exists or the container registers at least one property in that scope**. For example, if your `"combat"` sub-config only defines `LEVEL` properties, no empty `combat-client.toml` or `combat-global.toml` files are ever written to `config/mymod/`.

### Nested Sub-Groups in TOML
Recursive sub-groups serialize cleanly into nested TOML tables matching `property.configPath()`:

{% code title="config/mymod/combat-global.toml" %}
```toml
[weapons.swords.criticals]
	# Multiplier applied to critical sword hits.
	# Range: [1.0 - 5.0]
	# Default: 1.5
	crit_multiplier = 1.5
```
{% endcode %}

### Complex Codec Values (`JavaOps` <-> NightConfig)
`AbstractProperty` recursively bridges `Codec<T>` outputs produced via `JavaOps` (`Map`, `List`, records built with `RecordCodecBuilder`) to and from NightConfig sub-tables automatically. Custom compound properties serialize as readable nested TOML tables rather than opaque strings (see [Custom Properties & Widgets](Custom-Properties-and-Widgets.md#nightconfig-and-javaops-toml-bridging)).

---

## Automatic 1.x File Migration

To ensure seamless upgrades for existing worlds and modpacks moving from Config Overhauled 1.x to 2.0.0, the implicit `"main"` container automatically checks for legacy 1.x filenames during startup and server attachment:

* `config/<modId>/<modId>-client.toml` -> `config/<modId>/main-client.toml`
* `config/<modId>/<modId>-global.toml` -> `config/<modId>/main-global.toml`
* `<world>/serverconfig/<modId>/<modId>-level.toml` -> `<world>/serverconfig/<modId>/main-level.toml`

If the legacy file exists and the new `main-<scope>.toml` file does **not** exist yet, Config Overhauled automatically moves the legacy file into place before reading it—preserving all existing player and server customizations without data loss.

---

## Client & Server Physical Decoupling

Config Overhauled maintains strict physical side separation so mods can author all schemas in `:common`:

* **Common API (`api.core.*`, `api.data.*`, `api.registry.*`, `api.factory.*`, `api.listener.*`):** 100% safe on both physical client and dedicated server. Even `KeyBind`, `KeyCodes`, `KeyModifier`, and `KeyCategory` live in `api.data` with zero LWJGL/GLFW imports.
* **Client-Only API (`api.client.gui.*`, `api.client.input.*`):** References Minecraft client rendering, screens, and GLFW input (`KeyBindHelper`, `WidgetRegistry`, `AbstractOptionEntry`, `AbstractConfigPopup`, `ConfigTextResolver`). Always invoke these strictly from client-side entrypoints (e.g., Fabric `ClientModInitializer`, Forge/NeoForge client setup events).
* **Type-Erased Screen Creation:** `ConfigManager.createScreen(S parent)` and `setScreenFactory(Function<Object, Object>)` avoid importing `net.minecraft.client.gui.screens.Screen` in `ConfigManager` so dedicated servers never attempt to class-load client GUI classes.
