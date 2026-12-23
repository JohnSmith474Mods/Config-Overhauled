package johnsmith.configoverhauled.client.mods;

import johnsmith.configoverhauled.Constants;
import johnsmith.configoverhauled.impl.client.mods.drop.DroppedModManifest;
import johnsmith.configoverhauled.impl.client.mods.drop.IModJarInspector;
import johnsmith.configoverhauled.impl.client.mods.drop.LoaderKind;
import johnsmith.configoverhauled.impl.client.mods.drop.TomlModJarParser;
import johnsmith.configoverhauled.impl.client.mods.drop.VersionCompareResult;
import johnsmith.configoverhauled.impl.client.mods.drop.VersionMatchResult;

import net.neoforged.fml.ModList;

import org.apache.maven.artifact.versioning.DefaultArtifactVersion;
import org.apache.maven.artifact.versioning.InvalidVersionSpecificationException;
import org.apache.maven.artifact.versioning.VersionRange;

import java.nio.file.Path;
import java.util.Optional;

/**
 * NeoForge {@link IModJarInspector} strategy using {@link TomlModJarParser} for
 * {@code META-INF/neoforge.mods.toml} and Maven's {@link VersionRange} / {@link DefaultArtifactVersion}.
 */
public final class NeoForgeModJarInspector implements IModJarInspector {

    @Override
    public LoaderKind activeLoader() {
        return LoaderKind.NEOFORGE;
    }

    @Override
    public String runningMinecraftVersion() {
        return getInstalledModVersion("minecraft").orElse("");
    }

    @Override
    public String runningLoaderVersion() {
        return getInstalledModVersion("neoforge").orElse("");
    }

    @Override
    public DroppedModManifest inspectJar(Path jarPath) {
        return TomlModJarParser.parseTomlManifest(jarPath, LoaderKind.NEOFORGE, "META-INF/neoforge.mods.toml", "neoforge");
    }

    @Override
    public VersionMatchResult matchesVersionRange(String installedVersion, String rangeSpec) {
        if (installedVersion == null || installedVersion.isBlank() || rangeSpec == null || rangeSpec.isBlank() || "*".equals(rangeSpec.trim())) {
            return VersionMatchResult.MATCH;
        }
        try {
            VersionRange range = VersionRange.createFromVersionSpec(rangeSpec.trim());
            DefaultArtifactVersion version = new DefaultArtifactVersion(installedVersion.trim());
            return range.containsVersion(version) ? VersionMatchResult.MATCH : VersionMatchResult.MISMATCH;
        } catch (InvalidVersionSpecificationException | RuntimeException e) {
            Constants.LOG.debug("Unparseable NeoForge version range '{}' against '{}': {}", rangeSpec, installedVersion, e.getMessage());
            return VersionMatchResult.UNPARSEABLE;
        }
    }

    @Override
    public VersionCompareResult compareVersions(String candidateVersion, String installedVersion) {
        if (candidateVersion == null || candidateVersion.isBlank() || installedVersion == null || installedVersion.isBlank()) {
            return VersionCompareResult.UNPARSEABLE;
        }
        try {
            DefaultArtifactVersion candidate = new DefaultArtifactVersion(candidateVersion.trim());
            DefaultArtifactVersion installed = new DefaultArtifactVersion(installedVersion.trim());
            int cmp = candidate.compareTo(installed);
            if (cmp > 0) return VersionCompareResult.NEWER;
            if (cmp < 0) return VersionCompareResult.OLDER;
            return VersionCompareResult.SAME;
        } catch (RuntimeException e) {
            Constants.LOG.debug("Unable to compare NeoForge versions '{}' vs '{}': {}", candidateVersion, installedVersion, e.getMessage());
            return candidateVersion.trim().equals(installedVersion.trim())
                    ? VersionCompareResult.SAME
                    : VersionCompareResult.UNPARSEABLE;
        }
    }

    @Override
    public Optional<String> getInstalledModVersion(String modId) {
        return ModList.get().getModContainerById(modId)
                .map(c -> c.getModInfo().getVersion().toString());
    }

    @Override
    public Optional<Path> getInstalledModFile(String modId) {
        return ModList.get().getModContainerById(modId)
                .map(c -> c.getModInfo().getOwningFile().getFile().getFilePath());
    }
}
