package johnsmith.configoverhauled.impl.core;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.ConfigContainer;
import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.data.ConfigDescription;
import johnsmith.configoverhauled.api.data.ConfigScope;
import johnsmith.configoverhauled.api.registry.ConfigRegistry;
import johnsmith.configoverhauled.api.registry.DynamicPropertyTypeRegistry;
import johnsmith.configoverhauled.impl.client.gui.screen.DefaultConfigLandingScreen;
import johnsmith.configoverhauled.impl.client.gui.screen.DefaultConfigScreen;
import johnsmith.configoverhauled.impl.platform.Services;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

public class DefaultConfigManager implements ConfigManager {
    private final String modId;
    private final Logger logger;

    private final Object containerLock = new Object();
    private final Map<String, DefaultConfigContainer> containers = new ConcurrentHashMap<>();
    private final List<ConfigContainer> orderedContainers = new CopyOnWriteArrayList<>();
    private final DefaultConfigContainer mainContainer;

    private volatile Path configDirectory;
    private volatile Path activeServerConfigDirectory;
    private volatile boolean initialized = false;
    private volatile boolean autoRegisterScreen = true;
    private volatile boolean introductionDeclared = false;
    private volatile String customIntroductionKey = null;
    private volatile @Nullable net.minecraft.resources.Identifier customModIcon = null;
    private volatile Boolean landingPageOverride = null;

    private Function<Object, Object> screenFactory;
    private volatile boolean warnedScreenFactoryLandingOverride = false;

    public DefaultConfigManager(String modId, Logger logger) {
        if (logger == null) throw new IllegalArgumentException("Logger cannot be null");
        this.logger = logger;

        if (modId == null || modId.isEmpty()) {
            logError("Mod ID cannot be null or empty.");
            throw new IllegalArgumentException("Mod ID cannot be null or empty");
        }
        this.modId = modId;

        this.mainContainer = new DefaultConfigContainer(ConfigContainer.MAIN_ID, this);
        this.containers.put(ConfigContainer.MAIN_ID, this.mainContainer);
        this.orderedContainers.add(this.mainContainer);

        ConfigRegistry.registerManager(this);
        logInfo("Initialized DefaultConfigManager for '{}'.", this.modId);
    }

    @Override
    public String modId() {
        return this.modId;
    }

    @Override
    public Logger logger() {
        return this.logger;
    }

    @Override
    public void init() {
        init(Services.PLATFORM.getConfigDirectory());
    }

    @Override
    public void init(Path configDirectory) {
        if (configDirectory == null) {
            throw new IllegalArgumentException("Config directory cannot be null");
        }
        logInfo("Initializing configuration directory: {}", configDirectory);
        this.configDirectory = configDirectory;
        this.initialized = true;

        Path modConfigDir = configDirectory.resolve(this.modId);
        try {
            Files.createDirectories(modConfigDir);
        } catch (java.io.IOException e) {
            logError("Failed to create config directory for {}: {}", this.modId, e.getMessage());
        }

        for (ConfigContainer container : getConfigs()) {
            container.init(modConfigDir);
        }
        logInfo("Initialization complete for '{}'.", this.modId);
    }

    @Override
    public void attachServerConfig(MinecraftServer server) {
        logInfo("Attaching server configuration for '{}'.", this.modId);
        Path worldDir = server.getWorldPath(LevelResource.ROOT);
        Path modServerConfigDir = worldDir.resolve("serverconfig").resolve(this.modId);
        this.activeServerConfigDirectory = modServerConfigDir;

        try {
            Files.createDirectories(modServerConfigDir);
        } catch (java.io.IOException e) {
            logError("Failed to create server config directory for {}: {}", this.modId, e.getMessage());
        }

        for (ConfigContainer container : getConfigs()) {
            container.attachServerConfig(modServerConfigDir);
        }
        logInfo("Server configuration attached to: {}", modServerConfigDir);
    }

    @Override
    public void detachServerConfig() {
        this.activeServerConfigDirectory = null;
        for (ConfigContainer container : getConfigs()) {
            container.detachServerConfig();
        }
        logInfo("Server configuration detached for '{}'.", this.modId);
    }

    @Override
    public void loadScope(ConfigScope targetScope) {
        logInfo("Loading configuration scope: {}", targetScope);
        for (ConfigContainer container : getConfigs()) {
            container.loadScope(targetScope);
        }
    }

    @Override
    public void saveScope(ConfigScope targetScope) {
        logInfo("Saving configuration scope: {}", targetScope);
        for (ConfigContainer container : getConfigs()) {
            container.saveScope(targetScope);
        }
    }

