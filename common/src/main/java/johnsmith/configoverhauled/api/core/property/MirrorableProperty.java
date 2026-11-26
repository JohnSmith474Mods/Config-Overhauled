package johnsmith.configoverhauled.api.core.property;

import johnsmith.configoverhauled.api.core.Group;

import java.util.Optional;

/**
 * Compile-time opted-in {@link Property} handle permitting cross-mod UI mirroring and
 * external default-value overrides.
 * <p>
 * Properties deny mirroring and default overrides by default. Library mods explicitly opt a
 * property in during declaration by calling {@link Group.IOptionalStep#allowMirroring()} prior to
 * {@link Group.IMirrorableStep#register()}:
 * <pre>{@code
 * public static final MirrorableProperty<Integer> PROTECTION_NUMERATOR = GROUP
 *         .define("protection_numerator")
 *         .asProperty()
 *         .levelSide()
 *         .asInteger(1)
 *         .range(1, 20)
 *         .allowMirroring()
 *         .register();
 * }</pre>
 * <p>
 * Dependent mods can then display the property inside their own {@link Group} via
 * {@link Group#mirrorProperty(MirrorableProperty)} or
 * {@link Group#mirrorProperty(MirrorableProperty, Object)}, or request a default-value override
 * directly via {@link #overrideDefault(String, Object)}. The owning mod's
 * {@link johnsmith.configoverhauled.api.core.ConfigContainer} always remains the sole source of
 * truth for disk persistence and network synchronization.
 *
 * @param <T> The foundational data type managed by this property.
 */
public interface MirrorableProperty<T> extends Property<T> {
    /**
     * Retrieves the original baseline default declared by the owning mod prior to any external
     * default-value override.
     *
     * @return The unoverridden base default value.
     */
    @Override
    T baseDefaultValue();

    /**
     * Retrieves the mod ID currently overriding this property's effective default value, if any.
     *
     * @return An {@link Optional} containing the overriding mod ID, or empty if unoverridden.
     */
    @Override
    Optional<String> defaultOverrideOwner();

    /**
     * Requests a default-value override on behalf of {@code requestingModId}.
     * <p>
     * The candidate {@code newDefault} is validated against this property's bounds and custom
     * validators before being accepted. When accepted:
     * <ul>
     *     <li>{@link #defaultValue()} returns {@code newDefault} across disk comments, GUI reset
     *         actions, and tooltips.</li>
     *     <li>If this property has not been loaded from a pre-existing TOML entry on disk
     *         (including fresh config files generated earlier during the same startup), its active
     *         disk and unsynced runtime values are updated to {@code newDefault} and re-saved if
     *         already initialized.</li>
     *     <li>If a pre-existing value was already loaded from disk, that saved value is preserved
     *         so explicit user edits are never overwritten.</li>
     * </ul>
     *
     * @param requestingModId The mod ID requesting the default override.
     * @param newDefault      The new effective default value.
     * @return {@code true} if the override was accepted, or {@code false} if rejected by validation.
     */
    boolean overrideDefault(String requestingModId, T newDefault);
}
