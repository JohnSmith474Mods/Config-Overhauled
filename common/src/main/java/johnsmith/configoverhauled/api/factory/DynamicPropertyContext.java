package johnsmith.configoverhauled.api.factory;

import com.mojang.serialization.Codec;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.core.property.PropertySpec;
import johnsmith.configoverhauled.api.core.property.PropertyType;
import johnsmith.configoverhauled.api.data.ConfigScope;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * Typed construction context passed to dynamic property factories registered via
 * {@link johnsmith.configoverhauled.api.registry.DynamicPropertyTypeRegistry#register(String, String, Codec, java.util.function.Function)}.
 * <p>
 * Eliminates unchecked {@code Object} casts from the legacy {@link PropertyFactory} signature and
 * provides {@link #specBuilder()} / {@link #toSpec(PropertyType)} helpers for constructing
 * {@link PropertySpec} instances cleanly from the public API.
 *
 * @param resourceName The property identifier within its parent group.
 * @param group        The parent group containing this dynamic property.
 * @param scope        The target configuration scope (typically {@link ConfigScope#LEVEL}).
 * @param defaultValue The typed default value prior to disk loading or network synchronization.
 * @param min          Optional typed lower validation bound, or {@code null} when unbounded.
 * @param max          Optional typed upper validation bound, or {@code null} when unbounded.
 * @param codec        The typed Mojang {@link Codec} used for serialization and synchronization.
 * @param <T>          The underlying property value type.
 */
public record DynamicPropertyContext<T>(
        String resourceName,
        Group group,
        ConfigScope scope,
        T defaultValue,
        @Nullable T min,
        @Nullable T max,
        Codec<T> codec
) {
    public DynamicPropertyContext {
        Objects.requireNonNull(resourceName, "Dynamic property resourceName cannot be null");
        Objects.requireNonNull(group, "Dynamic property group cannot be null");
        Objects.requireNonNull(scope, "Dynamic property scope cannot be null");
        Objects.requireNonNull(defaultValue, "Dynamic property defaultValue cannot be null");
        Objects.requireNonNull(codec, "Dynamic property codec cannot be null");
    }

    /**
     * Creates a pre-populated {@link PropertySpec.Builder} marked as
     * {@link PropertySpec.Builder#dynamic(boolean) dynamic} using this context's coordinates,
     * scope, default value, and codec.
     */
    public PropertySpec.Builder<T> specBuilder() {
        return PropertySpec.builder(this.resourceName, this.group, this.scope, this.defaultValue, this.codec)
                .dynamic(true);
    }

    /**
     * Builds a dynamic {@link PropertySpec} with no static {@link PropertyType} token attached.
     */
    public PropertySpec<T> toSpec() {
        return this.specBuilder().build();
    }

    /**
     * Builds a dynamic {@link PropertySpec} associated with the given {@link PropertyType} token
     * so 3-tier {@link johnsmith.configoverhauled.api.client.gui.registry.WidgetRegistry} lookups
     * resolve the custom widget automatically.
     *
     * @param propertyType Optional property type token, or {@code null}.
     * @return An immutable {@link PropertySpec} ready for {@link johnsmith.configoverhauled.api.core.property.AbstractProperty}.
     */
    public PropertySpec<T> toSpec(@Nullable PropertyType<T, ?> propertyType) {
        return this.specBuilder()
                .propertyType(propertyType)
                .build();
    }
}
