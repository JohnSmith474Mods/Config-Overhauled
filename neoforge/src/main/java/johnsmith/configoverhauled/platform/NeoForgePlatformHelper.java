package johnsmith.configoverhauled.platform;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Optional;

import johnsmith.configoverhauled.impl.platform.services.IPlatformHelper;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.network.PacketDistributor;

public class NeoForgePlatformHelper implements IPlatformHelper {

    @Override
    public String getPlatformName() { return "NeoForge"; }

    @Override
    public boolean isModLoaded(String modId) { return ModList.get().isLoaded(modId); }

    @Override
    public boolean isDevelopmentEnvironment() { return !FMLLoader.getCurrent().isProduction(); }

    @Override
    public Path getConfigDirectory() { return FMLPaths.CONFIGDIR.get(); }

    @Override
    public String getModDisplayName(String modId) {
        return ModList.get().getModContainerById(modId)
                .map(container -> container.getModInfo().getDisplayName())
                .orElse(modId);
    }

    @Override
    public String getModVersion(String modId) {
        return ModList.get().getModContainerById(modId)
                .map(container -> container.getModInfo().getVersion().toString())
                .orElse("");
    }

    @Override
    public Optional<byte[]> loadModIconBytes(String modId) {
        return ModList.get().getModContainerById(modId).flatMap(container -> {
            Optional<String> logoOpt = container.getModInfo().getLogoFile();
            if (logoOpt.isEmpty() || logoOpt.get().isBlank()) {
                return Optional.empty();
            }
            try (InputStream stream = container.getModInfo().getOwningFile().getFile().getContents().openFile(logoOpt.get())) {
                if (stream != null) {
                    return Optional.of(stream.readAllBytes());
                }
            } catch (IOException | RuntimeException ignored) {
            }
            return Optional.empty();
        });
    }

    @Override
    public void sendToClient(CustomPacketPayload payload, ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, payload);
    }

    @Override
    public void sendToServer(CustomPacketPayload payload) {
        if (FMLEnvironment.getDist().isClient()) {
            ClientPacketDistributor.sendToServer(payload);
        }
    }

    @Override
    public void sendToAllClients(CustomPacketPayload payload, MinecraftServer server) {
        PacketDistributor.sendToAllPlayers(payload);
    }
}