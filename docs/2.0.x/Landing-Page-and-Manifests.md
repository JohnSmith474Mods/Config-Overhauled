---
description: "Build rich multi-config landing pages with square mod icons, Minecraft 26.1+ safe item fallbacks, clickable deep-linked manifests, auto-generated trees, and the in-game dev Manifest Editor."
---

# Landing Page & Interactive Manifests

Config Overhauled 2.0.0 introduces a dedicated **Config Landing Page** (`DefaultConfigLandingScreen`) that turns complex mod configurations into navigable, interactive handbooks—complete with an introduction banner, clickable container and category navigation cards, interactive deep-link manifests, and a built-in development editor.

---

## Landing Page Activation Rules

You do not need to manually build or open the landing page—`ConfigManager.createScreen(parent)` automatically chooses between the landing page and the direct configuration screen based on `manager.shouldShowLandingPage()`:

| Condition | Default Landing Page Behavior |
| :--- | :--- |
| Mod has only the implicit `"main"` config, no introduction, and no manifests | Bypassed — opens directly into `DefaultConfigScreen` |
| Mod declares at least one named sub-config (`hasSubConfigs()`) | **Activated automatically** |
| Mod declares an introduction (`withIntroduction(...)`) | **Activated automatically** |
| Any container or category declares a manifest (`withManifest(...)`) | **Activated automatically** |
| Explicit override via `manager.setLandingPageEnabled(true\|false)` | Forces landing page on or off regardless of metadata |

---

## Configuring Introductions, Mod Icons & Navigation Icons

```java
import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.ConfigContainer;
import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.registry.ConfigRegistry;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;

public static final ConfigManager MANAGER = ConfigRegistry.getOrCreateManager("mymod")
        .withIntroduction()                                                     // <modId>.config.introduction
        .setModIcon(Identifier.fromNamespaceAndPath("mymod", "textures/gui/mod_icon.png"))
        .withManifest()                                                         // main container manifest
        .withIcon(Items.REPEATER)
        .withFallbackTexture(Identifier.withDefaultNamespace("textures/item/repeater.png"));

public static final ConfigContainer COMBAT = MANAGER.define("combat")
        .asSubConfig()
        .withManifest()
        .withIconTexture(Identifier.fromNamespaceAndPath("mymod", "textures/gui/combat_icon.png"));

public static final Category WEAPONS = COMBAT.define("weapons")
        .asCategory()
        .withManifest()
        .withIcon(Items.IRON_SWORD)
        .withDefaultFallback();
```

### Mod Header Icon (`setModIcon`)
* Call `manager.setModIcon(Identifier)` to supply a **square (1:1)** texture displayed beside your mod title on the landing page.
* When omitted (or cleared with `null`), Config Overhauled falls back to the mod icon declared in `fabric.mod.json`, `mods.toml`, or `neoforge.mods.toml`.
* Both explicit and platform icons are validated for square dimensions; non-square banners (common in Forge/NeoForge `logoFile` headers) are omitted cleanly with a log warning rather than stretched.

### Minecraft 26.1+ Safe Icons (`IIconFallbackStep`)
Because Minecraft 26.1+ lazily initializes item/block registries and item models when entering a world, rendering an `ItemStack` on the Main Menu before a world loads is unsafe. Config Overhauled enforces safety at compile time:

1. **Texture-Only Icon (Safe Everywhere):**
   `withIconTexture(Identifier texturePath)` renders the texture directly on both the Main Menu and in-world.
2. **Item / Block Icon + Mandatory Fallback (`IIconFallbackStep`):**
   Calling `withIcon(ItemLike)` or `withIcon(Identifier itemId)` returns `IIconFallbackStep<T>`, which **must** be terminated before continuing the fluent chain:
   * `.withFallbackTexture(Identifier texturePath)` — Renders the item in-world and uses `texturePath` on the Main Menu.
   * `.withDefaultFallback()` — Renders the item in-world and falls back to `minecraft:textures/item/writable_book.png` (containers) or `minecraft:textures/item/paper.png` (categories) on the Main Menu.

---

## Interactive Manifest Markup

Manifests and introductions are localized strings stored in your mod's language file (e.g., `assets/<modId>/lang/en_us.json`). Config Overhauled's `ManifestParser` transforms inline markup into styled text and **clickable deep links** that jump straight to a target config, category tab, group, or highlighted property row.

### Supported Inline Formatting Tags
* `<b>...</b>` — Bold text
* `<i>...</i>` — Italic text
* `<u>...</u>` — Underlined text

Tags may be nested freely (e.g., `<b><i>Important</i></b>`).

### Supported Deep-Link Tags

| Syntax | Auto-Labeled (Self-Closing) | Custom Label |
| :--- | :--- | :--- |
| Config Container | `<config:combat/>` | `<config:combat>Combat Settings</config>` |
| Category | `<category:weapons/>` | `<category:weapons>Weapon Tuning</category>` |
| Group / Sub-Group | `<group:weapons.swords.criticals/>` | `<group:weapons.swords.criticals>Criticals</group>` |
| Property | `<property:weapons.swords.criticals.crit_multiplier/>` | `<property:weapons.swords.criticals.crit_multiplier>Crit Multiplier</property>` |

### Path Resolution & Cross-Container References
* **Relative to current context:** Inside a container or category manifest, paths resolve relative to the active `Category` -> active `ConfigContainer` -> implicit `main` container.
* **Cross-container references:** Prefix any `<category:>`, `<group:>`, or `<property:>` path with `<containerId>/` to jump into another container:

{% code title="assets/mymod/lang/en_us.json" %}
```json
{
  "mymod.config.introduction": "Welcome to <b>My Mod</b>!\nStart with <config:main>General Settings</config> or jump straight to <property:combat/weapons.swords.criticals.crit_multiplier>Critical Multiplier</property>.",
  "mymod.config.combat.manifest": "Controls melee and ranged balance.\nSee <category:weapons/> or inspect <group:weapons.swords/>."
}
```
{% endcode %}

{% hint style="info" %}
When you click a `<property:...>` or `<group:...>` link on the landing page, Config Overhauled opens the target `ConfigContainer`, switches to the target `Category` tab, scrolls directly to the target row/header, and briefly highlights it.
{% endhint %}

---

## Auto-Generated Hierarchy Trees

If a container or category does **not** declare a custom manifest (or its manifest translation key is not yet populated), Config Overhauled automatically generates a clickable Unicode box-drawing overview tree (`ManifestTreeGenerator`) listing every category, group, nested sub-group, and property inside that container—so your landing page is immediately useful before writing a single line of prose.

---

## Dev-Only In-Game Manifest Editor

When running in a development environment (`Services.PLATFORM.isDevelopmentEnvironment()`), the landing page exposes a built-in **Edit Manifest** workflow so you can author, preview, and export introductions and manifests directly inside the game without restarting:

* **Guided Mode (`@`-Mention Completion):** Type `@` to open an autocomplete popup listing valid containers, categories, groups, and properties in your `ConfigManager`, inserting valid deep-link tags automatically.
* **Raw Mode:** Edit the underlying markup text directly with live validation highlighting any unresolved references.
* **Instant Preview & Timestamped JSON Export:** Saving applies an immediate in-memory preview override on the landing page and exports a timestamped JSON snippet to:
  ```text
  config/<modId>/manifest/<safeKey>-<yyyyMMdd-HHmmss>.json
  ```
  Copy the exported key-value pair directly into `assets/<modId>/lang/en_us.json` when you're happy with the formatting.
