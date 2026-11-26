package johnsmith.configoverhauled.impl.client.gui.manifest;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;

import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.impl.platform.Services;

import net.minecraft.locale.Language;

import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Resolves localized manifest strings and persists in-game dev-authored manifests to
 * {@code config/<mod_id>/manifest/<key>-<timestamp>.json} with immediate live preview caching.
 */
public final class ManifestStorage {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final DateTimeFormatter TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final Map<String, String> DEV_OVERRIDES = new ConcurrentHashMap<>();

    private ManifestStorage() {}

    public static @Nullable String resolve(String canonicalKey, @Nullable String legacyKey) {
        if (canonicalKey == null || canonicalKey.isBlank()) {
            return null;
        }
        String devOverride = DEV_OVERRIDES.get(canonicalKey);
        if (devOverride != null) {
            return devOverride;
        }

        Language language = Language.getInstance();
        if (language.has(canonicalKey)) {
            return language.getOrDefault(canonicalKey);
        }

        if (legacyKey != null && !legacyKey.isBlank() && !legacyKey.equals(canonicalKey)) {
            String legacyOverride = DEV_OVERRIDES.get(legacyKey);
            if (legacyOverride != null) {
                return legacyOverride;
            }
            if (language.has(legacyKey)) {
                return language.getOrDefault(legacyKey);
            }
        }
        return null;
    }

    public static boolean isMissing(String canonicalKey, @Nullable String legacyKey) {
        return resolve(canonicalKey, legacyKey) == null;
    }

    public static Path saveDevManifest(ConfigManager manager, String translationKey, String content) throws IOException {
        Path rootConfigDir = manager.getConfigDirectory().orElseGet(Services.PLATFORM::getConfigDirectory);
        Path manifestDir = rootConfigDir.resolve(manager.modId()).resolve("manifest");
        Files.createDirectories(manifestDir);

        String safeKey = translationKey.replaceAll("[^a-zA-Z0-9._-]", "_");
        String fileName = safeKey + "-" + TIMESTAMP_FORMAT.format(LocalDateTime.now()) + ".json";
        Path outputFile = manifestDir.resolve(fileName);

        JsonObject json = new JsonObject();
        json.addProperty(translationKey, content);
        Files.writeString(outputFile, GSON.toJson(json), StandardCharsets.UTF_8);

        DEV_OVERRIDES.put(translationKey, content);
        manager.logInfo("[Config Overhauled] Saved manifest '{}' to {}", translationKey, outputFile.toAbsolutePath());
        return outputFile;
    }
}
