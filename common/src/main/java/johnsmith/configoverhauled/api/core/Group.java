package johnsmith.configoverhauled.api.core;

import johnsmith.configoverhauled.api.core.property.MirrorableProperty;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.core.property.PropertyType;
import johnsmith.configoverhauled.api.core.property.PropertyBuildContext;

import com.mojang.serialization.Codec;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

import johnsmith.configoverhauled.api.data.BoundConflictPolicy;
import johnsmith.configoverhauled.api.data.ConfigScope;
import johnsmith.configoverhauled.api.data.KeyBind;
import johnsmith.configoverhauled.api.data.KeyCategory;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/**
 * Defines a structural subdivision within a {@link Category} or parent {@link Group}.
 * Serves as the primary registration container for configuration properties and nested sub-groups
 * via a fluent builder interface.
 */
public interface Group {
    /**
     * Retrieves the root category bounding this group (and any ancestor groups).
     *
     * @return The owning {@link Category} instance.
     */
    Category category();

    /**
     * Retrieves the immediate parent group if this is a nested sub-group.
     *
     * @return {@link Optional#empty()} for top-level groups, or the enclosing parent {@link Group}.
     */
    Optional<Group> parentGroup();

    /**
     * Retrieves the nesting depth of this group relative to its category.
     * Top-level groups have depth {@code 0}; direct sub-groups have depth {@code 1}, and so on.
     *
     * @return The zero-based nesting depth.
     */
    int depth();

    /**
     * Retrieves the dot-delimited structural path of this group relative to its category
     * (e.g., {@code "general"} for a top-level group or {@code "swords.criticals"} for a nested sub-group).
     *
     * @return The dot-joined group path.
     */
    String groupPath();

    /**
     * Retrieves the structural identifier of this group segment.
     *
     * @return The group segment identifier.
     */
    String id();

    /**
     * Retrieves the configuration container owning this group.
     *
     * @return The parent {@link ConfigContainer} instance.
     */
    default ConfigContainer container() {
        return category().container();
    }

    /**
     * Retrieves the configuration manager authoritative over this group.
     *
     * @return The {@link ConfigManager} instance.
     */
    default ConfigManager manager() {
        return container().manager();
    }

    /**
     * Retrieves the canonical localization key utilized for client-side GUI translation.
     *
     * @return The formatted translation key string.
     */
    String translationKey();

    /**
     * Retrieves the legacy Option A localization key ({@code <modId>.config.<category>.<groupPath>})
     * used for migration fallback on the {@value ConfigContainer#MAIN_ID} container.
     *
     * @return The Option A translation key string.
     */
    String legacyTranslationKey();

    /**
     * Retrieves all direct child sub-groups registered under this group in declaration order.
     *
     * @return An immutable snapshot of direct child sub-groups.
     */
    List<Group> subGroups();

    /**
     * Retrieves all properties directly displayed in this group in declaration order,
     * including both properties owned by this group and external properties mirrored into it
     * via {@link #mirrorProperty(MirrorableProperty)}.
     *
     * @return An immutable snapshot of direct properties (owned and mirrored).
     */
    List<Property<?>> properties();

    /**
     * Retrieves only the properties declared directly by this group (excluding mirrored properties).
     *
     * @return An immutable snapshot of owned properties in declaration order.
     */
    default List<Property<?>> ownedProperties() {
        return this.properties().stream()
                .filter(p -> !p.isMirroredIn(this))
                .toList();
    }

    /**
     * Retrieves only the external properties mirrored into this group via {@link #mirrorProperty(MirrorableProperty)}.
     *
     * @return An immutable snapshot of mirrored properties in declaration order.
     */
    default List<Property<?>> mirroredProperties() {
        return this.properties().stream()
                .filter(p -> p.isMirroredIn(this))
                .toList();
    }

    /**
     * Mirrors an opted-in {@link MirrorableProperty} into this group for display and editing inside
     * this mod's configuration screens without duplicating disk persistence or network synchronization.
     * <p>
     * The owning mod's {@link ConfigContainer} remains the sole source of truth for TOML storage and
     * server-client synchronization.
     *
     * @param property The mirrorable property handle to mirror into this group.
     * @param <T>      The property's data type.
     * @return The mirrored property handle.
     */
    <T> MirrorableProperty<T> mirrorProperty(MirrorableProperty<T> property);

