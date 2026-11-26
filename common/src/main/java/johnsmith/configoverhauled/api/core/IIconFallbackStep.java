package johnsmith.configoverhauled.api.core;

import net.minecraft.resources.Identifier;

/**
 * Mandatory fluent builder step returned after selecting an {@link net.minecraft.world.level.ItemLike}
 * or item registry {@link Identifier} icon on a {@link ConfigContainer}, {@link Category}, or {@link ConfigManager}.
 * <p>
 * Because Minecraft 26.1+ lazily initializes item/block registries and item models when entering a world,
 * rendering an item stack on the Main Menu before a world is loaded is unsafe. Requiring an explicit
 * texture fallback path (or {@link #withDefaultFallback()}) guarantees reliable icon rendering everywhere.
 *
 * @param <T> The owning builder type returned once the fallback is specified.
 */
public interface IIconFallbackStep<T> {
    /**
     * Specifies a texture asset path used whenever Minecraft's item/block registries or models
     * are unavailable (such as on the Main Menu before loading a world), terminating the icon builder step.
     *
     * @param texturePath The texture resource location (e.g., {@code minecraft:textures/item/comparator.png}
     *                    or {@code mymod:textures/gui/my_icon.png}).
     * @return The owning builder target for continued fluent chaining.
     */
    T withFallbackTexture(Identifier texturePath);

    /**
     * Uses the built-in default fallback texture ({@code minecraft:textures/item/writable_book.png}
     * for configs or {@code minecraft:textures/item/paper.png} for categories) whenever item rendering
     * is unavailable, terminating the icon builder step.
     *
     * @return The owning builder target for continued fluent chaining.
     */
    T withDefaultFallback();
}
