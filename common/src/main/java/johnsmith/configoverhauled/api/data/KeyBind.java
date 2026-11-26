package johnsmith.configoverhauled.api.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Immutable, dedicated-server-safe key binding value combining a canonical primary key or mouse button
 * ({@link KeyCodes}) with zero or more {@link KeyModifier} chord flags.
 * <p>
 * Supports:
 * <ul>
 *     <li>Single keyboard keys and mouse buttons (e.g., {@code KeyBind.of(KeyCodes.R)})</li>
 *     <li>Modifier chords (e.g., {@code KeyBind.of(KeyCodes.Z, KeyModifier.CTRL)})</li>
 *     <li>Modifier-only bindings distinguishing Left, Right, and virtual Any-side variants
 *         (e.g., {@code KeyBind.of(KeyCodes.LEFT_SHIFT)}, {@code KeyBind.of(KeyCodes.ANY_SHIFT)},
 *         or modifier chords such as {@code KeyBind.of(KeyCodes.LEFT_SHIFT, KeyModifier.CTRL)})</li>
 *     <li>An explicit {@link #UNBOUND} state</li>
 * </ul>
 * <p>
 * Serializes as a compact, human-readable string via {@link #CODEC} (e.g., {@code "ctrl+key.keyboard.z"},
 * {@code "key.keyboard.left.shift"}, {@code "key.keyboard.shift"}, or {@code "unbound"}).
 * For client-side runtime matching, live polling, and localized display formatting, see
 * {@link johnsmith.configoverhauled.api.client.input.KeyBindHelper}.
 */
public final class KeyBind {
    /** Canonical unbound key binding ({@link KeyCodes#UNBOUND} with no modifiers). */
    public static final KeyBind UNBOUND = new KeyBind(KeyCodes.UNBOUND, Collections.emptySet());

    /**
     * Codec serializing {@link KeyBind} values as canonical strings ({@code "[ctrl+][shift+][alt+][super+]<keyCode>"}
     * or {@code "unbound"}).
     */
    public static final Codec<KeyBind> CODEC = Codec.STRING.comapFlatMap(
            raw -> {
                if (raw == null) {
                    return DataResult.error(() -> "KeyBind value cannot be null");
                }
                return parse(raw)
                        .map(DataResult::success)
                        .orElseGet(() -> DataResult.error(() -> "Invalid KeyBind syntax: '" + raw
                                + "'. Expected 'unbound' or '[ctrl+][shift+][alt+][super+]<keyCode>' (e.g., 'ctrl+key.keyboard.z')."));
            },
            KeyBind::serializeString
    );

    private final String keyCode;
    private final Set<KeyModifier> modifiers;

    private KeyBind(String keyCode, Set<KeyModifier> modifiers) {
        this.keyCode = keyCode;
        this.modifiers = modifiers;
    }

    /**
     * Returns the canonical {@link #UNBOUND} key binding.
     *
     * @return {@link #UNBOUND}.
     */
    public static KeyBind unbound() {
        return UNBOUND;
    }

    /**
     * Constructs a {@link KeyBind} bound to a single key or mouse button with no modifiers.
     *
     * @param keyCode A canonical {@link KeyCodes} constant or supported alias (e.g., {@link KeyCodes#G}).
     * @return The canonicalized {@link KeyBind}.
     * @throws IllegalArgumentException If {@code keyCode} is invalid.
     */
    public static KeyBind of(String keyCode) {
        return of(keyCode, Collections.emptySet());
    }

    /**
     * Constructs a {@link KeyBind} bound to {@code keyCode} with the supplied modifier chord flags.
     *
     * @param keyCode   A canonical {@link KeyCodes} constant or supported alias.
     * @param modifiers Zero or more required {@link KeyModifier} flags.
     * @return The canonicalized {@link KeyBind}.
     * @throws IllegalArgumentException If {@code keyCode} is invalid.
     */
    public static KeyBind of(String keyCode, KeyModifier... modifiers) {
        Objects.requireNonNull(modifiers, "Modifiers array cannot be null");
        return of(keyCode, Arrays.asList(modifiers));
    }

    /**
     * Constructs a canonicalized {@link KeyBind} from {@code keyCode} and {@code modifiers}.
     * <p>
     * Canonicalization rules:
     * <ul>
     *     <li>If {@code keyCode} normalizes to {@link KeyCodes#UNBOUND}, {@link #UNBOUND} is returned
     *         (all modifiers are cleared).</li>
     *     <li>If {@code keyCode} is itself a modifier key (Left, Right, or Any), its own
     *         {@link KeyModifier} family is stripped from {@code modifiers} so redundant combinations
     *         such as {@code Shift + Left Shift} cannot occur.</li>
     * </ul>
     *
     * @param keyCode   A canonical {@link KeyCodes} constant or supported alias.
     * @param modifiers Collection of required {@link KeyModifier} flags.
     * @return The canonicalized {@link KeyBind}.
     * @throws IllegalArgumentException If {@code keyCode} is invalid or {@code modifiers} contains {@code null}.
     */
    public static KeyBind of(String keyCode, Collection<KeyModifier> modifiers) {
        Objects.requireNonNull(modifiers, "Modifiers collection cannot be null");
        String normalized = KeyCodes.normalize(keyCode)
                .orElseThrow(() -> new IllegalArgumentException("Invalid key code: '" + keyCode + "'"));
        if (KeyCodes.UNBOUND.equals(normalized)) {
            return UNBOUND;
        }
        EnumSet<KeyModifier> canonicalMods = EnumSet.noneOf(KeyModifier.class);
        for (KeyModifier mod : modifiers) {
            Objects.requireNonNull(mod, "Modifier element cannot be null");
            canonicalMods.add(mod);
        }
        // Prevent redundant self-modifier chords (e.g. Shift + Left Shift)
        KeyCodes.modifierFamily(normalized).ifPresent(canonicalMods::remove);
        Set<KeyModifier> immutableMods = canonicalMods.isEmpty()
                ? Collections.emptySet()
                : Collections.unmodifiableSet(canonicalMods);
        return new KeyBind(normalized, immutableMods);
    }

    /**
     * Parses a serialized {@link KeyBind} string such as {@code "unbound"}, {@code "ctrl+shift+key.keyboard.z"},
     * {@code "key.keyboard.left.shift"}, or shorthand forms like {@code "ctrl+z"}.
     *
     * @param raw The raw serialized string.
     * @return The parsed {@link KeyBind}, or {@link Optional#empty()} if the syntax is invalid.
     */
    public static Optional<KeyBind> parse(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()
                || trimmed.equalsIgnoreCase("unbound")
                || trimmed.equalsIgnoreCase("none")
                || trimmed.equalsIgnoreCase(KeyCodes.UNBOUND)) {
            return Optional.of(UNBOUND);
        }
        String[] parts = trimmed.split("\\+");
        if (parts.length == 0) {
            return Optional.empty();
        }
        EnumSet<KeyModifier> parsedMods = EnumSet.noneOf(KeyModifier.class);
        for (int i = 0; i < parts.length - 1; i++) {
            Optional<KeyModifier> mod = KeyModifier.parse(parts[i]);
            if (mod.isEmpty()) {
                return Optional.empty();
            }
            parsedMods.add(mod.get());
        }
        Optional<String> primary = KeyCodes.normalize(parts[parts.length - 1]);
        if (primary.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(of(primary.get(), parsedMods));
    }

    /**
     * Returns the canonical primary key or mouse button code (e.g., {@code "key.keyboard.z"},
     * {@code "key.keyboard.left.shift"}, {@code "key.mouse.middle"}, or {@link KeyCodes#UNBOUND}).
     *
     * @return The canonical key code.
     */
    public String keyCode() {
        return this.keyCode;
    }

    /**
     * Returns the immutable set of required {@link KeyModifier} flags in canonical order
     * ({@code CTRL}, {@code SHIFT}, {@code ALT}, {@code SUPER}).
     *
     * @return The immutable modifier set.
     */
    public Set<KeyModifier> modifiers() {
        return this.modifiers;
    }

    /**
     * Returns whether this key binding is unbound ({@link KeyCodes#UNBOUND}).
     *
     * @return {@code true} if unbound.
     */
    public boolean isUnbound() {
        return KeyCodes.UNBOUND.equals(this.keyCode);
    }

    /**
     * Returns whether this key binding is bound to a key or mouse button.
     *
     * @return {@code true} if bound.
     */
    public boolean isBound() {
        return !this.isUnbound();
    }

    /**
     * Returns whether the primary input is a mouse button ({@code key.mouse.*}).
     *
     * @return {@code true} if bound to a mouse button.
     */
    public boolean isMouse() {
        return KeyCodes.isMouse(this.keyCode);
    }

    /**
     * Returns whether the primary input is a keyboard key.
     *
     * @return {@code true} if bound to a keyboard key.
     */
    public boolean isKeyboard() {
        return KeyCodes.isKeyboard(this.keyCode);
    }

    /**
     * Returns whether this binding's primary key is itself a modifier key (Left, Right, or Any).
     *
     * @return {@code true} if this is a modifier-only binding (single modifier or modifier chord).
     */
    public boolean isModifierOnly() {
        return KeyCodes.isModifier(this.keyCode);
    }

    /**
     * Returns whether this binding's primary key is a virtual any-side modifier key
     * ({@link KeyCodes#ANY_SHIFT}, {@link KeyCodes#ANY_CONTROL}, {@link KeyCodes#ANY_ALT}, or {@link KeyCodes#ANY_SUPER}).
     *
     * @return {@code true} if primary key is an any-side modifier.
     */
    public boolean isVirtualAnyModifier() {
        return KeyCodes.isVirtualAnyModifier(this.keyCode);
    }

    /**
     * Returns whether this binding requires one or more {@link KeyModifier} chord flags.
     *
     * @return {@code true} if {@link #modifiers()} is non-empty.
     */
    public boolean hasModifiers() {
        return !this.modifiers.isEmpty();
    }

    /**
     * Returns whether this binding requires the specified {@link KeyModifier} chord flag.
     *
     * @param modifier The modifier to test.
     * @return {@code true} if present in {@link #modifiers()}.
     */
    public boolean hasModifier(KeyModifier modifier) {
        return modifier != null && this.modifiers.contains(modifier);
    }

    /**
     * Returns a copy of this {@link KeyBind} with a new primary key code while preserving compatible modifiers.
     *
     * @param newKeyCode The new canonical key code or alias.
     * @return The updated canonicalized {@link KeyBind}.
     */
    public KeyBind withKeyCode(String newKeyCode) {
        return of(newKeyCode, this.modifiers);
    }

    /**
     * Returns a copy of this {@link KeyBind} with the specified modifier flags replacing the current set.
     *
     * @param newModifiers The replacement modifiers.
     * @return The updated canonicalized {@link KeyBind}.
     */
    public KeyBind withModifiers(KeyModifier... newModifiers) {
        return of(this.keyCode, newModifiers);
    }

    /**
     * Returns a copy of this {@link KeyBind} with the specified modifier flags replacing the current set.
     *
     * @param newModifiers The replacement modifiers.
     * @return The updated canonicalized {@link KeyBind}.
     */
    public KeyBind withModifiers(Collection<KeyModifier> newModifiers) {
        return of(this.keyCode, newModifiers);
    }

    /**
     * Returns a copy of this {@link KeyBind} with {@code modifier} explicitly enabled or disabled.
     *
     * @param modifier The modifier to update.
     * @param enabled  {@code true} to include {@code modifier}; {@code false} to remove it.
     * @return The updated canonicalized {@link KeyBind}.
     */
    public KeyBind withModifier(KeyModifier modifier, boolean enabled) {
        Objects.requireNonNull(modifier, "Modifier cannot be null");
        if (this.isUnbound()) {
            return UNBOUND;
        }
        EnumSet<KeyModifier> copy = this.modifiers.isEmpty()
                ? EnumSet.noneOf(KeyModifier.class)
                : EnumSet.copyOf(this.modifiers);
        if (enabled) {
            copy.add(modifier);
        } else {
            copy.remove(modifier);
        }
        return of(this.keyCode, copy);
    }

    /**
     * Returns a copy of this {@link KeyBind} with {@code modifier} toggled.
     *
     * @param modifier The modifier to toggle.
     * @return The updated canonicalized {@link KeyBind}.
     */
    public KeyBind toggleModifier(KeyModifier modifier) {
        return this.withModifier(modifier, !this.hasModifier(modifier));
    }

    /**
     * Serializes this {@link KeyBind} into its canonical TOML/network string representation
     * (e.g., {@code "ctrl+shift+key.keyboard.z"}, {@code "key.keyboard.left.shift"}, or {@code "unbound"}).
     *
     * @return The canonical serialized string.
     */
    public String serializeString() {
        if (this.isUnbound()) {
            return "unbound";
        }
        if (this.modifiers.isEmpty()) {
            return this.keyCode;
        }
        StringBuilder sb = new StringBuilder();
        for (KeyModifier modifier : KeyModifier.values()) {
            if (this.modifiers.contains(modifier)) {
                sb.append(modifier.serializedName()).append('+');
            }
        }
        sb.append(this.keyCode);
        return sb.toString();
    }

    /**
     * Produces a server-safe English display string (e.g., {@code "Ctrl + Z"}, {@code "Left Shift"},
     * or {@code "Unbound"}). Client UI code should prefer
     * {@link johnsmith.configoverhauled.api.client.input.KeyBindHelper#getDisplayName(KeyBind)} for localized names.
     *
     * @return The fallback human-readable string.
     */
    public String fallbackDisplayString() {
        if (this.isUnbound()) {
            return "Unbound";
        }
        StringBuilder sb = new StringBuilder();
        for (KeyModifier modifier : KeyModifier.values()) {
            if (this.modifiers.contains(modifier)) {
                if (!sb.isEmpty()) {
                    sb.append(" + ");
                }
                sb.append(modifier.fallbackLabel());
            }
        }
        if (!sb.isEmpty()) {
            sb.append(" + ");
        }
        sb.append(KeyCodes.fallbackDisplayName(this.keyCode));
        return sb.toString();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof KeyBind other)) {
            return false;
        }
        return this.keyCode.equals(other.keyCode) && this.modifiers.equals(other.modifiers);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.keyCode, this.modifiers);
    }

    @Override
    public String toString() {
        return this.serializeString();
    }
}
