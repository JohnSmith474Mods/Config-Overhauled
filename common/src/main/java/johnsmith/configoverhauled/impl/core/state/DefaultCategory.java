package johnsmith.configoverhauled.impl.core.state;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.ConfigContainer;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.core.IIconFallbackStep;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ItemLike;

public final class DefaultCategory implements Category {
    private final String id;
    private final ConfigContainer container;
    private volatile boolean manifestDeclared = false;
    private volatile String customManifestKey = null;
    private volatile boolean textureOnlyIcon = false;
    private volatile Identifier customIconId = null;
    private volatile ItemLike customIconItem = null;
    private volatile Identifier customIconTexture = null;

    public DefaultCategory(String id, ConfigContainer container) {
        this.id = Objects.requireNonNull(id, "Category ID cannot be null");
        this.container = Objects.requireNonNull(container, "ConfigContainer cannot be null");
    }

    @Override
    public String id() {
        return this.id;
    }

    @Override
    public ConfigContainer container() {
        return this.container;
    }

    @Override
    public String translationKey() {
        if (this.container.manager().hasSubConfigs()) {
            return this.container.translationKey() + "." + this.id;
        }
        return legacyTranslationKey();
    }

    @Override
    public String legacyTranslationKey() {
        return this.container.manager().modId() + ".config." + this.id;
    }

    @Override
    public Category withManifest() {
        this.manifestDeclared = true;
        this.customManifestKey = null;
        return this;
    }

    @Override
    public Category withManifest(String translationKey) {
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
        return Optional.of(this.legacyTranslationKey() + ".manifest");
    }

    @Override
    public Category withIconTexture(Identifier texturePath) {
        if (texturePath == null) {
            throw new IllegalArgumentException("Category icon texture path cannot be null.");
        }
        this.textureOnlyIcon = true;
        this.customIconTexture = texturePath;
        this.customIconId = null;
        this.customIconItem = null;
        return this;
    }

    @Override
    public IIconFallbackStep<Category> withIcon(Identifier itemId) {
        if (itemId == null) {
            throw new IllegalArgumentException("Category icon identifier cannot be null.");
        }
        return new IIconFallbackStep<>() {
            @Override
            public Category withFallbackTexture(Identifier texturePath) {
                if (texturePath == null) {
                    throw new IllegalArgumentException("Category fallback texture path cannot be null.");
                }
                DefaultCategory.this.textureOnlyIcon = false;
                DefaultCategory.this.customIconId = itemId;
                DefaultCategory.this.customIconItem = null;
                DefaultCategory.this.customIconTexture = texturePath;
                return DefaultCategory.this;
            }

            @Override
            public Category withDefaultFallback() {
                DefaultCategory.this.textureOnlyIcon = false;
                DefaultCategory.this.customIconId = itemId;
                DefaultCategory.this.customIconItem = null;
                DefaultCategory.this.customIconTexture = DEFAULT_ICON_TEXTURE;
                return DefaultCategory.this;
            }
        };
    }

    @Override
    public IIconFallbackStep<Category> withIcon(ItemLike icon) {
        if (icon == null) {
            throw new IllegalArgumentException("Category icon item cannot be null.");
        }
        return new IIconFallbackStep<>() {
            @Override
            public Category withFallbackTexture(Identifier texturePath) {
                if (texturePath == null) {
                    throw new IllegalArgumentException("Category fallback texture path cannot be null.");
                }
                DefaultCategory.this.textureOnlyIcon = false;
                DefaultCategory.this.customIconItem = icon;
                DefaultCategory.this.customIconId = null;
                DefaultCategory.this.customIconTexture = texturePath;
                return DefaultCategory.this;
            }

            @Override
            public Category withDefaultFallback() {
                DefaultCategory.this.textureOnlyIcon = false;
                DefaultCategory.this.customIconItem = icon;
                DefaultCategory.this.customIconId = null;
                DefaultCategory.this.customIconTexture = DEFAULT_ICON_TEXTURE;
                return DefaultCategory.this;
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

    @Override
    public IGroupStep define(String id) {
        return () -> this.container.registerGroup(this, id);
    }

    @Override
    public List<Group> groups() {
        return this.container.getGroupsIn(this);
    }

    @Override
    public void remove(Group group) {
        this.container.remove(group);
        if (this.isEmpty()) {
            this.container.remove(this);
        }
    }

    @Override
    public boolean isEmpty() {
        return this.container.getGroupsIn(this).isEmpty();
    }

    @Override
    public boolean hasSubGroups() {
        for (Group group : groups()) {
            if (group.hasSubGroups()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DefaultCategory that)) return false;
        return this.id.equals(that.id) && this.container.equals(that.container);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.id, this.container);
    }

    @Override
    public String toString() {
        return "DefaultCategory[id=" + this.id + ", container=" + this.container.id() + "]";
    }
}