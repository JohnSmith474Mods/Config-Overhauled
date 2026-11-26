package johnsmith.configoverhauled.impl.command;

import com.google.gson.JsonObject;

import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.ConfigContainer;
import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.registry.ConfigRegistry;

import net.minecraft.ChatFormatting;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

public class ConfigLangGenCommand extends AbstractDataGenCommand {

    public static Component executeLang(String modId) {
        return executeLang(modId, true);
    }

    public static Component executeLang(String modId, boolean onlyMissingEntries) {
        ConfigManager manager = ConfigRegistry.getManager(modId);
        if (manager == null) {
            return Component.literal("Unrecognized mod ID: " + modId).withStyle(ChatFormatting.RED);
        }

        JsonObject langObject = buildLangObject(manager, onlyMissingEntries);
        if (onlyMissingEntries && langObject.isEmpty()) {
            return Component.literal("No missing localization entries found for " + modId + ".")
                    .withStyle(ChatFormatting.GREEN);
        }

        return executeDatagen(modId, "lang", "Lang file generated: ", ignored -> langObject);
    }

    private static JsonObject buildLangObject(ConfigManager manager, boolean onlyMissingEntries) {
        JsonObject langObject = new JsonObject();
        Language language = Language.getInstance();
        boolean hasSubConfigs = manager.hasSubConfigs();

        manager.introductionKey().ifPresent(key -> addIfNeeded(langObject, key, onlyMissingEntries, language));

        for (ConfigContainer container : manager.getConfigs()) {
            if (container.isEmpty()) continue;

            if (hasSubConfigs) {
                addIfNeeded(langObject, container.translationKey(), onlyMissingEntries, language);
            }
            container.manifestKey().ifPresent(key -> addIfNeeded(langObject, key, onlyMissingEntries, language));

            for (Category category : container.getCategories()) {
                addIfNeeded(langObject, category.translationKey(), onlyMissingEntries, language);
                category.manifestKey().ifPresent(key -> addIfNeeded(langObject, key, onlyMissingEntries, language));

                for (Group group : category.groups()) {
                    collectGroupLang(langObject, group, onlyMissingEntries, language);
                }
            }
        }
        return langObject;
    }

    private static void collectGroupLang(JsonObject langObject, Group group, boolean onlyMissingEntries, Language language) {
        addIfNeeded(langObject, group.translationKey(), onlyMissingEntries, language);

        for (Property<?> property : group.properties()) {
            if (property.isMirroredIn(group)) {
                continue;
            }
            addIfNeeded(langObject, property.translationKey(), onlyMissingEntries, language);
            addIfNeeded(langObject, property.descriptionTranslationKey(), onlyMissingEntries, language);
        }

        for (Group subGroup : group.subGroups()) {
            collectGroupLang(langObject, subGroup, onlyMissingEntries, language);
        }
    }

    private static void addIfNeeded(JsonObject langObject, String key, boolean onlyMissingEntries, Language language) {
        if (!onlyMissingEntries || !language.has(key)) {
            langObject.addProperty(key, "");
        }
    }
}