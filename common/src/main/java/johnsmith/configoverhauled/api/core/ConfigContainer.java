package johnsmith.configoverhauled.api.core;

import johnsmith.configoverhauled.api.core.property.Property;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import johnsmith.configoverhauled.api.data.ConfigDescription;
import johnsmith.configoverhauled.api.data.ConfigScope;
import johnsmith.configoverhauled.api.registry.DynamicPropertyTypeRegistry;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ItemLike;

/**
 * Represents a discrete, self-contained configuration document set belonging to a {@link ConfigManager}.
 * Each container owns its own category/group/property schema hierarchy and scope-partitioned disk files
 * ({@code <id>-client.toml}, {@code <id>-global.toml}, and {@code <id>-level.toml}).
 */
public interface ConfigContainer {
    /**
     * The canonical identifier for the implicit primary configuration container owned by every {@link ConfigManager}.
     */
    String MAIN_ID = "main";

    /**
     * The default landing-page item icon for configuration containers ({@code minecraft:writable_book}).
     */
    Identifier DEFAULT_ICON = Identifier.withDefaultNamespace("writable_book");

    /**
     * The default texture asset path for configuration containers ({@code minecraft:textures/item/writable_book.png}),
     * used safely on the Main Menu before item/block registries are populated.
     */
    Identifier DEFAULT_ICON_TEXTURE = Identifier.withDefaultNamespace("textures/item/writable_book.png");

    /**
     * Retrieves the structural identifier of this configuration container.
     *
     * @return The container ID (e.g., {@value #MAIN_ID} or a named sub-config ID).
     */
    String id();

    /**
     * Retrieves the owning configuration manager.
     *
     * @return The parent {@link ConfigManager}.
     */
    ConfigManager manager();

    /**
     * Retrieves the localization key for this configuration container's display title.
     *
     * @return The formatted translation key string.
     */
    String translationKey();

    /**
     * Declares an implicit manifest translation key for this configuration container
     * ({@code <translationKey>.manifest} or {@code <modId>.config.manifest} for single-config mods).
     *
     * @return This {@link ConfigContainer} instance for fluent chaining.
     */
    ConfigContainer withManifest();

    /**
     * Declares an explicit manifest translation key for this configuration container.
     *
     * @param translationKey The custom localization key for this container's manifest.
     * @return This {@link ConfigContainer} instance for fluent chaining.
     */
    ConfigContainer withManifest(String translationKey);

    /**
     * Retrieves the canonical manifest translation key for this container, if a manifest has been declared.
     *
     * @return An {@link Optional} containing the manifest translation key.
     */
    Optional<String> manifestKey();

    /**
     * Retrieves the legacy Option A manifest translation key ({@code <modId>.config.manifest})
     * used for fallback resolution on the {@value #MAIN_ID} container when sub-configs exist.
     *
     * @return An {@link Optional} containing the legacy manifest key, if applicable.
     */
    Optional<String> legacyManifestKey();

    /**
     * Assigns a direct texture asset path for this container's landing-page icon.
     * Texture icons work identically on the Main Menu and in-world without requiring item registries.
     *
     * @param texturePath The texture resource location (e.g., {@code mymod:textures/gui/config_icon.png}).
     * @return This {@link ConfigContainer} instance for fluent chaining.
     */
    ConfigContainer withIconTexture(Identifier texturePath);

    /**
     * Begins configuring an item icon (by registry {@link Identifier}) for this container on the landing page.
     * Callers must terminate the returned {@link IIconFallbackStep} by supplying a texture fallback for pre-world rendering.
     *
     * @param itemId The item registry identifier (e.g., {@code minecraft:compass}).
     * @return The mandatory fallback-texture builder step.
     */
    IIconFallbackStep<ConfigContainer> withIcon(Identifier itemId);

    /**
     * Begins configuring an item or block icon for this container on the landing page.
     * Callers must terminate the returned {@link IIconFallbackStep} by supplying a texture fallback for pre-world rendering.
     *
     * @param icon The item or block to display when in-world.
     * @return The mandatory fallback-texture builder step.
     */
    IIconFallbackStep<ConfigContainer> withIcon(ItemLike icon);

    /**
     * Retrieves the texture asset {@link Identifier} used for this container's landing-page icon
     * whenever rendering from a texture path (including on the Main Menu before a world is loaded).
     * Never accesses Minecraft item/block registries.
     *
     * @return The texture resource location, defaulting to {@link #DEFAULT_ICON_TEXTURE}.
     */
    Identifier iconTexture();

    /**
     * Retrieves the optional item registry {@link Identifier} configured for in-world item rendering.
     * Empty if this container was configured as texture-only via {@link #withIconTexture(Identifier)}.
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
     * Allocates disk paths and executes initial loading for CLIENT and GLOBAL scopes within the mod's config directory.
     *
     * @param modConfigDirectory The mod-specific configuration directory ({@code config/<modId>/}).
     */
    void init(Path modConfigDirectory);

    /**
     * Allocates and loads the LEVEL-scoped configuration file inside the active world's server config directory.
     *
     * @param modServerConfigDirectory The mod-specific world serverconfig directory ({@code <world>/serverconfig/<modId>/}).
     */
    void attachServerConfig(Path modServerConfigDirectory);

    /**
     * Closes and detaches the active LEVEL-scoped server configuration file, if attached.
     */
    void detachServerConfig();

    /**
     * Forces a synchronous disk read operation for all properties in this container bound to the specified scope.
     *
     * @param targetScope The target synchronization scope.
     */
    void loadScope(ConfigScope targetScope);

    /**
     * Forces a synchronous disk write operation for all properties in this container bound to the specified scope.
     *
     * @param targetScope The target synchronization scope.
     */
    void saveScope(ConfigScope targetScope);

