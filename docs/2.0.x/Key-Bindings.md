---
description: "Configure client-side keyboard, mouse, modifier-only, and chord key bindings with KeyBind, KeyCodes, KeyCategory exclusions, and KeyBindHelper runtime matching."
---

# Client-Side Key Bindings

Config Overhauled 2.0.0 provides a dedicated, first-class **KeyBind** configuration type designed for custom editor screens, tool shortcuts, hold-to-inspect modifiers, and mod-specific hotkeys—complete with modifier chords, Left/Right/Any modifier granularity, opt-out input restrictions, an interactive capture modal, and conflict warnings.

{% hint style="info" %}
**Dedicated-Server Safe by Design:**
`KeyBind`, `KeyCodes`, `KeyModifier`, and `KeyCategory` live in `johnsmith.configoverhauled.api.data` with **zero client/LWJGL imports**, so you can declare `asKeyBind(...)` properties directly inside your shared `:common` configuration class. Only `KeyBindHelper` (`api.client.input`) is client-only.
{% endhint %}

---

## Declaring KeyBind Properties

Because key bindings are strictly client-side, `.asKeyBind(KeyBind defaultValue)` is exposed exclusively on `Group.IClientTypeStep` (immediately after `.clientSide()`). Calling `.asKeyBind(...)` on `.globalSide()` or `.levelSide()` fails at compile time.

```java
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.data.KeyBind;
import johnsmith.configoverhauled.api.data.KeyCategory;
import johnsmith.configoverhauled.api.data.KeyCodes;
import johnsmith.configoverhauled.api.data.KeyModifier;

// 1. Modifier chord (Ctrl + Z)
public static final Property<KeyBind> UNDO_KEY = CONTROLS
        .define("undo_key")
        .asProperty()
        .clientSide()
        .asKeyBind(KeyBind.of(KeyCodes.Z, KeyModifier.CTRL))
        .disallowModifierOnly()
        .disallowMouse()
        .register();

// 2. Virtual "Any Shift" modifier-only bind (matches either Left Shift or Right Shift)
public static final Property<KeyBind> INSPECT_HOLD = CONTROLS
        .define("inspect_hold")
        .asProperty()
        .clientSide()
        .asKeyBind(KeyBind.of(KeyCodes.ANY_SHIFT))
        .disallowModifiers()
        .requireBound()
        .register();

// 3. Unbound by default, excluding primary mouse clicks and system keys
public static final Property<KeyBind> QUICK_PING = CONTROLS
        .define("quick_ping")
        .asProperty()
        .clientSide()
        .asKeyBind(KeyBind.UNBOUND)
        .excludeCategory(KeyCategory.MOUSE_PRIMARY, KeyCategory.SYSTEM)
        .excludeKey(KeyCodes.ESCAPE)
        .register();
```

---

## Opt-Out Exclusions (`IKeyBindBuilder`)

By default, every keyboard key, modifier key (Left, Right, or Any), mouse button, modifier chord, and `KeyBind.UNBOUND` is permitted. Chain opt-out methods on `IKeyBindBuilder` to restrict allowed inputs:

| Method | Effect |
| :--- | :--- |
| `.excludeCategory(KeyCategory...)` | Disallows any key or mouse button matching the specified categories. |
| `.excludeCategories(Collection<KeyCategory>)` | Collection overload of `excludeCategory`. |
| `.excludeKey(String...)` | Disallows specific canonical `KeyCodes` identifiers (e.g., `KeyCodes.ESCAPE`, `KeyCodes.MOUSE_LEFT`). |
| `.excludeKeys(Collection<String>)` | Collection overload of `excludeKey`. |
| `.disallowModifiers()` | Prevents modifier chord flags (`Ctrl`, `Shift`, `Alt`, `Super`), restricting to a single primary key or mouse button. |
| `.singleKeyOnly()` | Convenience alias for `.disallowModifiers()`. |
| `.disallowModifierOnly()` | Convenience alias for `.excludeCategory(KeyCategory.MODIFIER_KEYS)` — prevents binding a modifier key as the primary key while still allowing modifier chords like `Ctrl + Z`. |
| `.disallowMouse()` | Convenience alias for `.excludeCategory(KeyCategory.MOUSE)`. |
| `.requireBound()` | Disallows `KeyBind.UNBOUND`, ensuring a valid key or mouse button is always set. |

