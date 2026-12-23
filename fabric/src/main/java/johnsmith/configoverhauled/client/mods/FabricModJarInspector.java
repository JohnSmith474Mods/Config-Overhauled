package johnsmith.configoverhauled.client.mods;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import johnsmith.configoverhauled.Constants;
import johnsmith.configoverhauled.impl.client.mods.drop.DroppedModManifest;
import johnsmith.configoverhauled.impl.client.mods.drop.IModJarInspector;
import johnsmith.configoverhauled.impl.client.mods.drop.LoaderKind;
import johnsmith.configoverhauled.impl.client.mods.drop.TomlModJarParser;
import johnsmith.configoverhauled.impl.client.mods.drop.VersionCompareResult;
import johnsmith.configoverhauled.impl.client.mods.drop.VersionMatchResult;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Fabric {@link IModJarInspector} strategy using Gson for {@code fabric.mod.json} and Fabric Loader's
 * native {@link Version} / {@link VersionPredicate} evaluators.
 */
public final class FabricModJarInspector implements IModJarInspector {

    @Override
    public LoaderKind activeLoader() {
        return LoaderKind.FABRIC_QUILT;
    }

    @Override
    public String runningMinecraftVersion() {
        return getInstalledModVersion("minecraft").orElse("");
    }

    @Override
    public String runningLoaderVersion() {
        return getInstalledModVersion("fabricloader").orElse("");
    }

    @Override
    public DroppedModManifest inspectJar(Path jarPath) {
        String fileName = jarPath.getFileName().toString();
        try (ZipFile zip = new ZipFile(jarPath.toFile())) {
            Set<LoaderKind> detected = TomlModJarParser.detectLoaders(zip);
            ZipEntry entry = zip.getEntry("fabric.mod.json");
            if (entry == null) {
                boolean hasQuilt = zip.getEntry("quilt.mod.json") != null;
                return new DroppedModManifest(
                        jarPath, fileName, false, detected, hasQuilt,
                        null, null, null, DroppedModManifest.EnvironmentSide.BOTH,
                        null, null, null, List.of(), List.of(), List.of()
                );
            }

            JsonObject root;
            try (InputStream in = zip.getInputStream(entry);
                 InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                root = JsonParser.parseReader(reader).getAsJsonObject();
            }

            String modId = getJsonString(root, "id");
            String name = getJsonString(root, "name");
            String version = getJsonString(root, "version");
            DroppedModManifest.EnvironmentSide env = parseEnvironment(getJsonString(root, "environment"));

            String mcRange = null;
            String loaderRange = null;
            String javaRange = null;
            List<DroppedModManifest.DependencyRequirement> required = new ArrayList<>();
            List<DroppedModManifest.DependencyRequirement> recommended = new ArrayList<>();
            List<DroppedModManifest.DependencyRequirement> incompatible = new ArrayList<>();

            if (root.has("depends") && root.get("depends").isJsonObject()) {
                for (Map.Entry<String, JsonElement> dep : root.getAsJsonObject("depends").entrySet()) {
                    String depId = dep.getKey();
                    String range = extractRangeString(dep.getValue());
                    if ("minecraft".equals(depId)) {
                        mcRange = range;
                    } else if ("fabricloader".equals(depId)) {
                        loaderRange = range;
                    } else if ("java".equals(depId)) {
                        javaRange = range;
                    } else {
                        required.add(new DroppedModManifest.DependencyRequirement(depId, range));
                    }
                }
            }

            collectDeps(root, "recommends", recommended);
            collectDeps(root, "breaks", incompatible);
            collectDeps(root, "conflicts", incompatible);

            return new DroppedModManifest(
                    jarPath, fileName, false, detected, true,
                    modId, name, version, env,
                    mcRange, loaderRange, javaRange,
                    required, recommended, incompatible
            );
        } catch (IOException | RuntimeException e) {
            Constants.LOG.debug("Failed to parse fabric.mod.json in '{}': {}", fileName, e.getMessage());
            return DroppedModManifest.unreadable(jarPath);
        }
    }

