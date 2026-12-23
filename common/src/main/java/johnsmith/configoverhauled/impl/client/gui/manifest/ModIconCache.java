package johnsmith.configoverhauled.impl.client.gui.manifest;

import com.mojang.blaze3d.platform.NativeImage;

import johnsmith.configoverhauled.Constants;
import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.impl.client.mods.ModIconSource;
import johnsmith.configoverhauled.impl.platform.Services;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads, validates, and caches square (1:1) mod icon textures for the landing page header.
 * <p>
 * Prefers an explicit texture supplied via {@link ConfigManager#setModIcon(Identifier)} and falls back
 * to the platform mod icon via {@link johnsmith.configoverhauled.impl.platform.services.IPlatformHelper#loadModIconBytes(String)}.
 * Non-square icons (such as Forge/NeoForge banners) are omitted with a one-time warning in the log.
 */
public final class ModIconCache {
    public record ModIcon(Identifier texture, int width, int height) {}

    private record CacheKey(String modId, @Nullable Identifier explicitIcon) {}

    private static final Map<CacheKey, Optional<ModIcon>> CACHE = new ConcurrentHashMap<>();
    private static final Map<String, Optional<ModIcon>> MOD_LIST_CACHE = new ConcurrentHashMap<>();

    private ModIconCache() {}

    /**
     * Checks whether a mod-list icon has already been resolved (cached hit or known-absent).
     * Used by the Mods screen to apply a per-frame decode budget for large modpacks.
     */
    public static boolean isModListIconCached(String cacheKey) {
        return cacheKey != null && MOD_LIST_CACHE.containsKey(cacheKey);
    }

    /**
     * Silently resolves a 1:1 square icon for the Mods screen from a {@link ModIconSource}.
     * Non-square icons (such as Forge/NeoForge banners) are omitted without warning spam so
     * the UI can render the uniform {@code Items.NAME_TAG} placeholder.
     */
    public static @Nullable ModIcon getModListIcon(String cacheKey, ModIconSource source) {
        if (cacheKey == null || cacheKey.isBlank() || source == null || source instanceof ModIconSource.None) {
            return null;
        }
        return MOD_LIST_CACHE.computeIfAbsent(cacheKey, key -> loadModListIconSilent(key, source)).orElse(null);
    }

    /**
     * Clears cached mod-list icons (e.g., on resource reload).
     */
    public static void invalidateModListIcons() {
        MOD_LIST_CACHE.clear();
    }

    private static Optional<ModIcon> loadModListIconSilent(String cacheKey, ModIconSource source) {
        if (source instanceof ModIconSource.ResourceTexture(Identifier textureId)) {
            Optional<Resource> resourceOpt = Minecraft.getInstance().getResourceManager().getResource(textureId);
            if (resourceOpt.isEmpty()) {
                return Optional.empty();
            }
            try (InputStream in = resourceOpt.get().open();
                 NativeImage image = NativeImage.read(in)) {
                int width = image.getWidth();
                int height = image.getHeight();
                if (width <= 0 || height <= 0 || width != height) {
                    return Optional.empty();
                }
                return Optional.of(new ModIcon(textureId, width, height));
            } catch (IOException | RuntimeException ignored) {
                return Optional.empty();
            }
        }
        if (source instanceof ModIconSource.LazyBytes(var byteSupplier)) {
            Optional<byte[]> bytesOpt;
            try {
                bytesOpt = byteSupplier.get();
            } catch (RuntimeException ignored) {
                return Optional.empty();
            }
            if (bytesOpt == null || bytesOpt.isEmpty() || bytesOpt.get().length == 0) {
                return Optional.empty();
            }
            try (ByteArrayInputStream in = new ByteArrayInputStream(bytesOpt.get());
                 NativeImage image = NativeImage.read(in)) {
                int width = image.getWidth();
                int height = image.getHeight();
                if (width <= 0 || height <= 0 || width != height) {
                    return Optional.empty();
                }
                String safePath = "mod_list_icon/" + cacheKey.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_");
                Identifier textureId = Identifier.fromNamespaceAndPath(Constants.MOD_ID, safePath);
                TextureResources textureResources = TextureResources.from2dImage(() -> textureId.toString(), image);
                Minecraft.getInstance().getTextureManager().registerProvider(textureId, new ExternalTextureProvider(textureResources));
                return Optional.of(new ModIcon(textureId, width, height));
            } catch (IOException | RuntimeException ignored) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    public static @Nullable ModIcon getIcon(ConfigManager manager) {
        if (manager == null) {
            return null;
        }
        String modId = manager.modId();
        if (modId == null || modId.isBlank()) {
            return null;
        }
        Identifier explicitIcon = manager.modIcon().orElse(null);
        CacheKey key = new CacheKey(modId, explicitIcon);
        return CACHE.computeIfAbsent(key, k -> loadIcon(manager, k.modId(), k.explicitIcon())).orElse(null);
    }

    public static @Nullable ModIcon getIcon(String modId) {
        if (modId == null || modId.isBlank()) {
            return null;
        }
        CacheKey key = new CacheKey(modId, null);
        return CACHE.computeIfAbsent(key, k -> loadPlatformIcon(null, k.modId())).orElse(null);
    }

    private static Optional<ModIcon> loadIcon(ConfigManager manager, String modId, @Nullable Identifier explicitIcon) {
        if (explicitIcon != null) {
            Optional<Resource> resourceOpt = Minecraft.getInstance().getResourceManager().getResource(explicitIcon);
            if (resourceOpt.isPresent()) {
                try (InputStream in = resourceOpt.get().open();
                     NativeImage image = NativeImage.read(in)) {
                    int width = image.getWidth();
                    int height = image.getHeight();
                    if (width <= 0 || height <= 0) {
                        return Optional.empty();
                    }
                    if (width != height) {
                        manager.logWarn(
                                "Explicit mod icon '{}' for mod '{}' does not have square dimensions ({}x{}). "
                                        + "Omitting mod icon on landing page; supply a 1:1 square texture via ConfigManager.setModIcon(Identifier).",
                                explicitIcon, modId, width, height
                        );
                        return Optional.empty();
                    }
                    return Optional.of(new ModIcon(explicitIcon, width, height));
                } catch (IOException | RuntimeException e) {
                    manager.logWarn(
                            "Unable to decode explicit mod icon '{}' for mod '{}': {}. Falling back to platform mod icon.",
                            explicitIcon, modId, e.getMessage()
                    );
                }
            } else {
                manager.logWarn(
                        "Explicit mod icon '{}' for mod '{}' was not found in resources; falling back to platform mod icon.",
                        explicitIcon, modId
                );
            }
        }
        return loadPlatformIcon(manager, modId);
    }

    private static Optional<ModIcon> loadPlatformIcon(@Nullable ConfigManager manager, String modId) {
        Optional<byte[]> bytesOpt = Services.PLATFORM.loadModIconBytes(modId);
        if (bytesOpt.isEmpty() || bytesOpt.get().length == 0) {
            return Optional.empty();
        }
        try (ByteArrayInputStream in = new ByteArrayInputStream(bytesOpt.get());
             NativeImage image = NativeImage.read(in)) {
            int width = image.getWidth();
            int height = image.getHeight();
            if (width <= 0 || height <= 0) {
                return Optional.empty();
            }
            if (width != height) {
                String warnMsg = "Platform mod icon for mod '{}' does not have square dimensions ({}x{}). "
                        + "Omitting mod icon on landing page; call ConfigManager.setModIcon(Identifier) with a 1:1 square texture to display one.";
                if (manager != null) {
                    manager.logWarn(warnMsg, modId, width, height);
                } else {
                    Constants.LOG.warn(warnMsg, modId, width, height);
                }
                return Optional.empty();
            }

            String safePath = "mod_icon/" + modId.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_");
            Identifier textureId = Identifier.fromNamespaceAndPath(Constants.MOD_ID, safePath);
            TextureResources textureResources = TextureResources.from2dImage(() -> textureId.toString(), image);
            Minecraft.getInstance().getTextureManager().registerProvider(textureId, new ExternalTextureProvider(textureResources));
            return Optional.of(new ModIcon(textureId, width, height));
        } catch (IOException | RuntimeException e) {
            Constants.LOG.debug("Unable to decode mod icon for '{}': {}", modId, e.getMessage());
            return Optional.empty();
        }
    }
}
