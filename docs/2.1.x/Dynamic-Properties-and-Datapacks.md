---
description: "Allocate dynamic LEVEL-scoped configuration properties at runtime from datapacks or JSON using ConfigDescription, DynamicPropertyTypeRegistry, DynamicPropertyContext, and typed property listeners."
---

# Dynamic Properties & Datapacks

While static properties are declared at startup in Java, **Dynamic Properties** allow mods, datapacks, and data-driven content systems (such as custom spells, mobs, or recipes) to allocate `ConfigScope.LEVEL` configuration entries **at runtime**. Dynamic properties participate automatically in world-level TOML files, server-to-client synchronization, in-game GUI editing, and automatic cleanup on disconnect.

---

## Hierarchical Coordinates (`ConfigDescription`)

Every dynamic property is addressed by a 5-field immutable record `johnsmith.configoverhauled.api.data.ConfigDescription`:

```java
public record ConfigDescription(
        String modId,
        String configId,   // Optional in JSON; defaults to "main"
        String category,
        String group,      // Dot-delimited for nested sub-groups (e.g., "swords.criticals")
        String property
)
```

A 4-argument convenience constructor `new ConfigDescription(modId, category, group, property)` automatically targets `ConfigContainer.MAIN_ID` (`"main"`).

### JSON Schema (`ConfigDescription.CODEC`)
Embed `ConfigDescription.CODEC` directly inside your datapack or registry codecs:

{% code title="example_ability.json" %}
```json
{
  "config": {
    "mod_id": "mymod",
    "config_id": "combat",
    "category": "abilities",
    "group": "fireball.scaling",
    "property": "base_damage"
  },
  "default_damage": 8.0
}
```
{% endcode %}

* `config_id` is **optional** in JSON—omitting it defaults to `"main"` for full backwards compatibility with 1.x datapacks.
* `group` supports dot-delimited nested sub-group paths (`"fireball.scaling"` creates/resolves sub-group `scaling` under `fireball`).

---

## Built-In Dynamic Types (`DynamicPropertyTypeRegistry`)

`johnsmith.configoverhauled.api.registry.DynamicPropertyTypeRegistry` ships with **12 built-in `TypeDefinition<T>` constants** (all bound to `ConfigScope.LEVEL`):

| Constant | Namespaced ID | Java Type `T` | Concrete Listener Class (`api.listener.*`) |
| :--- | :--- | :--- | :--- |
| `BOOLEAN` | `config_overhauled:boolean` | `Boolean` | `BooleanPropertyListener` |
| `INTEGER` | `config_overhauled:integer` | `Integer` | `IntegerPropertyListener` *(bounded)* |
| `LONG` | `config_overhauled:long` | `Long` | `LongPropertyListener` *(bounded)* |
| `FLOAT` | `config_overhauled:float` | `Float` | `FloatPropertyListener` *(bounded)* |
| `DOUBLE` | `config_overhauled:double` | `Double` | `DoublePropertyListener` *(bounded)* |
| `RGB_COLOR` | `config_overhauled:rgb_color` | `Integer` | `RGBColorPropertyListener` |
| `ARGB_COLOR` | `config_overhauled:argb_color` | `Integer` | `ARGBColorPropertyListener` |
| `STRING` | `config_overhauled:string` | `String` | `StringPropertyListener` |
| `BLOCK` | `config_overhauled:block` | `Block` | `BlockPropertyListener` |
| `ITEM` | `config_overhauled:item` | `Item` | `ItemPropertyListener` |
| `BLOCKS` | `config_overhauled:blocks` | `List<Block>` | `BlocksPropertyListener` |
| `ITEMS` | `config_overhauled:items` | `List<Item>` | `ItemsPropertyListener` |

---

## Consuming Dynamic Properties via Typed Listeners

Rather than calling `manager.getOrCreateDynamicProperty(...)` manually on every tick, wrap dynamic coordinates in one of the **12 concrete listener classes** in `johnsmith.configoverhauled.api.listener.*`.

In Config Overhauled 2.0.0:
* All 12 listener constructors are **`public`**.
* `AbstractPropertyListener<T>` implements **`Supplier<T>`** alongside `Property<T>`, so static properties and dynamic listeners can be passed interchangeably to any `Supplier<T>` API (including dynamic bounds!).
* Listeners automatically re-resolve after world reloads or server reconnects (`onPropertyInvalidated()` clears the cached reference; the next `.get()` resolves cleanly).

