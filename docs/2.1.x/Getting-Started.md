---
description: "Add Config Overhauled 2.0.0 to your Gradle build, initialize a ConfigManager, and wire up automatic or manual config screens on Fabric, Forge, and NeoForge."
---

# Getting Started & Setup

Config Overhauled 2.0.0 targets **Minecraft 26.1+** (up to `26.1.2`, `<26.2`) on **Java 25**, powered by **NightConfig 3.8.3**. All core configuration schemas live in your shared `:common` source set while loader-specific networking, lifecycle events, and screen registration are handled automatically by Config Overhauled.

---

## Gradle Dependencies

Add the Modrinth Maven repository to your project's `repositories` block, then declare the artifact matching each subproject.

```groovy
repositories {
    maven {
        name = "Modrinth"
        url = "https://api.modrinth.com/maven"
    }
}
```

{% tabs %}
{% tab title="Common (MultiLoader)" %}
In a MultiLoader workspace, compile `:common` against the NeoForge artifact using `compileOnly` (since Minecraft 26.1 is unobfuscated and `:common` shares Mojang-named classes):

```groovy
dependencies {
    compileOnly "maven.modrinth:config-overhauled:2.0.0+26.1-neoforge"
}
```
{% endtab %}

{% tab title="Fabric" %}
On Minecraft 26.1+ (unobfuscated Fabric Loom `1.15+`), declare dependencies with standard `implementation` instead of legacy `modImplementation` / `modApi`:

```groovy
dependencies {
    implementation "maven.modrinth:config-overhauled:2.0.0+26.1-fabric"
}
```

{% hint style="info" %}
Config Overhauled bundles **NightConfig 3.8.3** (`core` and `toml`) inside the Fabric JAR via Jar-in-Jar (`include`). If your IDE or dev runtime does not resolve NightConfig transitively, add `com.electronwill.night-config:core:3.8.3` and `com.electronwill.night-config:toml:3.8.3` to your dev dependencies.

Optional but recommended for accessing config screens from the Mods menu on Fabric: add **ModMenu**. Config Overhauled's built-in `ModMenuIntegration` automatically exposes your config screen to ModMenu without any extra code.
{% endhint %}
{% endtab %}

{% tab title="Forge" %}
```groovy
dependencies {
    implementation "maven.modrinth:config-overhauled:2.0.0+26.1-forge"
}
```
{% endtab %}

{% tab title="NeoForge" %}
```groovy
dependencies {
    implementation "maven.modrinth:config-overhauled:2.0.0+26.1-neoforge"
}
```
{% endtab %}
{% endtabs %}

---

## Quickstart Guide

{% stepper %}
{% step %}
### Define your configuration class in `:common`

Acquire your mod's [`ConfigManager`](API-Reference.md#configmanager) via `ConfigRegistry.getOrCreateManager(MOD_ID)`, declare your categories, groups, and properties as `public static final` fields, and expose an `init()` bootstrap method.

{% code title="MyModConfig.java" %}
```java
package com.example.mymod.config;

import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.registry.ConfigRegistry;

public final class MyModConfig {
    public static final String MOD_ID = "mymod";

    public static final ConfigManager MANAGER = ConfigRegistry.getOrCreateManager(MOD_ID);

    // Categories and groups inside the implicit "main" container
    public static final Category GENERAL = MANAGER.define("general").asCategory();
    public static final Group VISUALS = GENERAL.define("visuals").asGroup();
    public static final Group BALANCE = GENERAL.define("balance").asGroup();

    // Client-only setting -> config/mymod/main-client.toml
    public static final Property<Boolean> SHOW_HUD = VISUALS
            .define("show_hud")
            .asProperty()
            .clientSide()
            .asBoolean(true)
            .withComment("Displays the custom status overlay on the HUD.")
            .register();

    // Server-wide setting -> config/mymod/main-global.toml
    public static final Property<Integer> MAX_ENERGY = BALANCE
            .define("max_energy")
            .asProperty()
            .globalSide()
            .asInteger(1000)
            .range(100, 10000)
            .withComment("Maximum energy stored per generator.")
            .register();

    // Per-world setting -> <world>/serverconfig/mymod/main-level.toml
    public static final Property<Double> DAMAGE_MULTIPLIER = BALANCE
            .define("damage_multiplier")
            .asProperty()
            .levelSide()
            .asDouble(1.0)
            .range(0.1, 10.0)
            .register();

    private MyModConfig() {}

    public static void init() {
        // Automatically resolves the platform's default config directory
        MANAGER.init();
    }
}
```
{% endcode %}
{% endstep %}

{% step %}
### Call `init()` from each loader's common entrypoint

Invoke `MyModConfig.init()` during your mod's initialization phase. Accessing `MyModConfig` ensures every static `Category`, `Group`, and `Property` field is registered before `MANAGER.init()` loads and writes TOML files on disk.

{% tabs %}
{% tab title="Fabric" %}
```java
package com.example.mymod;

import com.example.mymod.config.MyModConfig;
import net.fabricmc.api.ModInitializer;

public final class MyModFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        MyModConfig.init();
    }
}
```
{% endtab %}

{% tab title="Forge" %}
```java
package com.example.mymod;

import com.example.mymod.config.MyModConfig;
import net.minecraftforge.fml.common.Mod;

@Mod(MyModConfig.MOD_ID)
public final class MyModForge {
    public MyModForge() {
        MyModConfig.init();
    }
}
```
{% endtab %}