    /**
     * Re-saves the specified scope only if its backing file has already been initialized and loaded.
     * Used internally when an external default override updates a fresh, unsaved property after initial
     * container startup.
     *
     * @param targetScope The target synchronization scope.
     */
    default void resaveScopeIfInitialized(ConfigScope targetScope) {
    }

    /**
     * Executes a synchronous disk read across all scopes in this container.
     */
    void load();

    /**
     * Executes a synchronous disk write across all scopes in this container.
     */
    void save();

    /**
     * Dispatches an asynchronous disk write operation across all scopes in this container.
     *
     * @return A CompletableFuture representing the state of the I/O execution.
     */
    CompletableFuture<Void> saveAll();

    /**
     * Initiates the fluent declaration step for a top-level category inside this container.
     *
     * @param id The category identifier.
     * @return The decision step to finalize category creation or retrieval.
     */
    ICategoryStep define(String id);

    /**
     * Resolves an existing top-level group or constructs a new one within the specified category.
     *
     * @param category The parent category.
     * @param id       The group identifier.
     * @return The bound {@link Group} instance.
     */
    Group registerGroup(Category category, String id);

    /**
     * Resolves an existing nested sub-group or constructs a new one beneath the specified parent group.
     *
     * @param parentGroup The parent group.
     * @param id          The sub-group identifier.
     * @return The bound nested {@link Group} instance.
     */
    Group registerSubGroup(Group parentGroup, String id);

    /**
     * Injects a property into this container's active memory state and synchronizes it with disk definitions.
     *
     * @param property The structural property definition.
     * @param <T>      The property value type.
     */
    <T> void registerProperty(Property<T> property);

    /**
     * Mirrors an opted-in external {@link johnsmith.configoverhauled.api.core.property.MirrorableProperty}
     * into the specified group of this container for UI display without duplicating disk persistence or
     * network synchronization.
     *
     * @param group    The display group belonging to this container.
     * @param property The mirrorable property handle to mirror.
     * @param <T>      The property value type.
     */
    default <T> void registerMirroredProperty(Group group, johnsmith.configoverhauled.api.core.property.MirrorableProperty<T> property) {
        throw new UnsupportedOperationException("ConfigContainer implementation does not support property mirroring.");
    }

    /**
     * Allocates a dynamic property instance at runtime matching the given coordinate description.
     *
     * @param description    The hierarchical coordinate map.
     * @param typeDefinition The underlying type definition.
     * @param defaultValue   The baseline value.
     * @param min            The lower validation boundary, or null.
     * @param max            The upper validation boundary, or null.
     * @return The dynamically constructed or existing {@link Property} instance.
     */
    Property<?> getOrCreateDynamicProperty(
            ConfigDescription description,
            DynamicPropertyTypeRegistry.TypeDefinition<?> typeDefinition,
            Object defaultValue,
            Object min,
            Object max
    );

    /**
     * Executes hierarchical teardown and unbinds a target category and all of its groups and properties.
     *
     * @param category The target category to remove.
     */
    void remove(Category category);

    /**
     * Executes hierarchical teardown and unbinds a target group along with any nested sub-groups and properties.
     *
     * @param group The target group to remove.
     */
    void remove(Group group);

    /**
     * Detaches a specific owned property from this container's active memory state.
     *
     * @param property The target property to remove.
     */
    void remove(Property<?> property);

    /**
     * Detaches a specific property (owned or mirrored) from the specified display group inside this container.
     *
     * @param group    The group from which to remove the property.
     * @param property The target property to detach.
     */
    default void removeFromGroup(Group group, Property<?> property) {
        this.remove(property);
    }

    /**
     * Retrieves all structurally active categories in declaration order.
     *
     * @return An immutable snapshot of categories.
     */
    List<Category> getCategories();

    /**
     * Retrieves all top-level groups bound to the specified category in declaration order.
     *
     * @param category The parent category.
     * @return An immutable snapshot of top-level groups.
     */
    List<Group> getGroupsIn(Category category);

    /**
     * Retrieves all direct child sub-groups bound to the specified group in declaration order.
     *
     * @param group The parent group.
     * @return An immutable snapshot of direct child sub-groups.
     */
    List<Group> getSubGroupsIn(Group group);

    /**
     * Retrieves all properties directly bound to the specified group in declaration order,
     * including both owned and mirrored properties.
     *
     * @param group The parent group.
     * @return An immutable snapshot of properties.
     */
    List<Property<?>> getPropertiesIn(Group group);

    /**
     * Retrieves every owned property registered across all categories and recursive group trees in this
     * container (excluding external properties mirrored into this container for UI display).
     *
     * @return An immutable snapshot of all owned properties in declaration order.
     */
    List<Property<?>> getAllProperties();

    /**
     * Resolves a property within this container matching the exact logical coordinates.
     *
     * @param description The coordinate map.
     * @return The resolved {@link Property} instance, or null if unbound.
     */
    Property<?> findProperty(ConfigDescription description);

    /**
     * Evaluates whether this container holds any registered categories.
     *
     * @return True if no categories are currently registered in this container.
     */
    boolean isEmpty();

    /**
     * Evaluates whether this container currently holds at least one property bound to the given scope.
     *
     * @param scope The scope to inspect.
     * @return True if one or more properties in this container use the given scope.
     */
    boolean hasPropertiesInScope(ConfigScope scope);

    /**
     * Fluent decision step returned by {@link ConfigContainer#define(String)}.
     */
    interface ICategoryStep {
        /**
         * Resolves an existing category or creates a new category with the requested identifier.
         *
         * @return The bound {@link Category} instance.
         */
        Category asCategory();
    }
}
