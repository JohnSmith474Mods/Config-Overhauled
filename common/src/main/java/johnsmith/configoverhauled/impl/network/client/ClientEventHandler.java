package johnsmith.configoverhauled.impl.network.client;

import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.registry.ConfigRegistry;

public class ClientEventHandler {
    public static void onClientDisconnect() {
        for (ConfigManager manager : ConfigRegistry.getAllManagers()) {
            for (Property<?> property : manager.getAllProperties()) {
                property.onDisconnect();
            }
        }
    }

    public static void onClientStopping() {
        ConfigRegistry.saveAllSynchronously();
    }
}