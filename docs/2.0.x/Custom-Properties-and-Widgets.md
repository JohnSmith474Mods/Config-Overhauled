---
description: "Create pure-API custom PropertyType builders, NightConfig-bridged compound properties, custom AbstractOptionEntry widgets, AbstractConfigPopup modals, and 3-tier WidgetRegistry overrides."
---

# Custom Properties & Widgets

Config Overhauled 2.0.0 is designed for **100% pure-API extensibility**: third-party mods can add custom compound property types, fluent builders, row widgets, and modal popups strictly against `johnsmith.configoverhauled.api.*` with **zero `impl` imports**.

The complete working reference implementation (`IntRange`, `IntRangeProperty`, `IntRangeEntry`, `IntRangePopup`, `CurriculumClient`) ships directly inside Config Overhauled's `curriculum` package.

---

## Part 1: Creating a Custom Static `PropertyType`

A custom static property consists of four clean pieces in `:common`:
1. An immutable **value type** with a Mojang `Codec<T>`.
2. An **`AbstractProperty<T>`** subclass defining domain invariants (`coerce`, `checkConstraints`, and optional `buildFormattedComment`).
3. An F-Bounded **`AbstractPropertyBuilder<T, B>`** subclass exposing type-specific fluent methods while inheriting all shared `IOptionalStep` modifiers automatically.
4. A **`PropertyType<T, B>`** token plugged directly into `group.define(...).asProperty().<scope>().as(MY_TYPE, defaultValue)`.

### Step 1: Define the Value Type & `Codec`
{% code title="IntRange.java" %}
```java
package com.example.mymod.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record IntRange(int min, int max) {
    public static final Codec<IntRange> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("min").forGetter(IntRange::min),
            Codec.INT.fieldOf("max").forGetter(IntRange::max)
    ).apply(instance, IntRange::new));

    public int span() {
        return this.max - this.min;
    }
}
```
{% endcode %}

### Step 2: Implement `AbstractProperty<T>`, `AbstractPropertyBuilder<T, B>` & `PropertyType`
{% code title="IntRangeProperty.java" %}
```java
package com.example.mymod.config;

import com.mojang.serialization.Codec;
import johnsmith.configoverhauled.api.core.property.AbstractProperty;
import johnsmith.configoverhauled.api.core.property.AbstractPropertyBuilder;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.core.property.PropertyBuildContext;
import johnsmith.configoverhauled.api.core.property.PropertySpec;
import johnsmith.configoverhauled.api.core.property.PropertyType;

import java.util.Optional;

public final class IntRangeProperty extends AbstractProperty<IntRange> {
    // Reusable PropertyType token — also used as a collision-free WidgetRegistry key!
    public static final PropertyType<IntRange, Builder> TYPE = Builder::new;

    private final int minAllowed;
    private final int maxAllowed;
    private final int minSpan;

    private IntRangeProperty(PropertySpec<IntRange> spec, int minAllowed, int maxAllowed, int minSpan) {
        super(spec);
        this.minAllowed = minAllowed;
        this.maxAllowed = maxAllowed;
        this.minSpan = minSpan;
    }

    public int minAllowed() { return this.minAllowed; }
    public int maxAllowed() { return this.maxAllowed; }
    public int minSpan() { return this.minSpan; }

    @Override
    protected IntRange coerce(IntRange value) {
        int low = Math.max(this.minAllowed, Math.min(this.maxAllowed, Math.min(value.min(), value.max())));
        int high = Math.max(this.minAllowed, Math.min(this.maxAllowed, Math.max(value.min(), value.max())));
        if (high - low < this.minSpan) {
            high = Math.min(this.maxAllowed, low + this.minSpan);
            low = Math.max(this.minAllowed, high - this.minSpan);
        }
        return new IntRange(low, high);
    }

    @Override
    protected Optional<String> checkConstraints(IntRange value) {
        if (value.min() > value.max()) {
            return Optional.of("Minimum cannot exceed maximum");
        }
        if (value.min() < this.minAllowed || value.max() > this.maxAllowed) {
            return Optional.of("Endpoints must stay within [" + this.minAllowed + ".." + this.maxAllowed + "]");
        }
        if (value.span() < this.minSpan) {
            return Optional.of("Range span must be at least " + this.minSpan);
        }
        return Optional.empty();
    }

    @Override
    protected String buildFormattedComment() {
        return super.buildFormattedComment()
                + "\n Allowed Bounds: [" + this.minAllowed + ".." + this.maxAllowed + "]";
    }

    public static final class Builder extends AbstractPropertyBuilder<IntRange, Builder> {
        private int minAllowed = Integer.MIN_VALUE;
        private int maxAllowed = Integer.MAX_VALUE;
        private int minSpan = 0;

        public Builder(PropertyBuildContext context, IntRange defaultValue) {
            super(context, defaultValue);
        }

        public Builder bounds(int minAllowed, int maxAllowed) {
            this.minAllowed = minAllowed;
            this.maxAllowed = maxAllowed;
            return this;
        }

        public Builder minSpan(int minSpan) {
            this.minSpan = minSpan;
            return this;
        }

        @Override
        protected Builder self() { return this; }

        @Override
        protected Codec<IntRange> resolveCodec() { return IntRange.CODEC; }

        @Override
        protected Property<IntRange> buildProperty(PropertySpec<IntRange> spec) {
            return new IntRangeProperty(spec, this.minAllowed, this.maxAllowed, this.minSpan);
        }
    }
}
```
{% endcode %}

