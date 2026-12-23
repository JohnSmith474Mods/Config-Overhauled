---
description: "Explore the transactional ConfigScreen footer, smart search filter tags, Option A/B translation keys, ConfigTextResolver fallbacks, and /config_overhauled CLI tools."
---

# Config Screen, Search & Localization

Config Overhauled's client configuration screen (`DefaultConfigScreen`) pairs a clean tabbed layout with **transactional editing**, **smart search filtering**, **zero-leakage localization**, and **built-in client CLI export commands**.

---

## Transactional Editing & Shift-Scoped Footer

Every `ConfigScreen` owns a [`ConfigEditSession`](Synchronization-and-Network-Protocol.md#transactional-editing-with-configeditsession). Modifying any widget stages a draft value in memory rather than immediately writing to disk or firing packets on every keystroke.

### Footer Controls

| Button | Default Behavior (Current View) | Holding **Shift** (All Tabs) |
| :--- | :--- | :--- |
| **Reset** / **Reset All** | Stages `defaultValue()` for visible properties in the active tab & search filter | Stages `defaultValue()` across **all** tabs in the container |
| **Revert** / **Revert All** | Discards staged drafts for visible properties in the active tab & search filter | Discards **all** staged drafts across the container |
| **Save** / **Save All** | Commits staged drafts for visible properties in the active tab & search filter | Commits **all** staged drafts across the container |
| **Done** | Closes the screen (prompts `UnsavedChangesPopup` if uncommitted drafts remain) | — |

{% hint style="info" %}
**Reload Alert for `LEVEL` Configs:**
If a player saves changes to a `ConfigScope.LEVEL` property and leaves the screen, Config Overhauled can display a reminder alert to run `/reload` when datapacks or world listeners depend on reload hooks. Users can toggle this reminder via Config Overhauled's own `show_reload_alert` client setting.
{% endhint %}

---

## Smart Search Query Syntax

The search bar at the top of `DefaultConfigScreen` filters properties live across the active category tab (supporting quoted phrases such as `#group:"sword criticals"`). Multiple terms and tags combine with **logical AND**:

| Filter Token | Matches | Example |
| :--- | :--- | :--- |
| Plain text | Property display label, resource name, group label, or tooltip | `damage` |
| `#group:<term>` | Group / sub-group ID or localized group header | `#group:criticals` |
| `#id:<term>` | Property `resourceName()` or full `configPath()` | `#id:max_energy` |
| `#key:<term>` | Canonical translation key | `#key:mymod.config` |
| `#word:<term>` | Whole-word match in display label or tooltip | `#word:hud` |
| `#scope:<scope>` | Operational scope: `client`, `global`, or `level` | `#scope:level` |
| `#modified` / `#modified:true\|false` | Properties whose live/staged value differs from `defaultValue()` | `#modified` |
| `#locked` / `#locked:true\|false` | Properties currently read-only due to server authority or Main Menu `LEVEL` lock | `#locked:false` |

---

## Localization Architecture (`ConfigTextResolver`)

Config Overhauled 2.0.0 supports both **single-config** and **multi-config** translation key schemes while guaranteeing **zero raw translation-key leakage** in the UI.

### Option A vs. Option B Translation Keys

#### Single-Config Mods (Option A — `!manager.hasSubConfigs()`)
| Element | Translation Key |
| :--- | :--- |
| Manager Introduction | `<modId>.config.introduction` |
| Main Container Manifest | `<modId>.config.manifest` |
| Category | `<modId>.config.<category>` |
| Category Manifest | `<modId>.config.<category>.manifest` |
| Group / Sub-Group | `<modId>.config.<category>.<groupPath>` |
| Property Label | `<modId>.config.<category>.<groupPath>.<property>` |
| Property Tooltip | `<modId>.config.<category>.<groupPath>.<property>.tooltip` |

#### Multi-Config Mods (Option B — `manager.hasSubConfigs()`)
Once at least one named sub-config is registered, container IDs are included in every canonical key so sub-configs never collide:

| Element | Translation Key |
| :--- | :--- |
| Manager Introduction | `<modId>.config.introduction` |
| Container Title | `<modId>.config.<configId>` |
| Container Manifest | `<modId>.config.<configId>.manifest` |
| Category | `<modId>.config.<configId>.<category>` |
| Category Manifest | `<modId>.config.<configId>.<category>.manifest` |
| Group / Sub-Group | `<modId>.config.<configId>.<category>.<groupPath>` |
| Property Label | `<modId>.config.<configId>.<category>.<groupPath>.<property>` |
| Property Tooltip | `<modId>.config.<configId>.<category>.<groupPath>.<property>.tooltip` |

{% hint style="success" %}
**Seamless Option A -> Option B Fallback:**
If your mod starts as a single-config mod (Option A) and later adds a sub-config (Option B), `ConfigTextResolver` automatically checks the legacy Option A key on the `"main"` container before falling back—so existing translations for your main config never break!
{% endhint %}

### Zero-Leakage Fallback Chains (`ConfigTextResolver`)
All built-in widgets—and any custom widget using `johnsmith.configoverhauled.api.client.gui.ConfigTextResolver`—resolve text cleanly:

* **Labels (`resolveContainerLabel`, `resolveCategoryLabel`, `resolveGroupLabel`, `resolvePropertyLabel`):**
  1. Canonical translation key (if present in `Language`).
  2. Legacy Option A key (on `"main"` container when `hasSubConfigs()`).
  3. Automatic Title-Case interpolation via `ConfigTextResolver.formatIdentifier(...)` (`max_health` -> `"Max Health"`, `HUDScale` -> `"Hud Scale"`).
  4. For properties, merges `property.labelStyle()` on top of the resolved `MutableComponent`.
* **Tooltips (`resolvePropertyDescription`):**
  1. Canonical `.tooltip` translation key.
  2. Legacy Option A `.tooltip` key (on `"main"` container).
  3. `property.comment()` (trimmed).
  4. `Optional.empty()` — never displays a raw `.tooltip` key string.
* **Enum Constants (`resolveEnumValue`):**
  1. Per-property key: `<propertyTranslationKey>.<constant_lower>`
  2. Legacy Option A per-property key (on `"main"` container)
  3. Shared mod-level enum key: `<modId>.config.enum.<enum_simple_name_lower>.<constant_lower>`
  4. Title-cased fallback (`VERY_HIGH` -> `"Very High"`, preferring `StringRepresentable#getSerializedName()` when implemented).

---

## Client CLI Commands (`/config_overhauled`)

Config Overhauled registers client-side developer and pack-maker commands under `/config_overhauled` across Fabric, Forge, and NeoForge:

### 1. Localization Export
```text
/config_overhauled localization <mod_id> [onlyMissingEntries]
```
* Generates a ready-to-paste JSON language template containing all containers, categories, groups, sub-groups, owned properties (skipping mirrored properties), `.tooltip` keys, enum keys, introductions, and declared manifests.
* `onlyMissingEntries` defaults to **`true`** (exports only keys missing from the currently active Minecraft language pack). Pass `false` to export the complete key set.
* Writes to `config/<mod_id>/lang/<mod_id>-<timestamp>.json` and prints a clickable chat link to open the file directly.

### 2. Config Snapshot Dump
```text
/config_overhauled dump <mod_id> <toml|json> <GLOBAL|LEVEL>
```
* Exports the active runtime values of all `GLOBAL` or `LEVEL` properties for `<mod_id>` in either `toml` or `json` format.
* Writes to `config/<mod_id>/dump/<mod_id>-<scope>-<timestamp>.<ext>` and prints a clickable chat link.

---

## Config Overhauled's Built-In Client Settings

Config Overhauled exposes its own user-facing preferences inside its `"main"` config (`config/config_overhauled/main-client.toml`):

| Property | Default | Description |
| :--- | :--- | :--- |
| `data_gen_link_color` | `#00FFFF` | Color of clickable file links printed by `/config_overhauled` commands. |
| `double_click_open_config` | `true` | Allows double-clicking config or category cards on the landing page to open them directly. |
| `show_reload_alert` | `true` | Displays a `/reload` reminder alert when leaving a config screen after editing `LEVEL`-scoped settings. |
| `prefix_sub_groups` *(mirrorable)* | `true` | Prefixes nested sub-group headers with their parent group title (e.g., `"Parent: Child"`). |
