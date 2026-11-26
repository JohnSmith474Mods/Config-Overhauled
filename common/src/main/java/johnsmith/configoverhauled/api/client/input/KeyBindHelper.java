package johnsmith.configoverhauled.api.client.input;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;

import johnsmith.configoverhauled.api.data.KeyBind;
import johnsmith.configoverhauled.api.data.KeyCodes;
import johnsmith.configoverhauled.api.data.KeyModifier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/**
 * Client-only runtime input matching, live key polling, and localized display utilities for {@link KeyBind}.
 * <p>
 * Intended primarily for custom editor screens, tools, and UI shortcuts (such as {@code Ctrl + Z},
 * {@code Ctrl + Shift + S}, or hold-to-inspect modifier keys). This helper is strictly client-side
 * and must not be referenced on a dedicated server.
 */
public final class KeyBindHelper {
    private KeyBindHelper() {
    }

    /**
     * Tests whether {@code event} triggers {@code bind} inside a screen's {@code keyPressed(KeyEvent)} handler.
     * <p>
     * Supports:
     * <ul>
     *     <li>Standard keys with exact modifier matching (e.g., {@code Ctrl + Z} will not trigger when
     *         {@code Ctrl + Shift + Z} is pressed).</li>
     *     <li>Modifier-only bindings distinguishing Left, Right, and virtual Any-side keys.</li>
     *     <li>Modifier-only chords (e.g., {@code Ctrl + Left Shift}) triggered in either press order.</li>
     * </ul>
     *
     * @param bind  The configured {@link KeyBind} to match against.
     * @param event The incoming keyboard press event.
     * @return {@code true} if {@code event} matches {@code bind}.
     */
    public static boolean matches(KeyBind bind, KeyEvent event) {
        if (bind == null || event == null || bind.isUnbound() || bind.isMouse()) {
            return false;
        }
        String pressedCode = keyCodeFromKeyEvent(event);
        if (KeyCodes.isUnbound(pressedCode)) {
            return false;
        }

        EnumSet<KeyModifier> activeMods = modifiersFromKeyEvent(event);

        if (!bind.isModifierOnly()) {
            return pressedCode.equals(bind.keyCode()) && activeMods.equals(bind.modifiers());
        }

        KeyModifier primaryFamily = KeyCodes.modifierFamily(bind.keyCode()).orElse(null);
        if (primaryFamily == null) {
            return false;
        }

        if (matchesPrimaryKeyCode(bind.keyCode(), pressedCode)) {
            EnumSet<KeyModifier> otherActive = EnumSet.copyOf(activeMods);
            otherActive.remove(primaryFamily);
            return otherActive.equals(bind.modifiers());
        }

        Optional<KeyModifier> pressedFamily = KeyCodes.modifierFamily(pressedCode);
        if (pressedFamily.isPresent()
                && bind.modifiers().contains(pressedFamily.get())
                && isKeyCodeDown(bind.keyCode())) {
            EnumSet<KeyModifier> combined = EnumSet.copyOf(activeMods);
            combined.add(pressedFamily.get());
            combined.remove(primaryFamily);
            return combined.equals(bind.modifiers());
        }

        return false;
    }

    /**
     * Tests whether {@code event} triggers a mouse-bound {@link KeyBind} inside a screen's
     * {@code mouseClicked(MouseButtonEvent, boolean)} handler.
     *
     * @param bind  The configured {@link KeyBind} to match against.
     * @param event The incoming mouse button press event.
     * @return {@code true} if {@code event} matches {@code bind} and its required modifiers.
     */
    public static boolean matchesMouse(KeyBind bind, MouseButtonEvent event) {
        if (bind == null || event == null || bind.isUnbound() || !bind.isMouse()) {
            return false;
        }
        String buttonCode = keyCodeFromMouseEvent(event);
        if (!buttonCode.equals(bind.keyCode())) {
            return false;
        }
        return modifiersFromMouseEvent(event).equals(bind.modifiers());
    }

    /**
     * Polls whether {@code bind} (both its primary key/mouse button and its exact required modifiers)
     * is currently held down on the active Minecraft client window.
     *
     * @param bind The {@link KeyBind} to poll.
     * @return {@code true} if currently held down with exact modifier state; {@code false} if unbound or unavailable.
     */
    public static boolean isDown(KeyBind bind) {
        if (bind == null || bind.isUnbound()) {
            return false;
        }
        if (!isKeyCodeDown(bind.keyCode())) {
            return false;
        }

        EnumSet<KeyModifier> heldModifiers = getCurrentlyHeldModifiers();
        KeyCodes.modifierFamily(bind.keyCode()).ifPresent(heldModifiers::remove);
        return heldModifiers.equals(bind.modifiers());
    }

