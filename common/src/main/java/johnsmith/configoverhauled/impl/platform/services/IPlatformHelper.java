package johnsmith.configoverhauled.impl.platform.services;

import java.nio.file.Path;
import java.util.Optional;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public interface IPlatformHelper {

    /**
     * Gets the name of the current platform
     *
     * @return The name of the current platform.
     */
    String getPlatformName();

    /**
     * Checks if a mod with the given id is loaded.
     *
     * @param modId The mod to check if it is loaded.
     * @return True if the mod is loaded, false otherwise.
     */
    boolean isModLoaded(String modId);

    /**
     * Check if the game is currently in a development environment.
     *
     * @return True if in a development environment, false otherwise.
     */
    boolean isDevelopmentEnvironment();

    /**
     * Gets the platform's default root configuration directory (e.g., {@code <gameDir>/config}).
     *
     * @return The default configuration root directory.
     */
    Path getConfigDirectory();

    /**
     * Resolves the human-readable display name for a loaded mod.
     *
     * @param modId The target mod ID.
     * @return The display name if available, otherwise {@code modId}.
     */
    default String getModDisplayName(String modId) {
        return modId;
    }

    /**
     * Resolves the version string for a loaded mod.
     *
     * @param modId The target mod ID.
     * @return The mod version string, or empty string if unavailable.
     */
    default String getModVersion(String modId) {
        return "";
    }

    /**
     * Loads the raw PNG/image bytes for a mod's declared icon or logo file, if present.
     *
     * @param modId The target mod ID.
     * @return An {@link Optional} containing the icon file bytes, or empty if no icon exists.
     */
    default Optional<byte[]> loadModIconBytes(String modId) {
        return Optional.empty();
    }

    /**
     * Gets the name of the environment type as a string.
     *
     * @return The name of the environment type.
     */
    default String getEnvironmentName() {
        return isDevelopmentEnvironment() ? "development" : "production";
    }

    void sendToClient(CustomPacketPayload payload, ServerPlayer player);

    void sendToServer(CustomPacketPayload payload);

    void sendToAllClients(CustomPacketPayload payload, MinecraftServer server);
}