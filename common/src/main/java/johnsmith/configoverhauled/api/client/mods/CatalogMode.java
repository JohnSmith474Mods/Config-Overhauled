package johnsmith.configoverhauled.api.client.mods;

/**
 * Describes the discovery scope of a {@link ModCatalog}.
 */
public enum CatalogMode {
    /**
     * Catalog includes all loaded mods discovered by the active loader or Mod Menu.
     */
    ALL_MODS,

    /**
     * Catalog includes only mods that have registered a {@link johnsmith.configoverhauled.api.core.ConfigManager}
     * with Config Overhauled (used on Fabric when Mod Menu is not installed).
     */
    CONFIG_OVERHAULED_ONLY
}
