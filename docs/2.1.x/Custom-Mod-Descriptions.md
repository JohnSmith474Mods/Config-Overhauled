---
description: "Author localized rich-text and seasonal holiday mod descriptions for Config Overhauled's Mods screen (ModMenu++) using lang/*.json keys—with zero Java dependency and full compatibility with native mod screens."
---

# Custom Mod Descriptions

Config Overhauled 2.1.0 (**ModMenu++**) supports optional **localized, rich-text, and seasonal mod descriptions** declared directly in your mod's standard Minecraft language files (`assets/<modId>/lang/*.json`).

Because these descriptions live in `lang/*.json` rather than in `fabric.mod.json`, `META-INF/mods.toml`, or `META-INF/neoforge.mods.toml`:

* **No Java dependency required:** Any mod (or resource pack) can provide rich descriptions for Config Overhauled's Mods screen without compiling against Config Overhauled.
* **Native screen compatibility preserved:** Mod Menu, Forge's Mods screen, and NeoForge's Mods screen continue reading your plain metadata description untouched—no raw markup tags leak into other mod screens.
* **Full localization support:** Translators can localize your mod's description across languages (`en_us.json`, `de_de.json`, `ja_jp.json`, etc.) using standard Minecraft resource pack workflows.

---

## Translation Key Convention & Resolution Order

Add a key matching `config_overhauled.mod_description.<modId>` (and optional seasonal variants) to your `assets/<modId>/lang/en_us.json`:

```json
{
  "config_overhauled.mod_description.mymod": "<color:#55FFFF><b>My Mod</b></color> adds modular arcane crafting.\n\n<b>Highlights:</b>\n• <u>Custom Altars:</u>\n  <color:#AAAAAA>Build multiblock structures with configurable power tiers.</color>"
}
```

When Config Overhauled displays a mod in its Mods screen, it resolves the description using the following fallback chain:

1. **Seasonal key (if active & enabled):** `config_overhauled.mod_description.<modId>.<season>` — checked only when the current local date falls inside a holiday window and **Enable Festive Descriptions** (`enable_festive_descriptions`) is `true`.
2. **Base custom key:** `config_overhauled.mod_description.<modId>` — used whenever no active seasonal key is present.
3. **Modloader metadata fallback:** The plain description from `fabric.mod.json`, `META-INF/mods.toml`, or `META-INF/neoforge.mods.toml` (rendered as plain text without tag parsing).

{% hint style="info" %}
Rich-text tag parsing is **only enabled** when a `config_overhauled.mod_description.<modId>` (or seasonal) key is resolved. Plain metadata descriptions from modloaders are never parsed as markup, so literal `<...>` characters in third-party mod descriptions render safely.
{% endhint %}

---

## Supported Formatting & Vanity Tags

All tags are **case-insensitive**, **nestable**, and **persist across `\n` line breaks** until closed. Closing tags pop the most recent active style off the stack.

| Tag | Effect | Notes |
| :--- | :--- | :--- |
| `<b>...</b>` | **Bold** | Standard Minecraft bold style. |
| `<i>...</i>` | *Italic* | Standard Minecraft italic style. |
| `<u>...</u>` | <u>Underline</u> | Standard Minecraft underline style. |
| `<s>...</s>` | ~~Strikethrough~~ | Standard Minecraft strikethrough style. |
| `<color:#RRGGBB>...</color>` | Custom 24-bit RGB hex color | Requires a 6-digit hex code (`#55FFFF`, `#AAAAAA`, etc.). Overrides an outer `<rainbow>` while inside. |
| `<obf>...</obf>` | Obfuscated text | Applies Minecraft's obfuscated/glitch character effect. |
| `<sga>...</sga>` | Standard Galactic Alphabet | Switches the glyph font to Minecraft's enchanting table font (`minecraft:alt`). |
| `<rainbow>...</rainbow>` | Animated rainbow wave | Smoothly cycles each non-whitespace character across the HSV spectrum from left to right. |

### Multi-Line Hanging Indentation

When a description line begins with leading spaces or tabs (`\t` is expanded to 4 spaces), Config Overhauled measures that indentation and **preserves it on word-wrapped continuation lines** (capped at half the viewport width). This keeps indented bullet descriptions neatly aligned without manual line breaks:

```json
{
  "config_overhauled.mod_description.mymod": "<b>Key Features:</b>\n• <u>Automated Sorting:</u>\n  <color:#AAAAAA>Long descriptions that wrap across multiple lines stay aligned with the two-space indent above.</color>"
}
```

### Accessibility & Screen Reader Narration

Before passing a description to Minecraft's **Narrator**, Config Overhauled automatically strips all supported formatting and vanity tags so screen readers speak clean, natural prose without reading raw `<color:...>` or `<b>` tokens aloud.

---

## Seasonal / Holiday Descriptions

Mods can optionally provide festive description overrides for three seasonal events by appending `.<season>` to their base description key:

| Key Suffix | Active Date Window | Example Key |
| :--- | :--- | :--- |
| `.april_fools` | **April 1** | `config_overhauled.mod_description.mymod.april_fools` |
| `.halloween` | **October 25 – November 1** | `config_overhauled.mod_description.mymod.halloween` |
| `.christmas` | **December 1 – December 31** | `config_overhauled.mod_description.mymod.christmas` |

If a mod defines only a subset of holidays (for example, `.christmas` only), other holiday windows automatically fall back to the base `config_overhauled.mod_description.<modId>` key.

### Example with Seasonal Variants

```json
{
  "config_overhauled.mod_description.mymod": "<color:#55FFFF><b>My Mod</b></color> — modular automation for Minecraft.",
  "config_overhauled.mod_description.mymod.april_fools": "<rainbow><b>My Mod (Totally Serious Edition)</b></rainbow>\n<sga>Ancient secret patch notes</sga> — now with 100% more <obf>bugs</obf> features.",
  "config_overhauled.mod_description.mymod.halloween": "<color:#FF7722><b>My Mod — Spooky Edition</b></color>\n<color:#AAAAAA>Haunted gears and pumpkin-powered pipelines.</color>",
  "config_overhauled.mod_description.mymod.christmas": "<color:#FF5555><b>My</b></color> <color:#55FF55><b>Mod</b></color> <color:#FFFFFF><b>— Holiday Edition</b></color>\n<color:#AAAAAA>Frosty contraptions for the winter season.</color>"
}
```

### Player Controls

Players can opt out of seasonal effects at any time under **Config Overhauled -> Client Settings -> GUI Settings**:

* **Enable Festive Descriptions (`enable_festive_descriptions`, default `true`):** Disabling this skips seasonal description keys (falling back immediately to the base `config_overhauled.mod_description.<modId>` key) and reverts festive ModMenu++ iconography to the standard icon.
* **Enable Festive Snow (`enable_festive_snow`, default `true`):** Toggles the gentle falling snow overlay on Config Overhauled screens during December (also toggleable directly via the snowflake button on Config Overhauled screens while the December window is active).