    /**
     * Overrides the effective default value of an opted-in {@link MirrorableProperty} on behalf of
     * this group's owning mod and mirrors it into this group for display and editing.
     * <p>
     * Existing values already loaded from disk are preserved; fresh/unsaved configs automatically
     * adopt {@code overriddenDefault} and GUI reset actions target it.
     *
     * @param property          The mirrorable property handle to override and mirror.
     * @param overriddenDefault The new effective default value requested by this mod.
     * @param <T>               The property's data type.
     * @return The mirrored property handle.
     */
    <T> MirrorableProperty<T> mirrorProperty(MirrorableProperty<T> property, T overriddenDefault);

    /**
     * Severs the structural bond between this group and the specified child sub-group.
     *
     * @param subGroup The target child sub-group to remove.
     */
    void remove(Group subGroup);

    /**
     * Severs the structural bond between this group and the specified property (whether owned or mirrored).
     *
     * @param property The target property to remove.
     */
    void remove(Property<?> property);

    /**
     * Evaluates the active state of this group's registry.
     *
     * @return True if neither properties nor child sub-groups are currently bound to this group.
     */
    boolean isEmpty();

    /**
     * Checks whether this group contains any nested child sub-groups.
     *
     * @return True if one or more child sub-groups exist.
     */
    boolean hasSubGroups();

    /**
     * Initiates the fluent decision sequence to either construct and bind a new property
     * or declare/retrieve a nested sub-group beneath this group.
     *
     * @param resourceName The identifier for the intended property or nested sub-group.
     * @return The decision step selecting between {@link IConfigStep#asProperty()} and {@link IConfigStep#asSubGroup()}.
     */
    IConfigStep define(String resourceName);

    /**
     * Decision step returned by {@link Group#define(String)}.
     * Allows explicit branching into a property definition ({@link #asProperty()}) or a nested sub-group ({@link #asSubGroup()}).
     * <p>
     * For smoother migration from 1.x, this interface temporarily inherits {@link IScopeStep};
     * however, calling scope methods directly without {@link #asProperty()} is deprecated and will be removed in a future release.
     */
    interface IConfigStep extends IScopeStep {
        /**
         * Proceeds into the property builder chain to define a configuration property.
         *
         * @return The scope selection step of the property builder.
         */
        IScopeStep asProperty();

        /**
         * Resolves an existing nested sub-group or creates a new one beneath the enclosing group.
         *
         * @return The bound nested {@link Group} instance.
         */
        Group asSubGroup();

        /**
         * @deprecated Deprecated since 2.0.0: invoke {@link #asProperty()} prior to invoking {@link #withScope(ConfigScope)}
         *             (e.g., {@code define("key").asProperty().withScope(scope)}).
         */
        @Deprecated(since = "2.0.0", forRemoval = true)
        @Override
        ITypeStep withScope(ConfigScope scope);

        /**
         * @deprecated Deprecated since 2.0.0: invoke {@link #asProperty()} prior to invoking {@link #clientSide()}
         *             (e.g., {@code define("key").asProperty().clientSide()}).
         */
        @Deprecated(since = "2.0.0", forRemoval = true)
        @Override
        IClientTypeStep clientSide();

        /**
         * @deprecated Deprecated since 2.0.0: invoke {@link #asProperty()} prior to invoking {@link #levelSide()}
         *             (e.g., {@code define("key").asProperty().levelSide()}).
         */
        @Deprecated(since = "2.0.0", forRemoval = true)
        @Override
        IServerTypeStep levelSide();

        /**
         * @deprecated Deprecated since 2.0.0: invoke {@link #asProperty()} prior to invoking {@link #globalSide()}
         *             (e.g., {@code define("key").asProperty().globalSide()}).
         */
        @Deprecated(since = "2.0.0", forRemoval = true)
        @Override
        IServerTypeStep globalSide();
    }

