package johnsmith.configoverhauled;

import johnsmith.configoverhauled.client.event.ForgeClientEvents;
import johnsmith.configoverhauled.client.mods.ForgeModsScreenHooks;
import johnsmith.configoverhauled.event.ForgeGameEvents;
import johnsmith.configoverhauled.network.ForgeNetworkRegistration;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.GameShuttingDownEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(Constants.MOD_ID)
public class Forge {

    public Forge(FMLJavaModLoadingContext context) {

        var modBusGroup = context.getModBusGroup();

        Common.init();

        FMLCommonSetupEvent.getBus(modBusGroup).addListener(ForgeNetworkRegistration::setup);

        if (FMLEnvironment.dist == Dist.CLIENT) {
            FMLClientSetupEvent.getBus(modBusGroup).addListener(ForgeClientEvents::onClientSetup);
            ClientPlayerNetworkEvent.LoggingOut.BUS.addListener(ForgeClientEvents::onClientDisconnect);
            GameShuttingDownEvent.BUS.addListener(ForgeClientEvents::onClientStopping);
            RegisterClientCommandsEvent.BUS.addListener(ForgeClientEvents::onClientCommands);
            ScreenEvent.Opening.BUS.addListener(ForgeModsScreenHooks::onScreenOpening);
            ScreenEvent.Init.Post.BUS.addListener(ForgeModsScreenHooks::onScreenInitPost);
        }

        PlayerEvent.PlayerLoggedInEvent.BUS.addListener(ForgeGameEvents::onPlayerJoin);
        ServerStartingEvent.BUS.addListener(ForgeGameEvents::onServerStarting);
        ServerStoppingEvent.BUS.addListener(ForgeGameEvents::onServerStopping);
    }
}