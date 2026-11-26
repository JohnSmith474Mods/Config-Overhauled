package johnsmith.configoverhauled.api.core.property;

import johnsmith.configoverhauled.api.core.Group;

import johnsmith.configoverhauled.api.data.ConfigScope;

/**
 * Extension hook allowing mods to plug custom {@link Property} types and F-Bounded fluent builders
 * directly into {@link Group.ITypeStep#as(PropertyType, Object)} without modifying core interfaces.
 * <p>
 * Example:
 * <pre>{@code
 * public static final PropertyType<Vec3, IVec3Builder> VEC3 = Vec3Builder::new;
 *
 * Property<Vec3> gravity = GROUP.define("gravity")
 *         .asProperty()
 *         .levelSide()
 *         .as(MyTypes.VEC3, new Vec3(0, -9.81, 0))
 *         .withComment("World gravity vector")
 *         .maxMagnitude(50.0)
 *         .register();
 * }</pre>
 *
 * @param <T> The underlying value type managed by the property.
 * @param <B> The specialized F-Bounded builder type returned after type selection.
 */
@FunctionalInterface
public interface PropertyType<T, B extends Group.IOptionalStep<T, B>> {
    /**
     * Instantiates the specialized fluent builder for this property type.
     *
     * @param context      The structural build context (parent group, resource name, and scope).
     * @param defaultValue The default value provided by the caller.
     * @return The specialized builder instance.
     */
    B createBuilder(PropertyBuildContext context, T defaultValue);

    /**
     * Declares whether this property type is permitted in the given {@link ConfigScope}.
     * Override to return {@code false} for scope-restricted custom types (e.g., client-only types)
     * to fail fast with an {@link IllegalArgumentException} during builder construction.
     *
     * @param scope The requested configuration scope.
     * @return {@code true} if the scope is supported (default).
     */
    default boolean supportsScope(ConfigScope scope) {
        return true;
    }
}
