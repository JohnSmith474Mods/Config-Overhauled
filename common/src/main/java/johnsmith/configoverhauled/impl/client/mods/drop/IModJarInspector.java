package johnsmith.configoverhauled.impl.client.mods.drop;

import java.nio.file.Path;
import java.util.Optional;

/**
 * Platform strategy SPI for parsing dropped mod JAR manifests and evaluating loader-native
 * version ranges and version comparisons.
 */
public interface IModJarInspector {

    LoaderKind activeLoader();

    String runningMinecraftVersion();

    String runningLoaderVersion();

    DroppedModManifest inspectJar(Path jarPath);

    VersionMatchResult matchesVersionRange(String installedVersion, String rangeSpec);

    VersionCompareResult compareVersions(String candidateVersion, String installedVersion);

    Optional<String> getInstalledModVersion(String modId);

    Optional<Path> getInstalledModFile(String modId);
}
