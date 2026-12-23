package johnsmith.configoverhauled.impl.client.mods.drop;

/**
 * Result of checking an installed version against a loader-native version range specification.
 */
public enum VersionMatchResult {
    MATCH,
    MISMATCH,
    UNPARSEABLE
}
