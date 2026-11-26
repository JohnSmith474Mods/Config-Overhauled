package johnsmith.configoverhauled.api.data;

/**
 * High-level input classes used to explicitly exclude groups of keys or mouse buttons on a
 * {@link johnsmith.configoverhauled.api.core.Group.IKeyBindBuilder}.
 * <p>
 * All keyboard keys, modifier keys, and mouse buttons are permitted by default; consumer mods
 * opt out of specific categories via
 * {@link johnsmith.configoverhauled.api.core.Group.IKeyBindBuilder#excludeCategory(KeyCategory...)}.
 */
public enum KeyCategory {
    /** Any keyboard key (excludes mouse buttons and {@link KeyCodes#UNBOUND}). */
    KEYBOARD("keyboard keys"),
    /** Any mouse button ({@code key.mouse.*}). */
    MOUSE("mouse buttons"),
    /** Primary left and right mouse buttons ({@link KeyCodes#MOUSE_LEFT} and {@link KeyCodes#MOUSE_RIGHT}). */
    MOUSE_PRIMARY("primary mouse buttons (Left/Right)"),
    /**
     * Modifier keys (Left/Right/Any Shift, Control, Alt, Super) bound as the <em>primary</em> key.
     * Excluding this category prevents modifier-only bindings while still allowing modifier chords
     * (such as {@code Ctrl + Z}) unless {@code disallowModifiers()} is also configured.
     */
    MODIFIER_KEYS("modifier keys"),
    /** Function keys {@code F1} through {@code F25}. */
    FUNCTION_KEYS("function keys (F1–F25)"),
    /** Numeric keypad keys ({@code key.keyboard.keypad.*}). */
    NUMPAD("numpad keys"),
    /** Navigation keys (arrow keys, Home, End, Page Up, Page Down, Insert, Delete). */
    NAVIGATION("navigation keys"),
    /** Whitespace and editing control keys (Space, Tab, Enter, Backspace). */
    WHITESPACE("whitespace keys (Space, Tab, Enter, Backspace)"),
    /** Alphabetic letter keys {@code A} through {@code Z}. */
    LETTERS("letter keys (A–Z)"),
    /** Top-row numeric digit keys {@code 0} through {@code 9}. */
    DIGITS("digit keys (0–9)"),
    /** Punctuation and symbol keys (comma, period, brackets, slash, minus, equal, etc.). */
    PUNCTUATION("punctuation keys"),
    /** System and lock keys (Escape, Caps Lock, Scroll Lock, Num Lock, Print Screen, Pause, Menu). */
    SYSTEM("system keys");

    private final String displayName;

    KeyCategory(String displayName) {
        this.displayName = displayName;
    }

    /**
     * Returns a concise human-readable description of this category used in validation error messages
     * and generated TOML comments.
     *
     * @return The human-readable category label.
     */
    public String displayName() {
        return this.displayName;
    }

    /**
     * Tests whether the given canonical {@link KeyCodes} identifier belongs to this category.
     *
     * @param keyCode The canonical key code to classify.
     * @return {@code true} if {@code keyCode} belongs to this category; {@code false} for unbound or non-matching keys.
     */
    public boolean matches(String keyCode) {
        if (KeyCodes.isUnbound(keyCode)) {
            return false;
        }
        String code = KeyCodes.normalize(keyCode).orElse(keyCode);
        return switch (this) {
            case KEYBOARD -> KeyCodes.isKeyboard(code);
            case MOUSE -> KeyCodes.isMouse(code);
            case MOUSE_PRIMARY -> KeyCodes.MOUSE_LEFT.equals(code) || KeyCodes.MOUSE_RIGHT.equals(code);
            case MODIFIER_KEYS -> KeyCodes.isModifier(code);
            case FUNCTION_KEYS -> KeyCodes.isFunctionKey(code);
            case NUMPAD -> code.startsWith("key.keyboard.keypad.");
            case NAVIGATION -> KeyCodes.isNavigationKey(code);
            case WHITESPACE -> KeyCodes.isWhitespaceKey(code);
            case LETTERS -> KeyCodes.isLetterKey(code);
            case DIGITS -> KeyCodes.isDigitKey(code);
            case PUNCTUATION -> KeyCodes.isPunctuationKey(code);
            case SYSTEM -> KeyCodes.isSystemKey(code);
        };
    }
}