    @Override
    public VersionMatchResult matchesVersionRange(String installedVersion, String rangeSpec) {
        if (installedVersion == null || installedVersion.isBlank() || rangeSpec == null || rangeSpec.isBlank() || "*".equals(rangeSpec.trim())) {
            return VersionMatchResult.MATCH;
        }
        try {
            Version parsed = Version.parse(installedVersion.trim());
            VersionPredicate predicate = VersionPredicate.parse(rangeSpec.trim());
            return predicate.test(parsed) ? VersionMatchResult.MATCH : VersionMatchResult.MISMATCH;
        } catch (VersionParsingException | RuntimeException e) {
            Constants.LOG.debug("Unparseable Fabric version range '{}' against '{}': {}", rangeSpec, installedVersion, e.getMessage());
            return VersionMatchResult.UNPARSEABLE;
        }
    }

    @Override
    public VersionCompareResult compareVersions(String candidateVersion, String installedVersion) {
        if (candidateVersion == null || candidateVersion.isBlank() || installedVersion == null || installedVersion.isBlank()) {
            return VersionCompareResult.UNPARSEABLE;
        }
        try {
            Version candidate = Version.parse(candidateVersion.trim());
            Version installed = Version.parse(installedVersion.trim());
            int cmp = candidate.compareTo(installed);
            if (cmp > 0) return VersionCompareResult.NEWER;
            if (cmp < 0) return VersionCompareResult.OLDER;
            return VersionCompareResult.SAME;
        } catch (VersionParsingException | RuntimeException e) {
            Constants.LOG.debug("Unable to compare Fabric versions '{}' vs '{}': {}", candidateVersion, installedVersion, e.getMessage());
            return candidateVersion.trim().equals(installedVersion.trim())
                    ? VersionCompareResult.SAME
                    : VersionCompareResult.UNPARSEABLE;
        }
    }

    @Override
    public Optional<String> getInstalledModVersion(String modId) {
        return FabricLoader.getInstance().getModContainer(modId)
                .map(c -> c.getMetadata().getVersion().getFriendlyString());
    }

    @Override
    public Optional<Path> getInstalledModFile(String modId) {
        return FabricLoader.getInstance().getModContainer(modId)
                .map(ModContainer::getOrigin)
                .filter(origin -> origin.getKind() == net.fabricmc.loader.api.metadata.ModOrigin.Kind.PATH)
                .flatMap(origin -> origin.getPaths().stream().findFirst());
    }

    private static void collectDeps(JsonObject root, String field, List<DroppedModManifest.DependencyRequirement> out) {
        if (root.has(field) && root.get(field).isJsonObject()) {
            for (Map.Entry<String, JsonElement> dep : root.getAsJsonObject(field).entrySet()) {
                out.add(new DroppedModManifest.DependencyRequirement(dep.getKey(), extractRangeString(dep.getValue())));
            }
        }
    }

    private static String extractRangeString(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return "*";
        }
        if (element.isJsonPrimitive()) {
            return element.getAsString().trim();
        }
        if (element.isJsonArray()) {
            List<String> parts = new ArrayList<>();
            for (JsonElement item : element.getAsJsonArray()) {
                if (item.isJsonPrimitive()) {
                    parts.add(item.getAsString().trim());
                }
            }
            return String.join(" || ", parts);
        }
        return "*";
    }

    private static DroppedModManifest.EnvironmentSide parseEnvironment(String raw) {
        if (raw == null) {
            return DroppedModManifest.EnvironmentSide.BOTH;
        }
        return switch (raw.toLowerCase(Locale.ROOT)) {
            case "client" -> DroppedModManifest.EnvironmentSide.CLIENT;
            case "server" -> DroppedModManifest.EnvironmentSide.SERVER;
            default -> DroppedModManifest.EnvironmentSide.BOTH;
        };
    }

    private static String getJsonString(JsonObject obj, String key) {
        if (!obj.has(key) || !obj.get(key).isJsonPrimitive()) {
            return null;
        }
        return obj.get(key).getAsString().trim();
    }
}