{% tab title="NeoForge" %}
```java
package com.example.mymod;

import com.example.mymod.config.MyModConfig;
import net.neoforged.fml.common.Mod;

@Mod(MyModConfig.MOD_ID)
public final class MyModNeoForge {
    public MyModNeoForge() {
        MyModConfig.init();
    }
}
```
{% endtab %}
{% endtabs %}
{% endstep %}

{% step %}
### Read values safely anywhere in `:common`

Read the active runtime value with `.get()`—no caching wrappers needed. Both `Property<T>` and dynamic `AbstractPropertyListener<T>` implement `java.util.function.Supplier<T>`.

```java
if (MyModConfig.SHOW_HUD.get()) {
    int cap = MyModConfig.MAX_ENERGY.get();
    double dmg = baseDamage * MyModConfig.DAMAGE_MULTIPLIER.get();
}
```
{% endstep %}
{% endstepper %}

---

## Initialization Details & Lifecycle Order

### No-Arg vs. Custom Directory `init`

* `MANAGER.init()` — Resolves the active platform's standard `config/` directory automatically (Fabric Loader, Forge `FMLPaths.CONFIGDIR`, or NeoForge `FMLPaths.CONFIGDIR`) and initializes `CLIENT` and `GLOBAL` files for every registered container.
* `MANAGER.init(Path configDirectory)` — Initializes `CLIENT` and `GLOBAL` files under a custom root directory instead of the platform default.

{% hint style="warning" %}
**Define all static containers, categories, groups, and properties before calling `init()`.**
Calling `manager.define("sub").asSubConfig()` after `manager.init()` logs a development warning because initial disk parsing has already executed. Keep all static declarations in `static final` fields (or invoke their helper methods) before `MANAGER.init()`.
{% endhint %}

### What `init()` Loads vs. World Startup

| Scope | Loaded When | Disk Location |
| :--- | :--- | :--- |
| `ConfigScope.CLIENT` | `MANAGER.init()` (client only) | `config/<modId>/<containerId>-client.toml` |
| `ConfigScope.GLOBAL` | `MANAGER.init()` (client & dedicated server) | `config/<modId>/<containerId>-global.toml` |
| `ConfigScope.LEVEL` | Server start (`attachServerConfig`) — handled automatically by Config Overhauled | `<world>/serverconfig/<modId>/<containerId>-level.toml` |

You never need to manually hook server start/stop, player join, or client disconnect events—Config Overhauled's loader bridges (`ServerEventHandler` and `ClientEventHandler`) automatically attach/detach `LEVEL` configs, synchronize authoritative server settings on login, and revert local state on disconnect.

---

## Zero-Boilerplate Config Screen Registration

In Config Overhauled 2.0.0, **automatic config screen registration is enabled by default** on all three mod loaders:

* **Fabric:** Config Overhauled's `ModMenuIntegration` automatically exposes every registered `ConfigManager` via `getProvidedConfigScreenFactories()`, opening `manager::createScreen` when clicked in ModMenu.
* **Forge:** `ForgeClientEvents.onClientSetup` automatically registers `ConfigScreenHandler.ConfigScreenFactory` for every registered `ConfigManager` whose mod container does not already provide one.
* **NeoForge:** `NeoForge.onClientSetup` automatically registers `IConfigScreenFactory` for every registered `ConfigManager` whose mod container does not already provide one.

{% hint style="success" %}
If you use the default generated config screen (or the multi-config landing page), **you do not need to write any ModMenu, Forge, or NeoForge screen registration code at all.**
{% endhint %}

### Opting Out & Manual Screen Registration

If you want to control screen registration yourself (for instance, to wrap your screen inside a custom mod hub or register manually on a specific loader), opt out before client setup runs:

```java
MyModConfig.MANAGER.setAutoRegisterScreen(false);
```

Then register `MyModConfig.MANAGER::createScreen` (or your own `Screen`) using the loader's standard extension point:

{% tabs %}
{% tab title="Fabric (ModMenu)" %}
Implement `ModMenuApi` and declare the `"modmenu"` entrypoint in `fabric.mod.json`:

```java
package com.example.mymod.client;

import com.example.mymod.config.MyModConfig;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

public final class MyModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> MyModConfig.MANAGER.createScreen(parent);
    }
}
```
{% endtab %}

{% tab title="Forge" %}
```java
package com.example.mymod.client;

import com.example.mymod.config.MyModConfig;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModLoadingContext;

public final class MyModForgeClient {
    public static void registerScreen() {
        ModLoadingContext.get().registerExtensionPoint(
                ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory(
                        (mc, parent) -> MyModConfig.MANAGER.createScreen(parent)
                )
        );
    }
}
```
{% endtab %}

{% tab title="NeoForge" %}
```java
package com.example.mymod.client;

import com.example.mymod.config.MyModConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

public final class MyModNeoForgeClient {
    public static void registerScreen(ModContainer container) {
        container.registerExtensionPoint(
                IConfigScreenFactory.class,
                (modContainer, parent) -> MyModConfig.MANAGER.createScreen(parent)
        );
    }
}
```
{% endtab %}
{% endtabs %}

{% hint style="warning" %}
**Need custom per-property widgets?** Do **not** replace the entire screen via `ConfigManager.setScreenFactory(...)` just to customize how a property renders—doing so bypasses the multi-config landing page. Instead, register your widget via `WidgetRegistry.forMod(MOD_ID)` or `WidgetRegistry.registerGlobal(...)`. See [Custom Properties & Widgets](Custom-Properties-and-Widgets.md) for details.
{% endhint %}
