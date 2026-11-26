package johnsmith.configoverhauled.api.client.gui;

import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.ConfigContainer;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.core.property.Property;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;
import java.util.Optional;

/**
 * Smart client-side text resolver for Config Overhauled hierarchy labels, descriptions, and enum values.
 * <p>
 * Eliminates raw translation-key leakage by applying structured fallback chains:
 * <ul>
 *     <li><b>Labels:</b> {@code Language.has(canonicalKey)} &rarr; legacy main-container key (when applicable)
 *         &rarr; title-cased identifier ({@code max_health} &rarr; {@code "Max Health"}), then applies
 *         {@link Property#labelStyle()} for properties.</li>
 *     <li><b>Tooltips / Descriptions:</b> {@code Language.has(descriptionKey)} &rarr; legacy description key
 *         &rarr; {@link Property#comment()} &rarr; {@link Optional#empty()} (never renders raw {@code .tooltip} keys).</li>
 *     <li><b>Enum Values:</b> per-property enum key &rarr; mod-scoped enum key &rarr; formatted constant name
 *         ({@code VERY_HIGH} &rarr; {@code "Very High"}).</li>
 * </ul>
 */
public final class ConfigTextResolver {
    private ConfigTextResolver() {}

    /**
     * Resolves a localized label for {@code container}, falling back to a title-cased form of
     * {@link ConfigContainer#id()}.
     */
    public static MutableComponent resolveContainerLabel(ConfigContainer container) {
        String key = container.translationKey();
        if (Language.getInstance().has(key)) {
            return Component.translatable(key);
        }
        return Component.literal(formatIdentifier(container.id()));
    }

    /**
     * Resolves a localized label for {@code category}, falling back from canonical to legacy key
     * (on the implicit {@code "main"} container) and finally to a title-cased form of {@link Category#id()}.
     */
    public static MutableComponent resolveCategoryLabel(Category category) {
        Optional<String> existingKey = findExistingKey(category.container(), category.translationKey(), category.legacyTranslationKey());
        return existingKey
                .map(Component::translatable)
                .orElseGet(() -> Component.literal(formatIdentifier(category.id())));
    }

    /**
     * Resolves a localized label for {@code group}, falling back from canonical to legacy key
     * (on the implicit {@code "main"} container) and finally to a title-cased form of {@link Group#id()}.
     */
    public static MutableComponent resolveGroupLabel(Group group) {
        Optional<String> existingKey = findExistingKey(group.container(), group.translationKey(), group.legacyTranslationKey());
        return existingKey
                .map(Component::translatable)
                .orElseGet(() -> Component.literal(formatIdentifier(group.id())));
    }

    /**
     * Resolves a localized label for {@code property}, falling back to a title-cased form of
     * {@link Property#resourceName()}, and applies {@link Property#labelStyle()} if non-empty.
     */
    public static MutableComponent resolvePropertyLabel(Property<?> property) {
        Optional<String> existingKey = findExistingKey(property.container(), property.translationKey(), property.legacyTranslationKey());
        MutableComponent base = existingKey
                .map(Component::translatable)
                .orElseGet(() -> Component.literal(formatIdentifier(property.resourceName())));
        Style labelStyle = property.labelStyle();
        if (labelStyle != null && !labelStyle.isEmpty()) {
            base.withStyle(existing -> labelStyle.applyTo(existing));
        }
        return base;
    }

    /**
     * Resolves a tooltip / description component for {@code property}:
     * localized {@code .tooltip} key &rarr; legacy {@code .tooltip} key &rarr; {@link Property#comment()} &rarr; empty.
     * Never returns an untranslated raw key string.
     */
    public static Optional<MutableComponent> resolvePropertyDescription(Property<?> property) {
        Optional<String> existingKey = findExistingKey(
                property.container(),
                property.descriptionTranslationKey(),
                property.legacyDescriptionTranslationKey()
        );
        if (existingKey.isPresent()) {
            return Optional.of(Component.translatable(existingKey.get()));
        }
        String comment = property.comment();
        if (comment != null && !comment.isBlank()) {
            return Optional.of(Component.literal(comment.trim()));
        }
        return Optional.empty();
    }