### Step 3: Declare the Custom Property Fluently
```java
public static final Property<IntRange> LOOT_COUNT = REWARDS
        .define("loot_count")
        .asProperty()
        .levelSide()
        .as(IntRangeProperty.TYPE, new IntRange(4, 12))
        .bounds(1, 64)
        .minSpan(2)
        .withComment("Number of bonus items rolled per chest.")
        .register();
```

{% hint style="info" %}
**Restricting Scope on Custom `PropertyType`s:**
Override `PropertyType#supportsScope(ConfigScope)` to return `false` for unsupported scopes (for example, returning `scope == ConfigScope.CLIENT` for a client-only custom type) so invalid declarations fail fast with an `IllegalArgumentException`.
{% endhint %}

### NightConfig and `JavaOps` TOML Bridging
`AbstractProperty` automatically converts compound `Codec<T>` outputs (`Map`, `List`, nested records encoded via `JavaOps`) into structured NightConfig sub-tables and reads them back cleanly—so `LOOT_COUNT` serializes as human-readable TOML out of the box:

```toml
[general.rewards.loot_count]
	min = 4
	max = 12
```

---

## Part 2: Building Pure-API Custom Widgets & Modals

Config Overhauled exposes five public entry base classes and a modal base class inside `johnsmith.configoverhauled.api.client.gui.*`:

| Base Class | Package | Best Used For |
| :--- | :--- | :--- |
| `AbstractOptionEntry<T, W>` | `api.client.gui.entry` | Standard option row with label, reset button, lock/mirror tooltips, and a custom primary `AbstractWidget` `W` |
| `AbstractTextOptionEntry<T>` | `api.client.gui.entry` | Text-input option rows with live validation coloring |
| `AbstractButtonOptionEntry<T>` | `api.client.gui.entry` | Button-driven option rows (toggles, cyclers, popup launchers) |
| `AbstractListButtonEntry<E>` | `api.client.gui.entry` | List properties displaying item counts and opening a list editor |
| `AbstractConfigPopup<T>` | `api.client.gui.popup` | Centered overlay modals with dimmed backdrop, scope/lock header badges, Tab focus cycling, and Reset / Cancel / Apply footer controls |

### Example: Custom Option Row (`AbstractOptionEntry`)
{% code title="IntRangeEntry.java" %}
```java
package com.example.mymod.client.gui;

import com.example.mymod.config.IntRange;
import com.example.mymod.config.IntRangeProperty;
import johnsmith.configoverhauled.api.client.gui.entry.AbstractOptionEntry;
import johnsmith.configoverhauled.api.client.gui.screen.ConfigScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

public final class IntRangeEntry extends AbstractOptionEntry<IntRange, Button> {
    public IntRangeEntry(IntRangeProperty property, ConfigScreen parentScreen, Minecraft minecraft, Runnable onValueChanged) {
        super(property, parentScreen, minecraft, onValueChanged);
        // Keep button clickable even when server-locked so players can inspect values read-only
        this.widget.active = true;
        this.updateWidgetValue();
    }

    @Override
    protected Button createWidget() {
        return Button.builder(formatLabel(this.property.get()), b -> openPopup())
                .bounds(0, 0, 75, 20)
                .build();
    }

    @Override
    protected void updateWidgetValue() {
        if (this.widget != null) {
            this.widget.setMessage(formatLabel(this.property.get()));
        }
    }

    private Component formatLabel(IntRange range) {
        return Component.literal(range.min() + " .. " + range.max());
    }

    private void openPopup() {
        this.parentScreen.openPopup(new IntRangePopup(
                this.parentScreen,
                this.minecraft,
                (IntRangeProperty) this.property,
                this.isLocked,
                newRange -> {
                    this.setValue(newRange); // Stages into parentScreen's ConfigEditSession
                    this.updateWidgetValue();
                }
        ));
    }
}
```
{% endcode %}

### Safe Icons for Custom Widgets (`RenderableIcon` & `SafeIconRenderer`)
When rendering item, block, tag, or texture icons inside custom entries or popups, use `SafeIconRenderer` (`johnsmith.configoverhauled.api.client.gui`) to avoid air/null crashes and matrix/stratum leaks:

