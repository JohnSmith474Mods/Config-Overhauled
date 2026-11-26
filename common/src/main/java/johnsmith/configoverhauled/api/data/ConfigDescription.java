package johnsmith.configoverhauled.api.data;

import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import johnsmith.configoverhauled.api.core.ConfigContainer;

/**
 * Defines the precise hierarchical coordinates required to locate, bind, or dynamically construct a configuration property.
 *
 * @param modId    The target namespace or mod identifier.
 * @param configId The target configuration container identifier (defaults to {@value ConfigContainer#MAIN_ID}).
 * @param category The top-level classification category containing the target group.
 * @param group    The structural group path (dot-delimited for nested sub-groups, e.g., {@code "swords.criticals"}).
 * @param property The exact registry or resource name of the target property.
 */
public record ConfigDescription(
        String modId,
        String configId,
        String category,
        String group,
        String property
) {
    public ConfigDescription {
        if (configId == null || configId.isBlank()) {
            configId = ConfigContainer.MAIN_ID;
        }
    }

    /**
     * Convenience constructor targeting the implicit {@value ConfigContainer#MAIN_ID} configuration container.
     */
    public ConfigDescription(String modId, String category, String group, String property) {
        this(modId, ConfigContainer.MAIN_ID, category, group, property);
    }

    /**
     * Splits the dot-delimited {@link #group()} path into ordered group identifier segments.
     *
     * @return An immutable list of group path segments from top-level group to leaf sub-group.
     */
    public List<String> groupSegments() {
        if (group == null || group.isEmpty()) {
            return List.of();
        }
        return List.of(group.split("\\."));
    }

    /**
     * Standard codec for network transmission and disk serialization of property coordinates.
     * {@code config_id} is optional and defaults to {@value ConfigContainer#MAIN_ID} for backwards compatibility.
     */
    public static final Codec<ConfigDescription> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("mod_id").forGetter(ConfigDescription::modId),
            Codec.STRING.optionalFieldOf("config_id", ConfigContainer.MAIN_ID).forGetter(ConfigDescription::configId),
            Codec.STRING.fieldOf("category").forGetter(ConfigDescription::category),
            Codec.STRING.fieldOf("group").forGetter(ConfigDescription::group),
            Codec.STRING.fieldOf("property").forGetter(ConfigDescription::property)
    ).apply(instance, ConfigDescription::new));
}