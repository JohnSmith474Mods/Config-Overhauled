package johnsmith.configoverhauled.api.core.property;

import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.core.ConfigContainer;
import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.Group;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableCommentedConfig;
import com.mojang.serialization.Codec;

import johnsmith.configoverhauled.api.data.ConfigScope;

import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Style;

import java.util.Objects;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Represents a discrete, manageable configuration value within the structural hierarchy.
 * Handles state encapsulation, disk serialization, network synchronization, and lifecycle broadcasting.
 * <p>
 * Implements {@link Supplier} so property handles can be passed directly to dynamic bounds
 * ({@link Group.INumericBuilder#range(Supplier, Supplier)}) and standard Java/Minecraft supplier APIs
 * without allocating {@code prop::get} wrappers.
 *
 * @param <T> The foundational data type managed by this property.
 */
public interface Property<T> extends Supplier<T> {
    /**
     * Retrieves the exact registry identifier of the property.
     *
     * @return The resource string.
     */
    String resourceName();

    /**
     * Retrieves the structural group encapsulating this property.
     *
     * @return The bound Group instance.
     */
    Group parentGroup();

    /**
     * Retrieves the configuration container owning this property.
     *
     * @return The owning {@link ConfigContainer}.
     */
    default ConfigContainer container() {
        return parentGroup().container();
    }

    /**
     * Retrieves the effective baseline state prior to user modifications or disk loads.
     * When a {@link MirrorableProperty} has an active external default override, this returns
     * the overridden default; use {@link #baseDefaultValue()} to inspect the owning mod's
     * original declaration.
     *
     * @return The effective default value.
     */
    T defaultValue();

    /**
     * Retrieves the original baseline default value declared by the owning mod prior to any
     * external default-value override.
     *
     * @return The unoverridden base default value.
     */
    default T baseDefaultValue() {
        return defaultValue();
    }

    /**
     * Retrieves the mod ID currently overriding this property's effective default value, if any.
     *
     * @return An {@link Optional} containing the overriding mod ID, or empty if unoverridden.
     */
    default Optional<String> defaultOverrideOwner() {
        return Optional.empty();
    }

    /**
     * Returns {@code true} if an external mod has overridden this property's effective default value.
     *
     * @return {@code true} when {@link #defaultOverrideOwner()} is present.
     */
    default boolean hasDefaultOverride() {
        return defaultOverrideOwner().isPresent();
    }

    /**
     * Returns the underlying canonical {@link Property} instance, unwrapping any
     * {@link MirrorableProperty} delegate handles.
     *
     * @return The canonical property instance.
     */
    default Property<T> canonicalProperty() {
        return this;
    }

    /**
     * Returns {@code true} if this property is being displayed as a cross-mod mirror inside
     * {@code group} rather than owned by {@code group}.
     *
     * @param group The group displaying this property.
     * @return {@code true} if {@code group} is not this property's owning {@link #parentGroup()}.
     */
    default boolean isMirroredIn(Group group) {
        return group != null && !parentGroup().equals(group);
    }

    /**
     * Retrieves the serialization protocol required to translate the property state to and from external formats.
     *
     * @return The bound Codec instance.
     */
    Codec<T> codec();

    /**
     * Retrieves the operational boundary and synchronization policy governing the property.
     *
     * @return The designated ConfigScope.
     */
    ConfigScope scope();

    /**
     * Retrieves the supplementary text sequence injected during disk serialization.
     *
     * @return The documentation string, or null if unassigned.
     */
    String comment();

    /**
     * Retrieves the optional text {@link Style} applied to this property's resolved GUI label
     * (whether localized via language files or interpolated from {@link #resourceName()}).
     *
     * @return The configured label {@link Style}, defaulting to {@link Style#EMPTY}.
     */
    default Style labelStyle() {
        return Style.EMPTY;
    }

    /**
     * Retrieves an optional {@link PropertyType} token if this property was created via
     * {@link Group.ITypeStep#as(PropertyType, Object)}, enabling collision-free widget lookup
     * in {@link johnsmith.configoverhauled.api.client.gui.registry.WidgetRegistry}.
     *
     * @return The owning {@link PropertyType}, or {@link Optional#empty()} if not bound to a type token.
     */
    default Optional<PropertyType<?, ?>> propertyType() {
        return Optional.empty();
    }

    /**
     * Evaluates whether a candidate value satisfies all structural constraints (such as string max length/regex
     * or list size/uniqueness) and custom {@link Group.IOptionalStep#withValidator} predicates on this property.
     *
     * @param value The candidate value to validate.
     * @return {@link Optional#empty()} if valid, or a human-readable failure message if invalid.
     */
    default Optional<String> validateValue(T value) {
        return value == null ? Optional.of("Value cannot be null") : Optional.empty();
    }

    /**
     * Convenience predicate returning {@code true} when {@link #validateValue(Object)} produces no error.
     *
     * @param value The candidate value to check.
     * @return {@code true} if the value is accepted by this property.
     */
    default boolean isValidValue(T value) {
        return validateValue(value).isEmpty();
    }

    /**
     * Determines if the property was constructed dynamically at runtime rather than via static allocation.
     *
     * @return True if the property was dynamically injected.
     */
    boolean isDynamic();

    /**
     * Retrieves the canonical localization key utilized for client-side GUI title translation.
     *
     * @return The formatted translation key.
     */
    String translationKey();

    /**
     * Retrieves the legacy Option A title localization key ({@code <modId>.config.<category>.<groupPath>.<property>})
     * used for migration fallback on the {@value ConfigContainer#MAIN_ID} container.
     *
     * @return The Option A title translation key.
     */
    String legacyTranslationKey();

    /**
     * Retrieves the canonical extended localization key utilized for client-side GUI tooltip translation.
     *
     * @return The formatted tooltip key.
     */
    String descriptionTranslationKey();

    /**
     * Retrieves the legacy Option A tooltip localization key ({@code <modId>.config.<category>.<groupPath>.<property>.tooltip})
     * used for migration fallback on the {@value ConfigContainer#MAIN_ID} container.
     *
     * @return The Option A tooltip translation key.
     */
    String legacyDescriptionTranslationKey();

    /**
     * Retrieves the TOML key path relative to this property's {@link ConfigContainer}
     * ({@code <category>.<groupPath>.<resourceName>}).
     *
     * @return The container-relative TOML path string.
     */
    String configPath();

    /**
     * Constructs the immutable, globally unique identifier within the mod's {@link ConfigManager},
     * combining the container ID, category, group path, and resource name
     * ({@code <configId>.<category>.<groupPath>.<resourceName>}).
     *
     * @return The immutable hierarchical unique ID string.
     */
    String getUniqueId();

    /**
     * Retrieves the active runtime state.
     *
     * @return The current memory value.
     */
    @Override
    T get();

    /**
     * Mutates the active runtime and disk states, automatically broadcasting the transition to registered listeners.
     *
     * @param newValue The requested state mutation.
     */
    void set(T newValue);

    /**
     * Forces a localized state override originating from an authoritative server command or operator edit.
     *
     * @param tag The serialized NBT payload representing the authoritative state.
     */
    void acceptAuthoritativeUpdate(Tag tag);

    /**
     * Applies an incoming network state sequence to the runtime value and sets the synchronization flag.
     *
     * @param serverValue The deserialized value transmitted by the authoritative server.
     */
    void onSync(T serverValue);

    /**
     * Executes local state teardown. Purges network-assigned runtime values, drops listeners, and detaches dynamic instances.
     */
    void onDisconnect();

    /**
     * Resets server-level state when a world's {@link ConfigScope#LEVEL} configuration is detached
     * so subsequent newly created worlds start cleanly from {@link #defaultValue()}.
     */
    default void onServerDetach() {}

    /**
     * Translates the active runtime value into a network-transmittable NBT payload.
     *
     * @return The serialized Tag sequence.
     */
    Tag encodeValueToNbt();

    /**
     * Mutates the runtime state by parsing an incoming network transmission payload.
     *
     * @param tag The serialized NBT state data.
     */
    void decodeValueFromNbt(Tag tag);

    /**
     * Extracts and applies the corresponding disk definition to the internal state variables.
     *
     * @param config The structural disk model holding the property value.
     */
    void load(UnmodifiableCommentedConfig config);

    /**
     * Injects the localized disk state and documentation string into the designated file format sequence.
     *
     * @param config The target structural disk model.
     */
    void save(CommentedConfig config);

    /**
     * Binds an external listener sequence to the property's lifecycle broadcast collection.
     *
     * @param listener The callback implementation.
     */
    void addListener(Listener listener);

    /**
     * Registers a value-change listener that receives the updated runtime value directly
     * whenever this property changes, returning the registered {@link Listener} handle so it
     * can be detached later via {@link #removeListener(Listener)}.
     *
     * @param listener Callback invoked with the new runtime value.
     * @return The registered {@link Listener} handle.
     */
    default Listener addListener(Consumer<T> listener) {
        Objects.requireNonNull(listener, "Property value listener cannot be null");
        Listener handle = () -> listener.accept(this.get());
        this.addListener(handle);
        return handle;
    }

    /**
     * Registers a transition listener that receives both the previous and updated runtime values
     * whenever this property changes, returning the registered {@link Listener} handle so it
     * can be detached later via {@link #removeListener(Listener)}.
     *
     * @param listener Callback invoked with {@code (oldValue, newValue)}.
     * @return The registered {@link Listener} handle.
     */
    default Listener addListener(BiConsumer<T, T> listener) {
        Objects.requireNonNull(listener, "Property transition listener cannot be null");
        final Object[] lastSeen = new Object[]{this.get()};
        Listener handle = () -> {
            @SuppressWarnings("unchecked")
            T previous = (T) lastSeen[0];
            T current = this.get();
            lastSeen[0] = current;
            listener.accept(previous, current);
        };
        this.addListener(handle);
        return handle;
    }

    /**
     * Detaches an active listener sequence from the property's broadcast collection.
     *
     * @param listener The callback implementation to purge.
     */
    void removeListener(Listener listener);

    /**
     * Defines callback hooks for internal state transitions.
     * Functional interface targeting {@link #onPropertyChanged()} with a default no-op {@link #onPropertyInvalidated()}.
     */
    @FunctionalInterface
    interface Listener {
        /**
         * Triggered when the parent property detaches from the structural hierarchy or severs an authoritative connection.
         */
        default void onPropertyInvalidated() {}

        /**
         * Triggered upon localized disk state modifications or successful authoritative network synchronization.
         */
        void onPropertyChanged();
    }
}