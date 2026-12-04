# Initialization and Platform Integration

Config Overhauled requires explicit path resolution during the primary boot sequence of the host environment. Client-side graphical interface generation mandates platform-specific screen factory registration.

## Dependency Management

Add the Modrinth Maven repository to the root build configuration. Add the library dependencies to the respective subproject build files. Replace `[MOD_VERSION]` and `[GAME_VERSION]` with the target release version.

### Root Project (`build.gradle`)

```groovy
allprojects {
    repositories {
        // ...
        maven {
            name = "Modrinth"
            url = "https://api.modrinth.com/maven"
        }
    }
}
```

### Subproject Dependencies

{% tabs %}
{% tab title="Common (common/build.gradle)" %}
Use the NeoForge version for the common project dependency.

```groovy
dependencies {
    // ...
    compileOnly "maven.modrinth:config-overhauled:[MOD_VERSION]+[GAME_VERSION]-neoforge"
}
```
{% endtab %}

{% tab title="Fabric (fabric/build.gradle)" %}
```groovy
dependencies {
    // ...
    modApi "maven.modrinth:config-overhauled:[MOD_VERSION]+[GAME_VERSION]-fabric"

    // Explicitly add Night Config for the development environment runtime
    implementation "com.electronwill.night-config:toml:3.8.3"
    implementation "com.electronwill.night-config:core:3.8.3"
}
```

{% hint style="info" %}
This project depends on [NightConfig](https://github.com/TheElectronWill/night-config). Explicitly adding it for the development environment runtime resolves the dependency locally and does not bundle the library into the compiled modification.
{% endhint %}
{% endtab %}

{% tab title="Forge (forge/build.gradle)" %}
```groovy
dependencies {
    // ...
    implementation "maven.modrinth:config-overhauled:[MOD_VERSION]+[GAME_VERSION]-forge"
}
```
{% endtab %}

{% tab title="NeoForge (neoforge/build.gradle)" %}
```groovy
dependencies {
    // ...
    implementation "maven.modrinth:config-overhauled:[MOD_VERSION]+[GAME_VERSION]-neoforge"
}
```
{% endtab %}
{% endtabs %}

## Common Configuration Class

To keep the architecture clean and maintainable, define the `ConfigManager` and all configuration properties in a single, common class. This acts as the single source of truth and prevents duplicate code across different mod loaders.

Create a class named `ExampleConfig` (or similar) in the common codebase:

```java
package com.example.mod.config;

import johnsmith.configoverhauled.api.ConfigManager;
import johnsmith.configoverhauled.api.registry.ConfigRegistry;

public class ExampleConfig {
    // Instantiate the manager once for your entire mod
    public static final ConfigManager CONFIG = ConfigRegistry.getOrCreateManager("example_mod");
}
```

## Bootstrapping the Manager

Once the common class is set up, call `ConfigManager::init` and pass it the platform's default configuration directory.

{% tabs %}
{% tab title="Fabric" %}
```java
import com.example.mod.config.ExampleConfig;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public class MyModFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        // Initialize the directory and load Client/Global scopes
        ExampleConfig.CONFIG.init(FabricLoader.getInstance().getConfigDir());
    }
}
```
{% endtab %}

{% tab title="Forge" %}
```java
import com.example.mod.config.ExampleConfig;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

@Mod(Constants.MOD_ID)
public class ExampleMod {
    public ExampleMod() {
        // Initialize the directory and load Client/Global scopes
        ExampleConfig.CONFIG.init(FMLPaths.CONFIGDIR.get());
    }
}
```
{% endtab %}

{% tab title="NeoForge" %}
```java
import com.example.mod.config.ExampleConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;

@Mod(Constants.MOD_ID)
public class ExampleMod {
    public ExampleMod(ModContainer modContainer) {
        // Initialize the directory and load Client/Global scopes
        ExampleConfig.CONFIG.init(FMLPaths.CONFIGDIR.get());
    }
}
```
{% endtab %}
{% endtabs %}