package johnsmith.configoverhauled.impl.core;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;

import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.ConfigContainer;
import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.data.ConfigDescription;
import johnsmith.configoverhauled.api.data.ConfigScope;
import johnsmith.configoverhauled.api.factory.PropertyFactory;
import johnsmith.configoverhauled.api.registry.DynamicPropertyTypeRegistry;
import johnsmith.configoverhauled.api.core.IIconFallbackStep;
import johnsmith.configoverhauled.impl.core.state.DefaultCategory;
import johnsmith.configoverhauled.impl.core.state.DefaultGroup;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ItemLike;

public class DefaultConfigContainer implements ConfigContainer {
    private static final Pattern VALID_ID_PATTERN = Pattern.compile("[a-z0-9_-]+");

    private final String id;
    private final ConfigManager manager;

    private volatile boolean manifestDeclared = false;
    private volatile String customManifestKey = null;
    private volatile boolean textureOnlyIcon = false;
    private volatile Identifier customIconId = null;
    private volatile ItemLike customIconItem = null;
    private volatile Identifier customIconTexture = null;

    private volatile Path modConfigDirectory;
    private volatile Path modServerConfigDirectory;

    private volatile CommentedFileConfig clientConfig;
    private volatile CommentedFileConfig globalConfig;
    private volatile CommentedFileConfig levelConfig;

    private final Object fileLifecycleLock = new Object();
    private final Object levelConfigLock = new Object();
    private final Object categoryLock = new Object();

    private final Map<String, Category> categories = new ConcurrentHashMap<>();
    private final List<Category> orderedCategories = new CopyOnWriteArrayList<>();
    private final Map<Category, List<Group>> categoriesToGroups = new ConcurrentHashMap<>();
    private final Map<Group, List<Group>> groupsToSubGroups = new ConcurrentHashMap<>();
    private final Map<Group, List<Property<?>>> groupsToProperties = new ConcurrentHashMap<>();
    private final Map<String, Property<?>> propertyIndex = new ConcurrentHashMap<>();

    public DefaultConfigContainer(String id, ConfigManager manager) {
        validateId("Config container", id);
        if (manager == null) {
            throw new IllegalArgumentException("ConfigManager cannot be null");
        }
        this.id = id;
        this.manager = manager;
    }

    static void validateId(String kind, String id) {
        if (id == null || !VALID_ID_PATTERN.matcher(id).matches()) {
            throw new IllegalArgumentException(
                    kind + " ID '" + id + "' is invalid. Allowed characters: lowercase letters, digits, '_', and '-' (pattern [a-z0-9_-]+)."
            );
        }
    }

    @Override
    public String id() {
        return this.id;
    }

    @Override
    public ConfigManager manager() {
        return this.manager;
    }

    @Override
    public String translationKey() {
        return this.manager.modId() + ".config." + this.id;
    }

    @Override
    public ConfigContainer withManifest() {
        this.manifestDeclared = true;
        this.customManifestKey = null;
        return this;
    }

    @Override
    public ConfigContainer withManifest(String translationKey) {
        if (translationKey == null || translationKey.isBlank()) {
            throw new IllegalArgumentException("Manifest translation key cannot be null or blank.");
        }
        this.manifestDeclared = true;
        this.customManifestKey = translationKey;
        return this;
    }

    @Override
    public Optional<String> manifestKey() {
        if (!this.manifestDeclared) {
            return Optional.empty();
        }
        if (this.customManifestKey != null) {
            return Optional.of(this.customManifestKey);
        }
        if (MAIN_ID.equals(this.id) && !this.manager.hasSubConfigs()) {
            return Optional.of(this.manager.modId() + ".config.manifest");
        }
        return Optional.of(this.translationKey() + ".manifest");
    }