    @Override
    public void load() {
        logInfo("Loading all configuration scopes.");
        for (ConfigContainer container : getConfigs()) {
            container.load();
        }
    }

    @Override
    public void save() {
        logInfo("Saving all configuration scopes.");
        for (ConfigContainer container : getConfigs()) {
            container.save();
        }
    }

    @Override
    public CompletableFuture<Void> saveAll() {
        logInfo("Dispatching asynchronous save operation for all scopes.");
        return CompletableFuture.runAsync(this::save);
    }

    @Override public void logInfo(String message, Object... params) { logger.info(message, params); }
    @Override public void logWarn(String message, Object... params) { logger.warn(message, params); }
    @Override public void logError(String message, Object... params) { logger.error(message, params); }
    @Override public void logDebug(String message, Object... params) { logger.debug(message, params); }

    @Override
    public ConfigContainer mainConfig() {
        return this.mainContainer;
    }

    @Override
    public Optional<ConfigContainer> getConfig(String id) {
        if (id == null) return Optional.empty();
        return Optional.ofNullable(this.containers.get(id));
    }

    @Override
    public List<ConfigContainer> getConfigs() {
        return List.copyOf(this.orderedContainers);
    }

    @Override
    public boolean hasSubConfigs() {
        return this.orderedContainers.size() > 1;
    }

    @Override
    public IManagerDefineStep define(String id) {
        DefaultConfigContainer.validateId("Config or category", id);
        return new IManagerDefineStep() {
            @Override
            public ConfigContainer asSubConfig() {
                return getOrCreateSubConfig(id, false);
            }

            @Override
            public Category asCategory() {
                return mainContainer.define(id).asCategory();
            }
        };
    }

    private DefaultConfigContainer getOrCreateSubConfig(String id, boolean allowSilentLateInit) {
        if (ConfigContainer.MAIN_ID.equals(id)) {
            return this.mainContainer;
        }
        DefaultConfigContainer existing = this.containers.get(id);
        if (existing != null) {
            return existing;
        }

        DefaultConfigContainer created;
        boolean newlyCreated = false;
        synchronized (this.containerLock) {
            created = this.containers.get(id);
            if (created == null) {
                created = new DefaultConfigContainer(id, this);
                this.containers.put(id, created);
                this.orderedContainers.add(created);
                newlyCreated = true;
            }
        }

        if (newlyCreated) {
            Path configDir = this.configDirectory;
            if (this.initialized && configDir != null) {
                if (!allowSilentLateInit && Services.PLATFORM.isDevelopmentEnvironment()) {
                    logWarn(
                            "Sub-config '{}' for mod '{}' was defined after ConfigManager.init() was already called. "
                                    + "Define static sub-configs before calling init() so files are initialized deterministically.",
                            id, this.modId
                    );
                }
                created.init(configDir.resolve(this.modId));
            }
            Path serverDir = this.activeServerConfigDirectory;
            if (serverDir != null) {
                created.attachServerConfig(serverDir);
            }
        }
        return created;
    }

    @Override
    public Property<?> getOrCreateDynamicProperty(
            ConfigDescription description,
            DynamicPropertyTypeRegistry.TypeDefinition<?> typeDefinition,
            Object defaultValue,
            Object min,
            Object max
    ) {
        DefaultConfigContainer container = getOrCreateSubConfig(description.configId(), true);
        return container.getOrCreateDynamicProperty(description, typeDefinition, defaultValue, min, max);
    }

    @Override
    public List<Property<?>> getAllProperties() {
        List<Property<?>> all = new ArrayList<>();
        for (ConfigContainer container : getConfigs()) {
            all.addAll(container.getAllProperties());
        }
        return List.copyOf(all);
    }

    @Override
    public Optional<Path> getConfigDirectory() {
        return Optional.ofNullable(this.configDirectory);
    }

    @Override
    public Property<?> findProperty(ConfigDescription description) {
        if (description == null) return null;
        DefaultConfigContainer container = this.containers.get(description.configId());
        if (container == null) return null;
        return container.findProperty(description);
    }

    @Override
    public void setScreenFactory(Function<Object, Object> factory) {
        this.screenFactory = factory;
        this.warnedScreenFactoryLandingOverride = false;
        logInfo("Custom screen factory injected.");
    }

