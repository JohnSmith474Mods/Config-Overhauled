package johnsmith.configoverhauled.impl.client.mods.drop;

import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;

/**
 * Normalized, loader-agnostic manifest extracted from a dropped {@code .jar} archive by an
 * {@link IModJarInspector} platform strategy.
 */
public record DroppedModManifest(
        Path jarPath,
        String fileName,
        boolean unreadableZip,
        Set<LoaderKind> detectedLoaders,
        boolean hasActiveLoaderMetadata,
        @Nullable String modId,
        @Nullable String displayName,
        @Nullable String version,
        EnvironmentSide environment,
        @Nullable String requiredMinecraftRange,
        @Nullable String requiredLoaderRange,
        @Nullable String requiredJavaRange,
        List<DependencyRequirement> requiredDependencies,
        List<DependencyRequirement> recommendedDependencies,
        List<DependencyRequirement> incompatibilities
) {
    public enum EnvironmentSide {
        BOTH,
        CLIENT,
        SERVER
    }

    public record DependencyRequirement(String modId, @Nullable String versionRange) {}

    public String effectiveLabel() {
        if (displayName != null && !displayName.isBlank()) {
            return displayName;
        }
        if (modId != null && !modId.isBlank()) {
            return modId;
        }
        return fileName;
    }

    public static DroppedModManifest unreadable(Path jarPath) {
        return new DroppedModManifest(
                jarPath,
                jarPath.getFileName().toString(),
                true,
                Set.of(),
                false,
                null,
                null,
                null,
                EnvironmentSide.BOTH,
                null,
                null,
                null,
                List.of(),
                List.of(),
                List.of()
        );
    }
}