    @Override
    public Optional<String> legacyManifestKey() {
        if (!this.manifestDeclared) {
            return Optional.empty();
        }
        if (this.customManifestKey != null) {
            return Optional.of(this.customManifestKey);
        }
        if (MAIN_ID.equals(this.id)) {
            return Optional.of(this.manager.modId() + ".config.manifest");
        }
        return Optional.of(this.translationKey() + ".manifest");
    }

    @Override
    public ConfigContainer withIconTexture(Identifier texturePath) {
        if (texturePath == null) {
            throw new IllegalArgumentException("Container icon texture path cannot be null.");
        }
        this.textureOnlyIcon = true;
        this.customIconTexture = texturePath;
        this.customIconId = null;
        this.customIconItem = null;
        return this;
    }

    @Override
    public IIconFallbackStep<ConfigContainer> withIcon(Identifier itemId) {
        if (itemId == null) {
            throw new IllegalArgumentException("Container icon identifier cannot be null.");
        }
        return new IIconFallbackStep<>() {
            @Override
            public ConfigContainer withFallbackTexture(Identifier texturePath) {
                if (texturePath == null) {
                    throw new IllegalArgumentException("Container fallback texture path cannot be null.");
                }
                DefaultConfigContainer.this.textureOnlyIcon = false;
                DefaultConfigContainer.this.customIconId = itemId;
                DefaultConfigContainer.this.customIconItem = null;
                DefaultConfigContainer.this.customIconTexture = texturePath;
                return DefaultConfigContainer.this;
            }

            @Override
            public ConfigContainer withDefaultFallback() {
                DefaultConfigContainer.this.textureOnlyIcon = false;
                DefaultConfigContainer.this.customIconId = itemId;
                DefaultConfigContainer.this.customIconItem = null;
                DefaultConfigContainer.this.customIconTexture = DEFAULT_ICON_TEXTURE;
                return DefaultConfigContainer.this;
            }
        };
    }

    @Override
    public IIconFallbackStep<ConfigContainer> withIcon(ItemLike icon) {
        if (icon == null) {
            throw new IllegalArgumentException("Container icon item cannot be null.");
        }
        return new IIconFallbackStep<>() {
            @Override
            public ConfigContainer withFallbackTexture(Identifier texturePath) {
                if (texturePath == null) {
                    throw new IllegalArgumentException("Container fallback texture path cannot be null.");
                }
                DefaultConfigContainer.this.textureOnlyIcon = false;
                DefaultConfigContainer.this.customIconItem = icon;
                DefaultConfigContainer.this.customIconId = null;
                DefaultConfigContainer.this.customIconTexture = texturePath;
                return DefaultConfigContainer.this;
            }

            @Override
            public ConfigContainer withDefaultFallback() {
                DefaultConfigContainer.this.textureOnlyIcon = false;
                DefaultConfigContainer.this.customIconItem = icon;
                DefaultConfigContainer.this.customIconId = null;
                DefaultConfigContainer.this.customIconTexture = DEFAULT_ICON_TEXTURE;
                return DefaultConfigContainer.this;
            }
        };
    }

    @Override
    public Identifier iconTexture() {
        Identifier tex = this.customIconTexture;
        return (tex != null) ? tex : DEFAULT_ICON_TEXTURE;
    }

    @Override
    public Optional<Identifier> iconItemId() {
        if (this.textureOnlyIcon || this.customIconItem != null) {
            return Optional.empty();
        }
        Identifier id = this.customIconId;
        return Optional.of(id != null ? id : DEFAULT_ICON);
    }

    @Override
    public Optional<ItemLike> iconItem() {
        if (this.textureOnlyIcon) {
            return Optional.empty();
        }
        return Optional.ofNullable(this.customIconItem);
    }

    private String scopeFileName(ConfigScope scope) {
        return switch (scope) {
            case CLIENT -> this.id + "-client.toml";
            case GLOBAL -> this.id + "-global.toml";
            case LEVEL -> this.id + "-level.toml";
        };
    }