    /**
     * Phase 1 of the fluent property builder: Determines the network and lifecycle scope of the property.
     */
    interface IScopeStep {
        /**
         * Assigns a generalized scope.
         *
         * @param scope The target ConfigScope.
         * @return The subsequent type resolution step.
         */
        ITypeStep withScope(ConfigScope scope);

        /**
         * Assigns the {@link ConfigScope#CLIENT} scope, exposing the client-scoped type step.
         *
         * @return The client-scoped type resolution step.
         */
        IClientTypeStep clientSide();

        /**
         * Assigns the {@link ConfigScope#LEVEL} scope, exposing the server-scoped type step.
         *
         * @return The server-scoped type resolution step.
         */
        IServerTypeStep levelSide();

        /**
         * Assigns the {@link ConfigScope#GLOBAL} scope, exposing the server-scoped type step.
         *
         * @return The server-scoped type resolution step.
         */
        IServerTypeStep globalSide();
    }

    /**
     * Compile-time scope marker for {@link ConfigScope#CLIENT} property definitions.
     * Inherits all shared types from {@link ITypeStep} and exposes client-only configuration types
     * such as {@link #asKeyBind(KeyBind)}.
     */
    interface IClientTypeStep extends ITypeStep {
        /**
         * Binds the property to a client-side {@link KeyBind} supporting single keyboard keys,
         * mouse buttons, modifier-only keys (Left, Right, or virtual Any), and modifier chords.
         * <p>
         * All keys and mouse buttons are permitted by default; chain exclusion modifiers on the
         * returned {@link IKeyBindBuilder} to restrict allowed inputs.
         *
         * @param defaultValue The baseline key binding (pass {@link KeyBind#UNBOUND} for unbound by default).
         * @return The specialized key binding builder.
         */
        IKeyBindBuilder asKeyBind(KeyBind defaultValue);
    }

    /**
     * Compile-time scope marker for server-authoritative ({@link ConfigScope#GLOBAL} / {@link ConfigScope#LEVEL})
     * property definitions. Inherits all shared types from {@link ITypeStep}.
     */
    interface IServerTypeStep extends ITypeStep {}

    /**
     * Phase 2 of the fluent builder: Determines the fundamental data type and baseline state,
     * transitioning into a specialized F-Bounded builder carrying type-specific modifiers.
     */
    interface ITypeStep {
        /**
         * Binds the property to a boolean state.
         *
         * @param defaultValue The baseline boolean state.
         * @return The specialized boolean builder.
         */
        IBooleanBuilder asBoolean(boolean defaultValue);

        /**
         * Binds the property to an integer value. Chain {@link INumericBuilder#range}, {@link INumericBuilder#min},
         * or {@link INumericBuilder#max} for static or dynamically dependent bounds.
         *
         * @param defaultValue The baseline integer state.
         * @return The specialized numeric builder.
         */
        INumericBuilder<Integer> asInteger(int defaultValue);

        /**
         * Binds the property to a bounded integer value.
         *
         * @param defaultValue The baseline integer state.
         * @param min          The lower validation boundary.
         * @param max          The upper validation boundary.
         * @return The specialized numeric builder.
         * @deprecated Deprecated since 2.0.0: use {@code asInteger(defaultValue).range(min, max)} instead.
         */
        @Deprecated(since = "2.0.0", forRemoval = true)
        INumericBuilder<Integer> asInteger(int defaultValue, int min, int max);

        /**
         * Binds the property to a double value. Chain {@link INumericBuilder#range}, {@link INumericBuilder#min},
         * or {@link INumericBuilder#max} for static or dynamically dependent bounds.
         *
         * @param defaultValue The baseline double state.
         * @return The specialized numeric builder.
         */
        INumericBuilder<Double> asDouble(double defaultValue);

        /**
         * Binds the property to a bounded double value.
         *
         * @param defaultValue The baseline double state.
         * @param min          The lower validation boundary.
         * @param max          The upper validation boundary.
         * @return The specialized numeric builder.
         * @deprecated Deprecated since 2.0.0: use {@code asDouble(defaultValue).range(min, max)} instead.
         */
        @Deprecated(since = "2.0.0", forRemoval = true)
        INumericBuilder<Double> asDouble(double defaultValue, double min, double max);

