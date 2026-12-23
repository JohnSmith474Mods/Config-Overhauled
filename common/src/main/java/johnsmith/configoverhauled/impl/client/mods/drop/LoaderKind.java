package johnsmith.configoverhauled.impl.client.mods.drop;

import java.util.Set;

/**
 * Identifies the mod loader metadata format detected in a dropped {@code .jar} archive or active runtime.
 */
public enum LoaderKind {
    FABRIC_QUILT("Fabric / Quilt"),
    FORGE("Forge"),
    NEOFORGE("NeoForge");

    private final String displayName;

    LoaderKind(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    public static String formatAll(Set<LoaderKind> loaders) {
        return String.join(" / ", loaders.stream().map(LoaderKind::displayName).toList());
    }
}
