package johnsmith.configoverhauled.client.event;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import johnsmith.configoverhauled.Constants;
import johnsmith.configoverhauled.impl.client.mods.ModsScreenCoordinator;
import johnsmith.configoverhauled.impl.client.mods.drop.SessionDropLog;
import johnsmith.configoverhauled.impl.command.AbstractDataGenCommand;
import johnsmith.configoverhauled.impl.command.ConfigDumpCommand;
import johnsmith.configoverhauled.impl.command.ConfigLangGenCommand;
import johnsmith.configoverhauled.impl.network.client.ClientEventHandler;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.event.GameShuttingDownEvent;

@EventBusSubscriber(modid = Constants.MOD_ID, value = Dist.CLIENT)
public class NeoForgeClientEvents {

    @SubscribeEvent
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

    @SubscribeEvent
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

    @SubscribeEvent
    public static void onClientDisconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        Minecraft.getInstance().execute(ClientEventHandler::onClientDisconnect);
    }

    @SubscribeEvent
    public static void onClientStopping(GameShuttingDownEvent event) {
        ClientEventHandler.onClientStopping();
    }

    @SubscribeEvent
    public static void onClientCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(Constants.COMMAND_ROOT)
                .then(Commands.literal(Constants.COMMAND_LOCALIZATION)
                        .then(Commands.argument(Constants.ARG_MOD_ID, StringArgumentType.word())
                                .suggests(AbstractDataGenCommand::suggestModIds)
                                .executes(context -> {
                                    String modId = StringArgumentType.getString(context, Constants.ARG_MOD_ID);
                                    context.getSource().sendSystemMessage(ConfigLangGenCommand.executeLang(modId, true));
                                    return 1;
                                })
                                .then(Commands.argument(Constants.ARG_ONLY_MISSING_ENTRIES, BoolArgumentType.bool())
                                        .executes(context -> {
                                            String modId = StringArgumentType.getString(context, Constants.ARG_MOD_ID);
                                            boolean onlyMissing = BoolArgumentType.getBool(context, Constants.ARG_ONLY_MISSING_ENTRIES);
                                            context.getSource().sendSystemMessage(ConfigLangGenCommand.executeLang(modId, onlyMissing));
                                            return 1;
                                        }))))
                .then(Commands.literal(Constants.COMMAND_DUMP)
                        .then(Commands.argument(Constants.ARG_MOD_ID, StringArgumentType.word())
                                .suggests(AbstractDataGenCommand::suggestModIds)
                                .then(Commands.argument(Constants.ARG_FORMAT, StringArgumentType.word())
                                        .suggests(ConfigDumpCommand::suggestFormats)
                                        .then(Commands.argument(Constants.ARG_SCOPE, StringArgumentType.word())
                                                .suggests(ConfigDumpCommand::suggestScopes)
                                                .executes(context -> {
                                                    String modId = StringArgumentType.getString(context, Constants.ARG_MOD_ID);
                                                    String format = StringArgumentType.getString(context, Constants.ARG_FORMAT);
                                                    String scope = StringArgumentType.getString(context, Constants.ARG_SCOPE);
                                                    context.getSource().sendSystemMessage(ConfigDumpCommand.executeDump(modId, format, scope));
                                                    return 1;
                                                }))))));
    }
}