        /**
         * Binds the property to a float value. Chain {@link INumericBuilder#range}, {@link INumericBuilder#min},
         * or {@link INumericBuilder#max} for static or dynamically dependent bounds.
         *
         * @param defaultValue The baseline float state.
         * @return The specialized numeric builder.
         */
        INumericBuilder<Float> asFloat(float defaultValue);

        /**
         * Binds the property to a bounded float value.
         *
         * @param defaultValue The baseline float state.
         * @param min          The lower validation boundary.
         * @param max          The upper validation boundary.
         * @return The specialized numeric builder.
         * @deprecated Deprecated since 2.0.0: use {@code asFloat(defaultValue).range(min, max)} instead.
         */
        @Deprecated(since = "2.0.0", forRemoval = true)
        INumericBuilder<Float> asFloat(float defaultValue, float min, float max);

        /**
         * Binds the property to a long value. Chain {@link INumericBuilder#range}, {@link INumericBuilder#min},
         * or {@link INumericBuilder#max} for static or dynamically dependent bounds.
         *
         * @param defaultValue The baseline long state.
         * @return The specialized numeric builder.
         */
        INumericBuilder<Long> asLong(long defaultValue);

        /**
         * Binds the property to a bounded long value.
         *
         * @param defaultValue The baseline long state.
         * @param min          The lower validation boundary.
         * @param max          The upper validation boundary.
         * @return The specialized numeric builder.
         * @deprecated Deprecated since 2.0.0: use {@code asLong(defaultValue).range(min, max)} instead.
         */
        @Deprecated(since = "2.0.0", forRemoval = true)
        INumericBuilder<Long> asLong(long defaultValue, long min, long max);

        /**
         * Binds the property to an opaque RGB color integer.
         *
         * @param defaultValue The baseline color state as a 24-bit RGB integer.
         * @return The specialized color builder.
         */
        IColorBuilder asRGBColor(int defaultValue);

        /**
         * Binds the property to a translucent ARGB color integer.
         *
         * @param defaultValue The baseline color state as a 32-bit ARGB integer.
         * @return The specialized color builder.
         */
        IColorBuilder asARGBColor(int defaultValue);

        /**
         * Binds the property to a string literal.
         *
         * @param defaultValue The baseline string state.
         * @return The specialized string builder.
         */
        IStringBuilder asString(String defaultValue);

        /**
         * Binds the property to an enumerated type using Config Overhauled's built-in case-insensitive
         * enum codec (supports {@link net.minecraft.util.StringRepresentable} serialized names and {@link Enum#name()}).
         *
         * @param defaultValue The baseline enumeration state.
         * @param <E>          The enum type.
         * @return The specialized enum builder.
         */
        <E extends Enum<E>> IEnumBuilder<E> asEnum(E defaultValue);

        /**
         * Binds the property to an enumerated type using a custom codec.
         *
         * @param defaultValue The baseline enumeration state.
         * @param codec        The serialization protocol for the enumeration.
         * @param <E>          The enum type.
         * @return The specialized enum builder.
         */
        <E extends Enum<E>> IEnumBuilder<E> asEnum(E defaultValue, Codec<E> codec);

        /**
         * Binds the property to a uniform list of elements.
         *
         * @param defaultValue The baseline list state.
         * @param elementCodec The serialization protocol for individual elements.
         * @param <E>          The element type.
         * @return The specialized list builder.
         */
        <E> IListBuilder<E> asList(List<E> defaultValue, Codec<E> elementCodec);

        /**
         * Binds the property to a structural Block registry reference.
         *
         * @param defaultValue The baseline Block state.
         * @return The specialized registry builder.
         */
        IRegistryBuilder<Block> asBlock(Block defaultValue);

        /**
         * Binds the property to an Item registry reference.
         *
         * @param defaultValue The baseline Item state.
         * @return The specialized registry builder.
         */
        IRegistryBuilder<Item> asItem(Item defaultValue);

