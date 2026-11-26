package johnsmith.configoverhauled.impl.core.state;

import com.mojang.serialization.Codec;
import johnsmith.configoverhauled.api.core.property.AbstractPropertyBuilder;
import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.ConfigContainer;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.core.property.PropertyBuildContext;
import johnsmith.configoverhauled.api.core.property.PropertySpec;
import johnsmith.configoverhauled.api.core.property.PropertyType;
import johnsmith.configoverhauled.api.data.BoundConflictPolicy;
import johnsmith.configoverhauled.api.data.Color;
import johnsmith.configoverhauled.api.data.ConfigScope;
import johnsmith.configoverhauled.api.data.KeyBind;
import johnsmith.configoverhauled.api.data.KeyCategory;
import johnsmith.configoverhauled.api.data.KeyCodes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Pattern;

public final class DefaultGroup implements Group {
    private final Category category;
    private final Group parentGroup;
    private final String id;
    private final ConfigContainer container;
    private final int depth;
    private final String groupPath;

    public DefaultGroup(Category category, Group parentGroup, String id, ConfigContainer container) {
        this.category = Objects.requireNonNull(category, "Category cannot be null");
        this.parentGroup = parentGroup;
        this.id = Objects.requireNonNull(id, "Group ID cannot be null");
        this.container = Objects.requireNonNull(container, "ConfigContainer cannot be null");
        this.depth = (parentGroup == null) ? 0 : parentGroup.depth() + 1;
        this.groupPath = (parentGroup == null) ? id : parentGroup.groupPath() + "." + id;
    }

    @Override
    public Category category() {
        return this.category;
    }

    @Override
    public Optional<Group> parentGroup() {
        return Optional.ofNullable(this.parentGroup);
    }

    @Override
    public int depth() {
        return this.depth;
    }

    @Override
    public String groupPath() {
        return this.groupPath;
    }

    @Override
    public String id() {
        return this.id;
    }

    @Override
    public ConfigContainer container() {
        return this.container;
    }

    @Override
    public String translationKey() {
        if (this.parentGroup != null) {
            return this.parentGroup.translationKey() + "." + this.id;
        }
        return this.category.translationKey() + "." + this.id;
    }

    @Override
    public String legacyTranslationKey() {
        return this.category.legacyTranslationKey() + "." + this.groupPath;
    }

    @Override
    public List<Group> subGroups() {
        return this.container.getSubGroupsIn(this);
    }

    @Override
    public List<Property<?>> properties() {
        return this.container.getPropertiesIn(this);
    }

    @Override
    public <T> johnsmith.configoverhauled.api.core.property.MirrorableProperty<T> mirrorProperty(
            johnsmith.configoverhauled.api.core.property.MirrorableProperty<T> property
    ) {
        Objects.requireNonNull(property, "Mirrorable property cannot be null");
        this.container.registerMirroredProperty(this, property);
        return property;
    }

    @Override
    public <T> johnsmith.configoverhauled.api.core.property.MirrorableProperty<T> mirrorProperty(
            johnsmith.configoverhauled.api.core.property.MirrorableProperty<T> property,
            T overriddenDefault
    ) {
        Objects.requireNonNull(property, "Mirrorable property cannot be null");
        property.overrideDefault(this.manager().modId(), overriddenDefault);
        return this.mirrorProperty(property);
    }

    @Override
    public void remove(Group subGroup) {
        this.container.remove(subGroup);
        cascadeCleanupIfEmpty();
    }

    @Override
    public void remove(Property<?> property) {
        this.container.removeFromGroup(this, property);
        cascadeCleanupIfEmpty();
    }

    private void cascadeCleanupIfEmpty() {
        if (!this.isEmpty()) {
            return;
        }
        if (this.parentGroup != null) {
            this.parentGroup.remove(this);
        } else {
            this.category.remove(this);
        }
    }

    @Override
    public boolean isEmpty() {
        return this.container.getPropertiesIn(this).isEmpty()
                && this.container.getSubGroupsIn(this).isEmpty();
    }

    @Override
    public boolean hasSubGroups() {
        return !this.container.getSubGroupsIn(this).isEmpty();
    }

