package johnsmith.configoverhauled.api.core;

import johnsmith.configoverhauled.api.core.property.Property;

import java.util.List;
import java.util.Optional;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ItemLike;

/**
 * Represents a top-level structural classification within a {@link ConfigContainer}.
 * Organizes subsidiary property groups and recursive sub-group trees.
 */
public interface Category {
    /**
     * The default landing-page item icon for categories ({@code minecraft:paper}).
     */
    Identifier DEFAULT_ICON = Identifier.withDefaultNamespace("paper");

    /**
     * The default texture asset path for categories ({@code minecraft:textures/item/paper.png}),
     * used safely on the Main Menu before item/block registries are populated.
     */
    Identifier DEFAULT_ICON_TEXTURE = Identifier.withDefaultNamespace("textures/item/paper.png");

    /**
     * Retrieves the structural identifier of the category.
     *
     * @return The unique string identifier.
     */
    String id();

    /**
     * Retrieves the configuration container owning this category.
     *
     * @return The parent {@link ConfigContainer} instance.
     */
    ConfigContainer container();

    /**
     * Retrieves the configuration manager authoritative over this category.
     *
     * @return The parent {@link ConfigManager} instance.
     */
    default ConfigManager manager() {
        return container().manager();
    }

    /**
     * Retrieves the canonical localization key utilized for client-side GUI translation.
     * Uses Option A ({@code <modId>.config.<category>}) when no sub-configs exist,
     * and Option B ({@code <modId>.config.<configId>.<category>}) once sub-configs are present.
     *
     * @return The formatted translation key string.
     */
    String translationKey();

    /**
     * Retrieves the legacy Option A localization key ({@code <modId>.config.<category>})
     * used for migration fallback on the {@value ConfigContainer#MAIN_ID} container.
     *
     * @return The Option A translation key string.
     */
    String legacyTranslationKey();

    /**
     * Declares an implicit manifest translation key ({@code <translationKey>.manifest}) for this category.
     *
     * @return This {@link Category} instance for fluent chaining.
     */
    Category withManifest();

    /**
     * Declares an explicit manifest translation key for this category.
     *
     * @param translationKey The custom localization key for this category's manifest.
     * @return This {@link Category} instance for fluent chaining.
     */
    Category withManifest(String translationKey);

    /**
     * Retrieves the canonical manifest translation key for this category, if a manifest has been declared.
     *
     * @return An {@link Optional} containing the manifest translation key.
     */
    Optional<String> manifestKey();

    /**
     * Retrieves the legacy Option A manifest translation key ({@code <legacyTranslationKey>.manifest})
     * used for fallback resolution on the {@value ConfigContainer#MAIN_ID} container.
     *
     * @return An {@link Optional} containing the legacy manifest key, if applicable.
     */
    Optional<String> legacyManifestKey();

    /**
     * Assigns a direct texture asset path for this category's landing-page icon.
     * Texture icons work identically on the Main Menu and in-world without requiring item registries.
     *
     * @param texturePath The texture resource location (e.g., {@code minecraft:textures/item/comparator.png}).
     * @return This {@link Category} instance for fluent chaining.
     */
    Category withIconTexture(Identifier texturePath);

    /**
     * Begins configuring an item icon (by registry {@link Identifier}) for this category on the landing page.
     * Callers must terminate the returned {@link IIconFallbackStep} by supplying a texture fallback for pre-world rendering.
     *
     * @param itemId The item registry identifier (e.g., {@code minecraft:comparator}).
     * @return The mandatory fallback-texture builder step.
     */
    IIconFallbackStep<Category> withIcon(Identifier itemId);

    /**
     * Begins configuring an item or block icon for this category on the landing page.
     * Callers must terminate the returned {@link IIconFallbackStep} by supplying a texture fallback for pre-world rendering.
     *
     * @param icon The item or block to display when in-world.
     * @return The mandatory fallback-texture builder step.
     */
    IIconFallbackStep<Category> withIcon(ItemLike icon);

    /**
     * Retrieves the texture asset {@link Identifier} used for this category's landing-page icon
     * whenever rendering from a texture path (including on the Main Menu before a world is loaded).
     * Never accesses Minecraft item/block registries.
     *
     * @return The texture resource location, defaulting to {@link #DEFAULT_ICON_TEXTURE}.
     */
    Identifier iconTexture();

    /**
     * Retrieves the optional item registry {@link Identifier} configured for in-world item rendering.
     * Empty if this category was configured as texture-only via {@link #withIconTexture(Identifier)}.
     *
     * @return An {@link Optional} containing the item identifier, if applicable.
     */
    Optional<Identifier> iconItemId();

    /**
     * Retrieves the optional {@link ItemLike} reference configured via {@link #withIcon(ItemLike)}
     * for deferred in-world item rendering.
     *
     * @return An {@link Optional} containing the configured {@link ItemLike}, if any.
     */
    Optional<ItemLike> iconItem();

    /**
     * Initiates the fluent declaration step for a top-level group within this category.
     *
     * @param id The target group identifier.
     * @return The decision step to finalize group creation or retrieval.
     */
    IGroupStep define(String id);

    /**
     * Retrieves all top-level groups registered in this category in declaration order.
     *
     * @return An immutable snapshot of top-level groups.
     */
    List<Group> groups();

    /**
     * Severs the structural bond between this category and the specified group.
     *
     * @param group The target group to remove.
     */
    void remove(Group group);

    /**
     * Evaluates the active state of the category's structural hierarchy.
     *
     * @return True if no subsidiary groups are registered.
     */
    boolean isEmpty();

    /**
     * Checks whether any group in this category contains nested sub-groups.
     *
     * @return True if at least one sub-group exists anywhere under this category.
     */
    boolean hasSubGroups();

    /**
     * Fluent decision step returned by {@link Category#define(String)}.
     */
    interface IGroupStep {
        /**
         * Resolves an existing group or creates a new top-level {@link Group} inside this category.
         *
         * @return The bound {@link Group} instance.
         */
        Group asGroup();
    }
}