        /**
         * Binds the property to a list of Block registry references.
         *
         * @param defaultValue The baseline Block list state.
         * @return The specialized list builder.
         */
        IListBuilder<Block> asBlocks(List<Block> defaultValue);

        /**
         * Binds the property to a list of Item registry references.
         *
         * @param defaultValue The baseline Item list state.
         * @return The specialized list builder.
         */
        IListBuilder<Item> asItems(List<Item> defaultValue);

        /**
         * Open extension hook allowing third-party mods to plug custom {@link PropertyType} builders
         * directly into the fluent pipeline while preserving full compile-time builder typing.
         *
         * @param type         The custom property type factory.
         * @param defaultValue The baseline value for the custom property.
         * @param <T>          The underlying data type.
         * @param <B>          The concrete F-Bounded builder returned by {@code type}.
         * @return The custom builder initialized with the active {@link PropertyBuildContext}.
         * @throws IllegalArgumentException if {@link PropertyType#supportsScope(ConfigScope)} rejects the chosen scope.
         */
        <T, B extends IOptionalStep<T, B>> B as(PropertyType<T, B> type, T defaultValue);
    }

    /**
     * Phase 3 of the fluent builder: Permits assignment of metadata, composable validation,
     * and change listeners while preserving the concrete specialized builder type via F-Bounded Polymorphism.
     *
     * @param <T> The data type managed by the pending property.
     * @param <B> The self-referential builder implementation.
     */
    interface IOptionalStep<T, B extends IOptionalStep<T, B>> {
        /**
         * Appends a descriptive documentation line for disk serialization.
         * <p>
         * Calling {@code withComment} multiple times appends each call as a new line
         * rather than overwriting previous comment lines.
         *
         * @param comment The documentation line (or multi-line string) to append.
         * @return The current builder sequence.
         */
        B withComment(String comment);

        /**
         * Overrides the default localization key trajectory.
         *
         * @param translationKey The specialized translation key.
         * @return The current builder sequence.
         */
        B withTranslationKey(String translationKey);

        /**
         * Applies a text {@link Style} to this property's resolved GUI label (whether localized via
         * language files or interpolated from {@link Property#resourceName()}).
         *
         * @param style The style to merge onto the property label.
         * @return The current builder sequence.
         */
        B withLabelStyle(Style style);

        /**
         * Transforms this property's label {@link Style} fluently (e.g., {@code s -> s.withColor(0x55FFFF).withBold(true)}).
         *
         * @param styleUpdater Style transformation function.
         * @return The current builder sequence.
         */
        B withLabelStyle(UnaryOperator<Style> styleUpdater);

        /**
         * Applies one or more {@link ChatFormatting} codes to this property's resolved GUI label.
         *
         * @param formats Formatting codes (colors, bold, italic, etc.) to apply.
         * @return The current builder sequence.
         */
        B withLabelStyle(ChatFormatting... formats);

        /**
         * Appends a custom validation predicate evaluated whenever a candidate value is parsed, loaded,
         * edited in the GUI, or applied via {@link Property#set(Object)}.
         * Multiple calls compose in declaration order.
         *
         * @param validator Predicate returning {@code true} for valid values.
         * @return The current builder sequence.
         */
        B withValidator(Predicate<T> validator);

        /**
         * Appends a custom validation predicate with a human-readable failure message surfaced in logs and GUIs.
         * Multiple calls compose in declaration order.
         *
         * @param validator      Predicate returning {@code true} for valid values.
         * @param failureMessage Optional failure message displayed when validation fails.
         * @return The current builder sequence.
         */
        B withValidator(Predicate<T> validator, @Nullable String failureMessage);

        /**
         * Attaches a persistent lifecycle listener to the property upon registration.
         * <p>
         * Because {@link Property.Listener} is a zero-argument {@link FunctionalInterface},
         * callers may pass either a lambda/method reference (e.g., {@code () -> refreshCache()})
         * or a full {@link Property.Listener} implementation handling invalidation as well.
         *
         * @param listener The listener to notify when the property changes or invalidates.
         * @return The current builder sequence.
         */
        B onChanged(Property.Listener listener);

