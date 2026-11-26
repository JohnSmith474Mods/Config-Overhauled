package johnsmith.configoverhauled.impl.client.gui;

import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.ConfigContainer;
import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.client.gui.ConfigTextResolver;
import johnsmith.configoverhauled.impl.platform.Services;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Internal wrapper around {@link ConfigTextResolver} that additionally emits one-time development-mode
 * deprecation warnings when a multi-container mod falls back to legacy Option A keys
 * ({@code <modId>.config.<...>}) for the implicit {@value ConfigContainer#MAIN_ID} container.
 */
public final class ConfigTranslationHelper {
    private static final Set<String> WARNED_LEGACY_KEYS = ConcurrentHashMap.newKeySet();

    private ConfigTranslationHelper() {}

    public static MutableComponent translateContainer(ConfigContainer container) {
        return ConfigTextResolver.resolveContainerLabel(container);
    }

    public static MutableComponent translateCategory(Category category) {
        warnIfUsingLegacyKey(category.container(), category.translationKey(), category.legacyTranslationKey());
        return ConfigTextResolver.resolveCategoryLabel(category);
    }

    public static MutableComponent translateGroup(Group group) {
        warnIfUsingLegacyKey(group.container(), group.translationKey(), group.legacyTranslationKey());
        return ConfigTextResolver.resolveGroupLabel(group);
    }

    public static MutableComponent translateProperty(Property<?> property) {
        warnIfUsingLegacyKey(property.container(), property.translationKey(), property.legacyTranslationKey());
        return ConfigTextResolver.resolvePropertyLabel(property);
    }

    public static String resolvePropertyDescriptionKey(Property<?> property) {
        return resolveKey(
                property.container(),
                property.descriptionTranslationKey(),
                property.legacyDescriptionTranslationKey()
        );
    }

    public static Optional<MutableComponent> resolvePropertyDescription(Property<?> property) {
        warnIfUsingLegacyKey(property.container(), property.descriptionTranslationKey(), property.legacyDescriptionTranslationKey());
        return ConfigTextResolver.resolvePropertyDescription(property);
    }

    public static MutableComponent translatePropertyDescription(Property<?> property) {
        return resolvePropertyDescription(property).orElseGet(Component::empty);
    }

    public static MutableComponent translateEnumValue(Property<?> property, Enum<?> value) {
        return ConfigTextResolver.resolveEnumValue(property, value);
    }

    private static void warnIfUsingLegacyKey(ConfigContainer container, String canonicalKey, String legacyKey) {
        if (canonicalKey.equals(legacyKey)) {
            return;
        }
        Language language = Language.getInstance();
        if (!language.has(canonicalKey) && ConfigContainer.MAIN_ID.equals(container.id()) && language.has(legacyKey)) {
            if (Services.PLATFORM.isDevelopmentEnvironment() && WARNED_LEGACY_KEYS.add(legacyKey)) {
                ConfigManager manager = container.manager();
                manager.logWarn(
                        "[Config Overhauled] Legacy translation key '{}' is deprecated because mod '{}' defines sub-configs. "
                                + "Migrate it to '{}'.",
                        legacyKey, manager.modId(), canonicalKey
                );
            }
        }
    }

    private static String resolveKey(ConfigContainer container, String canonicalKey, String legacyKey) {
        if (canonicalKey.equals(legacyKey)) {
            return canonicalKey;
        }
        Language language = Language.getInstance();
        if (language.has(canonicalKey)) {
            return canonicalKey;
        }
        if (ConfigContainer.MAIN_ID.equals(container.id()) && language.has(legacyKey)) {
            warnIfUsingLegacyKey(container, canonicalKey, legacyKey);
            return legacyKey;
        }
        return canonicalKey;
    }
}
