package johnsmith.configoverhauled.impl.client.mods;

import johnsmith.configoverhauled.Config;
import johnsmith.configoverhauled.Constants;
import johnsmith.configoverhauled.impl.client.gui.screen.ConfigOverhauledModsScreen;
import johnsmith.configoverhauled.impl.client.gui.screen.QuitReminderScreen;
import johnsmith.configoverhauled.impl.client.gui.widget.SquareIconButton;
import johnsmith.configoverhauled.impl.client.mods.drop.SessionDropLog;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Coordinates Mixin-free interception, persistent toggling, shared button factories, and session
 * parent tracking between Config Overhauled's Mods screen and native / Mod Menu screens.
 */
public final class ModsScreenCoordinator {
    public static final Identifier WIZARD_HAT_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/mod_icon.png");
    public static final Identifier FESTIVE_WIZARD_HAT_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/festive_mod_icon.png");

    /**
     * Returns the ModMenu++ UI icon (switches to {@link #FESTIVE_WIZARD_HAT_ICON} during Christmas
     * season when festive mode is enabled; does not alter Config Overhauled's own mod icon).
     */
    public static Identifier modsMenuIcon() {
        return FestiveSeason.active() == FestiveSeason.CHRISTMAS ? FESTIVE_WIZARD_HAT_ICON : WIZARD_HAT_ICON;
    }

    private enum SessionState {
        IDLE,
        IN_SESSION,
        BYPASSING_NATIVE_OPEN,
        SWAPPING
    }

    private static SessionState state = SessionState.IDLE;
    private static @Nullable Screen sessionParent;

    private ModsScreenCoordinator() {}

    public static boolean isAccessibleModsScreenPreferred() {
        return Boolean.TRUE.equals(Config.USE_ACCESSIBLE_MODS_SCREEN.get());
    }

    public static void setAccessibleModsScreenPreferred(boolean preferred) {
        Config.USE_ACCESSIBLE_MODS_SCREEN.set(preferred);
        Config.MANAGER.save();
    }

    public static boolean isCycleButtonHidden() {
        return Boolean.TRUE.equals(Config.HIDE_MODS_SCREEN_CYCLE_BUTTON.get());
    }

    public static void recordPotentialSessionParent(@Nullable Screen screen) {
        if (screen == null || screen instanceof ConfigOverhauledModsScreen || isNativeModsScreen(screen)) {
            return;
        }
        if (state == SessionState.IDLE) {
            sessionParent = screen;
        }
    }

    public static @Nullable Screen resolveAndBeginSession(@Nullable Screen fallbackParent) {
        if (state == SessionState.IDLE) {
            if (fallbackParent != null
                    && !(fallbackParent instanceof ConfigOverhauledModsScreen)
                    && !isNativeModsScreen(fallbackParent)) {
                sessionParent = fallbackParent;
            }
            state = SessionState.IN_SESSION;
        }
        return sessionParent;
    }

    public static void endSession() {
        state = SessionState.IDLE;
    }

    public static @Nullable Screen getSessionParent() {
        return sessionParent;
    }

    public static boolean isNativeModsScreen(@Nullable Screen screen) {
        if (screen == null) {
            return false;
        }
        IModDiscoveryAdapter adapter = ClientServices.MOD_DISCOVERY;
        return adapter.supportsNativeScreenSwap() && adapter.isNativeModsScreen(screen);
    }

    public static boolean shouldInterceptNativeOpen(@Nullable Screen incomingScreen) {
        if (!isNativeModsScreen(incomingScreen)) {
            return false;
        }
        if (state == SessionState.BYPASSING_NATIVE_OPEN) {
            state = SessionState.IN_SESSION;
            return false;
        }
        return isAccessibleModsScreenPreferred();
    }

    public static boolean shouldInjectSwapButtonOnNative(@Nullable Screen screen) {
        return isNativeModsScreen(screen) && !isCycleButtonHidden();
    }

    public static ConfigOverhauledModsScreen createCoModsScreen(@Nullable Screen fallbackParent) {
        Screen rootParent = resolveAndBeginSession(fallbackParent);
        return new ConfigOverhauledModsScreen(rootParent);
    }

    public static void switchToNativeModsScreen(@Nullable Screen parent) {
        IModDiscoveryAdapter adapter = ClientServices.MOD_DISCOVERY;
        if (!adapter.supportsNativeScreenSwap()) {
            return;
        }
        Screen rootParent = resolveAndBeginSession(parent);
        Screen nativeScreen = adapter.createNativeModsScreen(rootParent);
        if (nativeScreen == null) {
            return;
        }
        setAccessibleModsScreenPreferred(false);
        state = SessionState.BYPASSING_NATIVE_OPEN;
        Minecraft.getInstance().gui.setScreen(nativeScreen);
    }

    public static void switchToCoModsScreen(@Nullable Screen fallbackParent) {
        setAccessibleModsScreenPreferred(true);
        Screen rootParent = resolveAndBeginSession(fallbackParent);
        Minecraft.getInstance().gui.setScreen(new ConfigOverhauledModsScreen(rootParent));
    }

    public static void runGuardedSwap(Runnable swapAction) {
        if (state == SessionState.SWAPPING) {
            return;
        }
        SessionState previous = state;
        state = SessionState.SWAPPING;
        try {
            swapAction.run();
        } finally {
            state = (previous == SessionState.IDLE) ? SessionState.IN_SESSION : previous;
        }
    }

    /**
     * Constructs the standard bottom-right square wizard-hat swap button injected onto native / Mod Menu screens.
     */
    public static SquareIconButton createNativeSwapButton(int screenWidth, int screenHeight) {
        int size = SquareIconButton.DEFAULT_SIZE;
        return new SquareIconButton(
                Math.max(6, screenWidth - size - 6),
                Math.max(6, screenHeight - size - 6),
                size,
                Component.translatable("config_overhauled.mods.swap_to_co"),
                modsMenuIcon(),
                button -> switchToCoModsScreen(getSessionParent())
        );
    }

    /**
     * Wraps a {@code TitleScreen} {@code Quit Game} button to surface {@link QuitReminderScreen}
     * when unresolved session mod-drop alerts exist.
     */
    public static Button createQuitReminderButton(Screen titleScreen, Button original) {
        return Button.builder(original.getMessage(), b -> {
            if (SessionDropLog.shouldRemindOnQuit()) {
                Minecraft.getInstance().gui.setScreen(new QuitReminderScreen(titleScreen));
            } else {
                Minecraft.getInstance().stop();
            }
        }).bounds(original.getX(), original.getY(), original.getWidth(), original.getHeight()).build();
    }

    /**
     * Opens {@code <gameDir>/mods} in the OS file manager, creating it if absent.
     */
    public static void openModsFolder() {
        try {
            Path modsDir = Minecraft.getInstance().gameDirectory.toPath().resolve("mods");
            Files.createDirectories(modsDir);
            Util.getPlatform().openPath(modsDir);
        } catch (IOException | RuntimeException e) {
            Constants.LOG.warn("Unable to open mods folder: {}", e.getMessage());
        }
    }
}
