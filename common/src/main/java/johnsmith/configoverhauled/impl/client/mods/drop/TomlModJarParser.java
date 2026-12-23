package johnsmith.configoverhauled.impl.client.mods.drop;

import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.toml.TomlFormat;

import johnsmith.configoverhauled.Constants;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Shared TOML manifest parser for Forge ({@code META-INF/mods.toml}) and NeoForge
 * ({@code META-INF/neoforge.mods.toml}) dropped mod JARs.
 */
public final class TomlModJarParser {
    private TomlModJarParser() {}

    public static Set<LoaderKind> detectLoaders(ZipFile zip) {
        Set<LoaderKind> detected = new LinkedHashSet<>();
        if (zip.getEntry("fabric.mod.json") != null || zip.getEntry("quilt.mod.json") != null) {
            detected.add(LoaderKind.FABRIC_QUILT);
        }
        if (zip.getEntry("META-INF/neoforge.mods.toml") != null) {
            detected.add(LoaderKind.NEOFORGE);
        }
        if (zip.getEntry("META-INF/mods.toml") != null) {
            detected.add(LoaderKind.FORGE);
        }
        return detected;
    }

    public static DroppedModManifest parseTomlManifest(
            Path jarPath,
            LoaderKind activeLoader,
            String primaryEntryName,
            String loaderDepModId
    ) {
        String fileName = jarPath.getFileName().toString();
        try (ZipFile zip = new ZipFile(jarPath.toFile())) {
            Set<LoaderKind> detected = detectLoaders(zip);
            ZipEntry entry = zip.getEntry(primaryEntryName);
            if (entry == null) {
                return new DroppedModManifest(
                        jarPath, fileName, false, detected, false,
                        null, null, null, DroppedModManifest.EnvironmentSide.BOTH,
                        null, null, null, List.of(), List.of(), List.of()
                );
            }

            Config root;
            try (InputStream in = zip.getInputStream(entry);
                 InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                root = TomlFormat.instance().createParser().parse(reader);
            }

            String modId = null;
            String displayName = null;
            String version = null;
            DroppedModManifest.EnvironmentSide env = DroppedModManifest.EnvironmentSide.BOTH;

            List<Config> modsList = root.get("mods");
            if (modsList != null && !modsList.isEmpty()) {
                Config primaryMod = modsList.getFirst();
                modId = getString(primaryMod, "modId");
                displayName = getString(primaryMod, "displayName");
                version = getString(primaryMod, "version");
                if ("${file.jarVersion}".equals(version)) {
                    version = null;
                }
            }

            String mcRange = null;
            String loaderRange = null;
            List<DroppedModManifest.DependencyRequirement> required = new ArrayList<>();
            List<DroppedModManifest.DependencyRequirement> recommended = new ArrayList<>();
            List<DroppedModManifest.DependencyRequirement> incompatible = new ArrayList<>();

            if (modId != null) {
                Object depsObj = root.get("dependencies." + modId);
                if (depsObj instanceof List<?> rawDeps) {
                    for (Object obj : rawDeps) {
                        if (!(obj instanceof Config dep)) {
                            continue;
                        }
                        String depId = getString(dep, "modId");
                        if (depId == null || depId.isBlank()) {
                            continue;
                        }
                        String range = getString(dep, "versionRange");
                        String side = getString(dep, "side");
                        if ("SERVER".equalsIgnoreCase(side)) {
                            continue;
                        }

                        // NeoForge uses type="required"|"optional"|"incompatible"|"discouraged";
                        // Forge uses mandatory=true|false
                        String type = getString(dep, "type");
                        boolean isRequired;
                        boolean isIncompatible = false;
                        if (type != null) {
                            String lowerType = type.toLowerCase(Locale.ROOT);
                            isRequired = "required".equals(lowerType);
                            isIncompatible = "incompatible".equals(lowerType);
                        } else {
                            Boolean mandatory = dep.get("mandatory");
                            isRequired = Boolean.TRUE.equals(mandatory);
                        }

                        if ("minecraft".equals(depId)) {
                            if (isRequired && range != null && !range.isBlank()) {
                                mcRange = range;
                            }
                            continue;
                        }
                        if (loaderDepModId.equals(depId)) {
                            if (isRequired && range != null && !range.isBlank()) {
                                loaderRange = range;
                            }
                            continue;
                        }

                        DroppedModManifest.DependencyRequirement req = new DroppedModManifest.DependencyRequirement(depId, range);
                        if (isIncompatible) {
                            incompatible.add(req);
                        } else if (isRequired) {
                            required.add(req);
                        } else {
                            recommended.add(req);
                        }
                    }
                }
            }

            return new DroppedModManifest(
                    jarPath, fileName, false, detected, true,
                    modId, displayName, version, env,
                    mcRange, loaderRange, null,
                    required, recommended, incompatible
            );
        } catch (IOException | RuntimeException e) {
            Constants.LOG.debug("Failed to parse TOML manifest '{}' in '{}': {}", primaryEntryName, fileName, e.getMessage());
            return DroppedModManifest.unreadable(jarPath);
        }
    }

    private static String getString(Config config, String key) {
        Object val = config.get(key);
        return val != null ? val.toString().trim() : null;
    }
}