### Available `KeyCategory` Values

| Category | Matches |
| :--- | :--- |
| `KEYBOARD` | Any keyboard key (excludes mouse buttons and `UNBOUND`) |
| `MOUSE` | Any mouse button (`key.mouse.*`) |
| `MOUSE_PRIMARY` | `KeyCodes.MOUSE_LEFT` and `KeyCodes.MOUSE_RIGHT` |
| `MODIFIER_KEYS` | Left, Right, and Any Shift / Control / Alt / Super keys bound as primary key |
| `FUNCTION_KEYS` | `F1` through `F25` |
| `NUMPAD` | Numeric keypad keys (`key.keyboard.keypad.*`) |
| `NAVIGATION` | Arrow keys, Home, End, Page Up, Page Down, Insert, Delete |
| `WHITESPACE` | Space, Tab, Enter, Backspace |
| `LETTERS` | Alphabetic keys `A` through `Z` |
| `DIGITS` | Top-row digits `0` through `9` |
| `PUNCTUATION` | Comma, period, brackets, slash, minus, equal, etc. |
| `SYSTEM` | Escape, Caps Lock, Scroll Lock, Num Lock, Print Screen, Pause, Menu |

---

## Working with `KeyBind`, `KeyCodes` & `KeyModifier`

### Constructing & Transforming `KeyBind` Values
`KeyBind` is immutable and automatically canonicalized:
* `KeyBind.UNBOUND` / `KeyBind.unbound()` — Canonical unbound state (`key.keyboard.unknown`, no modifiers).
* `KeyBind.of(String keyCode)` — Single key or mouse button (e.g., `KeyBind.of(KeyCodes.R)`, `KeyBind.of(KeyCodes.MOUSE_MIDDLE)`).
* `KeyBind.of(String keyCode, KeyModifier... modifiers)` — Key plus required modifier chord flags (e.g., `KeyBind.of(KeyCodes.S, KeyModifier.CTRL, KeyModifier.SHIFT)`).
* `KeyBind.parse(String raw)` — Parses canonical strings or convenient shorthands (e.g., `"ctrl+z"`, `"unbound"` -> `Optional<KeyBind>`).
* Immutable copy helpers: `.withKeyCode(String)`, `.withModifiers(...)`, `.withModifier(KeyModifier, boolean)`, `.toggleModifier(KeyModifier)`.
* Inspection helpers: `.keyCode()`, `.modifiers()`, `.isBound()`, `.isUnbound()`, `.isKeyboard()`, `.isMouse()`, `.isModifierOnly()`, `.isVirtualAnyModifier()`, `.hasModifiers()`, `.hasModifier(KeyModifier)`.

{% hint style="info" %}
**Self-Modifier Canonicalization:**
If the primary key is itself a modifier key (Left, Right, or Any), its own `KeyModifier` family is automatically stripped from `modifiers()` so redundant chords like `Shift + Left Shift` can never be constructed. Cross-family modifier chords like `Ctrl + Left Shift` remain valid!
{% endhint %}

### Modifier Side Variants (`KeyCodes` & `KeyModifier`)
`KeyModifier` defines the four canonical modifier families in serialization order: `CTRL`, `SHIFT`, `ALT`, `SUPER`.

When binding a modifier key as the **primary key**, `KeyCodes` distinguishes three side variants per family:
* **Left:** `KeyCodes.LEFT_CONTROL`, `KeyCodes.LEFT_SHIFT`, `KeyCodes.LEFT_ALT`, `KeyCodes.LEFT_SUPER`
* **Right:** `KeyCodes.RIGHT_CONTROL`, `KeyCodes.RIGHT_SHIFT`, `KeyCodes.RIGHT_ALT`, `KeyCodes.RIGHT_SUPER`
* **Virtual Any-Side:** `KeyCodes.ANY_CONTROL`, `KeyCodes.ANY_SHIFT`, `KeyCodes.ANY_ALT`, `KeyCodes.ANY_SUPER`

