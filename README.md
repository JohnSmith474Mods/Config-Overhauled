# Quickstart Guide 26.1

Welcome to the Config Overhauled **2.0.0** Quickstart Guide!

If you are new to the framework, we highly recommend reviewing the full documentation on our project [Wiki](https://github.com/JohnSmith474Mods/Config-Overhauled/wiki) or exploring the built-in **Interactive Curriculum** directly in-game (and in the bundled `johnsmith.configoverhauled.CurriculumConfig` sources/Javadoc).

If you are a seasoned user returning for a quick refresher or you just want to dive straight into the code, you're in the right place! Peruse the sections below to get your configuration setup up and running in a breeze.

### Installation

Add the Modrinth Maven repository and the library dependency to `build.gradle`. Replace `[MOD_VERSION]`, `[GAME_VERSION]`, and `[PLATFORM]` (e.g., `2.0.0+26.1-fabric`, `2.0.0+26.1-neoforge`, or `2.0.0+26.1-forge`) with the target release version.

```groovy
repositories {
    maven {
        name = "Modrinth"
        url = "https://api.modrinth.com/maven"
    }
}

dependencies {
    implementation "maven.modrinth:config-overhauled:[MOD_VERSION]+[GAME_VERSION]-[PLATFORM]"
}
```

### Configuration Definition

Initialize the manager, define structural boundaries (categories, groups, nested sub-groups, or named sub-configs), and register properties using the fluent 2.0.0 builder pipeline.

```java
package com.example.mod;

import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.ConfigContainer;
import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.core.property.MirrorableProperty;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.data.KeyBind;
import johnsmith.configoverhauled.api.data.KeyCategory;
import johnsmith.configoverhauled.api.data.KeyCodes;
import johnsmith.configoverhauled.api.data.KeyModifier;
import johnsmith.configoverhauled.api.registry.ConfigRegistry;

public class ExampleConfig {
    // Initializes the centralized configuration manager for the specified mod ID.
    public static final ConfigManager MANAGER = ConfigRegistry.getOrCreateManager("examplemod");

    // Defines a top-level category inside the implicit "main" config container.
    public static final Category EXAMPLE_CATEGORY = MANAGER.define("example_category").asCategory();

    // Defines a top-level group within the category (chain .define("...").asSubGroup() for arbitrary nesting).
    public static final Group EXAMPLE_GROUP = EXAMPLE_CATEGORY.define("example_group").asGroup();

    // Optional: define additional named sub-configs (generates config/examplemod/advanced-*.toml).
    public static final ConfigContainer ADVANCED_CONFIG = MANAGER.define("advanced").asSubConfig();

    // Standard boolean property (GLOBAL scope).
    public static final Property<Boolean> ENABLE_FEATURE = EXAMPLE_GROUP.define("enable_feature")
            // Step 1: Branch into a property definition (as opposed to .asSubGroup()).
            .asProperty()
            // Step 2: Assign the synchronization scope (clientSide(), globalSide(), or levelSide()).
            .globalSide()
            // Step 3: Bind the data type and default value.
            .asBoolean(true)
            // Step 4: Optional modifiers (comments, validators, label styles, onChanged listeners, mirroring).
            .withComment("An optional comment description for the .TOML file.")
            // Finalizes validation specs and binds the property to the active ConfigManager.
            .register();

    // Bounded numeric property with F-Bounded range, step, and custom validator modifiers (LEVEL scope).
    public static final Property<Integer> MAX_STACK_LIMIT = EXAMPLE_GROUP.define("max_stack_limit")
            .asProperty()
            .levelSide()
            .asInteger(16)
            .range(1, 64)
            .step(1)
            .withValidator(v -> (v & (v - 1)) == 0, "Must be a power of two")
            .withComment("Per-world power-of-two stack limit.")
            .register();

    // Client-only KeyBind property supporting keyboard keys, mouse buttons, modifiers, and chords.
    public static final Property<KeyBind> UNDO_SHORTCUT = EXAMPLE_GROUP.define("undo_shortcut")
            .asProperty()
            .clientSide()
            .asKeyBind(KeyBind.of(KeyCodes.Z, KeyModifier.CTRL))
            .excludeCategory(KeyCategory.MOUSE_PRIMARY)
            .withComment("Editor undo shortcut (defaults to Ctrl + Z).")
            .register();

    // Opt-in mirrorable property that dependent mods may mirror or override defaults for.
    public static final MirrorableProperty<Double> DAMAGE_MULTIPLIER = EXAMPLE_GROUP.define("damage_multiplier")
            .asProperty()
            .globalSide()
            .asDouble(1.0D)
            .range(0.1D, 10.0D)
            .allowMirroring()
            .register();
}
```

Read any property's active value at runtime with `ENABLE_FEATURE.get()` (all `Property<T>` instances also implement `Supplier<T>` and can be passed directly into dynamic bounds such as `.range(MIN_PROP, MAX_PROP)`).

### Operational Scopes & File Layout

Properties mandate an operational scope determining their storage location and network synchronization policy. Each config container writes scope-split TOML files under `config/<modid>/` (with automatic one-time migration from legacy 1.x `<modid>-<scope>.toml` files):

- `CLIENT` (`config/<modid>/<config>-client.toml`): Operates exclusively on the local client. Never synced by servers and always editable.
- `GLOBAL` (`config/<modid>/<config>-global.toml`): Shared instance-wide configuration. Synchronized from server to clients in multiplayer and locked for non-operators.
- `LEVEL` (`<world>/serverconfig/<modid>/<config>-level.toml`): Scoped to a specific world save. Server-authoritative, synchronized to connected clients, and editable only while loaded into a world.

*(For the implicit primary config container, `<config>` is `main`.)*

### Initialization & Automatic GUI Integration

Call `ExampleConfig.MANAGER.init()` once during mod startup (either in your shared common initializer or per-loader entrypoint) to resolve platform config paths and load `CLIENT`/`GLOBAL` files.

Config Overhauled **automatically registers** your mod's configuration screen (and multi-config landing page) with **Mod Menu** on Fabric, **Forge**, and **NeoForge**—no loader-specific GUI boilerplate is required.

#### Shared / Common Initialization

```java
// Works directly in common code across Fabric, Forge, and NeoForge:
ExampleConfig.MANAGER.init();
```

#### Loader Entrypoints

- **Fabric** (`ModInitializer`):
  ```java
  @Override
  public void onInitialize() {
      ExampleConfig.MANAGER.init();
  }
  ```
- **Forge** (`@Mod`):
  ```java
  public ExampleMod(FMLJavaModLoadingContext context) {
      ExampleConfig.MANAGER.init();
  }
  ```
- **NeoForge** (`@Mod`):
  ```java
  public ExampleMod(ModContainer modContainer) {
      ExampleConfig.MANAGER.init();
  }
  ```

> **Custom Paths or Manual Screen Wiring:** Use `ExampleConfig.MANAGER.init(Path)` if you need a custom root config directory. If you prefer to register or wrap your mod's config screen manually, call `ExampleConfig.MANAGER.setAutoRegisterScreen(false)` and invoke `ExampleConfig.MANAGER.createScreen(parentScreen)` directly.

### Localization & Data Generation Commands

Config Overhauled dynamically resolves localization keys for every config container, category, group, sub-group, property, description, and manifest (falling back cleanly to interpolated `Title Case` labels when a key is missing):

- `/config_overhauled localization <mod_id> [onlyMissingEntries]` — Generates a formatted JSON localization template under `config/<mod_id>/lang/`. By default (`onlyMissingEntries = true`), only keys absent from the active language are emitted; pass `false` to export all keys.
- `/config_overhauled dump <mod_id> <toml|json> <GLOBAL|LEVEL>` — Exports a snapshot of all properties in the specified scope to `config/<mod_id>/dump/`.