* `SafeIconRenderer.ofItem(Item[, float scale])` / `ofBlock(Block[, float scale])` / `ofStack(ItemStack[, float scale])`
* `SafeIconRenderer.ofItemTag(TagKey<Item>[, float scale, long intervalMs])` — Lazily resolves tag contents and cycles through items automatically.
* `SafeIconRenderer.cycling(List<RenderableIcon>[, long intervalMs])`
* `SafeIconRenderer.ofTexture(Identifier texture, int width, int height)`

---

## Part 3: 3-Tier `WidgetRegistry` Registration

Register your `WidgetFactory` once during **client initialization** using `johnsmith.configoverhauled.api.client.gui.registry.WidgetRegistry`.

### Resolution Precedence
`WidgetRegistry.createEntry(...)` resolves factories across **3 tiers** in strict priority order:

1. **Screen-local tier** — `screen.registerWidget(...)` on a single `ConfigScreen` instance.
2. **Mod-scoped tier** — `WidgetRegistry.forMod(modId).register(...)`, scoped exclusively to that mod's config screens (and inherited by cross-mod mirrored rows of that mod's properties).
3. **Global tier** — `WidgetRegistry.registerGlobal(...)`, shared automatically across every mod's config screens.

Within each tier, lookup runs in order: **`PropertyType` token -> exact `Property` class -> superclass chain -> interface BFS**.

### Registering Custom vs. Built-In Widgets

{% tabs %}
{% tab title="Global Custom PropertyType (Recommended)" %}
Registering against a `PropertyType` token guarantees zero collisions on erased generics or shared Minecraft types and automatically shares the widget with any dependent mod using your `PropertyType`:

```java
// Call from your client initializer (FabricClient / Forge / NeoForge client setup)
WidgetRegistry.registerGlobal(
        IntRangeProperty.TYPE,
        (property, screen, minecraft, onValueChanged) ->
                new IntRangeEntry((IntRangeProperty) property, screen, minecraft, onValueChanged)
);
```
{% endtab %}

{% tab title="Mod-Scoped Override (Customize Built-Ins)" %}
The global tier locks Config Overhauled's built-in property classes against overwrite so one mod cannot break another mod's UI. To customize how a built-in property type renders inside **your own mod's** screens, register against `WidgetRegistry.forMod(MOD_ID)`:

```java
WidgetRegistry.forMod(MyModConfig.MOD_ID).register(
        MyCustomProperty.class,
        (property, screen, minecraft, onValueChanged) ->
                new MyCustomEntry(property, screen, minecraft, onValueChanged)
);
```
{% endtab %}

{% tab title="Screen-Local Override" %}
```java
ConfigScreen screen = ConfigScreenFactory.createDefault(parent, MyModConfig.MANAGER);
screen.registerWidget(
        IntRangeProperty.TYPE,
        (property, s, mc, cb) -> new SpecialIntRangeEntry((IntRangeProperty) property, s, mc, cb)
);
```
{% endtab %}
{% endtabs %}

---

## Replacing the Entire Config Screen (`ConfigScreenFactory`)

If you need to replace the entire configuration screen rather than individual property widgets, you can supply a custom screen factory on your `ConfigManager` during client initialization:

```java
MyModConfig.MANAGER.setScreenFactory(parent -> {
    ConfigScreen screen = ConfigScreenFactory.createDefault((Screen) parent, MyModConfig.MANAGER);
    // Customize screen-level widget overrides here
    return screen;
});
```

{% hint style="warning" %}
**`setScreenFactory` Bypasses the Landing Page:**
Calling `ConfigManager.setScreenFactory(...)` replaces the entire screen entry point and bypasses Config Overhauled's multi-config landing page (logging a one-time warning if a landing page would otherwise be shown). Unless you are intentionally building a bespoke full-screen UI, prefer `WidgetRegistry.forMod(MOD_ID)` or `WidgetRegistry.registerGlobal(...)` so you keep the landing page, manifests, search bar, and transactional footer automatically.
{% endhint %}

---

## Common GUI Implementation Pitfalls

* **Stage Instead of Mutating Directly:** Inside custom `AbstractOptionEntry` subclasses, always call `this.setValue(newValue)` (or `parentScreen.stageValue(property, newValue)`) rather than `property.set(newValue)` so edits respect the screen's `ConfigEditSession`, Reset/Revert buttons, and atomic batch commits.
* **Respect `this.isLocked`:** Server-scoped properties viewed by non-operators on multiplayer servers (or `LEVEL` properties viewed on the Main Menu) set `this.isLocked = true`. Disable mutating controls (or open popups in read-only inspection mode) when locked.
* **Use `this.parentScreen.setDeferredTooltip(...)`:** Never render tooltips inline during `extractContent(...)`, or adjacent rows will paint over them. Always pass tooltip lines to `setDeferredTooltip(...)` so the screen renders them on the top Z-layer.
* **Keep Client Imports Out of `:common` Config Classes:** Register widgets inside a dedicated client initializer class (`MyModClient.init()`) so dedicated servers never attempt to class-load Minecraft client GUI types.
