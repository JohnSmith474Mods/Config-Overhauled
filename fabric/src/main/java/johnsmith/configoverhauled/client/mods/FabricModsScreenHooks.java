package johnsmith.configoverhauled.client.mods;

import johnsmith.configoverhauled.impl.client.gui.widget.SquareIconButton;
import johnsmith.configoverhauled.impl.client.mods.ModsScreenCoordinator;
import johnsmith.configoverhauled.impl.client.mods.drop.SessionDropLog;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Mixin-free Fabric screen hooks for:
 * <ul>
 *     <li>Intercepting Mod Menu's {@code ModsScreen} when CO's accessible Mods screen is preferred.</li>
 *     <li>Injecting the square wizard-hat swap button onto Mod Menu when native mode is active.</li>
 *     <li>Injecting the square wizard-hat accessor button on {@link TitleScreen} and {@link PauseScreen}
 *         in Mod Menu's vacant slot when Mod Menu is not installed.</li>
 * </ul>
 */
public final class FabricModsScreenHooks {

    private FabricModsScreenHooks() {}

    public static void register() {
        ScreenEvents.BEFORE_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof TitleScreen || screen instanceof PauseScreen) {
                ModsScreenCoordinator.endSession();
                ModsScreenCoordinator.recordPotentialSessionParent(screen);
            }