        /**
         * Attaches a persistent value-change listener that receives the updated runtime value directly
         * whenever this property is loaded with a changed disk value, committed via GUI/API, or synced.
         * <p>
         * Eliminates the need to reference the {@code static final Property} field inside its own
         * initializer or call {@link Property#get()} inside the callback (e.g., {@code .onChanged(MyCache::apply)}).
         *
         * @param listener Callback invoked with the new runtime value.
         * @return The current builder sequence.
         */
        B onChanged(Consumer<T> listener);

        /**
         * Attaches a persistent transition listener that receives both the previous and updated runtime values
         * whenever this property changes.
         *
         * @param listener Callback invoked with {@code (oldValue, newValue)}.
         * @return The current builder sequence.
         */
        B onChanged(BiConsumer<T, T> listener);

        /**
         * Opts this property in to cross-mod UI mirroring ({@link Group#mirrorProperty(MirrorableProperty)})
         * and external default-value overrides ({@link MirrorableProperty#overrideDefault(String, Object)}).
         * <p>
         * Properties deny mirroring by default. Calling this step narrows the builder's {@link #register()}
         * return type to {@link MirrorableProperty}, enforcing opt-in at compile time.
         *
         * @return The mirrorable terminal builder step.
         */
        IMirrorableStep<T> allowMirroring();

        /**
         * Terminates the builder sequence, allocates the property instance, and binds it to the active ConfigManager.
         *
         * @return The constructed and synchronized Property instance.
         */
        Property<T> register();
    }

    /**
     * Opted-in terminal builder step returned by {@link IOptionalStep#allowMirroring()}.
     * Retains all shared {@link IOptionalStep} modifiers and produces a compile-time {@link MirrorableProperty}
     * handle when {@link #register()} is invoked.
     *
     * @param <T> The data type managed by the pending property.
     */
    interface IMirrorableStep<T> extends IOptionalStep<T, IMirrorableStep<T>> {
        @Override
        default IMirrorableStep<T> allowMirroring() {
            return this;
        }

        /**
         * Terminates the builder sequence, allocates the property instance, binds it to the active ConfigManager,
         * and returns a {@link MirrorableProperty} handle permitting cross-mod mirroring and default overrides.
         *
         * @return The constructed mirrorable property handle.
         */
        @Override
        MirrorableProperty<T> register();
    }

    /**
     * Specialized F-Bounded builder for boolean properties.
     */
    interface IBooleanBuilder extends IOptionalStep<Boolean, IBooleanBuilder> {}

    /**
     * Specialized F-Bounded builder for numeric properties ({@code Integer}, {@code Long}, {@code Float}, {@code Double}).
     * Supports both static numeric bounds and dynamically computed bounds via {@link Supplier} (for example,
     * bounding one property's minimum or maximum relative to another {@link Property#get()}).
     *
     * @param <N> The numeric value type.
     */
    interface INumericBuilder<N extends Number & Comparable<N>> extends IOptionalStep<N, INumericBuilder<N>> {
        /**
         * Sets a static inclusive lower bound.
         *
         * @param min The minimum allowed value.
         * @return This builder.
         */
        INumericBuilder<N> min(N min);

        /**
         * Sets a static inclusive upper bound.
         *
         * @param max The maximum allowed value.
         * @return This builder.
         */
        INumericBuilder<N> max(N max);

        /**
         * Sets static inclusive lower and upper bounds.
         *
         * @param min The minimum allowed value.
         * @param max The maximum allowed value.
         * @return This builder.
         */
        INumericBuilder<N> range(N min, N max);

        /**
         * Sets a dynamically evaluated inclusive lower bound (e.g., referencing another property's live value).
         *
         * @param minSupplier Supplier evaluated live whenever the lower bound is checked or displayed.
         * @return This builder.
         */
        INumericBuilder<N> min(Supplier<N> minSupplier);

        /**
         * Sets a dynamically evaluated inclusive upper bound (e.g., referencing another property's live value).
         *
         * @param maxSupplier Supplier evaluated live whenever the upper bound is checked or displayed.
         * @return This builder.
         */
        INumericBuilder<N> max(Supplier<N> maxSupplier);

