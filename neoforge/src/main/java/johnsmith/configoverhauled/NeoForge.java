package johnsmith.configoverhauled;

import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.registry.ConfigRegistry;
import johnsmith.configoverhauled.curriculum.client.CurriculumClient;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@Mod(Constants.MOD_ID)
public class NeoForge {
    public NeoForge(ModContainer modContainer, IEventBus modEventBus) {
        Common.init();

        if (FMLEnvironment.getDist() == Dist.CLIENT) {
            modEventBus.addListener(NeoForge::onClientSetup);
        }
    }

    private static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            CurriculumClient.init();
            for (ConfigManager manager : ConfigRegistry.getAllManagers()) {
                if (!manager.isAutoRegisterScreenEnabled()) continue;
                ModList.get().getModContainerById(manager.modId()).ifPresent(container -> {
                    if (container.getCustomExtension(IConfigScreenFactory.class).isEmpty()) {
                        container.registerExtensionPoint(
                                IConfigScreenFactory.class,
                                (minecraft, parentScreen) -> manager.createScreen(parentScreen)
                        );
                    }
                });
            }
        });
    }
}