    private String legacyScopeFileName(ConfigScope scope) {
        return switch (scope) {
            case CLIENT -> this.manager.modId() + "-client.toml";
            case GLOBAL -> this.manager.modId() + "-global.toml";
            case LEVEL -> this.manager.modId() + "-level.toml";
        };
    }

    private void migrateLegacyFileIfPresent(Path directory, ConfigScope scope) {
        if (!MAIN_ID.equals(this.id) || directory == null) {
            return;
        }
        String legacyName = legacyScopeFileName(scope);
        String targetName = scopeFileName(scope);
        if (legacyName.equals(targetName)) {
            return;
        }
        Path legacyPath = directory.resolve(legacyName);
        Path targetPath = directory.resolve(targetName);
        if (!Files.exists(targetPath) && Files.exists(legacyPath)) {
            try {
                Files.move(legacyPath, targetPath);
                this.manager.logInfo("Migrated legacy 1.x config file '{}' to '{}'.", legacyName, targetName);
            } catch (IOException e) {
                this.manager.logError("Failed to migrate legacy config file '{}' to '{}': {}", legacyName, targetName, e.getMessage());
            }
        }
    }

    @Override
    public void init(Path modConfigDirectory) {
        this.modConfigDirectory = modConfigDirectory;
        try {
            Files.createDirectories(modConfigDirectory);
        } catch (IOException e) {
            this.manager.logError("Failed to create config directory '{}' for container '{}': {}", modConfigDirectory, this.id, e.getMessage());
        }

        migrateLegacyFileIfPresent(modConfigDirectory, ConfigScope.CLIENT);
        migrateLegacyFileIfPresent(modConfigDirectory, ConfigScope.GLOBAL);

        synchronized (this.fileLifecycleLock) {
            initScopeFileIfNeeded(ConfigScope.CLIENT);
            initScopeFileIfNeeded(ConfigScope.GLOBAL);
        }

        loadScope(ConfigScope.CLIENT);
        loadScope(ConfigScope.GLOBAL);
        saveScope(ConfigScope.CLIENT);
        saveScope(ConfigScope.GLOBAL);
    }

    private CommentedFileConfig initScopeFileIfNeeded(ConfigScope scope) {
        if (scope == ConfigScope.LEVEL) {
            return initLevelFileIfNeeded();
        }
        CommentedFileConfig existing = (scope == ConfigScope.CLIENT) ? this.clientConfig : this.globalConfig;
        if (existing != null) {
            return existing;
        }
        Path dir = this.modConfigDirectory;
        if (dir == null) {
            return null;
        }
        Path path = dir.resolve(scopeFileName(scope));
        if (!Files.exists(path) && !hasPropertiesInScope(scope)) {
            return null;
        }
        CommentedFileConfig created = CommentedFileConfig.builder(path).sync().build();
        created.load();
        if (scope == ConfigScope.CLIENT) {
            this.clientConfig = created;
        } else {
            this.globalConfig = created;
        }
        return created;
    }

    private CommentedFileConfig initLevelFileIfNeeded() {
        synchronized (this.levelConfigLock) {
            if (this.levelConfig != null) {
                return this.levelConfig;
            }
            Path dir = this.modServerConfigDirectory;
            if (dir == null) {
                return null;
            }
            Path path = dir.resolve(scopeFileName(ConfigScope.LEVEL));
            if (!Files.exists(path) && !hasPropertiesInScope(ConfigScope.LEVEL)) {
                return null;
            }
            CommentedFileConfig created = CommentedFileConfig.builder(path).sync().build();
            created.load();
            this.levelConfig = created;
            return created;
        }
    }

