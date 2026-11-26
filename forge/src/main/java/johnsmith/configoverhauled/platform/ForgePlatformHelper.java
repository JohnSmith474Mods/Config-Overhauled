package johnsmith.configoverhauled.platform;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import johnsmith.configoverhauled.impl.platform.services.IPlatformHelper;
import johnsmith.configoverhauled.network.ForgeNetworkRegistration;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.network.PacketDistributor;

public class ForgePlatformHelper implements IPlatformHelper {

    @Override
    public String getPlatformName() { return "Forge";}

    @Override
    public boolean isModLoaded(String modId) { return ModList.getMods().stream().anyMatch(
            modInfo -> modInfo.getModId().equals(modId)); }

    @Override
    public boolean isDevelopmentEnvironment() { return !FMLLoader.isProduction(); }

    @Override
    public Path getConfigDirectory() { return FMLPaths.CONFIGDIR.get(); }

    @Override
    public String getModDisplayName(String modId) {
        return ModList.getModContainerById(modId)
                .map(container -> container.getModInfo().getDisplayName())
                .orElse(modId);
    }

    @Override
    public String getModVersion(String modId) {
        return ModList.getModContainerById(modId)
                .map(container -> container.getModInfo().getVersion().toString())
                .orElse("");
    }

    @Override
    public Optional<byte[]> loadModIconBytes(String modId) {
        return ModList.getModContainerById(modId).flatMap(container -> {
            Optional<String> logoOpt = container.getModInfo().getLogoFile();
            if (logoOpt.isEmpty() || logoOpt.get().isBlank()) {
                return Optional.empty();
            }
            try {
                Path logoPath = container.getModInfo().getOwningFile().getFile().findResource(logoOpt.get().split("/"));
                if (Files.exists(logoPath)) {
                    return Optional.of(Files.readAllBytes(logoPath));
                }
            } catch (IOException | RuntimeException ignored) {
            }
            return Optional.empty();
        });
    }

    @Override
    public void sendToClient(CustomPacketPayload payload, ServerPlayer player) {
        ForgeNetworkRegistration.CHANNEL.send(payload, PacketDistributor.PLAYER.with(player));
    }

    @Override
    public void sendToServer(CustomPacketPayload payload) {
        ForgeNetworkRegistration.CHANNEL.send(payload, PacketDistributor.SERVER.noArg());
    }

    @Override
    public void sendToAllClients(CustomPacketPayload payload, MinecraftServer server) {
        ForgeNetworkRegistration.CHANNEL.send(payload, PacketDistributor.ALL.noArg());
    }
}