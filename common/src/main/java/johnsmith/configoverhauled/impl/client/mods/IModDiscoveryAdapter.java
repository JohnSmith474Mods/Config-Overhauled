package johnsmith.configoverhauled.impl.client.mods;

import johnsmith.configoverhauled.api.client.mods.CatalogMode;
import johnsmith.configoverhauled.api.client.mods.DiscoverySource;

import net.minecraft.client.gui.screens.Screen;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Client-only platform SPI bridging Fabric (Mod Menu / CO-only), Forge, and NeoForge mod discovery
 * and native Mods screen interoperability.
 */
public interface IModDiscoveryAdapter {

    DiscoverySource source();

    CatalogMode mode();

    /**
     * Returns {@code true} if the current platform has a native or Mod Menu Mods screen that can be
     * intercepted and cycled with Config Overhauled's Mods screen.
     */
    boolean supportsNativeScreenSwap();

    /**
     * Discovers mods using the active loader's native API without performing eager PNG decoding.
     */
    List<RawDiscoveredMod> discoverMods();

    /**
     * Returns {@code true} if the given screen is the loader's native (or Mod Menu) Mods screen.
     */
    boolean isNativeModsScreen(@Nullable Screen screen);

    /**
     * Constructs a fresh instance of the native (or Mod Menu) Mods screen for the given parent.
     */
    @Nullable Screen createNativeModsScreen(@Nullable Screen parent);

    /**
     * Optional square icon source for the "Switch to Native / Mod Menu" swap button on CO's Mods screen.
     * Falls back to {@code Items.NAME_TAG} when empty or non-square.
     */
    default ModIconSource nativeSwapIcon() {
        return ModIconSource.None.INSTANCE;
    }

    /**
     * Human-readable name of the native screen (e.g., "Mod Menu", "Forge Mods", "NeoForge Mods")
     * for tooltips and narrator announcements.
     */
    String nativeScreenName();
}
