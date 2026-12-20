package johnsmith.configoverhauled.client.event;

import johnsmith.configoverhauled.Constants;
import johnsmith.configoverhauled.impl.command.AbstractDataGenCommand;
import johnsmith.configoverhauled.impl.command.ConfigDumpCommand;
import johnsmith.configoverhauled.impl.command.ConfigLangGenCommand;
import johnsmith.configoverhauled.impl.network.client.ClientEventHandler;

import net.minecraft.client.Minecraft;

import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.BooleanArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.event.GameShuttingDownEvent;

@EventBusSubscriber(modid = Constants.MOD_ID, value = Dist.CLIENT)
public class NeoForgeClientEvents {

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
                        .then(Commands.argument(Constants.ARG_MOD_ID, StringArgument.word())
                                .suggests(AbstractDataGenCommand.suggestModIdsProvider())
                                .executes(context -> {
                                    String modId = StringArgument.getString(context, Constants.ARG_MOD_ID);
                                    context.getSource().sendSystemMessage(ConfigLangGenCommand.executeLang(modId, true));
                                    return 1;
                                })
                                .then(Commands.argument(Constants.ARG_ONLY_MISSING_ENTRIES, BooleanArgument.bool())
                                        .executes(context -> {
                                            String modId = StringArgument.getString(context, Constants.ARG_MOD_ID);
                                            boolean onlyMissing = BooleanArgument.getBool(context, Constants.ARG_ONLY_MISSING_ENTRIES);
                                            context.getSource().sendSystemMessage(ConfigLangGenCommand.executeLang(modId, onlyMissing));
                                            return 1;
                                        }))))
                .then(Commands.literal(Constants.COMMAND_DUMP)
                        .then(Commands.argument(Constants.ARG_MOD_ID, StringArgument.word())
                                .suggests(AbstractDataGenCommand.suggestModIdsProvider())
                                .then(Commands.argument(Constants.ARG_FORMAT, StringArgument.word())
                                        .suggests(ConfigDumpCommand.suggestFormatsProvider())
                                        .then(Commands.argument(Constants.ARG_SCOPE, StringArgument.word())
                                                .suggests(ConfigDumpCommand.suggestScopesProvider())
                                                .executes(context -> {
                                                    String modId = StringArgument.getString(context, Constants.ARG_MOD_ID);
                                                    String format = StringArgument.getString(context, Constants.ARG_FORMAT);
                                                    String scope = StringArgument.getString(context, Constants.ARG_SCOPE);
                                                    context.getSource().sendSystemMessage(ConfigDumpCommand.executeDump(modId, format, scope));
                                                    return 1;
                                                }))))));
    }
}