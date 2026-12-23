package johnsmith.configoverhauled.api.client.mods;

/**
 * Identifies the underlying discovery provider that produced a {@link ModCatalog} or {@link DiscoveredMod}.
 */
public enum DiscoverySource {
    FABRIC_MOD_MENU,
    FABRIC_CO_ONLY,
    FORGE,
    NEOFORGE
}