    /**
     * Polls whether a single canonical {@link KeyCodes} key or mouse button (including virtual
     * any-side modifier keys such as {@link KeyCodes#ANY_SHIFT}) is currently held down.
     *
     * @param keyCode The canonical key code to poll.
     * @return {@code true} if currently pressed.
     */
    public static boolean isKeyCodeDown(String keyCode) {
        if (KeyCodes.isUnbound(keyCode)) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) {
            return false;
        }
        Window window = mc.getWindow();
        if (window == null) {
            return false;
        }

        if (KeyCodes.isVirtualAnyModifier(keyCode)) {
            Optional<KeyModifier> family = KeyCodes.modifierFamily(keyCode);
            return family.isPresent()
                    && (isPhysicalKeyDown(mc, window, family.get().leftKeyCode())
                    || isPhysicalKeyDown(mc, window, family.get().rightKeyCode()));
        }
        return isPhysicalKeyDown(mc, window, keyCode);
    }

    /**
     * Returns the set of {@link KeyModifier} families currently held down on the client keyboard.
     *
     * @return A mutable {@link EnumSet} of currently held modifiers.
     */
    public static EnumSet<KeyModifier> getCurrentlyHeldModifiers() {
        EnumSet<KeyModifier> held = EnumSet.noneOf(KeyModifier.class);
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getWindow() == null) {
            return held;
        }
        Window window = mc.getWindow();
        for (KeyModifier modifier : KeyModifier.values()) {
            if (isPhysicalKeyDown(mc, window, modifier.leftKeyCode())
                    || isPhysicalKeyDown(mc, window, modifier.rightKeyCode())) {
                held.add(modifier);
            }
        }
        return held;
    }

    /**
     * Extracts the canonical {@link KeyCodes} identifier from a {@link KeyEvent}.
     *
     * @param event The keyboard event.
     * @return The canonical key code, or {@link KeyCodes#UNBOUND} if unknown.
     */
    public static String keyCodeFromKeyEvent(KeyEvent event) {
        if (event == null) {
            return KeyCodes.UNBOUND;
        }
        InputConstants.Key key = InputConstants.getKey(event);
        if (key == InputConstants.UNKNOWN) {
            return KeyCodes.UNBOUND;
        }
        return KeyCodes.normalize(key.getName()).orElse(KeyCodes.UNBOUND);
    }

    /**
     * Extracts the canonical {@link KeyCodes} identifier from a {@link MouseButtonEvent}.
     *
     * @param event The mouse button event.
     * @return The canonical mouse button key code (e.g., {@link KeyCodes#MOUSE_LEFT}).
     */
    public static String keyCodeFromMouseEvent(MouseButtonEvent event) {
        if (event == null) {
            return KeyCodes.UNBOUND;
        }
        InputConstants.Key key = InputConstants.Type.MOUSE.getOrCreate(event.button());
        return KeyCodes.normalize(key.getName()).orElse(KeyCodes.UNBOUND);
    }

    /**
     * Converts a modifier bitmask (using {@link InputConstants} modifier bits) into an {@link EnumSet}
     * of {@link KeyModifier} flags.
     *
     * @param modifierBits The modifier bitmask.
     * @return A mutable {@link EnumSet} of active modifiers.
     */
    public static EnumSet<KeyModifier> modifiersFromBits(int modifierBits) {
        EnumSet<KeyModifier> mods = EnumSet.noneOf(KeyModifier.class);
        if ((modifierBits & InputConstants.MOD_CONTROL) != 0) {
            mods.add(KeyModifier.CTRL);
        }
        if ((modifierBits & InputConstants.MOD_SHIFT) != 0) {
            mods.add(KeyModifier.SHIFT);
        }
        if ((modifierBits & InputConstants.MOD_ALT) != 0) {
            mods.add(KeyModifier.ALT);
        }
        if ((modifierBits & InputConstants.MOD_SUPER) != 0) {
            mods.add(KeyModifier.SUPER);
        }
        return mods;
    }

    /**
     * Extracts the immutable set of active {@link KeyModifier} flags from a {@link KeyEvent}.
     *
     * @param event The keyboard event.
     * @return An immutable set of active modifiers.
     */
    public static Set<KeyModifier> modifiersFromEvent(KeyEvent event) {
        if (event == null) {
            return Collections.emptySet();
        }
        return Collections.unmodifiableSet(modifiersFromKeyEvent(event));
    }

    /**
     * Extracts the immutable set of active {@link KeyModifier} flags from a {@link MouseButtonEvent}.
     *
     * @param event The mouse button event.
     * @return An immutable set of active modifiers.
     */
    public static Set<KeyModifier> modifiersFromEvent(MouseButtonEvent event) {
        if (event == null) {
            return Collections.emptySet();
        }
        return Collections.unmodifiableSet(modifiersFromMouseEvent(event));
    }

    private static EnumSet<KeyModifier> modifiersFromKeyEvent(KeyEvent event) {
        EnumSet<KeyModifier> mods = modifiersFromBits(event.modifiers());
        if (event.hasControlDown()) {
            mods.add(KeyModifier.CTRL);
        }
        if (event.hasShiftDown()) {
            mods.add(KeyModifier.SHIFT);
        }
        if (event.hasAltDown()) {
            mods.add(KeyModifier.ALT);
        }
        return mods;
    }

    private static EnumSet<KeyModifier> modifiersFromMouseEvent(MouseButtonEvent event) {
        EnumSet<KeyModifier> mods = modifiersFromBits(event.modifiers());
        if (event.hasControlDown()) {
            mods.add(KeyModifier.CTRL);
        }
        if (event.hasShiftDown()) {
            mods.add(KeyModifier.SHIFT);
        }
        if (event.hasAltDown()) {
            mods.add(KeyModifier.ALT);
        }
        return mods;
    }

    /**
     * Builds a localized display {@link Component} for {@code bind} (e.g., {@code "Ctrl + Shift + Z"},
     * {@code "Left Shift"}, {@code "Any Shift"}, {@code "Middle Button"}, or {@code "Unbound"}).
     *
     * @param bind The key binding to format.
     * @return The localized display component.
     */
    public static Component getDisplayName(KeyBind bind) {
        if (bind == null || bind.isUnbound()) {
            return Component.translatable("config_overhauled.keybind.unbound");
        }
        if (!bind.hasModifiers()) {
            return getKeyDisplayName(bind.keyCode());
        }
        MutableComponent combined = Component.empty();
        boolean first = true;
        for (KeyModifier modifier : KeyModifier.values()) {
            if (bind.hasModifier(modifier)) {
                if (!first) {
                    combined.append(Component.literal(" + "));
                }
                combined.append(Component.translatable(modifier.translationKey()));
                first = false;
            }
        }
        combined.append(Component.literal(" + "));
        combined.append(getKeyDisplayName(bind.keyCode()));
        return combined;
    }

    /**
     * Builds a localized display {@link Component} for a single canonical {@link KeyCodes} key or mouse button.
     *
     * @param keyCode The canonical key code.
     * @return The localized key label component.
     */
    public static Component getKeyDisplayName(String keyCode) {
        if (KeyCodes.isUnbound(keyCode)) {
            return Component.translatable("config_overhauled.keybind.unbound");
        }
        if (KeyCodes.ANY_SHIFT.equals(keyCode)) {
            return Component.translatable("config_overhauled.keybind.any_shift");
        }
        if (KeyCodes.ANY_CONTROL.equals(keyCode)) {
            return Component.translatable("config_overhauled.keybind.any_control");
        }
        if (KeyCodes.ANY_ALT.equals(keyCode)) {
            return Component.translatable("config_overhauled.keybind.any_alt");
        }
        if (KeyCodes.ANY_SUPER.equals(keyCode)) {
            return Component.translatable("config_overhauled.keybind.any_super");
        }
        try {
            InputConstants.Key inputKey = InputConstants.getKey(keyCode);
            if (inputKey != InputConstants.UNKNOWN) {
                return inputKey.getDisplayName();
            }
        } catch (IllegalArgumentException ignored) {
        }
        return Component.literal(KeyCodes.fallbackDisplayName(keyCode));
    }

    private static boolean matchesPrimaryKeyCode(String boundKeyCode, String pressedKeyCode) {
        if (boundKeyCode.equals(pressedKeyCode)) {
            return true;
        }
        if (KeyCodes.isVirtualAnyModifier(boundKeyCode)) {
            Optional<KeyModifier> boundFamily = KeyCodes.modifierFamily(boundKeyCode);
            Optional<KeyModifier> pressedFamily = KeyCodes.modifierFamily(pressedKeyCode);
            return boundFamily.isPresent() && boundFamily.equals(pressedFamily);
        }
        return false;
    }

    private static boolean isPhysicalKeyDown(Minecraft mc, Window window, String keyCode) {
        try {
            InputConstants.Key key = InputConstants.getKey(keyCode);
            if (key == InputConstants.UNKNOWN) {
                return false;
            }
            if (key.getType() == InputConstants.Type.MOUSE) {
                MouseHandler mouse = mc.mouseHandler;
                if (mouse == null) {
                    return false;
                }
                int button = key.getValue();
                if (button == InputConstants.MOUSE_BUTTON_LEFT) {
                    return mouse.isLeftPressed();
                }
                if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
                    return mouse.isRightPressed();
                }
                if (button == InputConstants.MOUSE_BUTTON_MIDDLE) {
                    return mouse.isMiddlePressed();
                }
                return false;
            }
            return InputConstants.isKeyDown(key.getValue());
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }
}
