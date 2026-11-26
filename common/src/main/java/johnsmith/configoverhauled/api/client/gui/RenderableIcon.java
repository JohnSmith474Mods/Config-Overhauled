package johnsmith.configoverhauled.api.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Functional icon-rendering callback for custom configuration widgets, selection screens, and previews.
 * <p>
 * See {@link SafeIconRenderer} for safe factory methods covering items, blocks, stacks, item tags,
 * cycling icon collections, and 2D GUI textures.
 */
@FunctionalInterface
public interface RenderableIcon {
    /** No-op icon renderer. */
    RenderableIcon EMPTY = (graphics, x, y) -> {};

    /**
     * Extracts render state for this icon at the given top-left screen coordinates.
     *
     * @param graphics The active {@link GuiGraphicsExtractor}.
     * @param x        Left coordinate in GUI pixels.
     * @param y        Top coordinate in GUI pixels.
     */
    void render(GuiGraphicsExtractor graphics, int x, int y);
}