### Unbounded Dynamic Property Listener
```java
import johnsmith.configoverhauled.api.data.ConfigDescription;
import johnsmith.configoverhauled.api.listener.BooleanPropertyListener;

ConfigDescription desc = new ConfigDescription("mymod", "combat", "abilities", "fireball.scaling", "ignite_blocks");
BooleanPropertyListener igniteBlocks = new BooleanPropertyListener(desc, true);

// Lazily resolves on first get() and tracks live server/GUI updates
if (igniteBlocks.get()) {
    igniteTarget(level, pos);
}
```

### Bounded Dynamic Property Listener
Numeric listeners (`IntegerPropertyListener`, `LongPropertyListener`, `FloatPropertyListener`, `DoublePropertyListener`) extend `BoundedPropertyListener<T>`, eagerly registering their `[min, max]` boundaries upon construction:

```java
import johnsmith.configoverhauled.api.data.ConfigDescription;
import johnsmith.configoverhauled.api.listener.FloatPropertyListener;

ConfigDescription desc = new ConfigDescription("mymod", "combat", "abilities", "fireball.scaling", "base_damage");
FloatPropertyListener baseDamage = new FloatPropertyListener(desc, 8.0f, 0.0f, 100.0f);

float damage = baseDamage.get();
```

### Direct Dynamic Allocation
If you need the raw `Property<?>` handle directly, call `ConfigManager.getOrCreateDynamicProperty(...)` (which routes to the container specified by `description.configId()`) or `ConfigContainer.getOrCreateDynamicProperty(...)`:

```java
ConfigManager manager = ConfigRegistry.getOrCreateManager("mymod");
Property<?> prop = manager.getOrCreateDynamicProperty(
        desc,
        DynamicPropertyTypeRegistry.FLOAT,
        8.0f,
        0.0f,
        100.0f
);
```

---

## Registering Custom Dynamic Property Types (Pure API)

In Config Overhauled 2.0.0, register custom dynamic property types cleanly using the **strongly typed `DynamicPropertyContext<T>` overload** (no unsafe casts or `impl` imports):

```java
import johnsmith.configoverhauled.api.core.property.AbstractProperty;
import johnsmith.configoverhauled.api.core.property.PropertySpec;
import johnsmith.configoverhauled.api.factory.DynamicPropertyContext;
import johnsmith.configoverhauled.api.registry.DynamicPropertyTypeRegistry;

public static final DynamicPropertyTypeRegistry.TypeDefinition<IntRange> INT_RANGE_DYNAMIC =
        DynamicPropertyTypeRegistry.register(
                "mymod",
                "int_range",
                IntRange.CODEC,
                (DynamicPropertyContext<IntRange> ctx) -> {
                    // ctx.toSpec(PropertyType) builds a dynamic PropertySpec bound to IntRangeProperty.TYPE
                    // so 3-tier WidgetRegistry lookups resolve IntRangeEntry automatically!
                    PropertySpec<IntRange> spec = ctx.toSpec(IntRangeProperty.TYPE);
                    return new DynamicIntRangeProperty(spec, ctx.min(), ctx.max());
                }
        );
```

`DynamicPropertyContext<T>` exposes typed accessors (`resourceName()`, `group()`, `scope()`, `defaultValue()`, `min()`, `max()`, `codec()`) plus convenience helpers (`specBuilder()`, `toSpec()`, and `toSpec(PropertyType<T, ?>)`).

You can then create a matching custom `AbstractPropertyListener<IntRange>` (or `BoundedPropertyListener<IntRange>`) referencing `INT_RANGE_DYNAMIC`, and look up registered definitions by namespaced string ID via `DynamicPropertyTypeRegistry.get("mymod:int_range")`.

{% hint style="info" %}
The legacy untyped `DynamicPropertyTypeRegistry.register(modId, typeId, codec, PropertyFactory<T>)` overload remains available for backwards compatibility, but new 2.0.0 code should prefer the `Function<DynamicPropertyContext<T>, Property<T>>` overload above.
{% endhint %}
