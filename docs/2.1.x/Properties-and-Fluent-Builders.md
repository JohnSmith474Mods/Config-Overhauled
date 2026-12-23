---
description: "Declare strongly typed configuration properties using Config Overhauled 2.0.0's F-Bounded fluent builders, composable validation, dynamic dependent bounds, and reactive listeners."
---

# Properties & Fluent Builders

Config Overhauled 2.0.0 uses an **F-Bounded Polymorphic fluent builder** (`Group.define(...)`) that enforces scope safety and exposes type-specific constraint modifiers at compile time—without losing shared modifiers like comments, label styling, custom validators, or change listeners.

---

## The Fluent Builder Pipeline

Every static property follows a 4-phase declaration sequence:

```java
Property<Integer> maxPlayers = GROUP
        .define("max_players")             // Phase 0: resourceName (IConfigStep)
        .asProperty()                      // Branch into property builder (IScopeStep)
        .levelSide()                       // Phase 1: ConfigScope (IClientTypeStep / IServerTypeStep / ITypeStep)
        .asInteger(16)                     // Phase 2: Data type -> INumericBuilder<Integer>
        .range(1, 100)                     // Phase 3: Type-specific + shared IOptionalStep modifiers
        .step(1)
        .withComment("Maximum players allowed in this arena.")
        .onChanged(newMax -> ArenaManager.resize(newMax))
        .register();                       // Phase 4: Finalize & bind to ConfigContainer
```