    @Override
    public void attachServerConfig(Path modServerConfigDirectory) {
        this.modServerConfigDirectory = modServerConfigDirectory;
        try {
            Files.createDirectories(modServerConfigDirectory);
        } catch (IOException e) {
            this.manager.logError("Failed to create server config directory '{}' for container '{}': {}", modServerConfigDirectory, this.id, e.getMessage());
        }

        migrateLegacyFileIfPresent(modServerConfigDirectory, ConfigScope.LEVEL);

        synchronized (this.levelConfigLock) {
            closeLevelConfigInternal();
            initLevelFileIfNeeded();
        }

        loadScope(ConfigScope.LEVEL);
        saveScope(ConfigScope.LEVEL);
    }

    @Override
    public void detachServerConfig() {
        synchronized (this.levelConfigLock) {
            this.modServerConfigDirectory = null;
            closeLevelConfigInternal();
        }
        for (Property<?> property : getAllProperties()) {
            if (property.scope() == ConfigScope.LEVEL) {
                property.onServerDetach();
            }
        }
    }

    private void closeLevelConfigInternal() {
        CommentedFileConfig activeLevelConfig = this.levelConfig;
        if (activeLevelConfig != null) {
            this.levelConfig = null;
            synchronized (activeLevelConfig) {
                try {
                    activeLevelConfig.close();
                } catch (Exception e) {
                    this.manager.logError("Failed to close server configuration for '{}/{}': {}", this.manager.modId(), this.id, e.getMessage());
                }
            }
        }
    }

    private CommentedFileConfig getOrCreateConfigForScope(ConfigScope scope) {
        if (scope == ConfigScope.LEVEL) {
            CommentedFileConfig cfg = this.levelConfig;
            return (cfg != null) ? cfg : initLevelFileIfNeeded();
        }
        CommentedFileConfig cfg = (scope == ConfigScope.CLIENT) ? this.clientConfig : this.globalConfig;
        if (cfg != null) {
            return cfg;
        }
        synchronized (this.fileLifecycleLock) {
            return initScopeFileIfNeeded(scope);
        }
    }

    @Override
    public void loadScope(ConfigScope targetScope) {
        CommentedFileConfig targetFile = getOrCreateConfigForScope(targetScope);
        if (targetFile == null) {
            return;
        }

        synchronized (targetFile) {
            for (Property<?> property : getAllProperties()) {
                if (property.scope() == targetScope) {
                    property.load(targetFile);
                }
            }
        }
    }

    @Override
    public void saveScope(ConfigScope targetScope) {
        if (!hasPropertiesInScope(targetScope)) {
            return;
        }
        CommentedFileConfig targetFile = getOrCreateConfigForScope(targetScope);
        if (targetFile == null) {
            return;
        }

        synchronized (targetFile) {
            for (Property<?> property : getAllProperties()) {
                if (property.scope() == targetScope) {
                    property.save(targetFile);
                }
            }
            targetFile.save();
        }
    }

    @Override
    public void resaveScopeIfInitialized(ConfigScope targetScope) {
        CommentedFileConfig existing = switch (targetScope) {
            case CLIENT -> this.clientConfig;
            case GLOBAL -> this.globalConfig;
            case LEVEL -> this.levelConfig;
        };
        if (existing != null) {
            saveScope(targetScope);
        }
    }

    @Override
    public void load() {
        loadScope(ConfigScope.CLIENT);
        loadScope(ConfigScope.GLOBAL);
        loadScope(ConfigScope.LEVEL);
    }

    @Override
    public void save() {
        saveScope(ConfigScope.CLIENT);
        saveScope(ConfigScope.GLOBAL);
        saveScope(ConfigScope.LEVEL);
    }

    @Override
    public CompletableFuture<Void> saveAll() {
        return CompletableFuture.runAsync(this::save);
    }

    @Override
    public ICategoryStep define(String id) {
        validateId("Category", id);
        return () -> getOrCreateCategory(id);
    }

    private Category getOrCreateCategory(String id) {
        Category existing = this.categories.get(id);
        if (existing != null) {
            return existing;
        }
        synchronized (this.categoryLock) {
            Category category = this.categories.get(id);
            if (category == null) {
                this.manager.logDebug("Registering new category '{}' in container '{}'.", id, this.id);
                category = new DefaultCategory(id, this);
                this.categoriesToGroups.put(category, new CopyOnWriteArrayList<>());
                this.categories.put(id, category);
                this.orderedCategories.add(category);
            }
            return category;
        }
    }

