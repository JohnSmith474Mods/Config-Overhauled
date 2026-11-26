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
import net.neoforged.neoforgespi.language.IModInfo;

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
            IModInfo modInfo = container.getModInfo();
            Optional<String> iconOpt = modInfo.getConfig().<String>getConfigElement("iconFile")
                    .filter(s -> !s.isBlank())
                    .or(() -> modInfo.getOwningFile().getConfig().<String>getConfigElement("iconFile")
                            .filter(s -> !s.isBlank()))
                    .or(() -> modInfo.getLogoFile().filter(s -> !s.isBlank()));
            if (iconOpt.isEmpty()) {
                return Optional.empty();
            }
            return readIconPath(modInfo, iconOpt.get().trim());
        });
    }

    private static Optional<byte[]> readIconPath(IModInfo modInfo, String iconPath) {
        String filePath = iconPath;
        IModInfo targetModInfo = modInfo;

        int hashIdx = iconPath.indexOf('#');
        if (hashIdx >= 0) {
            String packId = iconPath.substring(0, hashIdx);
            filePath = iconPath.substring(hashIdx + 1);
            if (packId.startsWith("mod/")) {
                String targetModId = packId.substring("mod/".length());
                targetModInfo = ModList.get().getModContainerById(targetModId)
                        .map(c -> c.getModInfo())
                        .orElse(modInfo);
            }
        } else {
            int colonIdx = iconPath.indexOf(':');
            if (colonIdx > 0) {
                String namespace = iconPath.substring(0, colonIdx);
                String relPath = iconPath.substring(colonIdx + 1);
                String assetPath = "assets/" + namespace + "/" + relPath;
                Optional<byte[]> ownBytes = openModFileBytes(modInfo, assetPath);
                if (ownBytes.isPresent()) {
                    return ownBytes;
                }
                if (!namespace.equals(modInfo.getModId())) {
                    return ModList.get().getModContainerById(namespace)
                            .flatMap(c -> openModFileBytes(c.getModInfo(), assetPath));
                }
                return Optional.empty();
            }
        }

        return openModFileBytes(targetModInfo, filePath);
    }

    private static Optional<byte[]> openModFileBytes(IModInfo modInfo, String filePath) {
        try (InputStream stream = modInfo.getOwningFile().getFile().getContents().openFile(filePath)) {
            if (stream != null) {
                return Optional.of(stream.readAllBytes());
            }
        } catch (IOException | RuntimeException ignored) {
        }
        return Optional.empty();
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