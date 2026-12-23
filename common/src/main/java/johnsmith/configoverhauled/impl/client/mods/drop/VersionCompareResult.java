package johnsmith.configoverhauled.impl.client.mods.drop;

/**
 * Result of comparing a dropped mod's version against an already-installed version.
 */
public enum VersionCompareResult {
    NEWER,
    SAME,
    OLDER,
    UNPARSEABLE
}
