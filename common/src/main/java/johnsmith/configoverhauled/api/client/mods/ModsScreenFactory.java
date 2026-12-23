package johnsmith.configoverhauled.api.client.mods;

import johnsmith.configoverhauled.impl.client.mods.ModsScreenCoordinator;

import net.minecraft.client.gui.screens.Screen;

import org.jetbrains.annotations.Nullable;

/**
 * Public factory for opening Config Overhauled's unified accessible Mods screen without referencing
 * internal implementation classes.
 */
public final class ModsScreenFactory {
    private ModsScreenFactory() {}

    /**
     * Constructs Config Overhauled's accessible Mods screen returning to {@code parent} when closed.
     *
     * @param parent The parent screen to return to upon pressing Done, or {@code null}.
     * @return The constructed Mods screen.
     */
    public static Screen create(@Nullable Screen parent) {
        return ModsScreenCoordinator.createCoModsScreen(parent);
    }
}
