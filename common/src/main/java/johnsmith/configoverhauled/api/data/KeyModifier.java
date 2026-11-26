package johnsmith.configoverhauled.api.data;

import java.util.Locale;
import java.util.Optional;

/**
 * Modifier key families that may be combined with a primary key or mouse button in a {@link KeyBind}.
 * <p>
 * Modifiers serialize in declaration order ({@code ctrl}, {@code shift}, {@code alt}, {@code super})
 * and match either the Left or Right physical modifier key at runtime. When a modifier key itself is
 * bound as the <em>primary</em> key of a {@link KeyBind}, Left, Right, and Any-side variants are
 * distinguished via {@link KeyCodes}.
 */
public enum KeyModifier {
    /** Control modifier family (Left Ctrl or Right Ctrl). */
    CTRL("ctrl", "config_overhauled.keybind.modifier.ctrl", "Ctrl",
            KeyCodes.LEFT_CONTROL, KeyCodes.RIGHT_CONTROL, KeyCodes.ANY_CONTROL),
    /** Shift modifier family (Left Shift or Right Shift). */
    SHIFT("shift", "config_overhauled.keybind.modifier.shift", "Shift",
            KeyCodes.LEFT_SHIFT, KeyCodes.RIGHT_SHIFT, KeyCodes.ANY_SHIFT),
    /** Alt / Option modifier family (Left Alt or Right Alt). */
    ALT("alt", "config_overhauled.keybind.modifier.alt", "Alt",
            KeyCodes.LEFT_ALT, KeyCodes.RIGHT_ALT, KeyCodes.ANY_ALT),
    /** Super / Windows / Command modifier family (Left Super or Right Super). */
    SUPER("super", "config_overhauled.keybind.modifier.super", "Super",
            KeyCodes.LEFT_SUPER, KeyCodes.RIGHT_SUPER, KeyCodes.ANY_SUPER);

    private final String serializedName;
    private final String translationKey;
    private final String fallbackLabel;
    private final String leftKeyCode;
    private final String rightKeyCode;
    private final String anyKeyCode;

    KeyModifier(
            String serializedName,
            String translationKey,
            String fallbackLabel,
            String leftKeyCode,
            String rightKeyCode,
            String anyKeyCode
    ) {
        this.serializedName = serializedName;
        this.translationKey = translationKey;
        this.fallbackLabel = fallbackLabel;
        this.leftKeyCode = leftKeyCode;
        this.rightKeyCode = rightKeyCode;
        this.anyKeyCode = anyKeyCode;
    }

    /**
     * Returns the canonical lowercase token used when serializing a {@link KeyBind} (e.g., {@code "ctrl"}).
     *
     * @return The canonical serialized modifier token.
     */
    public String serializedName() {
        return this.serializedName;
    }

    /**
     * Returns the localization key used to render this modifier's short label in the UI.
     *
     * @return The translation key for this modifier.
     */
    public String translationKey() {
        return this.translationKey;
    }

    /**
     * Returns the server-safe English fallback label (e.g., {@code "Ctrl"}, {@code "Shift"}).
     *
     * @return The fallback display label.
     */
    public String fallbackLabel() {
        return this.fallbackLabel;
    }

    /**
     * Returns the canonical {@link KeyCodes} identifier for the left-side physical key in this family.
     *
     * @return The left-side key code.
     */
    public String leftKeyCode() {
        return this.leftKeyCode;
    }

    /**
     * Returns the canonical {@link KeyCodes} identifier for the right-side physical key in this family.
     *
     * @return The right-side key code.
     */
    public String rightKeyCode() {
        return this.rightKeyCode;
    }

    /**
     * Returns the virtual "any-side" {@link KeyCodes} identifier matching either Left or Right in this family.
     *
     * @return The any-side key code.
     */
    public String anyKeyCode() {
        return this.anyKeyCode;
    }

    /**
     * Parses a modifier token case-insensitively, accepting standard aliases such as
     * {@code "control"}, {@code "meta"}, {@code "win"}, or {@code "cmd"}.
     *
     * @param token The raw modifier token to parse.
     * @return The matching {@link KeyModifier}, or {@link Optional#empty()} if unrecognized.
     */
    public static Optional<KeyModifier> parse(String token) {
        if (token == null) {
            return Optional.empty();
        }
        return switch (token.trim().toLowerCase(Locale.ROOT)) {
            case "ctrl", "control" -> Optional.of(CTRL);
            case "shift" -> Optional.of(SHIFT);
            case "alt", "option" -> Optional.of(ALT);
            case "super", "meta", "win", "windows", "cmd", "command" -> Optional.of(SUPER);
            default -> Optional.empty();
        };
    }

    /**
     * Resolves the modifier family to which a canonical modifier key code belongs, if any.
     *
     * @param keyCode The canonical {@link KeyCodes} identifier (Left, Right, or Any).
     * @return The matching {@link KeyModifier} family, or {@link Optional#empty()} for non-modifier keys.
     */
    public static Optional<KeyModifier> fromKeyCode(String keyCode) {
        if (keyCode == null || keyCode.isEmpty()) {
            return Optional.empty();
        }
        String normalized = keyCode.trim().toLowerCase(Locale.ROOT);
        for (KeyModifier modifier : values()) {
            if (modifier.leftKeyCode.equals(normalized)
                    || modifier.rightKeyCode.equals(normalized)
                    || modifier.anyKeyCode.equals(normalized)) {
                return Optional.of(modifier);
            }
        }
        return Optional.empty();
    }
}
