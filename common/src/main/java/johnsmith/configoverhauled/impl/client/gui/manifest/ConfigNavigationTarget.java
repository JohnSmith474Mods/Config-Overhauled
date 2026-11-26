package johnsmith.configoverhauled.impl.client.gui.manifest;

import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.ConfigContainer;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.data.ConfigScope;
import johnsmith.configoverhauled.impl.client.gui.ConfigTranslationHelper;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable navigation destination resolved from a landing page selection or an interactive manifest tag.
 */
public record ConfigNavigationTarget(
        ConfigContainer container,
        @Nullable Category category,
        @Nullable Group group,
        @Nullable Property<?> property
) {
    public ConfigNavigationTarget {
        Objects.requireNonNull(container, "ConfigContainer cannot be null");
    }

    public static ConfigNavigationTarget ofContainer(ConfigContainer container) {
        return new ConfigNavigationTarget(container, null, null, null);
    }

    public static ConfigNavigationTarget ofCategory(Category category) {
        Objects.requireNonNull(category, "Category cannot be null");
        return new ConfigNavigationTarget(category.container(), category, null, null);
    }

    public static ConfigNavigationTarget ofGroup(Group group) {
        Objects.requireNonNull(group, "Group cannot be null");
        return new ConfigNavigationTarget(group.container(), group.category(), group, null);
    }

    public static ConfigNavigationTarget ofProperty(Property<?> property) {
        Objects.requireNonNull(property, "Property cannot be null");
        return ofProperty(property.parentGroup(), property);
    }

    public static ConfigNavigationTarget ofProperty(Group displayGroup, Property<?> property) {
        Objects.requireNonNull(displayGroup, "Group cannot be null");
        Objects.requireNonNull(property, "Property cannot be null");
        return new ConfigNavigationTarget(
                displayGroup.container(),
                displayGroup.category(),
                displayGroup,
                property.canonicalProperty()
        );
    }

    public boolean isAvailable(boolean isIngame) {
        if (this.property != null) {
            return this.property.scope() != ConfigScope.LEVEL || isIngame;
        }
        if (this.group != null) {
            return hasAvailableProperty(this.group, isIngame);
        }
        if (this.category != null) {
            return isCategoryAvailable(this.category, isIngame);
        }
        for (Category cat : this.container.getCategories()) {
            if (isCategoryAvailable(cat, isIngame)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isCategoryAvailable(Category category, boolean isIngame) {
        for (Group group : category.groups()) {
            if (hasAvailableProperty(group, isIngame)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasAvailableProperty(Group group, boolean isIngame) {
        for (Property<?> prop : group.properties()) {
            if (prop.scope() != ConfigScope.LEVEL || isIngame) {
                return true;
            }
        }
        for (Group sub : group.subGroups()) {
            if (hasAvailableProperty(sub, isIngame)) {
                return true;
            }
        }
        return false;
    }

    public Component buildBreadcrumb() {
        MutableComponent out = Component.empty();
        boolean hasPart = false;

        if (!ConfigContainer.MAIN_ID.equals(this.container.id()) || this.category == null) {
            out.append(ConfigTranslationHelper.translateContainer(this.container));
            hasPart = true;
        }
        if (this.category != null) {
            if (hasPart) out.append(Component.literal(" > "));
            out.append(ConfigTranslationHelper.translateCategory(this.category));
            hasPart = true;
        }
        if (this.group != null) {
            List<Group> chain = new ArrayList<>();
            Group cursor = this.group;
            while (cursor != null) {
                chain.add(cursor);
                cursor = cursor.parentGroup().orElse(null);
            }
            Collections.reverse(chain);
            for (Group g : chain) {
                if (hasPart) out.append(Component.literal(" > "));
                out.append(ConfigTranslationHelper.translateGroup(g));
                hasPart = true;
            }
        }
        if (this.property != null) {
            if (hasPart) out.append(Component.literal(" > "));
            out.append(ConfigTranslationHelper.translateProperty(this.property));
        }
        return out;
    }
}
