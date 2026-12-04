---
description: "Step-by-step migration guide for upgrading mods from Config Overhauled 1.x to 2.0.0 on Minecraft 26.1+ and Java 25."
---

# Migration Guide (1.x to 2.0)

Config Overhauled **2.0.0** targets **Minecraft 26.1+** on **Java 25** and introduces a cleaner package layout, multi-config containers, recursive sub-groups, transactional editing, and zero-boilerplate initialization. This guide summarizes every breaking change, deprecation, and automatic migration so you can upgrade quickly.

---

## 1. Platform & Build Requirements

* **Minecraft:** `26.1` (up to `26.1.2`, `<26.2`) — unobfuscated on all loaders.
* **Java:** `25`.
* **Dependency Coordinates:** `maven.modrinth:config-overhauled:2.0.0+26.1-<fabric|forge|neoforge>`.
* **Fabric Loom `1.15+`:** Replace `modImplementation` / `modApi` with standard `implementation` (see [Getting Started & Setup](Getting-Started.md#gradle-dependencies)).

---

## 2. Package Reorganization (Breaking Change)

Public API types were organized into clear functional subpackages under `johnsmith.configoverhauled.api.*`:

| Class / Interface | 1.x Package | 2.0.0 Package |
| :--- | :--- | :--- |
| `ConfigManager`, `Category`, `Group` | `api` | `api.core` |
| `Property` | `api` | `api.core.property` |
| `ConfigScope`, `ConfigDescription`, `Color` | `api` | `api.data` |
| `ConfigRegistry`, `DynamicPropertyTypeRegistry` | `api` | `api.registry` |
| `ConfigFactory`, `PropertyFactory` | `api` | `api.factory` |
| `AbstractPropertyListener`, `BoundedPropertyListener`, and all 12 typed listeners | `api.listener` | `api.listener` *(unchanged; constructors now `public`, implements `Supplier<T>`)* |
| `ConfigScreen`, `ConfigScreenFactory` | `api.client.gui` | `api.client.gui.screen` |
| `WidgetRegistry` | `api.client.gui` | `api.client.gui.registry` |
| `WidgetFactory` | `api.client.gui` | `api.client.gui.factory` |
| `ConfigEntry`, `AbstractConfigEntry`, `AbstractOptionEntry`, etc. | `api.client.gui` | `api.client.gui.entry` |

---

## 3. Fluent Builder Updates & Deprecations

### Insert `.asProperty()` After `group.define(...)`
Because `Group.define(id)` now branches between properties (`.asProperty()`) and nested sub-groups (`.asSubGroup()`), calling scope methods directly on `group.define(id)` is **deprecated for removal**:

```java
// 1.x (deprecated)
Property<Boolean> flag = GROUP.define("flag").clientSide().asBoolean(true).register();

// 2.0.0
Property<Boolean> flag = GROUP.define("flag").asProperty().clientSide().asBoolean(true).register();
```

### Replace 3-Argument Numeric Overloads with `.range(min, max)`
The 3-argument overloads `asInteger(def, min, max)`, `asLong(def, min, max)`, `asFloat(def, min, max)`, and `asDouble(def, min, max)` are **deprecated for removal**:

```java
// 1.x (deprecated)
Property<Integer> cap = GROUP.define("cap").globalSide().asInteger(10, 1, 100).register();

// 2.0.0
Property<Integer> cap = GROUP.define("cap")
        .asProperty()
        .globalSide()
        .asInteger(10)
        .range(1, 100)
        .register();
```

### Simplified Enums & Multi-Line Comments
* **No Manual Enum Codec Required:** `.asEnum(MyEnum.DEFAULT)` now uses a built-in case-insensitive codec supporting `StringRepresentable` and `Enum.name()`.
* **Chained `.withComment(...)` Appends:** Calling `.withComment(...)` multiple times now appends lines instead of overwriting the previous comment.

---

## 4. Zero-Boilerplate Initialization & Screen Registration

### No-Arg `MANAGER.init()`
You no longer need to inject platform-specific `Path` lookups into your common bootstrap:

```java
// 1.x
MANAGER.init(platformConfigDir);

// 2.0.0 (automatically resolves Fabric / Forge / NeoForge config directory)
MANAGER.init();
```

*(The `init(Path)` overload remains available if you intentionally use a custom directory.)*

### Remove Manual Screen Registration Boilerplate
Config Overhauled 2.0.0 automatically registers your mod's config screen with **ModMenu** (Fabric), **Forge**, and **NeoForge** out of the box.
* Delete your boilerplate `ModMenuApi`, `ConfigScreenHandler.ConfigScreenFactory`, and `IConfigScreenFactory` wrappers unless you need custom screen wrapping.
* If you keep manual registration, call `MANAGER.setAutoRegisterScreen(false)` to disable auto-registration.

---

## 5. `ConfigDescription` & Dynamic Properties

* `ConfigDescription` now has **5 record components**: `(String modId, String configId, String category, String group, String property)`.
  * A 4-arg convenience constructor `new ConfigDescription(modId, category, group, property)` defaults `configId` to `"main"`.
  * In JSON (`ConfigDescription.CODEC`), `"config_id"` is **optional** and defaults to `"main"`, so existing 1.x datapacks continue loading unchanged.
* Prefer the new typed `DynamicPropertyTypeRegistry.register(modId, typeId, codec, Function<DynamicPropertyContext<T>, Property<T>>)` overload over the legacy untyped `PropertyFactory` overload.

---

## 6. Networking Protocol Changes

* **Removed:** `ConfigUpdateRequestPacket` (legacy single-property update packet).
* **Added:** `ConfigBatchUpdateRequestPacket` (`config_overhauled:batch_update_request`) for atomic transactional commits with anchor-before-dependent ordering.
* **Forge Channel:** `SimpleChannel` `config_overhauled:main` bumped to protocol version `2`.
* **Property Identifiers:** `property.getUniqueId()` now includes `<configId>` (`<configId>.<category>.<groupPath>.<property>`), while `property.configPath()` returns the container-relative TOML path (`<category>.<groupPath>.<property>`).

---

## 7. Automatic Migrations (No Action Needed)

{% hint style="success" %}
Config Overhauled 2.0.0 preserves existing player configs and language files automatically:
* **TOML File Migration:** Legacy `<modId>-<scope>.toml` files for the primary `"main"` container are automatically moved to `main-<scope>.toml` if the new filename does not exist yet.
* **Translation Key Fallback:** Single-config mods keep Option A keys (`<modId>.config.<category>...`). If you add sub-configs later (switching to Option B `<modId>.config.<configId>.<category>...`), `ConfigTextResolver` automatically falls back to Option A keys on the `"main"` container so existing translations continue working.
{% endhint %}

---

## 8. Updated Client CLI Command

The 1.x `/config_lang_gen` command has been unified under `/config_overhauled`:

| 1.x Command | 2.0.0 Command |
| :--- | :--- |
| `/config_lang_gen <mod_id>` | `/config_overhauled localization <mod_id> [onlyMissingEntries]` |
| *(new in 2.0.0)* | `/config_overhauled dump <mod_id> <toml\|json> <GLOBAL\|LEVEL>` |
