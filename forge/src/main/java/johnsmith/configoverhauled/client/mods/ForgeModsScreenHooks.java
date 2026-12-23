package johnsmith.configoverhauled.client.mods;

import johnsmith.configoverhauled.impl.client.mods.ModsScreenCoordinator;
import johnsmith.configoverhauled.impl.client.mods.drop.SessionDropLog;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.event.ScreenEvent;

/**
 * Mixin-free Forge screen hooks for intercepting {@code ModListScreen}, injecting the swap button,
 * and surfacing the session mod-drop reminder on {@link TitleScreen}.
 */
public final class ForgeModsScreenHooks {

    private ForgeModsScreenHooks() {}

    public static void onScreenOpening(ScreenEvent.Opening event) {
        Screen newScreen = event.getNewScreen();
        Screen current = event.getCurrentScreen();

        if (newScreen instanceof TitleScreen || newScreen instanceof PauseScreen) {
            ModsScreenCoordinator.endSession();
            ModsScreenCoordinator.recordPotentialSessionParent(newScreen);
            return;
        }

        ModsScreenCoordinator.recordPotentialSessionParent(current);

        if (ModsScreenCoordinator.shouldInterceptNativeOpen(newScreen)) {
            event.setNewScreen(ModsScreenCoordinator.createCoModsScreen(current));
        }
    }

    public static void onScreenInitPost(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        if (screen instanceof TitleScreen && SessionDropLog.shouldRemindOnQuit()) {
            String quitLabel = Component.translatable("menu.quit").getString();
            for (GuiEventListener listener : event.getListenersList()) {
                if (listener instanceof Button btn && btn.getMessage().getString().equals(quitLabel)) {
                    event.removeListener(btn);
                    event.addListener(ModsScreenCoordinator.createQuitReminderButton(screen, btn));
                    break;
                }
            }
        }
        if (ModsScreenCoordinator.shouldInjectSwapButtonOnNative(screen)) {
            ModsScreenCoordinator.resolveAndBeginSession(ModsScreenCoordinator.getSessionParent());
            event.addListener(ModsScreenCoordinator.createNativeSwapButton(screen.width, screen.height));
        }
    }
}
