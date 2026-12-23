package johnsmith.configoverhauled.api.client.mods;

import johnsmith.configoverhauled.impl.client.mods.DefaultModCatalog;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Read-only catalog of mods discovered on the client across Fabric, Forge, and NeoForge.
 */
public interface ModCatalog {

    /**
     * Returns the cached client mod catalog, lazily running discovery on first access.
     *
     * @return The active {@link ModCatalog} snapshot.
     */
    static ModCatalog get() {
        return DefaultModCatalog.get();
    }

    /**
     * Returns whether this catalog covers all loaded mods or only Config Overhauled-managed mods.
     *
     * @return The catalog's discovery scope.
     */
    CatalogMode mode();

    /**
     * Returns the underlying loader/adapter that populated this catalog.
     *
     * @return The discovery source.
     */
    DiscoverySource source();

    /**
     * Returns {@code true} if any discovered mod declares a valid parent-child relationship.
     *
     * @return {@code true} when hierarchical grouping is present.
     */
    boolean hasHierarchy();

    /**
     * Returns {@code true} if any discovered mod carries {@link ModBadge#LIBRARY}.
     *
     * @return {@code true} when library mods are present.
     */
    boolean hasLibraries();

    /**
     * Returns an unmodifiable collection of every discovered mod in display-name order.
     *
     * @return All discovered mods.
     */
    Collection<DiscoveredMod> allMods();

    /**
     * Returns all top-level mods (those without a parent mod) in display-name order.
     *
     * @return Top-level mods.
     */
    List<DiscoveredMod> topLevelMods();

    /**
     * Looks up a discovered mod by its canonical mod ID.
     *
     * @param modId The target mod identifier.
     * @return The matching mod, or {@link Optional#empty()} if not present.
     */
    Optional<DiscoveredMod> getMod(String modId);

    /**
     * Returns the direct child mods grouped under {@code parentModId}.
     *
     * @param parentModId The parent mod identifier.
     * @return An unmodifiable list of child mods, or an empty list if none.
     */
    List<DiscoveredMod> getChildren(String parentModId);
}
