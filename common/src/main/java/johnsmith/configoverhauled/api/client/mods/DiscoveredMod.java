package johnsmith.configoverhauled.api.client.mods;

import net.minecraft.client.gui.screens.Screen;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Read-only, loader-agnostic snapshot of a discovered mod and its optional configuration screen factory.
 */
public interface DiscoveredMod {

    /**
     * Returns the mod's canonical identifier (e.g., {@code "config_overhauled"}).
     *
     * @return The mod ID.
     */
    String modId();

    /**
     * Returns the human-readable display name, falling back to {@link #modId()} when unspecified.
     *
     * @return The display name.
     */
    String displayName();

    /**
     * Returns the mod's friendly version string, or empty string if unavailable.
     *
     * @return The version string.
     */
    String version();

    /**
     * Returns a short single-line summary suitable for compact list rows and narrator previews.
     *
     * @return The summary string.
     */
    String summary();

    /**
     * Returns the full mod description for the detail viewport.
     *
     * @return The description text.
     */
    String description();

    /**
     * Returns the immutable list of declared mod authors.
     *
     * @return Author names.
     */
    List<String> authors();

    /**
     * Returns the immutable list of declared contributors or credits.
     *
     * @return Contributor names.
     */
    List<String> contributors();

    /**
     * Returns the immutable list of validated external {@link ModLink}s.
     *
     * @return Validated external links.
     */
    List<ModLink> links();

    /**
     * Returns the immutable set of classification {@link ModBadge}s attached to this mod.
     *
     * @return Classification badges.
     */
    Set<ModBadge> badges();

    /**
     * Returns the parent mod ID if this mod is nested under another mod (e.g., Fabric API sub-modules).
     *
     * @return The parent mod ID, or {@link Optional#empty()} for top-level mods.
     */
    Optional<String> parentId();

    /**
     * Returns the sorted list of direct child mod IDs grouped beneath this mod.
     *
     * @return Child mod IDs.
     */
    List<String> childIds();

    /**
     * Returns the discovery adapter that supplied this mod entry.
     *
     * @return The discovery source.
     */
    DiscoverySource source();

    /**
     * Returns {@code true} if this mod has registered a {@link johnsmith.configoverhauled.api.core.ConfigManager}.
     *
     * @return {@code true} for Config Overhauled-managed mods.
     */
    default boolean isConfigOverhauled() {
        return badges().contains(ModBadge.CONFIG_OVERHAULED);
    }

    /**
     * Returns {@code true} if this mod is tagged as a library.
     *
     * @return {@code true} if tagged {@link ModBadge#LIBRARY}.
     */
    default boolean isLibrary() {
        return badges().contains(ModBadge.LIBRARY);
    }

    /**
     * Returns {@code true} if this mod is a built-in runtime/loader component (e.g., Minecraft, Forge, NeoForge).
     *
     * @return {@code true} if tagged {@link ModBadge#BUILTIN}.
     */
    default boolean isBuiltin() {
        return badges().contains(ModBadge.BUILTIN);
    }

    /**
     * Returns {@code true} if this entry is a synthetic parent grouping node with no backing mod container.
     *
     * @return {@code true} if tagged {@link ModBadge#SYNTHETIC_PARENT}.
     */
    default boolean isSyntheticParent() {
        return badges().contains(ModBadge.SYNTHETIC_PARENT);
    }

    /**
     * Returns {@code true} if this mod exposes a configuration screen factory.
     *
     * @return {@code true} when {@link #createConfigScreen(Screen)} is backed by a factory.
     */
    boolean hasConfigScreen();

    /**
     * Safely constructs the mod's configuration screen, returning {@code null} if unavailable or if the
     * underlying third-party factory throws.
     *
     * @param parent The parent screen to return to upon closing the configuration screen.
     * @return The constructed configuration screen, or {@code null}.
     */
    @Nullable Screen createConfigScreen(@Nullable Screen parent);
}
