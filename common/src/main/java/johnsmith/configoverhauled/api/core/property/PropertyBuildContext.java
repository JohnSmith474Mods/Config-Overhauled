package johnsmith.configoverhauled.api.core.property;

import johnsmith.configoverhauled.api.core.ConfigContainer;
import johnsmith.configoverhauled.api.core.Group;

import com.mojang.serialization.Codec;
import johnsmith.configoverhauled.api.data.ConfigScope;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;

/**
 * Immutable context passed to {@link PropertyType#createBuilder(PropertyBuildContext, Object)}
 * when constructing built-in or third-party configuration properties through the fluent builder pipeline.
 */
public final class PropertyBuildContext {
    private final Group parentGroup;
    private final String resourceName;
    private final ConfigScope scope;
    private final @Nullable PropertyType<?, ?> propertyType;

    public PropertyBuildContext(Group parentGroup, String resourceName, ConfigScope scope) {
        this(parentGroup, resourceName, scope, null);
    }

    public PropertyBuildContext(
            Group parentGroup,
            String resourceName,
            ConfigScope scope,
            @Nullable PropertyType<?, ?> propertyType
    ) {
        this.parentGroup = Objects.requireNonNull(parentGroup, "Parent group cannot be null");
        this.resourceName = Objects.requireNonNull(resourceName, "Resource name cannot be null");
        this.scope = Objects.requireNonNull(scope, "ConfigScope cannot be null");
        this.propertyType = propertyType;
    }

    public Group parentGroup() {
        return this.parentGroup;
    }

    public String resourceName() {
        return this.resourceName;
    }

    public ConfigScope scope() {
        return this.scope;
    }

    public Optional<PropertyType<?, ?>> propertyType() {
        return Optional.ofNullable(this.propertyType);
    }

    /**
     * Creates a pre-populated {@link PropertySpec.Builder} bound to this build context's coordinates,
     * scope, and optional {@link PropertyType} identity.
     *
     * @param defaultValue The property's default value.
     * @param codec        The serialization codec for the property value.
     * @param <T>          The property's value type.
     * @return A pre-populated {@link PropertySpec.Builder}.
     */
    public <T> PropertySpec.Builder<T> specBuilder(T defaultValue, Codec<T> codec) {
        return PropertySpec.builder(this.resourceName, this.parentGroup, this.scope, defaultValue, codec)
                .propertyType(this.propertyType);
    }

    /**
     * Binds a newly constructed {@link Property} to the owning {@link ConfigContainer} and returns it.
     *
     * @param property The property instance to register.
     * @param <T>      The property's value type.
     * @param <P>      The concrete property subtype.
     * @return The registered property instance.
     */
    public <T, P extends Property<T>> P register(P property) {
        Objects.requireNonNull(property, "Property cannot be null");
        this.parentGroup.container().registerProperty(property);
        return property;
    }
}