### Canonical TOML Serialization
`KeyBind.CODEC` serializes bindings cleanly as `"[ctrl+][shift+][alt+][super+]<keyCode>"` or `"unbound"`:

{% code title="config/mymod/main-client.toml" %}
```toml
[general.controls]
	undo_key = "ctrl+key.keyboard.z"
	inspect_hold = "key.keyboard.shift"
	quick_ping = "unbound"
```
{% endcode %}

---

## Runtime Matching & Polling (`KeyBindHelper`)

On the **client side**, use `johnsmith.configoverhauled.api.client.input.KeyBindHelper` to match screen events, poll held keys, and format localized key names.

```java
import johnsmith.configoverhauled.api.client.input.KeyBindHelper;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

// Inside a custom Screen's keyPressed(KeyEvent)
@Override
public boolean keyPressed(KeyEvent event) {
    if (KeyBindHelper.matches(MyModConfig.UNDO_KEY.get(), event)) {
        performUndo();
        return true;
    }
    return super.keyPressed(event);
}

// Inside a custom Screen's mouseClicked(MouseButtonEvent, boolean)
@Override
public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
    if (KeyBindHelper.matchesMouse(MyModConfig.QUICK_PING.get(), event)) {
        triggerQuickPing();
        return true;
    }
    return super.mouseClicked(event, isDoubleClick);
}

// Live polling during render or client tick (works for keyboard, mouse, chords, and Any-side modifiers)
boolean inspecting = KeyBindHelper.isDown(MyModConfig.INSPECT_HOLD.get());

// Localized UI display label (e.g., "Ctrl + Z", "Any Shift", "Middle Button", "Unbound")
Component hotkeyLabel = KeyBindHelper.getDisplayName(MyModConfig.UNDO_KEY.get());
```

### Complete `KeyBindHelper` Utility Reference

| Method | Purpose |
| :--- | :--- |
| `matches(KeyBind, KeyEvent)` | Matches keyboard press events with exact modifier state (also handles modifier-only chords pressed in either order). |
| `matchesMouse(KeyBind, MouseButtonEvent)` | Matches mouse button press events with exact modifier state. |
| `isDown(KeyBind)` | Polls whether the primary key/button and exact required modifiers are currently held down. |
| `isKeyCodeDown(String)` | Polls a single canonical `KeyCodes` identifier (including virtual `ANY_*` modifiers). |
| `getCurrentlyHeldModifiers()` | Returns an `EnumSet<KeyModifier>` of all currently held modifier families. |
| `keyCodeFromKeyEvent(KeyEvent)` / `keyCodeFromMouseEvent(MouseButtonEvent)` | Extracts the canonical `KeyCodes` string from a Minecraft input event. |
| `modifiersFromBits(int)` / `modifiersFromEvent(...)` | Converts GLFW modifier bitmasks or Minecraft events into `KeyModifier` sets. |
| `getDisplayName(KeyBind)` / `getKeyDisplayName(String)` | Produces localized Minecraft `Component` labels using vanilla key translations and Config Overhauled's modifier/unbound keys. |

---

## In-Game Capture UI & Conflict Detection

Clicking any `KeyBind` property row in a `ConfigScreen` opens **`KeyBindPopup`** directly:
* **Live Capture Mode:** Press any key, mouse button, or modifier chord to capture it immediately.
* **Manual Modifier Chips:** Toggle `Ctrl`, `Shift`, `Alt`, and `Super` chips explicitly (respecting `.disallowModifiers()`).
* **Left / Right / Any Side Cycling:** When a modifier key is bound as the primary key, cycle cleanly between `Left`, `Right`, and `Any` side variants.
* **Unbind & Validation:** Provides a one-click **Unbind** action (disabled if `.requireBound()` is set) and displays live error feedback if a captured key violates an excluded `KeyCategory` or `KeyCodes` rule.
* **Non-Blocking Conflict Warnings:** Automatically detects other `KeyBind` properties within the same `ConfigManager` bound to the same combination and displays a warning indicator without blocking the user from saving intentional context-specific overlaps.