    @Override
    @SuppressWarnings("unchecked")
    public <S> S createScreen(S parent) {
        if (this.screenFactory != null) {
            if (this.shouldShowLandingPage() && !this.warnedScreenFactoryLandingOverride) {
                this.warnedScreenFactoryLandingOverride = true;
                logWarn(
                        "Mod '{}' has a custom ConfigManager.setScreenFactory(...) registered, which bypasses the "
                                + "configured landing page (sub-configs, introduction, or manifests). If you only need "
                                + "custom per-property widgets, register them with WidgetRegistry instead of replacing the screen factory.",
                        this.modId
                );
            }
            logDebug("Constructing GUI via injected custom screen factory.");
            return (S) this.screenFactory.apply(parent);
        }
        if (this.shouldShowLandingPage()) {
            logDebug("Constructing default ConfigLandingScreen instance.");
            return (S) new DefaultConfigLandingScreen((Screen) parent, this);
        }
        logDebug("Constructing default ConfigScreen instance.");
        return (S) new DefaultConfigScreen((Screen) parent, this, this.mainContainer);
    }

    @Override
    public ConfigManager withIntroduction() {
        this.introductionDeclared = true;
        this.customIntroductionKey = null;
        return this;
    }

    @Override
    public ConfigManager withIntroduction(String translationKey) {
        if (translationKey == null || translationKey.isBlank()) {
            throw new IllegalArgumentException("Introduction translation key cannot be null or blank.");
        }
        this.introductionDeclared = true;
        this.customIntroductionKey = translationKey;
        return this;
    }

    @Override
    public Optional<String> introductionKey() {
        if (!this.introductionDeclared) {
            return Optional.empty();
        }
        if (this.customIntroductionKey != null) {
            return Optional.of(this.customIntroductionKey);
        }
        return Optional.of(this.modId + ".config.introduction");
    }

    @Override
    public ConfigManager setModIcon(@Nullable net.minecraft.resources.Identifier iconTexture) {
        this.customModIcon = iconTexture;
        return this;
    }

    @Override
    public Optional<net.minecraft.resources.Identifier> modIcon() {
        return Optional.ofNullable(this.customModIcon);
    }

    @Override
    public ConfigManager withManifest() {
        this.mainContainer.withManifest();
        return this;
    }

    @Override
    public ConfigManager withManifest(String translationKey) {
        this.mainContainer.withManifest(translationKey);
        return this;
    }

    @Override
    public ConfigManager withIconTexture(net.minecraft.resources.Identifier texturePath) {
        this.mainContainer.withIconTexture(texturePath);
        return this;
    }

    @Override
    public johnsmith.configoverhauled.api.core.IIconFallbackStep<ConfigManager> withIcon(net.minecraft.resources.Identifier itemId) {
        johnsmith.configoverhauled.api.core.IIconFallbackStep<ConfigContainer> delegate = this.mainContainer.withIcon(itemId);
        return new johnsmith.configoverhauled.api.core.IIconFallbackStep<>() {
            @Override
            public ConfigManager withFallbackTexture(net.minecraft.resources.Identifier texturePath) {
                delegate.withFallbackTexture(texturePath);
                return DefaultConfigManager.this;
            }

            @Override
            public ConfigManager withDefaultFallback() {
                delegate.withDefaultFallback();
                return DefaultConfigManager.this;
            }
        };
    }

    @Override
    public johnsmith.configoverhauled.api.core.IIconFallbackStep<ConfigManager> withIcon(net.minecraft.world.level.ItemLike icon) {
        johnsmith.configoverhauled.api.core.IIconFallbackStep<ConfigContainer> delegate = this.mainContainer.withIcon(icon);
        return new johnsmith.configoverhauled.api.core.IIconFallbackStep<>() {
            @Override
            public ConfigManager withFallbackTexture(net.minecraft.resources.Identifier texturePath) {
                delegate.withFallbackTexture(texturePath);
                return DefaultConfigManager.this;
            }

            @Override
            public ConfigManager withDefaultFallback() {
                delegate.withDefaultFallback();
                return DefaultConfigManager.this;
            }
        };
    }

    @Override
    public void setLandingPageEnabled(boolean enabled) {
        this.landingPageOverride = enabled;
    }

    @Override
    public boolean shouldShowLandingPage() {
        Boolean override = this.landingPageOverride;
        if (override != null) {
            return override;
        }
        if (this.hasSubConfigs() || this.introductionDeclared) {
            return true;
        }
        for (ConfigContainer container : this.orderedContainers) {
            if (container.manifestKey().isPresent()) {
                return true;
            }
            for (Category category : container.getCategories()) {
                if (category.manifestKey().isPresent()) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public void setAutoRegisterScreen(boolean enabled) {
        this.autoRegisterScreen = enabled;
    }

    @Override
    public boolean isAutoRegisterScreenEnabled() {
        return this.autoRegisterScreen;
    }
}