        /**
         * Sets dynamically evaluated inclusive lower and upper bounds.
         *
         * @param minSupplier Supplier for the minimum allowed value.
         * @param maxSupplier Supplier for the maximum allowed value.
         * @return This builder.
         */
        INumericBuilder<N> range(Supplier<N> minSupplier, Supplier<N> maxSupplier);

        /**
         * Configures how inverted dynamic bounds ({@code lower > upper}) are resolved at runtime.
         * Defaults to {@link BoundConflictPolicy#PREFER_LOWER}.
         *
         * @param policy The conflict resolution policy to apply when dynamic bounds overlap.
         * @return This builder.
         */
        INumericBuilder<N> onBoundConflict(BoundConflictPolicy policy);

        /**
         * Declares the preferred increment/decrement step size for numeric controls and future slider UX.
         *
         * @param step The positive step size.
         * @return This builder.
         */
        INumericBuilder<N> step(N step);

        /**
         * Marks this numeric property as preferring slider presentation in client UIs (dedicated slider UX ships in 2.2.0).
         *
         * @return This builder.
         */
        INumericBuilder<N> asSlider();
    }

    /**
     * Specialized F-Bounded builder for RGB and ARGB color properties.
     */
    interface IColorBuilder extends IOptionalStep<Integer, IColorBuilder> {}

    /**
     * Specialized F-Bounded builder for string properties with built-in length and regex constraints.
     */
    interface IStringBuilder extends IOptionalStep<String, IStringBuilder> {
        /**
         * Enforces a maximum allowed character length.
         *
         * @param maxLength Positive maximum character count.
         * @return This builder.
         */
        IStringBuilder maxLength(int maxLength);

        /**
         * Enforces that values match the supplied regular expression.
         *
         * @param regex Regular expression string compiled via {@link Pattern#compile(String)}.
         * @return This builder.
         */
        IStringBuilder pattern(String regex);

        /**
         * Enforces that values match the supplied regular expression, displaying a custom failure message on mismatch.
         *
         * @param regex          Regular expression string compiled via {@link Pattern#compile(String)}.
         * @param failureMessage Optional custom failure message shown on mismatch.
         * @return This builder.
         */
        IStringBuilder pattern(String regex, @Nullable String failureMessage);

        /**
         * Enforces that values match the supplied precompiled {@link Pattern}.
         *
         * @param pattern Precompiled regular expression pattern.
         * @return This builder.
         */
        IStringBuilder pattern(Pattern pattern);

        /**
         * Enforces that values match the supplied precompiled {@link Pattern}, displaying a custom failure message on mismatch.
         *
         * @param pattern        Precompiled regular expression pattern.
         * @param failureMessage Optional custom failure message shown on mismatch.
         * @return This builder.
         */
        IStringBuilder pattern(Pattern pattern, @Nullable String failureMessage);
    }

    /**
     * Specialized F-Bounded builder for enumerated properties.
     *
     * @param <E> The enum type.
     */
    interface IEnumBuilder<E extends Enum<E>> extends IOptionalStep<E, IEnumBuilder<E>> {}

    /**
     * Specialized F-Bounded builder for list properties with size and uniqueness constraints.
     *
     * @param <E> The list element type.
     */
    interface IListBuilder<E> extends IOptionalStep<List<E>, IListBuilder<E>> {
        /**
         * Enforces a minimum number of elements in the list.
         *
         * @param minSize Non-negative minimum element count.
         * @return This builder.
         */
        IListBuilder<E> minSize(int minSize);

        /**
         * Enforces a maximum number of elements in the list.
         *
         * @param maxSize Non-negative maximum element count.
         * @return This builder.
         */
        IListBuilder<E> maxSize(int maxSize);

        /**
         * Enforces inclusive minimum and maximum element counts on the list.
         *
         * @param minSize Non-negative minimum element count.
         * @param maxSize Maximum element count (must be >= {@code minSize}).
         * @return This builder.
         */
        IListBuilder<E> sizeRange(int minSize, int maxSize);