    @Override
    public IConfigStep define(String resourceName) {
        return new ConfigStepImpl(this, resourceName);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DefaultGroup that)) return false;
        return this.container.id().equals(that.container.id())
                && this.category.id().equals(that.category.id())
                && this.groupPath.equals(that.groupPath)
                && this.container.manager().modId().equals(that.container.manager().modId());
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.container.manager().modId(), this.container.id(), this.category.id(), this.groupPath);
    }

    @SuppressWarnings("removal")
    private static final class ConfigStepImpl implements IConfigStep {
        private final DefaultGroup group;
        private final String resourceName;

        private ConfigStepImpl(DefaultGroup group, String resourceName) {
            this.group = group;
            this.resourceName = resourceName;
        }

        @Override
        public IScopeStep asProperty() {
            return new BuilderPipeline(this.group, this.resourceName);
        }

        @Override
        public Group asSubGroup() {
            return this.group.container().registerSubGroup(this.group, this.resourceName);
        }

        @Deprecated(since = "2.0.0", forRemoval = true)
        @Override
        public ITypeStep withScope(ConfigScope scope) {
            warnDeprecatedScopeCall("withScope");
            return asProperty().withScope(scope);
        }

        @Deprecated(since = "2.0.0", forRemoval = true)
        @Override
        public IClientTypeStep clientSide() {
            warnDeprecatedScopeCall("clientSide");
            return asProperty().clientSide();
        }

        @Deprecated(since = "2.0.0", forRemoval = true)
        @Override
        public IServerTypeStep levelSide() {
            warnDeprecatedScopeCall("levelSide");
            return asProperty().levelSide();
        }

        @Deprecated(since = "2.0.0", forRemoval = true)
        @Override
        public IServerTypeStep globalSide() {
            warnDeprecatedScopeCall("globalSide");
            return asProperty().globalSide();
        }

        private void warnDeprecatedScopeCall(String methodName) {
            if (johnsmith.configoverhauled.impl.platform.Services.PLATFORM.isDevelopmentEnvironment()) {
                this.group.manager().logWarn(
                        "[Config Overhauled] '{}()' on Group.IConfigStep is deprecated since 2.0.0; "
                                + "invoke 'asProperty()' prior to invoking '{}()' (e.g., define(\"{}\").asProperty().{}()).",
                        methodName, methodName, this.resourceName, methodName
                );
            }
        }
    }

    @SuppressWarnings("removal")
    private static final class BuilderPipeline implements IScopeStep, IClientTypeStep, IServerTypeStep {
        private final DefaultGroup group;
        private final String resourceName;
        private ConfigScope scope;

        private BuilderPipeline(DefaultGroup group, String resourceName) {
            this.group = group;
            this.resourceName = resourceName;
        }

        private PropertyBuildContext buildContext() {
            return new PropertyBuildContext(this.group, this.resourceName, this.scope);
        }

        @Override
        public ITypeStep withScope(ConfigScope scope) {
            this.scope = Objects.requireNonNull(scope, "ConfigScope cannot be null");
            return this;
        }

        @Override
        public IClientTypeStep clientSide() {
            this.scope = ConfigScope.CLIENT;
            return this;
        }

        @Override
        public IServerTypeStep levelSide() {
            this.scope = ConfigScope.LEVEL;
            return this;
        }

        @Override
        public IServerTypeStep globalSide() {
            this.scope = ConfigScope.GLOBAL;
            return this;
        }

        @Override
        public IBooleanBuilder asBoolean(boolean defaultValue) {
            return new BooleanBuilderImpl(buildContext(), defaultValue);
        }

        @Override
        public INumericBuilder<Integer> asInteger(int defaultValue) {
            return new NumericBuilderImpl<>(
                    buildContext(),
                    defaultValue,
                    Codec.INT,
                    Integer.MIN_VALUE,
                    Integer.MAX_VALUE,
                    DefaultProperty.Integer::new
            );
        }

        @Deprecated(since = "2.0.0", forRemoval = true)
        @Override
        public INumericBuilder<Integer> asInteger(int defaultValue, int min, int max) {
            return asInteger(defaultValue).range(min, max);
        }

        @Override
        public INumericBuilder<Double> asDouble(double defaultValue) {
            return new NumericBuilderImpl<>(
                    buildContext(),
                    defaultValue,
                    Codec.DOUBLE,
                    -Double.MAX_VALUE,
                    Double.MAX_VALUE,
                    DefaultProperty.Double::new
            );
        }

        @Deprecated(since = "2.0.0", forRemoval = true)
        @Override
        public INumericBuilder<Double> asDouble(double defaultValue, double min, double max) {
            return asDouble(defaultValue).range(min, max);
        }

        @Override
        public INumericBuilder<Float> asFloat(float defaultValue) {
            return new NumericBuilderImpl<>(
                    buildContext(),
                    defaultValue,
                    Codec.FLOAT,
                    -Float.MAX_VALUE,
                    Float.MAX_VALUE,
                    DefaultProperty.Float::new
            );
        }

        @Deprecated(since = "2.0.0", forRemoval = true)
        @Override
        public INumericBuilder<Float> asFloat(float defaultValue, float min, float max) {
            return asFloat(defaultValue).range(min, max);
        }

        @Override
        public INumericBuilder<Long> asLong(long defaultValue) {
            return new NumericBuilderImpl<>(
                    buildContext(),
                    defaultValue,
                    Codec.LONG,
                    Long.MIN_VALUE,
                    Long.MAX_VALUE,
                    DefaultProperty.Long::new
            );
        }

        @Deprecated(since = "2.0.0", forRemoval = true)
        @Override
        public INumericBuilder<Long> asLong(long defaultValue, long min, long max) {
            return asLong(defaultValue).range(min, max);
        }

        @Override
        public IColorBuilder asRGBColor(int defaultValue) {
            return new ColorBuilderImpl(buildContext(), defaultValue, Color.RGB_CODEC, DefaultProperty.RGBColor::new);
        }

        @Override
        public IColorBuilder asARGBColor(int defaultValue) {
            return new ColorBuilderImpl(buildContext(), defaultValue, Color.ARGB_CODEC, DefaultProperty.ARGBColor::new);
        }

        @Override
        public IStringBuilder asString(String defaultValue) {
            return new StringBuilderImpl(buildContext(), defaultValue);
        }

        @Override
        public <E extends Enum<E>> IEnumBuilder<E> asEnum(E defaultValue) {
            return new EnumBuilderImpl<>(buildContext(), defaultValue, DefaultProperty.Enum.createDefaultCodec(defaultValue));
        }

        @Override
        public <E extends Enum<E>> IEnumBuilder<E> asEnum(E defaultValue, Codec<E> codec) {
            return new EnumBuilderImpl<>(buildContext(), defaultValue, codec);
        }

        @Override
        public <E> IListBuilder<E> asList(List<E> defaultValue, Codec<E> elementCodec) {
            return new ListBuilderImpl<>(
                    buildContext(),
                    defaultValue,
                    elementCodec,
                    (spec, minSize, maxSize, unique) -> new DefaultProperty.List<>(spec, elementCodec, minSize, maxSize, unique)
            );
        }

        @Override
        public IRegistryBuilder<Block> asBlock(Block defaultValue) {
            return new RegistryBuilderImpl<>(buildContext(), defaultValue, BuiltInRegistries.BLOCK.byNameCodec(), DefaultProperty.Block::new);
        }

        @Override
        public IRegistryBuilder<Item> asItem(Item defaultValue) {
            return new RegistryBuilderImpl<>(buildContext(), defaultValue, BuiltInRegistries.ITEM.byNameCodec(), DefaultProperty.Item::new);
        }

        @Override
        public IListBuilder<Block> asBlocks(List<Block> defaultValue) {
            return new ListBuilderImpl<>(
                    buildContext(),
                    defaultValue,
                    BuiltInRegistries.BLOCK.byNameCodec(),
                    DefaultProperty.Blocks::new
            );
        }

        @Override
        public IListBuilder<Item> asItems(List<Item> defaultValue) {
            return new ListBuilderImpl<>(
                    buildContext(),
                    defaultValue,
                    BuiltInRegistries.ITEM.byNameCodec(),
                    DefaultProperty.Items::new
            );
        }

        @Override
        public IKeyBindBuilder asKeyBind(KeyBind defaultValue) {
            return new KeyBindBuilderImpl(buildContext(), defaultValue);
        }

        @Override
        public <T, B extends IOptionalStep<T, B>> B as(PropertyType<T, B> type, T defaultValue) {
            Objects.requireNonNull(type, "PropertyType cannot be null");
            if (!type.supportsScope(this.scope)) {
                throw new IllegalArgumentException(
                        "PropertyType '" + type.getClass().getName() + "' does not support ConfigScope." + this.scope
                                + " for property '" + this.resourceName + "'"
                );
            }
            return type.createBuilder(new PropertyBuildContext(this.group, this.resourceName, this.scope, type), defaultValue);
        }
    }

    @FunctionalInterface
    private interface NumericFactory<N extends Number & Comparable<N>> {
        DefaultProperty.Bounded<N> create(
                PropertySpec<N> spec,
                Supplier<N> lowerBoundSupplier,
                Supplier<N> upperBoundSupplier,
                boolean dynamicLower,
                boolean dynamicUpper,
                BoundConflictPolicy conflictPolicy,
                @Nullable N step,
                boolean preferSlider
        );
    }

    @FunctionalInterface
    private interface ListFactory<E> {
        DefaultProperty.List<E> create(
                PropertySpec<List<E>> spec,
                int minSize,
                int maxSize,
                boolean unique
        );
    }

    private static final class BooleanBuilderImpl extends AbstractPropertyBuilder<Boolean, IBooleanBuilder> implements IBooleanBuilder {
        private BooleanBuilderImpl(PropertyBuildContext context, Boolean defaultValue) {
            super(context, defaultValue);
        }

        @Override
        protected IBooleanBuilder self() {
            return this;
        }

        @Override
        protected Codec<Boolean> resolveCodec() {
            return Codec.BOOL;
        }

        @Override
        protected Property<Boolean> buildProperty(PropertySpec<Boolean> spec) {
            return new DefaultProperty.Boolean(spec);
        }
    }

    private static final class NumericBuilderImpl<N extends Number & Comparable<N>>
            extends AbstractPropertyBuilder<N, INumericBuilder<N>>
            implements INumericBuilder<N> {
        private final Codec<N> codec;
        private final NumericFactory<N> factory;
        private Supplier<N> lowerBoundSupplier;
        private Supplier<N> upperBoundSupplier;
        private @Nullable N staticLowerBound;
        private @Nullable N staticUpperBound;
        private boolean dynamicLower = false;
        private boolean dynamicUpper = false;
        private BoundConflictPolicy conflictPolicy = BoundConflictPolicy.PREFER_LOWER;
        private @Nullable N step = null;
        private boolean preferSlider = false;

        private NumericBuilderImpl(
                PropertyBuildContext context,
                N defaultValue,
                Codec<N> codec,
                N defaultMin,
                N defaultMax,
                NumericFactory<N> factory
        ) {
            super(context, defaultValue);
            this.codec = codec;
            this.factory = factory;
            this.staticLowerBound = defaultMin;
            this.staticUpperBound = defaultMax;
            this.lowerBoundSupplier = () -> defaultMin;
            this.upperBoundSupplier = () -> defaultMax;
        }

        @Override
        protected INumericBuilder<N> self() {
            return this;
        }

        @Override
        protected Codec<N> resolveCodec() {
            return this.codec;
        }

        @Override
        public INumericBuilder<N> min(N min) {
            Objects.requireNonNull(min, "Minimum bound cannot be null");
            this.staticLowerBound = min;
            this.lowerBoundSupplier = () -> min;
            this.dynamicLower = false;
            return this;
        }

        @Override
        public INumericBuilder<N> max(N max) {
            Objects.requireNonNull(max, "Maximum bound cannot be null");
            this.staticUpperBound = max;
            this.upperBoundSupplier = () -> max;
            this.dynamicUpper = false;
            return this;
        }

        @Override
        public INumericBuilder<N> range(N min, N max) {
            Objects.requireNonNull(min, "Minimum bound cannot be null");
            Objects.requireNonNull(max, "Maximum bound cannot be null");
            if (min.compareTo(max) > 0) {
                throw new IllegalArgumentException("Minimum bound (" + min + ") cannot exceed maximum bound (" + max + ")");
            }
            this.staticLowerBound = min;
            this.staticUpperBound = max;
            this.lowerBoundSupplier = () -> min;
            this.upperBoundSupplier = () -> max;
            this.dynamicLower = false;
            this.dynamicUpper = false;
            return this;
        }

        @Override
        public INumericBuilder<N> min(Supplier<N> minSupplier) {
            Objects.requireNonNull(minSupplier, "Minimum bound supplier cannot be null");
            this.staticLowerBound = null;
            this.lowerBoundSupplier = minSupplier;
            this.dynamicLower = true;
            return this;
        }

        @Override
        public INumericBuilder<N> max(Supplier<N> maxSupplier) {
            Objects.requireNonNull(maxSupplier, "Maximum bound supplier cannot be null");
            this.staticUpperBound = null;
            this.upperBoundSupplier = maxSupplier;
            this.dynamicUpper = true;
            return this;
        }

        @Override
        public INumericBuilder<N> range(Supplier<N> minSupplier, Supplier<N> maxSupplier) {
            Objects.requireNonNull(minSupplier, "Minimum bound supplier cannot be null");
            Objects.requireNonNull(maxSupplier, "Maximum bound supplier cannot be null");
            this.staticLowerBound = null;
            this.staticUpperBound = null;
            this.lowerBoundSupplier = minSupplier;
            this.upperBoundSupplier = maxSupplier;
            this.dynamicLower = true;
            this.dynamicUpper = true;
            return this;
        }

        @Override
        public INumericBuilder<N> onBoundConflict(BoundConflictPolicy policy) {
            this.conflictPolicy = Objects.requireNonNull(policy, "BoundConflictPolicy cannot be null");
            return this;
        }

        @Override
        public INumericBuilder<N> step(N step) {
            Objects.requireNonNull(step, "Step size cannot be null");
            if (step.doubleValue() <= 0.0) {
                throw new IllegalArgumentException("Step size must be positive, got: " + step);
            }
            this.step = step;
            return this;
        }

        @Override
        public INumericBuilder<N> asSlider() {
            this.preferSlider = true;
            return this;
        }

        @Override
        protected Property<N> buildProperty(PropertySpec<N> spec) {
            if (!this.dynamicLower && !this.dynamicUpper
                    && this.staticLowerBound != null && this.staticUpperBound != null
                    && this.staticLowerBound.compareTo(this.staticUpperBound) > 0) {
                throw new IllegalArgumentException(
                        "Minimum bound (" + this.staticLowerBound + ") cannot exceed maximum bound (" + this.staticUpperBound
                                + ") for property '" + this.context.resourceName() + "'"
                );
            }
            return this.factory.create(
                    spec,
                    this.lowerBoundSupplier,
                    this.upperBoundSupplier,
                    this.dynamicLower,
                    this.dynamicUpper,
                    this.conflictPolicy,
                    this.step,
                    this.preferSlider
            );
        }
    }

    private static final class ColorBuilderImpl extends AbstractPropertyBuilder<Integer, IColorBuilder> implements IColorBuilder {
        private final Codec<Integer> codec;
        private final Function<PropertySpec<Integer>, DefaultProperty<Integer>> factory;

        private ColorBuilderImpl(
                PropertyBuildContext context,
                Integer defaultValue,
                Codec<Integer> codec,
                Function<PropertySpec<Integer>, DefaultProperty<Integer>> factory
        ) {
            super(context, defaultValue);
            this.codec = codec;
            this.factory = factory;
        }

        @Override
        protected IColorBuilder self() {
            return this;
        }

        @Override
        protected Codec<Integer> resolveCodec() {
            return this.codec;
        }

        @Override
        protected Property<Integer> buildProperty(PropertySpec<Integer> spec) {
            return this.factory.apply(spec);
        }
    }

    private static final class StringBuilderImpl extends AbstractPropertyBuilder<String, IStringBuilder> implements IStringBuilder {
        private int maxLength = Integer.MAX_VALUE;
        private @Nullable Pattern pattern = null;
        private @Nullable String patternFailureMessage = null;

        private StringBuilderImpl(PropertyBuildContext context, String defaultValue) {
            super(context, defaultValue);
        }

        @Override
        protected IStringBuilder self() {
            return this;
        }

        @Override
        protected Codec<String> resolveCodec() {
            return Codec.STRING;
        }

        @Override
        public IStringBuilder maxLength(int maxLength) {
            if (maxLength <= 0) {
                throw new IllegalArgumentException("maxLength must be positive, got: " + maxLength);
            }
            this.maxLength = maxLength;
            return this;
        }

        @Override
        public IStringBuilder pattern(String regex) {
            return this.pattern(regex, null);
        }

        @Override
        public IStringBuilder pattern(String regex, @Nullable String failureMessage) {
            Objects.requireNonNull(regex, "Regex pattern cannot be null");
            return this.pattern(Pattern.compile(regex), failureMessage);
        }

        @Override
        public IStringBuilder pattern(Pattern pattern) {
            return this.pattern(pattern, null);
        }

        @Override
        public IStringBuilder pattern(Pattern pattern, @Nullable String failureMessage) {
            this.pattern = Objects.requireNonNull(pattern, "Pattern cannot be null");
            this.patternFailureMessage = failureMessage;
            return this;
        }

        @Override
        protected Property<String> buildProperty(PropertySpec<String> spec) {
            return new DefaultProperty.String(spec, this.maxLength, this.pattern, this.patternFailureMessage);
        }
    }

    private static final class EnumBuilderImpl<E extends Enum<E>>
            extends AbstractPropertyBuilder<E, IEnumBuilder<E>>
            implements IEnumBuilder<E> {
        private final Codec<E> codec;

        private EnumBuilderImpl(PropertyBuildContext context, E defaultValue, Codec<E> codec) {
            super(context, defaultValue);
            this.codec = Objects.requireNonNull(codec, "Enum codec cannot be null");
        }

        @Override
        protected IEnumBuilder<E> self() {
            return this;
        }

        @Override
        protected Codec<E> resolveCodec() {
            return this.codec;
        }

        @Override
        protected Property<E> buildProperty(PropertySpec<E> spec) {
            return new DefaultProperty.Enum<>(spec);
        }
    }

    private static final class ListBuilderImpl<E>
            extends AbstractPropertyBuilder<List<E>, IListBuilder<E>>
            implements IListBuilder<E> {
        private final Codec<E> elementCodec;
        private final ListFactory<E> factory;
        private int minSize = 0;
        private int maxSize = Integer.MAX_VALUE;
        private boolean unique = false;

        private ListBuilderImpl(
                PropertyBuildContext context,
                List<E> defaultValue,
                Codec<E> elementCodec,
                ListFactory<E> factory
        ) {
            super(context, defaultValue);
            this.elementCodec = Objects.requireNonNull(elementCodec, "Element codec cannot be null");
            this.factory = factory;
        }

        @Override
        protected IListBuilder<E> self() {
            return this;
        }

        @Override
        protected Codec<List<E>> resolveCodec() {
            return this.elementCodec.listOf();
        }

        @Override
        public IListBuilder<E> minSize(int minSize) {
            if (minSize < 0) {
                throw new IllegalArgumentException("minSize cannot be negative, got: " + minSize);
            }
            this.minSize = minSize;
            return this;
        }

        @Override
        public IListBuilder<E> maxSize(int maxSize) {
            if (maxSize < 0) {
                throw new IllegalArgumentException("maxSize cannot be negative, got: " + maxSize);
            }
            this.maxSize = maxSize;
            return this;
        }

        @Override
        public IListBuilder<E> sizeRange(int minSize, int maxSize) {
            if (minSize < 0 || maxSize < minSize) {
                throw new IllegalArgumentException("Invalid list size range: [" + minSize + ", " + maxSize + "]");
            }
            this.minSize = minSize;
            this.maxSize = maxSize;
            return this;
        }

        @Override
        public IListBuilder<E> unique() {
            this.unique = true;
            return this;
        }

        @Override
        protected Property<List<E>> buildProperty(PropertySpec<List<E>> spec) {
            if (this.minSize > this.maxSize) {
                throw new IllegalArgumentException(
                        "List minSize (" + this.minSize + ") cannot exceed maxSize (" + this.maxSize
                                + ") for property '" + this.context.resourceName() + "'"
                );
            }
            return this.factory.create(spec, this.minSize, this.maxSize, this.unique);
        }
    }

    private static final class RegistryBuilderImpl<R>
            extends AbstractPropertyBuilder<R, IRegistryBuilder<R>>
            implements IRegistryBuilder<R> {
        private final Codec<R> codec;
        private final Function<PropertySpec<R>, DefaultProperty<R>> factory;

        private RegistryBuilderImpl(
                PropertyBuildContext context,
                R defaultValue,
                Codec<R> codec,
                Function<PropertySpec<R>, DefaultProperty<R>> factory
        ) {
            super(context, defaultValue);
            this.codec = codec;
            this.factory = factory;
        }

        @Override
        protected IRegistryBuilder<R> self() {
            return this;
        }

        @Override
        protected Codec<R> resolveCodec() {
            return this.codec;
        }

        @Override
        protected Property<R> buildProperty(PropertySpec<R> spec) {
            return this.factory.apply(spec);
        }
    }

    private static final class KeyBindBuilderImpl
            extends AbstractPropertyBuilder<KeyBind, IKeyBindBuilder>
            implements IKeyBindBuilder {
        private final EnumSet<KeyCategory> excludedCategories = EnumSet.noneOf(KeyCategory.class);
        private final Set<String> excludedKeys = new LinkedHashSet<>();
        private boolean allowModifiers = true;
        private boolean allowUnbound = true;

        private KeyBindBuilderImpl(PropertyBuildContext context, KeyBind defaultValue) {
            super(context, defaultValue);
        }

        @Override
        protected IKeyBindBuilder self() {
            return this;
        }

        @Override
        protected Codec<KeyBind> resolveCodec() {
            return KeyBind.CODEC;
        }

        @Override
        public IKeyBindBuilder excludeCategory(KeyCategory... categories) {
            Objects.requireNonNull(categories, "Excluded categories array cannot be null");
            for (KeyCategory category : categories) {
                Objects.requireNonNull(category, "Excluded category cannot be null");
                this.excludedCategories.add(category);
            }
            return this;
        }

        @Override
        public IKeyBindBuilder excludeCategories(Collection<KeyCategory> categories) {
            Objects.requireNonNull(categories, "Excluded categories collection cannot be null");
            for (KeyCategory category : categories) {
                Objects.requireNonNull(category, "Excluded category cannot be null");
                this.excludedCategories.add(category);
            }
            return this;
        }

        @Override
        public IKeyBindBuilder excludeKey(String... keyCodes) {
            Objects.requireNonNull(keyCodes, "Excluded key codes array cannot be null");
            for (String keyCode : keyCodes) {
                this.addExcludedKey(keyCode);
            }
            return this;
        }

        @Override
        public IKeyBindBuilder excludeKeys(Collection<String> keyCodes) {
            Objects.requireNonNull(keyCodes, "Excluded key codes collection cannot be null");
            for (String keyCode : keyCodes) {
                this.addExcludedKey(keyCode);
            }
            return this;
        }

        private void addExcludedKey(String rawKeyCode) {
            Objects.requireNonNull(rawKeyCode, "Excluded key code cannot be null");
            String normalized = KeyCodes.normalize(rawKeyCode)
                    .orElseThrow(() -> new IllegalArgumentException("Invalid excluded key code: '" + rawKeyCode + "'"));
            if (KeyCodes.UNBOUND.equals(normalized)) {
                this.allowUnbound = false;
            } else {
                this.excludedKeys.add(normalized);
            }
        }

        @Override
        public IKeyBindBuilder disallowModifiers() {
            this.allowModifiers = false;
            return this;
        }

        @Override
        public IKeyBindBuilder requireBound() {
            this.allowUnbound = false;
            return this;
        }

        @Override
        protected Property<KeyBind> buildProperty(PropertySpec<KeyBind> spec) {
            DefaultProperty.KeyBind property = new DefaultProperty.KeyBind(
                    spec,
                    this.excludedCategories,
                    this.excludedKeys,
                    this.allowModifiers,
                    this.allowUnbound
            );
            Optional<String> defaultError = property.validateValue(spec.defaultValue());
            if (defaultError.isPresent()) {
                throw new IllegalArgumentException(
                        "Default KeyBind '" + spec.defaultValue() + "' violates constraints for property '"
                                + this.context.resourceName() + "': " + defaultError.get()
                );
            }
            return property;
        }
    }
}