            if (FabricModDiscoveryAdapter.isModMenuLoaded() && ModsScreenCoordinator.shouldInterceptNativeOpen(screen)) {
                ModsScreenCoordinator.runGuardedSwap(() ->
                        client.gui.setScreen(ModsScreenCoordinator.createCoModsScreen(ModsScreenCoordinator.getSessionParent()))
                );
            }
        });

        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            ModsScreenCoordinator.recordPotentialSessionParent(screen);

            if (screen instanceof TitleScreen && SessionDropLog.shouldRemindOnQuit()) {
                wrapQuitButton(client, screen);
            }

            if (FabricModDiscoveryAdapter.isModMenuLoaded()) {
                if (ModsScreenCoordinator.shouldInjectSwapButtonOnNative(screen)) {
                    ModsScreenCoordinator.resolveAndBeginSession(ModsScreenCoordinator.getSessionParent());
                    injectSwapButton(screen, scaledWidth, scaledHeight);
                }
            } else if (screen instanceof TitleScreen || screen instanceof PauseScreen) {
                injectStandaloneAccessorButton(client, screen, scaledWidth, scaledHeight);
            }
        });
    }

    private static void wrapQuitButton(Minecraft client, Screen titleScreen) {
        List<AbstractWidget> widgets = Screens.getWidgets(titleScreen);
        String quitLabel = Component.translatable("menu.quit").getString();
        for (int i = 0; i < widgets.size(); i++) {
            if (widgets.get(i) instanceof Button btn && btn.getMessage().getString().equals(quitLabel)) {
                widgets.set(i, ModsScreenCoordinator.createQuitReminderButton(titleScreen, btn));
                break;
            }
        }
    }

    private static void injectSwapButton(Screen nativeScreen, int scaledWidth, int scaledHeight) {
        Screens.getWidgets(nativeScreen).add(ModsScreenCoordinator.createNativeSwapButton(scaledWidth, scaledHeight));
    }

    private static void injectStandaloneAccessorButton(Minecraft client, Screen screen, int scaledWidth, int scaledHeight) {
        List<AbstractWidget> buttons = Screens.getWidgets(screen);
        int size = SquareIconButton.DEFAULT_SIZE;
        int[] pos = placeStandaloneAccessorButton(buttons, screen, scaledWidth, scaledHeight, size);
        SquareIconButton openButton = new SquareIconButton(
                pos[0],
                pos[1],
                size,
                Component.translatable("config_overhauled.mods.open_button"),
                ModsScreenCoordinator.modsMenuIcon(),
                button -> client.gui.setScreen(ModsScreenCoordinator.createCoModsScreen(screen))
        );
        buttons.add(openButton);
    }

    /**
     * Locates the vacant compact icon slot on {@link TitleScreen} or {@link PauseScreen}.
     * On 26.2+ {@link TitleScreen}, appends to the centered icon row (right of Accessibility) and re-centers the row.
     */
    private static int[] placeStandaloneAccessorButton(
            List<AbstractWidget> buttons,
            Screen screen,
            int scaledWidth,
            int scaledHeight,
            int size
    ) {
        if (screen instanceof TitleScreen) {
            AbstractWidget iconRowAnchor = findWidgetByTranslation(buttons, "options.accessibility");
            if (iconRowAnchor == null) {
                iconRowAnchor = findWidgetByTranslation(buttons, "options.accessibility.title");
            }
            if (iconRowAnchor == null) {
                iconRowAnchor = findRightmostIconRowButton(buttons, size);
            }
            if (iconRowAnchor != null) {
                return appendAndRecenterIconRow(buttons, iconRowAnchor, scaledWidth, size);
            }
        }

        AbstractWidget anchor = screen instanceof TitleScreen
                ? findWidgetByTranslation(buttons, "menu.online")
                : null;
        if (anchor == null) {
            anchor = findWidgetByTranslation(buttons, "menu.options");
        }

        if (anchor != null) {
            int rightX = anchor.getX() + anchor.getWidth() + 4;
            int leftX = anchor.getX() - size - 4;
            int y = anchor.getY();
            if (rightX + size <= scaledWidth - 4 && !overlapsAny(buttons, rightX, y, size, size)) {
                return new int[]{rightX, y};
            }
            if (leftX >= 4 && !overlapsAny(buttons, leftX, y, size, size)) {
                return new int[]{leftX, y};
            }
        }
        return new int[]{scaledWidth / 2 + 104, scaledHeight / 4 + 48 + 24 * 2};
    }

    private static int[] appendAndRecenterIconRow(
            List<AbstractWidget> buttons,
            AbstractWidget anchor,
            int scaledWidth,
            int size
    ) {
        int rowY = anchor.getY();
        java.util.List<AbstractWidget> row = new java.util.ArrayList<>();
        for (AbstractWidget w : buttons) {
            if (w.getY() == rowY && w.getHeight() == size && w.getWidth() == size) {
                row.add(w);
            }
        }
        row.sort(java.util.Comparator.comparingInt(AbstractWidget::getX));
        if (row.isEmpty()) {
            return new int[]{anchor.getX() + anchor.getWidth() + 4, rowY};
        }

        int gap = 4;
        if (row.size() >= 2) {
            int measured = row.get(1).getX() - (row.get(0).getX() + row.get(0).getWidth());
            if (measured >= 0 && measured <= 16) {
                gap = measured;
            }
        }

        int totalWidth = size;
        for (AbstractWidget w : row) {
            totalWidth += w.getWidth() + gap;
        }
        int cursorX = (scaledWidth - totalWidth) / 2;
        for (AbstractWidget w : row) {
            w.setX(cursorX);
            cursorX += w.getWidth() + gap;
        }
        return new int[]{cursorX, rowY};
    }

    private static AbstractWidget findWidgetByTranslation(List<AbstractWidget> buttons, String translationKey) {
        String targetText = Component.translatable(translationKey).getString();
        for (AbstractWidget widget : buttons) {
            if (widget.getMessage().getString().equals(targetText)) {
                return widget;
            }
        }
        return null;
    }

    private static AbstractWidget findRightmostIconRowButton(List<AbstractWidget> buttons, int size) {
        AbstractWidget realms = findWidgetByTranslation(buttons, "menu.online");
        AbstractWidget options = findWidgetByTranslation(buttons, "menu.options");
        if (realms == null || options == null) {
            return null;
        }
        int minY = realms.getY() + realms.getHeight();
        int maxY = options.getY();
        AbstractWidget rightmost = null;
        for (AbstractWidget w : buttons) {
            if (w.getWidth() == size && w.getHeight() == size && w.getY() >= minY && w.getY() + w.getHeight() <= maxY) {
                if (rightmost == null || w.getX() > rightmost.getX()) {
                    rightmost = w;
                }
            }
        }
        return rightmost;
    }

    private static boolean overlapsAny(List<AbstractWidget> buttons, int x, int y, int width, int height) {
        for (AbstractWidget w : buttons) {
            boolean overlapX = x < w.getX() + w.getWidth() && x + width > w.getX();
            boolean overlapY = y < w.getY() + w.getHeight() && y + height > w.getY();
            if (overlapX && overlapY) {
                return true;
            }
        }
        return false;
    }
}