    /**
     * Resolves a localized label for an enum constant belonging to {@code property}:
     * <ol>
     *     <li>Per-property key: {@code <propertyTranslationKey>.<constant_lower>}</li>
     *     <li>Mod-level enum key: {@code <modId>.config.enum.<enum_simple_name_lower>.<constant_lower>}</li>
     *     <li>Formatted fallback: title-cased {@link StringRepresentable#getSerializedName()} or {@link Enum#name()}</li>
     * </ol>
     */
    public static MutableComponent resolveEnumValue(Property<?> property, Enum<?> value) {
        Language language = Language.getInstance();
        String rawName = (value instanceof StringRepresentable representable)
                ? representable.getSerializedName()
                : value.name();
        String lowerConst = rawName.toLowerCase(Locale.ROOT);

        String perPropKey = property.translationKey() + "." + lowerConst;
        if (language.has(perPropKey)) {
            return Component.translatable(perPropKey);
        }
        String legacyPerPropKey = property.legacyTranslationKey() + "." + lowerConst;
        if (!legacyPerPropKey.equals(perPropKey)
                && ConfigContainer.MAIN_ID.equals(property.container().id())
                && language.has(legacyPerPropKey)) {
            return Component.translatable(legacyPerPropKey);
        }

        String modId = property.parentGroup().manager().modId();
        String enumName = value.getDeclaringClass().getSimpleName().toLowerCase(Locale.ROOT);
        String sharedEnumKey = modId + ".config.enum." + enumName + "." + lowerConst;
        if (language.has(sharedEnumKey)) {
            return Component.translatable(sharedEnumKey);
        }

        return Component.literal(formatIdentifier(rawName));
    }

    /**
     * Converts a snake_case, kebab-case, dot-separated, or camelCase identifier into a clean
     * human-readable Title Case label (e.g., {@code "max_health"} &rarr; {@code "Max Health"},
     * {@code "VERY_HIGH"} &rarr; {@code "Very High"}).
     */
    public static String formatIdentifier(String rawId) {
        if (rawId == null || rawId.isBlank()) {
            return "";
        }
        StringBuilder result = new StringBuilder(rawId.length() + 4);
        boolean startOfWord = true;
        char prev = 0;

        for (int i = 0; i < rawId.length(); i++) {
            char c = rawId.charAt(i);
            if (c == '_' || c == '-' || c == '.' || c == '/' || Character.isWhitespace(c)) {
                if (!result.isEmpty() && result.charAt(result.length() - 1) != ' ') {
                    result.append(' ');
                }
                startOfWord = true;
                prev = c;
                continue;
            }

            // Insert word break on camelCase boundary (e.g. maxHealth -> Max Health, HUDScale -> Hud Scale)
            if (!startOfWord && Character.isUpperCase(c)) {
                boolean prevLowerOrDigit = Character.isLowerCase(prev) || Character.isDigit(prev);
                boolean nextLower = (i + 1 < rawId.length()) && Character.isLowerCase(rawId.charAt(i + 1));
                if (prevLowerOrDigit || (Character.isUpperCase(prev) && nextLower)) {
                    if (!result.isEmpty() && result.charAt(result.length() - 1) != ' ') {
                        result.append(' ');
                    }
                    startOfWord = true;
                }
            }

            if (startOfWord) {
                result.append(Character.toTitleCase(c));
                startOfWord = false;
            } else {
                result.append(Character.toLowerCase(c));
            }
            prev = c;
        }

        return result.toString().trim();
    }

    private static Optional<String> findExistingKey(ConfigContainer container, String canonicalKey, String legacyKey) {
        Language language = Language.getInstance();
        if (language.has(canonicalKey)) {
            return Optional.of(canonicalKey);
        }
        if (!canonicalKey.equals(legacyKey)
                && ConfigContainer.MAIN_ID.equals(container.id())
                && language.has(legacyKey)) {
            return Optional.of(legacyKey);
        }
        return Optional.empty();
    }
}