### Phase 0: `.asProperty()` vs. `.asSubGroup()`
Calling `group.define("id")` returns `Group.IConfigStep`, where you explicitly choose between:
* `.asProperty()` — Proceeds to `IScopeStep` to define a leaf property.
* `.asSubGroup()` — Creates or resolves a nested sub-group beneath `group` (see [Architecture & Hierarchy](Architecture-and-Hierarchy.md#4-group--recursive-sub-groups)).

{% hint style="warning" %}
Calling `.clientSide()`, `.globalSide()`, `.levelSide()`, or `.withScope(...)` directly on `group.define("id")` without `.asProperty()` is **deprecated since 2.0.0** (`forRemoval = true`) and exists solely as a temporary bridge from 1.x. Always insert `.asProperty()` in new code.
{% endhint %}

### Phase 1: Compile-Time Scope Branching
* `.clientSide()` -> returns `Group.IClientTypeStep` (all shared types **plus** client-only types such as `.asKeyBind(...)`).
* `.globalSide()` / `.levelSide()` -> returns `Group.IServerTypeStep` (all shared server-safe types; client-only types cannot be called at compile time).
* `.withScope(ConfigScope)` -> returns `Group.ITypeStep` (generalized shared types).

---

## Built-In Data Types & Specialized Builders

| Builder Call | Java Type `T` | Specialized Builder | Type-Specific Modifiers |
| :--- | :--- | :--- | :--- |
| `asBoolean(boolean)` | `Boolean` | `IBooleanBuilder` | *(shared `IOptionalStep`)* |
| `asInteger(int)` | `Integer` | `INumericBuilder<Integer>` | `min`, `max`, `range` (static or `Supplier`), `onBoundConflict`, `step`, `asSlider` |
| `asLong(long)` | `Long` | `INumericBuilder<Long>` | `min`, `max`, `range` (static or `Supplier`), `onBoundConflict`, `step`, `asSlider` |
| `asFloat(float)` | `Float` | `INumericBuilder<Float>` | `min`, `max`, `range` (static or `Supplier`), `onBoundConflict`, `step`, `asSlider` |
| `asDouble(double)` | `Double` | `INumericBuilder<Double>` | `min`, `max`, `range` (static or `Supplier`), `onBoundConflict`, `step`, `asSlider` |
| `asRGBColor(int)` | `Integer` | `IColorBuilder` | 24-bit opaque `#RRGGBB` (`Color.RGB_CODEC`) |
| `asARGBColor(int)` | `Integer` | `IColorBuilder` | 32-bit translucent `#AARRGGBB` (`Color.ARGB_CODEC`) |
| `asString(String)` | `String` | `IStringBuilder` | `maxLength(int)`, `pattern(String\|Pattern[, String])` |
| `asEnum(E)` | `E extends Enum<E>` | `IEnumBuilder<E>` | Built-in case-insensitive codec (`StringRepresentable` or `Enum.name()`) |
| `asEnum(E, Codec<E>)` | `E extends Enum<E>` | `IEnumBuilder<E>` | Custom enum codec |
| `asList(List<E>, Codec<E>)` | `List<E>` | `IListBuilder<E>` | `minSize(int)`, `maxSize(int)`, `sizeRange(int, int)`, `unique()` |
| `asBlock(Block)` | `Block` | `IRegistryBuilder<Block>` | Registry-backed `Block` picker |
| `asItem(Item)` | `Item` | `IRegistryBuilder<Item>` | Registry-backed `Item` picker |
| `asBlocks(List<Block>)` | `List<Block>` | `IListBuilder<Block>` | `minSize`, `maxSize`, `sizeRange`, `unique` |
| `asItems(List<Item>)` | `List<Item>` | `IListBuilder<Item>` | `minSize`, `maxSize`, `sizeRange`, `unique` |
| `asKeyBind(KeyBind)` *(client only)* | `KeyBind` | `IKeyBindBuilder` | See [Client-Side Key Bindings](Key-Bindings.md) |
| `as(PropertyType<T, B>, T)` | Custom `T` | Custom `B` | Open third-party extension hook; see [Custom Properties & Widgets](Custom-Properties-and-Widgets.md) |

{% hint style="info" %}
The 1.x three-argument numeric overloads (`asInteger(def, min, max)`, `asDouble(def, min, max)`, `asFloat(def, min, max)`, `asLong(def, min, max)`) are **deprecated since 2.0.0** (`forRemoval = true`). Prefer `.asInteger(def).range(min, max)` and its equivalents.
{% endhint %}

### Built-In Enum Codec (`asEnum(E)`)
You no longer need to supply a manual `Codec<E>` for enums. Calling `.asEnum(MyMode.NORMAL)` automatically creates a case-insensitive codec that matches `StringRepresentable#getSerializedName()` when implemented, or `Enum#name()` otherwise.

### Colors (`asRGBColor` & `asARGBColor`)
Colors are backed by `Integer` and serialized in TOML as readable hex strings (`"#RRGGBB"` or `"#AARRGGBB"` via `Color.RGB_CODEC` / `Color.ARGB_CODEC`), with a dedicated in-game interactive HSV color picker modal (`ColorPopup`).

```java
public static final Property<Integer> ACCENT_COLOR = VISUALS
        .define("accent_color")
        .asProperty()
        .clientSide()
        .asRGBColor(0x3B82F6)
        .register();

public static final Property<Integer> OVERLAY_TINT = VISUALS
        .define("overlay_tint")
        .asProperty()
        .clientSide()
        .asARGBColor(0x80102030)
        .register();
```

---

## Type-Specific Validation & Constraints

All type-specific constraints are enforced consistently during TOML loading, GUI editing, programmatic `set(...)`, and authoritative server updates.

### String Constraints (`IStringBuilder`)
* `.maxLength(int maxLength)` — Rejects strings longer than `maxLength`.
* `.pattern(String regex)` / `.pattern(String regex, String failureMessage)` — Compiles a `Pattern` and enforces full-match validation.
* `.pattern(Pattern pattern)` / `.pattern(Pattern pattern, String failureMessage)` — Reuses a precompiled `Pattern`.

```java
public static final Property<String> SERVER_TAG = GENERAL_GROUP
        .define("server_tag")
        .asProperty()
        .globalSide()
        .asString("survival")
        .maxLength(24)
        .pattern("[a-z0-9_-]+", "Must be lowercase alphanumeric with hyphens or underscores")
        .register();
```

### List Constraints (`IListBuilder<E>`)
* `.minSize(int minSize)` — Enforces a minimum element count.
* `.maxSize(int maxSize)` — Enforces a maximum element count.
* `.sizeRange(int minSize, int maxSize)` — Enforces inclusive `[minSize, maxSize]` element counts.
* `.unique()` — Rejects duplicate elements in the list.

```java
public static final Property<List<Item>> STARTER_ITEMS = REWARDS
        .define("starter_items")
        .asProperty()
        .levelSide()
        .asItems(List.of(Items.BREAD, Items.TORCH))
        .sizeRange(0, 9)
        .unique()
        .register();
```

### Composable Custom Validators (`IOptionalStep`)
Chain any number of `.withValidator(...)` predicates on **any** property type. Multiple validators compose and execute in declaration order:

```java
public static final Property<Integer> EVEN_BATCH_SIZE = TUNING
        .define("even_batch_size")
        .asProperty()
        .globalSide()
        .asInteger(8)
        .range(2, 64)
        .withValidator(v -> v % 2 == 0, "Batch size must be an even number")
        .register();
```

You can also validate candidate values programmatically at any time:
* `property.validateValue(candidate)` -> `Optional<String>` (empty if valid, or the failure message if rejected).
* `property.isValidValue(candidate)` -> `boolean`.

---

## Dynamic Dependent Bounds

Numeric properties (`INumericBuilder<N>`) accept **`Supplier<N>`** for `.min(...)`, `.max(...)`, and `.range(...)`, allowing one property's valid interval to depend live on another property's value.

Because every `Property<T>` implements `Supplier<T>`, you can pass another property handle directly or compose a lambda expression:

```java
public static final Property<Integer> MIN_SPAWN_Y = WORLDGEN
        .define("min_spawn_y")
        .asProperty()
        .levelSide()
        .asInteger(16)
        .range(-64, 256)
        .register();

public static final Property<Integer> MAX_SPAWN_Y = WORLDGEN
        .define("max_spawn_y")
        .asProperty()
        .levelSide()
        .asInteger(96)
        .min(() -> MIN_SPAWN_Y.get() + 8)   // Live dynamic lower bound!
        .max(320)                            // Static upper bound
        .onBoundConflict(BoundConflictPolicy.PREFER_UPPER)
        .register();
```

### How Live Preview & Batch Sync Work Together
* **In the GUI:** Widgets evaluate dynamic bounds inside the screen's active [`ConfigEditSession`](Synchronization-and-Network-Protocol.md#transactional-editing-with-configeditsession), so changing `MIN_SPAWN_Y` from `16` to `100` immediately updates `MAX_SPAWN_Y`'s allowed range tooltip and validation *before* you even click **Save**—while gameplay threads still see the committed value `16`.
* **Over the Network:** When committing edits to a server, `ServerPayloadHandler` automatically applies static/anchor properties *before* dynamically bounded properties inside the atomic batch packet so dependent ranges validate against the new anchor value.

### Resolving Inverted Bounds (`BoundConflictPolicy`)
If a dynamic bound moves past the opposite bound (`rawLower > rawUpper`), Config Overhauled collapses the interval to a safe single-point range according to `.onBoundConflict(BoundConflictPolicy)`:

| Policy | Effective Range When `rawLower > rawUpper` | Best Used For |
| :--- | :--- | :--- |
| `BoundConflictPolicy.PREFER_LOWER` *(default)* | `[rawLower, rawLower]` | Safety floors (e.g., keeping a denominator >= numerator) |
| `BoundConflictPolicy.PREFER_UPPER` | `[rawUpper, rawUpper]` | Hard ceilings (e.g., world height limit or 100% cap) |
| `BoundConflictPolicy.PREFER_STATIC` | Prefers whichever bound is statically defined (falls back to `PREFER_LOWER` if both are dynamic) | Mixed static + dynamic bounds where the fixed constant is authoritative |

### Numeric Presentation Hints
* `.step(N step)` — Declares the preferred increment step size for numeric controls and future slider UX.
* `.asSlider()` — Forward-compatible presentation hint marking the numeric property for slider controls (dedicated slider UX is scheduled for 2.2.0).

---

## Metadata, Styling & Reactive Listeners

Every specialized builder inherits these shared modifiers from `Group.IOptionalStep<T, B>`:

### Multi-Line Comments
Calling `.withComment(String)` multiple times **appends each call on a new line** in the generated TOML file rather than overwriting previous comments:

```java
.withComment("Controls how aggressively mobs detect stealth players.")
.withComment("Higher values increase detection radius linearly.")
```

Additionally, if no `.tooltip` translation key exists in a language file, `ConfigTextResolver` automatically falls back to displaying `property.comment()` as the GUI tooltip.

### Label Styling & Custom Translation Keys
* `.withTranslationKey(String key)` — Overrides the automatic translation key path.
* `.withLabelStyle(Style style)` / `.withLabelStyle(UnaryOperator<Style>)` / `.withLabelStyle(ChatFormatting... formats)` — Applies color, bold, italic, or custom `Style` formatting to the property's GUI label (whether localized or auto-formatted from `resourceName()`):

```java
.withLabelStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
// or
.withLabelStyle(s -> s.withColor(0x55FFFF).withItalic(true))
```

### Reactive Change Listeners (`onChanged` & `addListener`)
Attach callbacks directly in the builder chain with `.onChanged(...)`—no need to reference a `static final Property` field inside its own initializer:

```java
// 1. Value-only Consumer<T>
.onChanged(newValue -> MyRenderCache.setOpacity(newValue))

// 2. Old/New transition BiConsumer<T, T>
.onChanged((oldVal, newVal) -> MyLogger.info("Changed from {} to {}", oldVal, newVal))

// 3. Zero-arg Property.Listener (functional interface, with optional onPropertyInvalidated())
.onChanged(() -> MyCache.invalidate())
```

You can also attach and detach listeners dynamically at runtime on any `Property<T>`:

```java
Property.Listener handle = MyModConfig.MAX_ENERGY.addListener(newCap -> rebuildBuffers(newCap));
// Later, when tearing down a subsystem:
MyModConfig.MAX_ENERGY.removeListener(handle);
```

{% hint style="info" %}
**When do listeners fire?**
Listeners are invoked on `set(...)`, on `load(...)` when the loaded value differs from the current runtime value, on `onSync(...)` when authoritative server values arrive, on `acceptAuthoritativeUpdate(...)`, on `onDisconnect()` when reverting synced overrides, and on `onServerDetach()` when `LEVEL` properties reset between worlds.
{% endhint %}

---

## Runtime State & Disk I/O Operations

### Reading & Mutating Properties
* `property.get()` — Returns the active runtime value (or the staged draft value when called inside an active `ConfigEditSession` scoped block on the client thread).
* `property.set(T newValue)` — Validates/coerces `newValue`, updates both disk and runtime state in memory, and notifies listeners. Does **not** automatically flush to disk—call `saveScope(...)` or `save()` when persisting programmatic edits.
* `property.defaultValue()` — Returns the effective default value (including any active external override on a `MirrorableProperty`). Use `property.baseDefaultValue()` for the original unoverridden default.

### Disk Synchronization Methods
Available on both `ConfigManager` (across all containers) and `ConfigContainer` (for a single container):

| Method | Behavior |
| :--- | :--- |
| `loadScope(ConfigScope)` | Synchronously reloads the TOML file for a single scope. |
| `saveScope(ConfigScope)` | Synchronously writes dirty/current values for a single scope. |
| `load()` | Synchronously reloads all active scopes. |
| `save()` | Synchronously writes all active scopes. |
| `saveAll()` | Asynchronously writes all active scopes, returning `CompletableFuture<Void>`. |
| `ConfigRegistry.saveAllSynchronously()` | Synchronously saves all registered managers across every mod. |
