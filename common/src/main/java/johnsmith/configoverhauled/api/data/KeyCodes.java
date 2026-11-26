package johnsmith.configoverhauled.api.data;

import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Dedicated-server-safe catalog of canonical Minecraft key and mouse button identifiers used by
 * {@link KeyBind}.
 * <p>
 * Every constant matches Minecraft's backend-neutral translation key format ({@code key.keyboard.*}
 * and {@code key.mouse.*}), ensuring identical TOML serialization across both GLFW-backed (26.1/26.2)
 * and SDL-backed (26.3+) Minecraft versions without referencing client-only input classes during
 * common config initialization.
 * <p>
 * Physical Left and Right modifier keys are distinguished by default (e.g., {@link #LEFT_SHIFT} vs.
 * {@link #RIGHT_SHIFT}). Virtual any-side constants ({@link #ANY_SHIFT}, {@link #ANY_CONTROL},
 * {@link #ANY_ALT}, {@link #ANY_SUPER}) match either physical side at runtime.
 */
public final class KeyCodes {
    /** Sentinel key code representing an unbound {@link KeyBind}. */
    public static final String UNBOUND = "key.keyboard.unknown";

    // region Alphabetic Keys (A-Z)
    public static final String A = "key.keyboard.a";
    public static final String B = "key.keyboard.b";
    public static final String C = "key.keyboard.c";
    public static final String D = "key.keyboard.d";
    public static final String E = "key.keyboard.e";
    public static final String F = "key.keyboard.f";
    public static final String G = "key.keyboard.g";
    public static final String H = "key.keyboard.h";
    public static final String I = "key.keyboard.i";
    public static final String J = "key.keyboard.j";
    public static final String K = "key.keyboard.k";
    public static final String L = "key.keyboard.l";
    public static final String M = "key.keyboard.m";
    public static final String N = "key.keyboard.n";
    public static final String O = "key.keyboard.o";
    public static final String P = "key.keyboard.p";
    public static final String Q = "key.keyboard.q";
    public static final String R = "key.keyboard.r";
    public static final String S = "key.keyboard.s";
    public static final String T = "key.keyboard.t";
    public static final String U = "key.keyboard.u";
    public static final String V = "key.keyboard.v";
    public static final String W = "key.keyboard.w";
    public static final String X = "key.keyboard.x";
    public static final String Y = "key.keyboard.y";
    public static final String Z = "key.keyboard.z";
    // endregion

    // region Top-Row Digit Keys (0-9)
    public static final String DIGIT_0 = "key.keyboard.0";
    public static final String DIGIT_1 = "key.keyboard.1";
    public static final String DIGIT_2 = "key.keyboard.2";
    public static final String DIGIT_3 = "key.keyboard.3";
    public static final String DIGIT_4 = "key.keyboard.4";
    public static final String DIGIT_5 = "key.keyboard.5";
    public static final String DIGIT_6 = "key.keyboard.6";
    public static final String DIGIT_7 = "key.keyboard.7";
    public static final String DIGIT_8 = "key.keyboard.8";
    public static final String DIGIT_9 = "key.keyboard.9";
    // endregion

    // region Function Keys (F1-F25)
    public static final String F1 = "key.keyboard.f1";
    public static final String F2 = "key.keyboard.f2";
    public static final String F3 = "key.keyboard.f3";
    public static final String F4 = "key.keyboard.f4";
    public static final String F5 = "key.keyboard.f5";
    public static final String F6 = "key.keyboard.f6";
    public static final String F7 = "key.keyboard.f7";
    public static final String F8 = "key.keyboard.f8";
    public static final String F9 = "key.keyboard.f9";
    public static final String F10 = "key.keyboard.f10";
    public static final String F11 = "key.keyboard.f11";
    public static final String F12 = "key.keyboard.f12";
    public static final String F13 = "key.keyboard.f13";
    public static final String F14 = "key.keyboard.f14";
    public static final String F15 = "key.keyboard.f15";
    public static final String F16 = "key.keyboard.f16";
    public static final String F17 = "key.keyboard.f17";
    public static final String F18 = "key.keyboard.f18";
    public static final String F19 = "key.keyboard.f19";
    public static final String F20 = "key.keyboard.f20";
    public static final String F21 = "key.keyboard.f21";
    public static final String F22 = "key.keyboard.f22";
    public static final String F23 = "key.keyboard.f23";
    public static final String F24 = "key.keyboard.f24";
    public static final String F25 = "key.keyboard.f25";
    // endregion

    // region Modifier Keys (Left, Right, and Virtual Any)
    public static final String LEFT_SHIFT = "key.keyboard.left.shift";
    public static final String RIGHT_SHIFT = "key.keyboard.right.shift";
    /** Virtual any-side Shift key matching either {@link #LEFT_SHIFT} or {@link #RIGHT_SHIFT}. */
    public static final String ANY_SHIFT = "key.keyboard.shift";

    public static final String LEFT_CONTROL = "key.keyboard.left.control";
    public static final String RIGHT_CONTROL = "key.keyboard.right.control";
    /** Virtual any-side Control key matching either {@link #LEFT_CONTROL} or {@link #RIGHT_CONTROL}. */
    public static final String ANY_CONTROL = "key.keyboard.control";

    public static final String LEFT_ALT = "key.keyboard.left.alt";
    public static final String RIGHT_ALT = "key.keyboard.right.alt";
    /** Virtual any-side Alt key matching either {@link #LEFT_ALT} or {@link #RIGHT_ALT}. */
    public static final String ANY_ALT = "key.keyboard.alt";

    public static final String LEFT_SUPER = "key.keyboard.left.win";
    public static final String RIGHT_SUPER = "key.keyboard.right.win";
    /** Virtual any-side Super/Win/Cmd key matching either {@link #LEFT_SUPER} or {@link #RIGHT_SUPER}. */
    public static final String ANY_SUPER = "key.keyboard.win";
    // endregion

    // region Whitespace & Editing Keys
    public static final String SPACE = "key.keyboard.space";
    public static final String TAB = "key.keyboard.tab";
    public static final String ENTER = "key.keyboard.enter";
    public static final String BACKSPACE = "key.keyboard.backspace";
    // endregion

    // region Navigation Keys
    public static final String UP = "key.keyboard.up";
    public static final String DOWN = "key.keyboard.down";
    public static final String LEFT = "key.keyboard.left";
    public static final String RIGHT = "key.keyboard.right";
    public static final String HOME = "key.keyboard.home";
    public static final String END = "key.keyboard.end";
    public static final String PAGE_UP = "key.keyboard.page.up";
    public static final String PAGE_DOWN = "key.keyboard.page.down";
    public static final String INSERT = "key.keyboard.insert";
    public static final String DELETE = "key.keyboard.delete";
    // endregion

    // region System & Lock Keys
    public static final String ESCAPE = "key.keyboard.escape";
    public static final String CAPS_LOCK = "key.keyboard.caps.lock";
    public static final String SCROLL_LOCK = "key.keyboard.scroll.lock";
    public static final String NUM_LOCK = "key.keyboard.num.lock";
    public static final String PRINT_SCREEN = "key.keyboard.print.screen";
    public static final String PAUSE = "key.keyboard.pause";
    public static final String MENU = "key.keyboard.menu";
    // endregion

    // region Punctuation & Symbol Keys
    public static final String APOSTROPHE = "key.keyboard.apostrophe";
    public static final String COMMA = "key.keyboard.comma";
    public static final String MINUS = "key.keyboard.minus";
    public static final String PERIOD = "key.keyboard.period";
    public static final String SLASH = "key.keyboard.slash";
    public static final String SEMICOLON = "key.keyboard.semicolon";
    public static final String EQUAL = "key.keyboard.equal";
    public static final String LEFT_BRACKET = "key.keyboard.left.bracket";
    public static final String BACKSLASH = "key.keyboard.backslash";
    public static final String RIGHT_BRACKET = "key.keyboard.right.bracket";
    public static final String GRAVE_ACCENT = "key.keyboard.grave.accent";
    public static final String WORLD_1 = "key.keyboard.world.1";
    public static final String WORLD_2 = "key.keyboard.world.2";
    // endregion

    // region Numpad / Keypad Keys
    public static final String KP_0 = "key.keyboard.keypad.0";
    public static final String KP_1 = "key.keyboard.keypad.1";
    public static final String KP_2 = "key.keyboard.keypad.2";
    public static final String KP_3 = "key.keyboard.keypad.3";
    public static final String KP_4 = "key.keyboard.keypad.4";
    public static final String KP_5 = "key.keyboard.keypad.5";
    public static final String KP_6 = "key.keyboard.keypad.6";
    public static final String KP_7 = "key.keyboard.keypad.7";
    public static final String KP_8 = "key.keyboard.keypad.8";
    public static final String KP_9 = "key.keyboard.keypad.9";
    public static final String KP_DECIMAL = "key.keyboard.keypad.decimal";
    public static final String KP_DIVIDE = "key.keyboard.keypad.divide";
    public static final String KP_MULTIPLY = "key.keyboard.keypad.multiply";
    public static final String KP_SUBTRACT = "key.keyboard.keypad.subtract";
    public static final String KP_ADD = "key.keyboard.keypad.add";
    public static final String KP_ENTER = "key.keyboard.keypad.enter";
    public static final String KP_EQUAL = "key.keyboard.keypad.equal";
    // endregion

    // region Mouse Buttons
    public static final String MOUSE_LEFT = "key.mouse.left";
    public static final String MOUSE_RIGHT = "key.mouse.right";
    public static final String MOUSE_MIDDLE = "key.mouse.middle";
    public static final String MOUSE_4 = "key.mouse.4";
    public static final String MOUSE_5 = "key.mouse.5";
    public static final String MOUSE_6 = "key.mouse.6";
    public static final String MOUSE_7 = "key.mouse.7";
    public static final String MOUSE_8 = "key.mouse.8";
    // endregion

    private static final Set<String> NAVIGATION_KEYS = Set.of(
            UP, DOWN, LEFT, RIGHT, HOME, END, PAGE_UP, PAGE_DOWN, INSERT, DELETE
    );
    private static final Set<String> WHITESPACE_KEYS = Set.of(
            SPACE, TAB, ENTER, BACKSPACE
    );
    private static final Set<String> SYSTEM_KEYS = Set.of(
            ESCAPE, CAPS_LOCK, SCROLL_LOCK, NUM_LOCK, PRINT_SCREEN, PAUSE, MENU
    );
    private static final Set<String> PUNCTUATION_KEYS = Set.of(
            APOSTROPHE, COMMA, MINUS, PERIOD, SLASH, SEMICOLON, EQUAL,
            LEFT_BRACKET, BACKSLASH, RIGHT_BRACKET, GRAVE_ACCENT, WORLD_1, WORLD_2
    );
    private static final Map<String, String> ALIASES = buildAliases();

    private KeyCodes() {
    }

    private static Map<String, String> buildAliases() {
        Map<String, String> map = new HashMap<>();
        map.put("unbound", UNBOUND);
        map.put("none", UNBOUND);
        map.put("unknown", UNBOUND);

        // Super/Ctrl/Alt/Shift aliases
        map.put("key.keyboard.left.super", LEFT_SUPER);
        map.put("key.keyboard.right.super", RIGHT_SUPER);
        map.put("key.keyboard.super", ANY_SUPER);
        map.put("key.keyboard.left.ctrl", LEFT_CONTROL);
        map.put("key.keyboard.right.ctrl", RIGHT_CONTROL);
        map.put("key.keyboard.ctrl", ANY_CONTROL);
        map.put("left.shift", LEFT_SHIFT);
        map.put("right.shift", RIGHT_SHIFT);
        map.put("left_shift", LEFT_SHIFT);
        map.put("right_shift", RIGHT_SHIFT);
        map.put("lshift", LEFT_SHIFT);
        map.put("rshift", RIGHT_SHIFT);
        map.put("shift", ANY_SHIFT);
        map.put("left.control", LEFT_CONTROL);
        map.put("right.control", RIGHT_CONTROL);
        map.put("left_control", LEFT_CONTROL);
        map.put("right_control", RIGHT_CONTROL);
        map.put("left.ctrl", LEFT_CONTROL);
        map.put("right.ctrl", RIGHT_CONTROL);
        map.put("left_ctrl", LEFT_CONTROL);
        map.put("right_ctrl", RIGHT_CONTROL);
        map.put("lctrl", LEFT_CONTROL);
        map.put("rctrl", RIGHT_CONTROL);
        map.put("ctrl", ANY_CONTROL);
        map.put("control", ANY_CONTROL);
        map.put("left.alt", LEFT_ALT);
        map.put("right.alt", RIGHT_ALT);
        map.put("left_alt", LEFT_ALT);
        map.put("right_alt", RIGHT_ALT);
        map.put("lalt", LEFT_ALT);
        map.put("ralt", RIGHT_ALT);
        map.put("alt", ANY_ALT);
        map.put("left.win", LEFT_SUPER);
        map.put("right.win", RIGHT_SUPER);
        map.put("left.super", LEFT_SUPER);
        map.put("right.super", RIGHT_SUPER);
        map.put("left_super", LEFT_SUPER);
        map.put("right_super", RIGHT_SUPER);
        map.put("lsuper", LEFT_SUPER);
        map.put("rsuper", RIGHT_SUPER);
        map.put("super", ANY_SUPER);
        map.put("win", ANY_SUPER);

        // Common short aliases for manual TOML edits
        for (char c = 'a'; c <= 'z'; c++) {
            map.put(String.valueOf(c), "key.keyboard." + c);
        }
        for (char c = '0'; c <= '9'; c++) {
            map.put(String.valueOf(c), "key.keyboard." + c);
        }
        for (int i = 1; i <= 25; i++) {
            map.put("f" + i, "key.keyboard.f" + i);
        }
        map.put("space", SPACE);
        map.put("tab", TAB);
        map.put("enter", ENTER);
        map.put("return", ENTER);
        map.put("backspace", BACKSPACE);
        map.put("escape", ESCAPE);
        map.put("esc", ESCAPE);
        map.put("up", UP);
        map.put("down", DOWN);
        map.put("left", LEFT);
        map.put("right", RIGHT);
        map.put("home", HOME);
        map.put("end", END);
        map.put("page.up", PAGE_UP);
        map.put("page_up", PAGE_UP);
        map.put("pageup", PAGE_UP);
        map.put("page.down", PAGE_DOWN);
        map.put("page_down", PAGE_DOWN);
        map.put("pagedown", PAGE_DOWN);
        map.put("insert", INSERT);
        map.put("delete", DELETE);
        map.put("del", DELETE);
        map.put("mouse.left", MOUSE_LEFT);
        map.put("mouse.right", MOUSE_RIGHT);
        map.put("mouse.middle", MOUSE_MIDDLE);
        map.put("mouse.1", MOUSE_LEFT);
        map.put("mouse.2", MOUSE_RIGHT);
        map.put("mouse.3", MOUSE_MIDDLE);
        for (int i = 4; i <= 8; i++) {
            map.put("mouse." + i, "key.mouse." + i);
        }
        return Collections.unmodifiableMap(map);
    }

    /**
     * Normalizes a canonical key name or supported short alias into its canonical {@code key.keyboard.*}
     * or {@code key.mouse.*} form.
     *
     * @param raw The raw key name or alias.
     * @return The canonical key code, or {@link Optional#empty()} if the input is null, blank, or malformed.
     */
    public static Optional<String> normalize(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String trimmed = raw.trim().toLowerCase(Locale.ROOT);
        if (trimmed.isEmpty()) {
            return Optional.of(UNBOUND);
        }
        String aliased = ALIASES.get(trimmed);
        if (aliased != null) {
            return Optional.of(aliased);
        }
        if ((trimmed.startsWith("key.keyboard.") && trimmed.length() > "key.keyboard.".length())
                || (trimmed.startsWith("key.mouse.") && trimmed.length() > "key.mouse.".length())
                || (trimmed.startsWith("scancode.") && trimmed.length() > "scancode.".length())) {
            if (!trimmed.contains("+") && !trimmed.contains(" ")) {
                return Optional.of(trimmed);
            }
        }
        return Optional.empty();
    }

    /**
     * Returns whether {@code keyCode} is a syntactically valid key identifier accepted by {@link KeyBind}.
     *
     * @param keyCode The key identifier to check.
     * @return {@code true} if {@link #normalize(String)} succeeds.
     */
    public static boolean isValidKeyCode(String keyCode) {
        return keyCode != null && !keyCode.isBlank() && normalize(keyCode).isPresent();
    }

    /**
     * Returns whether {@code keyCode} represents an unbound state ({@code null}, blank, or {@link #UNBOUND}).
     *
     * @param keyCode The key code to inspect.
     * @return {@code true} if unbound.
     */
    public static boolean isUnbound(String keyCode) {
        return keyCode == null || keyCode.isBlank() || UNBOUND.equals(keyCode.trim().toLowerCase(Locale.ROOT));
    }

    /**
     * Returns whether {@code keyCode} represents a mouse button ({@code key.mouse.*}).
     *
     * @param keyCode The canonical key code.
     * @return {@code true} if mouse button.
     */
    public static boolean isMouse(String keyCode) {
        return keyCode != null && keyCode.startsWith("key.mouse.");
    }

    /**
     * Returns whether {@code keyCode} represents a keyboard key (excluding {@link #UNBOUND}).
     *
     * @param keyCode The canonical key code.
     * @return {@code true} if keyboard key.
     */
    public static boolean isKeyboard(String keyCode) {
        return keyCode != null
                && !UNBOUND.equals(keyCode)
                && (keyCode.startsWith("key.keyboard.") || keyCode.startsWith("scancode."));
    }

    /**
     * Returns whether {@code keyCode} is any modifier key (Left, Right, or virtual Any).
     *
     * @param keyCode The canonical key code.
     * @return {@code true} if the key belongs to a {@link KeyModifier} family.
     */
    public static boolean isModifier(String keyCode) {
        return KeyModifier.fromKeyCode(keyCode).isPresent();
    }

    /**
     * Returns whether {@code keyCode} is one of the virtual any-side modifier keys
     * ({@link #ANY_SHIFT}, {@link #ANY_CONTROL}, {@link #ANY_ALT}, or {@link #ANY_SUPER}).
     *
     * @param keyCode The canonical key code.
     * @return {@code true} if any-side modifier.
     */
    public static boolean isVirtualAnyModifier(String keyCode) {
        return ANY_SHIFT.equals(keyCode)
                || ANY_CONTROL.equals(keyCode)
                || ANY_ALT.equals(keyCode)
                || ANY_SUPER.equals(keyCode);
    }

    /**
     * Returns whether {@code keyCode} is a left-side modifier key.
     *
     * @param keyCode The canonical key code.
     * @return {@code true} if left-side modifier.
     */
    public static boolean isLeftModifier(String keyCode) {
        return LEFT_SHIFT.equals(keyCode)
                || LEFT_CONTROL.equals(keyCode)
                || LEFT_ALT.equals(keyCode)
                || LEFT_SUPER.equals(keyCode);
    }

    /**
     * Returns whether {@code keyCode} is a right-side modifier key.
     *
     * @param keyCode The canonical key code.
     * @return {@code true} if right-side modifier.
     */
    public static boolean isRightModifier(String keyCode) {
        return RIGHT_SHIFT.equals(keyCode)
                || RIGHT_CONTROL.equals(keyCode)
                || RIGHT_ALT.equals(keyCode)
                || RIGHT_SUPER.equals(keyCode);
    }

    /**
     * Resolves the {@link KeyModifier} family of {@code keyCode}, if it is a modifier key.
     *
     * @param keyCode The canonical key code.
     * @return The modifier family, or {@link Optional#empty()} for non-modifier keys.
     */
    public static Optional<KeyModifier> modifierFamily(String keyCode) {
        return KeyModifier.fromKeyCode(keyCode);
    }

    /**
     * Converts any modifier key code to the left-side variant of its family, or returns {@code keyCode} unchanged.
     *
     * @param keyCode The canonical key code.
     * @return The left-side modifier key code, or {@code keyCode} if not a modifier.
     */
    public static String toLeftModifier(String keyCode) {
        return modifierFamily(keyCode).map(KeyModifier::leftKeyCode).orElse(keyCode);
    }

    /**
     * Converts any modifier key code to the right-side variant of its family, or returns {@code keyCode} unchanged.
     *
     * @param keyCode The canonical key code.
     * @return The right-side modifier key code, or {@code keyCode} if not a modifier.
     */
    public static String toRightModifier(String keyCode) {
        return modifierFamily(keyCode).map(KeyModifier::rightKeyCode).orElse(keyCode);
    }

    /**
     * Converts any modifier key code to the virtual any-side variant of its family, or returns {@code keyCode} unchanged.
     *
     * @param keyCode The canonical key code.
     * @return The virtual any-side modifier key code, or {@code keyCode} if not a modifier.
     */
    public static String toAnyModifier(String keyCode) {
        return modifierFamily(keyCode).map(KeyModifier::anyKeyCode).orElse(keyCode);
    }

    /**
     * Returns all {@link KeyCategory} classes matched by {@code keyCode}.
     *
     * @param keyCode The canonical key code.
     * @return An immutable set of matching categories (empty if unbound).
     */
    public static Set<KeyCategory> categoriesOf(String keyCode) {
        if (isUnbound(keyCode)) {
            return Set.of();
        }
        EnumSet<KeyCategory> result = EnumSet.noneOf(KeyCategory.class);
        for (KeyCategory category : KeyCategory.values()) {
            if (category.matches(keyCode)) {
                result.add(category);
            }
        }
        return Collections.unmodifiableSet(result);
    }

    static boolean isFunctionKey(String keyCode) {
        if (keyCode == null || !keyCode.startsWith("key.keyboard.f")) {
            return false;
        }
        String suffix = keyCode.substring("key.keyboard.f".length());
        if (suffix.isEmpty() || suffix.length() > 2) {
            return false;
        }
        try {
            int n = Integer.parseInt(suffix);
            return n >= 1 && n <= 25;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    static boolean isLetterKey(String keyCode) {
        if (keyCode == null || keyCode.length() != "key.keyboard.".length() + 1 || !keyCode.startsWith("key.keyboard.")) {
            return false;
        }
        char c = keyCode.charAt("key.keyboard.".length());
        return c >= 'a' && c <= 'z';
    }

    static boolean isDigitKey(String keyCode) {
        if (keyCode == null || keyCode.length() != "key.keyboard.".length() + 1 || !keyCode.startsWith("key.keyboard.")) {
            return false;
        }
        char c = keyCode.charAt("key.keyboard.".length());
        return c >= '0' && c <= '9';
    }

    static boolean isNavigationKey(String keyCode) {
        return NAVIGATION_KEYS.contains(keyCode);
    }

    static boolean isWhitespaceKey(String keyCode) {
        return WHITESPACE_KEYS.contains(keyCode);
    }

    static boolean isPunctuationKey(String keyCode) {
        return PUNCTUATION_KEYS.contains(keyCode);
    }

    static boolean isSystemKey(String keyCode) {
        return SYSTEM_KEYS.contains(keyCode);
    }

    /**
     * Produces a server-safe human-readable English display label for {@code keyCode}
     * (used in validation messages, TOML comments, and client fallbacks).
     *
     * @param keyCode The canonical key code.
     * @return A readable display string (e.g., {@code "Z"}, {@code "Left Shift"}, {@code "Any Shift"}, {@code "Unbound"}).
     */
    public static String fallbackDisplayName(String keyCode) {
        if (isUnbound(keyCode)) {
            return "Unbound";
        }
        return switch (keyCode) {
            case ANY_SHIFT -> "Any Shift";
            case ANY_CONTROL -> "Any Ctrl";
            case ANY_ALT -> "Any Alt";
            case ANY_SUPER -> "Any Super";
            case LEFT_SUPER -> "Left Super";
            case RIGHT_SUPER -> "Right Super";
            case MOUSE_LEFT -> "Left Button";
            case MOUSE_RIGHT -> "Right Button";
            case MOUSE_MIDDLE -> "Middle Button";
            default -> {
                if (keyCode.startsWith("key.mouse.")) {
                    yield "Button " + keyCode.substring("key.mouse.".length());
                }
                if (keyCode.startsWith("key.keyboard.keypad.")) {
                    yield "Numpad " + titleCaseSegment(keyCode.substring("key.keyboard.keypad.".length()));
                }
                if (keyCode.startsWith("key.keyboard.")) {
                    String tail = keyCode.substring("key.keyboard.".length());
                    if (tail.length() == 1 || isFunctionKey(keyCode)) {
                        yield tail.toUpperCase(Locale.ROOT);
                    }
                    yield titleCaseSegment(tail);
                }
                yield keyCode;
            }
        };
    }

    private static String titleCaseSegment(String raw) {
        String[] parts = raw.split("\\.");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) {
                sb.append(part.substring(1));
            }
        }
        return sb.toString();
    }
}
