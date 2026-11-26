package johnsmith.configoverhauled.client;

import java.util.HashMap;
import java.util.Map;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.registry.ConfigRegistry;

public class ModMenuIntegration implements ModMenuApi {
    @Override
    public Map<String, ConfigScreenFactory<?>> getProvidedConfigScreenFactories() {
        Map<String, ConfigScreenFactory<?>> factories = new HashMap<>();
        for (ConfigManager manager : ConfigRegistry.getAllManagers()) {
            if (manager.isAutoRegisterScreenEnabled()) {
                factories.put(manager.modId(), manager::createScreen);
            }
        }
        return factories;
    }
}