    @Override
    public Group registerGroup(Category category, String id) {
        if (category == null) {
            throw new IllegalArgumentException("Category cannot be null");
        }
        validateId("Group", id);

        List<Group> groups = this.categoriesToGroups.get(category);
        if (groups == null) {
            this.manager.logError("Cannot register group '{}': Category '{}' is not registered to container '{}'.", id, category.id(), this.id);
            throw new IllegalArgumentException("Category " + category.id() + " is not registered to container " + this.id);
        }

        synchronized (groups) {
            for (Group existing : groups) {
                if (existing.id().equals(id)) {
                    return existing;
                }
            }
            this.manager.logDebug("Registering new top-level Group '{}' in Category '{}' (container '{}').", id, category.id(), this.id);
            Group group = new DefaultGroup(category, null, id, this);
            groups.add(group);
            this.groupsToSubGroups.put(group, new CopyOnWriteArrayList<>());
            this.groupsToProperties.put(group, new CopyOnWriteArrayList<>());
            return group;
        }
    }

    @Override
    public Group registerSubGroup(Group parentGroup, String id) {
        if (parentGroup == null) {
            throw new IllegalArgumentException("Parent group cannot be null");
        }
        validateId("Sub-group", id);

        List<Group> subGroups = this.groupsToSubGroups.get(parentGroup);
        List<Property<?>> siblingProperties = this.groupsToProperties.get(parentGroup);
        if (subGroups == null || siblingProperties == null) {
            this.manager.logError("Cannot register sub-group '{}': Parent group '{}' is not registered to container '{}'.", id, parentGroup.groupPath(), this.id);
            throw new IllegalArgumentException("Parent group " + parentGroup.groupPath() + " is not registered to container " + this.id);
        }

        synchronized (parentGroup) {
            for (Property<?> existingProperty : siblingProperties) {
                if (!existingProperty.isMirroredIn(parentGroup) && existingProperty.resourceName().equals(id)) {
                    throw new IllegalArgumentException(
                            "Cannot register sub-group '" + id + "' under group '" + parentGroup.groupPath()
                                    + "': a property with the same identifier already exists in this group."
                    );
                }
            }
            for (Group existingSubGroup : subGroups) {
                if (existingSubGroup.id().equals(id)) {
                    return existingSubGroup;
                }
            }
            this.manager.logDebug("Registering new Sub-Group '{}' under '{}' (container '{}').", id, parentGroup.groupPath(), this.id);
            Group subGroup = new DefaultGroup(parentGroup.category(), parentGroup, id, this);
            subGroups.add(subGroup);
            this.groupsToSubGroups.put(subGroup, new CopyOnWriteArrayList<>());
            this.groupsToProperties.put(subGroup, new CopyOnWriteArrayList<>());
            return subGroup;
        }
    }

    @Override
    public <T> void registerProperty(Property<T> property) {
        if (property == null) {
            this.manager.logError("Cannot register property: property is null.");
            return;
        }
        Property<T> canonical = property.canonicalProperty();
        validateId("Property", canonical.resourceName());

        Group group = canonical.parentGroup();
        List<Property<?>> properties = this.groupsToProperties.get(group);
        List<Group> siblingSubGroups = this.groupsToSubGroups.get(group);
        if (properties == null || siblingSubGroups == null) {
            this.manager.logError("Cannot register property '{}': Parent group is null or not registered to container '{}'.", canonical.getUniqueId(), this.id);
            throw new IllegalArgumentException("Group is not registered to container " + this.id);
        }

        synchronized (group) {
            for (Group existingSubGroup : siblingSubGroups) {
                if (existingSubGroup.id().equals(canonical.resourceName())) {
                    throw new IllegalArgumentException(
                            "Cannot register property '" + canonical.resourceName() + "' in group '" + group.groupPath()
                                    + "': a sub-group with the same identifier already exists in this group."
                    );
                }
            }
            if (!properties.contains(canonical)) {
                this.manager.logDebug("Registering config property: {}", canonical.getUniqueId());
                properties.add(canonical);
                this.propertyIndex.put(canonical.configPath(), canonical);
            }
        }

        CommentedFileConfig targetFile = getOrCreateConfigForScope(canonical.scope());
        if (targetFile != null) {
            synchronized (targetFile) {
                canonical.load(targetFile);
            }
        }
    }