        /**
         * Enforces that all elements in the list are distinct (no duplicates allowed).
         *
         * @return This builder.
         */
        IListBuilder<E> unique();
    }

    /**
     * Specialized F-Bounded builder for single-value registry properties ({@link Block}, {@link Item}, etc.).
     *
     * @param <R> The registry entry type.
     */
    interface IRegistryBuilder<R> extends IOptionalStep<R, IRegistryBuilder<R>> {}

    /**
     * Specialized F-Bounded builder for client-side {@link KeyBind} properties.
     * <p>
     * By default, all keyboard keys, modifier keys (Left, Right, and Any), mouse buttons,
     * modifier chords, and the {@link KeyBind#UNBOUND} state are allowed. Chain the opt-out
     * exclusion methods below to restrict permitted inputs.
     */
    interface IKeyBindBuilder extends IOptionalStep<KeyBind, IKeyBindBuilder> {
        /**
         * Disallows any key or mouse button matching one or more {@link KeyCategory} classes.
         *
         * @param categories The categories to exclude.
         * @return This builder.
         */
        IKeyBindBuilder excludeCategory(KeyCategory... categories);

        /**
         * Disallows any key or mouse button matching any of the supplied {@link KeyCategory} classes.
         *
         * @param categories Collection of categories to exclude.
         * @return This builder.
         */
        IKeyBindBuilder excludeCategories(Collection<KeyCategory> categories);

        /**
         * Disallows specific individual key or mouse button codes (e.g., {@link johnsmith.configoverhauled.api.data.KeyCodes#ESCAPE},
         * {@link johnsmith.configoverhauled.api.data.KeyCodes#MOUSE_LEFT}).
         *
         * @param keyCodes Canonical {@link johnsmith.configoverhauled.api.data.KeyCodes} identifiers or aliases to exclude.
         * @return This builder.
         */
        IKeyBindBuilder excludeKey(String... keyCodes);

        /**
         * Disallows every key or mouse button code in {@code keyCodes}.
         *
         * @param keyCodes Collection of canonical {@link johnsmith.configoverhauled.api.data.KeyCodes} identifiers or aliases to exclude.
         * @return This builder.
         */
        IKeyBindBuilder excludeKeys(Collection<String> keyCodes);

        /**
         * Disallows modifier chord flags ({@code Ctrl}, {@code Shift}, {@code Alt}, {@code Super}),
         * restricting this binding to a single primary key or mouse button.
         *
         * @return This builder.
         */
        IKeyBindBuilder disallowModifiers();

        /**
         * Convenience alias for {@link #disallowModifiers()}, restricting this binding to a single key
         * without modifier chords.
         *
         * @return This builder.
         */
        default IKeyBindBuilder singleKeyOnly() {
            return this.disallowModifiers();
        }

        /**
         * Convenience alias for {@code excludeCategory(KeyCategory.MODIFIER_KEYS)}, preventing
         * modifier keys from being bound as the primary key while still permitting modifier chords
         * such as {@code Ctrl + Z}.
         *
         * @return This builder.
         */
        default IKeyBindBuilder disallowModifierOnly() {
            return this.excludeCategory(KeyCategory.MODIFIER_KEYS);
        }

        /**
         * Convenience alias for {@code excludeCategory(KeyCategory.MOUSE)}, preventing mouse buttons
         * from being bound.
         *
         * @return This builder.
         */
        default IKeyBindBuilder disallowMouse() {
            return this.excludeCategory(KeyCategory.MOUSE);
        }

        /**
         * Disallows {@link KeyBind#UNBOUND}, requiring a key or mouse button to always remain bound.
         *
         * @return This builder.
         */
        IKeyBindBuilder requireBound();
    }

    /**
     * Resolves the generic self-referential boundary of IOptionalStep.
     * Serves as a general concrete return type when no specialized builder interface is required.
     *
     * @param <T> The data type managed by the pending property.
     */
    interface IPropertyBuilder<T> extends IOptionalStep<T, IPropertyBuilder<T>> {}
}