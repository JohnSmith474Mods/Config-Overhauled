---
description: "Expose opted-in MirrorableProperty handles across mods or containers to display shared settings in another UI and override effective defaults without duplicating storage."
---

# Cross-Mod Property Mirroring

Library mods and modular mod suites often expose shared mechanics whose settings belong in a single authoritative TOML file—yet addon mods or feature-specific sub-configs want players to discover and edit those settings directly inside their own configuration screens, or ship a tailored default value.

Config Overhauled 2.0.0 solves this with **compile-time opt-in `MirrorableProperty<T>`**:
* **Single Source of Truth:** The owning mod's `ConfigContainer` remains solely responsible for TOML persistence, `/config_overhauled localization` generation, and server-client network synchronization.
* **Opt-In by Default Denial:** Standard `Property<T>` instances **cannot** be mirrored or have their defaults overridden. Library authors explicitly opt individual properties in at compile time with `.allowMirroring()`.
* **User Edits Protected:** Default overrides apply automatically to fresh/unsaved configs while preserving pre-existing player or server TOML values.

---

## Step 1: Opting In (Owning / Library Mod)

Call `.allowMirroring()` before `.register()` on any property builder. This narrows the terminal return type from `Property<T>` to `MirrorableProperty<T>` (`MirrorableProperty<T> extends Property<T>`):

{% code title="CoreLibraryConfig.java" %}
```java
package com.example.corelib.config;

import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.core.property.MirrorableProperty;
import johnsmith.configoverhauled.api.registry.ConfigRegistry;

public final class CoreLibraryConfig {
    public static final ConfigManager MANAGER = ConfigRegistry.getOrCreateManager("corelib");
    public static final Category MECHANICS = MANAGER.define("mechanics").asCategory();
    public static final Group ARMOR = MECHANICS.define("armor").asGroup();

    // Opted in -> returns MirrorableProperty<Integer>
    public static final MirrorableProperty<Integer> PROTECTION_NUMERATOR = ARMOR
            .define("protection_numerator")
            .asProperty()
            .levelSide()
            .asInteger(1)
            .range(1, 20)
            .withComment("Numerator controlling damage reduction scaling.")
            .allowMirroring()
            .register();
}
```
{% endcode %}

{% hint style="info" %}
`IMirrorableStep<T>` retains all shared `IOptionalStep` modifiers (`withComment`, `withTranslationKey`, `withLabelStyle`, `withValidator`, `onChanged`), so you can chain `.allowMirroring()` anywhere after your type-specific modifiers (such as `.range(...)`, `.pattern(...)`, or `.unique()`).
{% endhint %}

---

## Step 2: Mirroring & Overriding Defaults (Dependent Mod or Sub-Config)

Any other mod—or another `ConfigContainer` / `Group` within the same mod—can mirror the handle into its own `Group`:

### Display Only (Keep Owning Mod's Default)
```java
// Displays CoreLibraryConfig.PROTECTION_NUMERATOR inside MyAddonConfig.COMBAT_GROUP
MyAddonConfig.COMBAT_GROUP.mirrorProperty(CoreLibraryConfig.PROTECTION_NUMERATOR);
```

### Display + Override Effective Default
```java
// Displays the property AND overrides its effective default from 1 -> 4 on behalf of "myaddon"
MyAddonConfig.COMBAT_GROUP.mirrorProperty(CoreLibraryConfig.PROTECTION_NUMERATOR, 4);
```

### Override Effective Default Without Mirroring Into a UI
If your mod wants to adjust a library's default without displaying the setting in your own config screen, call `overrideDefault` directly:

```java
boolean accepted = CoreLibraryConfig.PROTECTION_NUMERATOR.overrideDefault("myaddon", 4);
```

`overrideDefault(String requestingModId, T newDefault)` validates `newDefault` against the property's bounds and custom validators first, returning `true` if accepted or `false` if rejected.

---

## Default Override & Disk Preservation Rules

When an override is accepted:

1. **Effective Default Updates Everywhere:** `property.defaultValue()` returns the overridden default (`4`), while `property.baseDefaultValue()` retains the owning mod's original declaration (`1`).
2. **Metadata Inspection:** `property.hasDefaultOverride()` returns `true` and `property.defaultOverrideOwner()` returns `Optional.of("myaddon")`.
3. **Existing User Edits Are Preserved:** If a value was already loaded from a pre-existing TOML entry on disk, that saved value is **never overwritten**.
4. **Fresh / Untouched Configs Adopt the Override Immediately:** If the property was not loaded from a pre-existing TOML entry—even if the owning mod already called `init()` earlier during the same startup—its active disk and unsynced runtime values automatically update to `newDefault`, and the owning container re-saves the scope cleanly via `resaveScopeIfInitialized(...)`.
5. **TOML Comments Reflect the Override:** The owning mod's TOML comment automatically documents both values:
   ```toml
   # Numerator controlling damage reduction scaling.
   # Range: [1 - 20]
   # Default: 4 (overridden by myaddon; base default: 1)
   protection_numerator = 4
   ```
6. **GUI Reset Targets the Effective Default:** Clicking the row Reset button (or Footer Reset) resets the property to `defaultValue()` (`4`), not `baseDefaultValue()` (`1`).

---

## Ownership, UI, Tooltips & Widget Inheritance

Because mirroring creates a **live view** rather than a copy, Config Overhauled keeps ownership boundaries strict across every subsystem:

* **Shared Transactional Editing:** Editing a mirrored property in the dependent mod's config screen stages changes against the **canonical property** (`property.canonicalProperty()`). Saving commits straight to the owning mod's TOML file (or transmits a `ConfigBatchUpdateRequestPacket` targeting the owning mod's `modId` and `configId`).
* **Mirror Attribution Tooltips:** In the UI, mirrored rows automatically display a tooltip attribution line indicating which mod (or container) owns the property (`Mirrored from ...`), plus default-override provenance when overridden.
* **Widget Inheritance:** If the owning mod registered a custom widget in `WidgetRegistry.forMod(owningModId)`, mirrored rows automatically inherit that mod-scoped widget so the property looks and behaves identically in every config screen.
* **Clean Container Filtering:**
  * `container.getAllProperties()` returns **only owned properties** (excluding mirrored properties), ensuring TOML I/O, network sync, and `/config_overhauled localization` never duplicate mirrored entries.
  * `group.properties()` returns both owned and mirrored properties in declaration order for UI rendering.
  * `group.ownedProperties()` and `group.mirroredProperties()` let you inspect each subset separately.
  * `property.isMirroredIn(group)` returns `true` when `group` is displaying `property` as a mirror rather than owning it.
  * `group.remove(property)` detaches a mirrored view from `group` without removing the canonical property from its owning mod.
