package johnsmith.configoverhauled.impl.network.client;

import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.registry.ConfigRegistry;
import johnsmith.configoverhauled.impl.network.common.packet.ConfigSyncPacket;

import net.minecraft.nbt.CompoundTag;

public class ClientPayloadHandler {
    public static void handleSyncPacket(ConfigSyncPacket packet) {
        ConfigManager manager = ConfigRegistry.getManager(packet.modId());
        if (manager == null) return;

        CompoundTag payload = packet.configData();
        for (Property<?> property : manager.getAllProperties()) {
            if (payload.contains(property.getUniqueId())) {
                property.decodeValueFromNbt(payload.get(property.getUniqueId()));
            }
        }
    }
}