    @Override
    public <T> void registerMirroredProperty(Group group, johnsmith.configoverhauled.api.core.property.MirrorableProperty<T> property) {
        if (group == null) {
            throw new IllegalArgumentException("Target group cannot be null");
        }
        if (property == null) {
            throw new IllegalArgumentException("Mirrorable property cannot be null");
        }
        List<Property<?>> properties = this.groupsToProperties.get(group);
        if (properties == null) {
            this.manager.logError("Cannot mirror property '{}' into group '{}': group is not registered to container '{}'.",
                    property.getUniqueId(), group.groupPath(), this.id);
            throw new IllegalArgumentException("Group " + group.groupPath() + " is not registered to container " + this.id);
        }
        Property<T> canonical = property.canonicalProperty();
        if (group.equals(canonical.parentGroup())) {
            throw new IllegalArgumentException(
                    "Cannot mirror property '" + canonical.getUniqueId() + "' into its own declaring group '" + group.groupPath() + "'."
            );
        }
        synchronized (group) {
            if (!properties.contains(canonical)) {
                this.manager.logDebug("Mirroring property '{}:{}' into '{}:{}/{}'.",
                        canonical.parentGroup().manager().modId(), canonical.getUniqueId(),
                        this.manager.modId(), this.id, group.groupPath());
                properties.add(canonical);
            }
        }
    }

    @Override
    public Property<?> getOrCreateDynamicProperty(
            ConfigDescription description,
            DynamicPropertyTypeRegistry.TypeDefinition<?> typeDefinition,
            Object defaultValue,
            Object min,
            Object max
    ) {
        this.manager.logDebug("Retrieving or creating dynamic property '{}' in container '{}'.", description.property(), this.id);
        Category category = this.define(description.category()).asCategory();

        List<String> segments = description.groupSegments();
        if (segments.isEmpty()) {
            throw new IllegalArgumentException("ConfigDescription group path cannot be empty for property: " + description.property());
        }
        Group group = this.registerGroup(category, segments.get(0));
        for (int i = 1; i < segments.size(); i++) {
            group = this.registerSubGroup(group, segments.get(i));
        }

        List<Property<?>> properties = this.groupsToProperties.get(group);
        synchronized (group) {
            for (Property<?> existing : properties) {
                if (!existing.isMirroredIn(group) && existing.resourceName().equals(description.property())) {
                    return existing;
                }
            }
            PropertyFactory<?> factory = typeDefinition.factory();
            Property<?> dynamicProperty = factory.create(description.property(), group, defaultValue, min, max, typeDefinition.codec());
            this.registerProperty(dynamicProperty);
            return dynamicProperty;
        }
    }

    @Override
    public void remove(Category category) {
        if (category == null) return;
        this.manager.logDebug("Removing category '{}' from container '{}'.", category.id(), this.id);
        synchronized (this.categoryLock) {
            this.categories.remove(category.id());
            this.orderedCategories.remove(category);
        }
        List<Group> groups = this.categoriesToGroups.remove(category);
        if (groups != null && !groups.isEmpty()) {
            for (Group group : List.copyOf(groups)) {
                this.remove(group);
            }
        }
    }

