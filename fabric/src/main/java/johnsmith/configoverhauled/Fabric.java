package johnsmith.configoverhauled;

import johnsmith.configoverhauled.impl.network.common.packet.ConfigBatchUpdateRequestPacket;
import johnsmith.configoverhauled.impl.network.common.packet.ConfigSyncPacket;
import johnsmith.configoverhauled.impl.network.server.ServerEventHandler;
import johnsmith.configoverhauled.impl.network.server.ServerPayloadHandler;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public class Fabric implements ModInitializer {
    
    @Override
    public void onInitialize() {
        Common.init();

        ServerLifecycleEvents.SERVER_STARTING.register(ServerEventHandler::onServerStarting);
        ServerLifecycleEvents.SERVER_STOPPING.register(ServerEventHandler::onServerStopping);

        PayloadTypeRegistry.clientboundPlay().register(ConfigSyncPacket.TYPE, ConfigSyncPacket.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ConfigBatchUpdateRequestPacket.TYPE, ConfigBatchUpdateRequestPacket.STREAM_CODEC);

        ServerPlayNetworking.registerGlobalReceiver(ConfigBatchUpdateRequestPacket.TYPE, (payload, context) -> {
            context.server().execute(() -> ServerPayloadHandler.handleBatchUpdateRequestPacket(payload, context.player()));
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerEventHandler.onPlayerJoin(handler.player);
        });
    }
}
