package johnsmith.configoverhauled.api.core;

import johnsmith.configoverhauled.api.core.property.Property;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

import johnsmith.configoverhauled.api.data.ConfigDescription;
import johnsmith.configoverhauled.api.data.ConfigScope;
import johnsmith.configoverhauled.api.registry.DynamicPropertyTypeRegistry;
import net.minecraft.server.MinecraftServer;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The authoritative controller for a mod's configuration suite.
 * Coordinates one or more {@link ConfigContainer} instances (the implicit {@value ConfigContainer#MAIN_ID} container
 * plus any named sub-configs), lifecycle I/O, network lookup routing, and GUI screen wiring.
 */
public interface ConfigManager {
    /**
     * Retrieves the bound namespace identifier.
     *
     * @return The registered mod ID.
     */
    String modId();

    /**
     * Retrieves the delegated logging framework instance.
     *
     * @return The SLF4J logger.
     */
    Logger logger();

    /**
     * Allocates primary disk paths using the platform's default config directory and executes initial parsing
     * for CLIENT and GLOBAL scopes across all registered containers.
     */
    void init();

    /**
     * Allocates primary disk paths under a custom config directory and executes initial parsing
     * for CLIENT and GLOBAL scopes across all registered containers.
     *
     * @param configDirectory The root configuration path provided by the platform environment or caller.
     */
    void init(Path configDirectory);

    /**
     * Allocates dynamic disk paths and executes parsing for the LEVEL scope tied to the active world instance
     * across all registered containers.
     *
     * @param server The active Minecraft server instance.
     */
    void attachServerConfig(MinecraftServer server);

    /**
     * Closes and detaches active LEVEL-scoped server configuration files across all registered containers.
     */
    void detachServerConfig();

    /**
     * Forces a synchronous disk read operation for all properties bound to the specified scope across all containers.
     *
     * @param targetScope The target synchronization scope.
     */
    void loadScope(ConfigScope targetScope);

    /**
     * Forces a synchronous disk write operation for all properties bound to the specified scope across all containers.
     *
     * @param targetScope The target synchronization scope.
     */
    void saveScope(ConfigScope targetScope);

    /**
     * Executes a synchronous disk read across all configuration scopes and containers.
     */
    void load();

    /**
     * Executes a synchronous disk write across all configuration scopes and containers.
     */
    void save();

    /**
     * Dispatches an asynchronous disk write operation across all configuration scopes and containers.
     *
     * @return A CompletableFuture representing the state of the I/O execution.
     */
    CompletableFuture<Void> saveAll();

    void logInfo(String message, Object... params);
    void logWarn(String message, Object... params);
    void logError(String message, Object... params);
    void logDebug(String message, Object... params);

    /**
     * Retrieves the implicit primary configuration container ({@value ConfigContainer#MAIN_ID}).
     *
     * @return The primary {@link ConfigContainer}.
     */
    ConfigContainer mainConfig();

    /**
     * Looks up a registered configuration container by identifier.
     *
     * @param id The container identifier.
     * @return An {@link Optional} containing the matching container, if registered.
     */
    Optional<ConfigContainer> getConfig(String id);

    /**
     * Retrieves all registered configuration containers in declaration order, starting with {@link #mainConfig()}.
     *
     * @return An immutable snapshot of all containers.
     */
    List<ConfigContainer> getConfigs();

    /**
     * Indicates whether this manager has registered any named sub-configs beyond the implicit {@value ConfigContainer#MAIN_ID} container.
     *
     * @return True if one or more named sub-configs exist.
     */
    boolean hasSubConfigs();

    /**
     * Initiates the fluent declaration step to define either a named sub-config container
     * or a category inside the implicit {@link #mainConfig()} container.
     *
     * @param id The target sub-config or category identifier.
     * @return The decision step selecting between {@link IManagerDefineStep#asSubConfig()} and {@link IManagerDefineStep#asCategory()}.
     */
    IManagerDefineStep define(String id);

    /**
     * Allocates a dynamic property instance at runtime, routing to the container specified by {@link ConfigDescription#configId()}.
     *
     * @param description    The absolute coordinate map.
     * @param typeDefinition The underlying data class.
     * @param defaultValue   The baseline state value.
     * @param min            The lower validation boundary.
     * @param max            The upper validation boundary.
     * @return The dynamically constructed Property instance.
     */
    Property<?> getOrCreateDynamicProperty(ConfigDescription description, DynamicPropertyTypeRegistry.TypeDefinition<?> typeDefinition, Object defaultValue, Object min, Object max);

    /**
     * Retrieves every registered property across all configuration containers in declaration order.
     *
     * @return An immutable snapshot of all properties managed by this mod.
     */
    List<Property<?>> getAllProperties();

    /**
     * Retrieves the target root disk directory assigned during initialization.
     */
    Optional<Path> getConfigDirectory();

    /**
     * Traverses the active configuration containers to resolve a property matching exact logical coordinates.
     *
     * @param description The exact definition map.
     * @return The resolved Property instance, or null if unbound.
     */
    Property<?> findProperty(ConfigDescription description);

    /**
     * Injects a custom screen factory to completely replace the default configuration screen entry point.
     * Execute binding prior to platform-specific GUI endpoint registration.
     * <p>
     * <strong>Note:</strong> Supplying a custom screen factory bypasses Config Overhauled's default
     * multi-config landing page (sub-configs, introduction, and manifests). If you only need custom
     * per-property editors, register factories via
     * {@link johnsmith.configoverhauled.api.client.gui.registry.WidgetRegistry#registerGlobal} or the
     * mod-tier {@link johnsmith.configoverhauled.api.client.gui.registry.WidgetRegistry#forMod(String)}
     * instead of replacing the screen factory.
     *
     * @param factory The functional screen construction sequence.
     */
    void setScreenFactory(Function<Object, Object> factory);

    /**
     * Triggers dynamic GUI generation for the active configuration hierarchy.
     *
     * @param parent The preceding menu screen entity.
     * @return The constructed configuration screen entity.
     */
    <S> S createScreen(S parent);

    /**
     * Declares an implicit manager-level introduction translation key ({@code <modId>.config.introduction})
     * displayed at the top of the landing page. Supports interactive manifest tags.
     *
     * @return This {@link ConfigManager} instance for fluent chaining.
     */
    ConfigManager withIntroduction();

    /**
     * Declares an explicit manager-level introduction translation key displayed at the top of the landing page.
     * Supports interactive manifest tags.
     *
     * @param translationKey The custom localization key for the introduction text.
     * @return This {@link ConfigManager} instance for fluent chaining.
     */
    ConfigManager withIntroduction(String translationKey);

    /**
     * Retrieves the configured manager-level introduction translation key, if declared.
     *
     * @return An {@link Optional} containing the introduction translation key.
     */
    Optional<String> introductionKey();

    /**
     * Assigns an explicit square (1:1) mod icon texture displayed in the landing page header.
     * <p>
     * When not explicitly supplied (or cleared with {@code null}), Config Overhauled falls back
     * to the platform mod icon declared in {@code fabric.mod.json}, {@code mods.toml}, or
     * {@code neoforge.mods.toml}. Both explicit and platform icons are validated for square
     * dimensions; non-square textures (such as Forge/NeoForge banners) are omitted with a log warning.
     *
     * @param iconTexture The square texture resource identifier (e.g., {@code modid:textures/gui/mod_icon.png}),
     *                    or {@code null} to clear an explicit override and use the platform fallback.
     * @return This {@link ConfigManager} instance for fluent chaining.
     */
    ConfigManager setModIcon(@Nullable net.minecraft.resources.Identifier iconTexture);

    /**
     * Retrieves the explicitly configured landing-page mod icon texture identifier, if set via {@link #setModIcon}.
     *
     * @return An {@link Optional} containing the explicit mod icon texture identifier.
     */
    Optional<net.minecraft.resources.Identifier> modIcon();

    /**
     * Declares an implicit manifest translation key on the primary {@link #mainConfig()} container.
     *
     * @return This {@link ConfigManager} instance for fluent chaining.
     */
    ConfigManager withManifest();

    /**
     * Declares an explicit manifest translation key on the primary {@link #mainConfig()} container.
     *
     * @param translationKey The custom localization key for the main config's manifest.
     * @return This {@link ConfigManager} instance for fluent chaining.
     */
    ConfigManager withManifest(String translationKey);

    /**
     * Assigns a direct texture asset path on the primary {@link #mainConfig()} container for the landing page.
     *
     * @param texturePath The texture resource location.
     * @return This {@link ConfigManager} instance for fluent chaining.
     */
    ConfigManager withIconTexture(net.minecraft.resources.Identifier texturePath);

    /**
     * Begins configuring an item icon (by registry {@link net.minecraft.resources.Identifier})
     * on the primary {@link #mainConfig()} container. Callers must supply a texture fallback to terminate.
     *
     * @param itemId The item registry identifier.
     * @return The mandatory fallback-texture builder step.
     */
    IIconFallbackStep<ConfigManager> withIcon(net.minecraft.resources.Identifier itemId);

    /**
     * Begins configuring an item or block icon on the primary {@link #mainConfig()} container.
     * Callers must supply a texture fallback to terminate.
     *
     * @param icon The item or block to display when in-world.
     * @return The mandatory fallback-texture builder step.
     */
    IIconFallbackStep<ConfigManager> withIcon(net.minecraft.world.level.ItemLike icon);

    /**
     * Explicitly forces the dedicated config landing page on or off for this manager.
     * When not explicitly overridden, the landing page activates automatically whenever this manager
     * defines multiple configs, an introduction, or any container/category manifest.
     *
     * @param enabled True to always open on the landing page, false to bypass directly into the main config screen.
     */
    void setLandingPageEnabled(boolean enabled);

    /**
     * Determines whether opening this manager's configuration screen should present the dedicated landing page.
     *
     * @return True if the landing page should be shown as the entry screen.
     */
    boolean shouldShowLandingPage();

    /**
     * Controls whether Config Overhauled automatically registers this mod's config screen with the active loader
     * (ModMenu on Fabric, Forge's ConfigScreenFactory, NeoForge's IConfigScreenFactory). Enabled by default.
     *
     * @param enabled True to allow automatic screen registration, false to opt out.
     */
    void setAutoRegisterScreen(boolean enabled);

    /**
     * Checks whether automatic platform config screen registration is enabled for this manager.
     *
     * @return True if automatic registration is enabled.
     */
    boolean isAutoRegisterScreenEnabled();

    /**
     * Fluent decision step returned by {@link ConfigManager#define(String)}.
     */
    interface IManagerDefineStep {
        /**
         * Resolves an existing sub-config or creates a new named {@link ConfigContainer}.
         * Passing {@value ConfigContainer#MAIN_ID} returns {@link ConfigManager#mainConfig()}.
         *
         * @return The bound {@link ConfigContainer}.
         */
        ConfigContainer asSubConfig();

        /**
         * Resolves an existing category or creates a new {@link Category} inside {@link ConfigManager#mainConfig()}.
         *
         * @return The bound {@link Category}.
         */
        Category asCategory();
    }
}