    @Override
    public void remove(Group group) {
        if (group == null) return;
        this.manager.logDebug("Removing group '{}' from container '{}'.", group.groupPath(), this.id);

        if (group.parentGroup().isPresent()) {
            Group parent = group.parentGroup().get();
            List<Group> siblings = this.groupsToSubGroups.get(parent);
            if (siblings != null) {
                siblings.remove(group);
            }
        } else {
            List<Group> topLevelGroups = this.categoriesToGroups.get(group.category());
            if (topLevelGroups != null) {
                topLevelGroups.remove(group);
            }
        }

        List<Group> childSubGroups = this.groupsToSubGroups.remove(group);
        if (childSubGroups != null && !childSubGroups.isEmpty()) {
            for (Group child : List.copyOf(childSubGroups)) {
                this.remove(child);
            }
        }

        List<Property<?>> properties = this.groupsToProperties.remove(group);
        if (properties != null && !properties.isEmpty()) {
            for (Property<?> property : List.copyOf(properties)) {
                if (this.equals(property.container())) {
                    this.propertyIndex.remove(property.configPath(), property);
                }
            }
        }
    }

    @Override
    public void remove(Property<?> property) {
        if (property == null) return;
        Property<?> canonical = property.canonicalProperty();
        this.removeFromGroup(canonical.parentGroup(), canonical);
    }

    @Override
    public void removeFromGroup(Group group, Property<?> property) {
        if (group == null || property == null) return;
        Property<?> canonical = property.canonicalProperty();
        this.manager.logDebug("Removing property '{}' from group '{}'.", canonical.resourceName(), group.groupPath());
        List<Property<?>> properties = this.groupsToProperties.get(group);
        if (properties != null) {
            synchronized (group) {
                properties.remove(canonical);
                if (this.equals(canonical.container())) {
                    this.propertyIndex.remove(canonical.configPath(), canonical);
                }
            }
        } else if (this.equals(canonical.container())) {
            this.propertyIndex.remove(canonical.configPath(), canonical);
        }
    }

    @Override
    public List<Category> getCategories() {
        return List.copyOf(this.orderedCategories);
    }

    @Override
    public List<Group> getGroupsIn(Category category) {
        List<Group> groups = this.categoriesToGroups.get(category);
        return groups == null ? List.of() : List.copyOf(groups);
    }

    @Override
    public List<Group> getSubGroupsIn(Group group) {
        List<Group> subGroups = this.groupsToSubGroups.get(group);
        return subGroups == null ? List.of() : List.copyOf(subGroups);
    }

    @Override
    public List<Property<?>> getPropertiesIn(Group group) {
        List<Property<?>> properties = this.groupsToProperties.get(group);
        return properties == null ? List.of() : List.copyOf(properties);
    }

    @Override
    public List<Property<?>> getAllProperties() {
        List<Property<?>> collected = new ArrayList<>();
        for (Category category : this.orderedCategories) {
            for (Group group : getGroupsIn(category)) {
                collectPropertiesRecursive(group, collected);
            }
        }
        return List.copyOf(collected);
    }

    private void collectPropertiesRecursive(Group group, List<Property<?>> target) {
        for (Property<?> property : getPropertiesIn(group)) {
            if (this.equals(property.container())) {
                target.add(property);
            }
        }
        for (Group subGroup : getSubGroupsIn(group)) {
            collectPropertiesRecursive(subGroup, target);
        }
    }

    @Override
    public Property<?> findProperty(ConfigDescription description) {
        if (description == null) return null;
        String path = description.category() + "." + description.group() + "." + description.property();
        return this.propertyIndex.get(path);
    }

    @Override
    public boolean isEmpty() {
        return this.orderedCategories.isEmpty();
    }

    @Override
    public boolean hasPropertiesInScope(ConfigScope scope) {
        for (Property<?> property : this.propertyIndex.values()) {
            if (property.scope() == scope) {
                return true;
            }
        }
        return false;
    }
}
