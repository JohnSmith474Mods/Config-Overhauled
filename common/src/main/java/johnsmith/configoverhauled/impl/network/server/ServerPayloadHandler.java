package johnsmith.configoverhauled.impl.network.server;

import johnsmith.configoverhauled.api.core.ConfigContainer;
import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.data.ConfigScope;
import johnsmith.configoverhauled.api.registry.ConfigRegistry;
import johnsmith.configoverhauled.impl.core.state.DefaultProperty;
import johnsmith.configoverhauled.impl.network.NetworkManager;
import johnsmith.configoverhauled.impl.network.common.packet.ConfigBatchUpdateRequestPacket;
import johnsmith.configoverhauled.impl.network.common.packet.ConfigSyncPacket;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ServerPayloadHandler {
    public static void handleBatchUpdateRequestPacket(ConfigBatchUpdateRequestPacket packet, ServerPlayer sender) {
        if (sender == null || packet.updates().isEmpty()) {
            return;
        }

        MinecraftServer server = sender.level().getServer();

        // 0. Ignore unauthorized config edits.
        boolean isAuthorized = sender.permissions().hasPermission(Permissions.COMMANDS_ADMIN)
                || server.isSingleplayerOwner(sender.nameAndId());
        if (!isAuthorized) {
            return;
        }

        // 1. Resolve ConfigManager and target ConfigContainer.
        ConfigManager manager = ConfigRegistry.getManager(packet.modId());
        if (manager == null) {
            return;
        }
        ConfigContainer container = manager.getConfig(packet.configId()).orElse(null);
        if (container == null) {
            return;
        }

        // 2. Index server-editable properties within the container.
        Map<String, Property<?>> editableByUniqueId = new HashMap<>();
        for (Property<?> property : container.getAllProperties()) {
            if (property.scope() != ConfigScope.CLIENT) {
                editableByUniqueId.put(property.getUniqueId(), property);
            }
        }

        // 3. Collect and order updates so static/anchor properties apply before dynamically bounded properties.
        List<Map.Entry<Property<?>, Tag>> orderedUpdates = new ArrayList<>();
        for (String uniqueId : packet.updates().keySet()) {
            Property<?> property = editableByUniqueId.get(uniqueId);
            if (property == null) {
                continue;
            }
            Tag encodedValue = packet.updates().get(uniqueId);
            if (encodedValue == null) {
                continue;
            }
            orderedUpdates.add(Map.entry(property, encodedValue));
        }

        if (orderedUpdates.isEmpty()) {
            return;
        }

        orderedUpdates.sort((a, b) -> Boolean.compare(hasDynamicBounds(a.getKey()), hasDynamicBounds(b.getKey())));

        // 4. Apply all valid updates in the batch and collect dirty scopes + delta sync payload.
        Set<ConfigScope> dirtyScopes = EnumSet.noneOf(ConfigScope.class);
        CompoundTag deltaPayload = new CompoundTag();

        for (Map.Entry<Property<?>, Tag> entry : orderedUpdates) {
            Property<?> property = entry.getKey();
            property.acceptAuthoritativeUpdate(entry.getValue());
            dirtyScopes.add(property.scope());
            deltaPayload.put(property.getUniqueId(), property.encodeValueToNbt());
        }

        // 5. Persist each modified scope to disk once.
        for (ConfigScope dirtyScope : dirtyScopes) {
            container.saveScope(dirtyScope);
        }

        // 6. Broadcast a single delta sync packet to all connected clients.
        NetworkManager.sendToAllClients(new ConfigSyncPacket(manager.modId(), deltaPayload), server);
    }

    private static boolean hasDynamicBounds(Property<?> property) {
        return property instanceof DefaultProperty.Bounded<?> bounded && bounded.hasDynamicBounds();
    }
}