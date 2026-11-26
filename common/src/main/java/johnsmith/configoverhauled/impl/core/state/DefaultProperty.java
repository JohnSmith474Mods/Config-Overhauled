package johnsmith.configoverhauled.impl.core.state;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import johnsmith.configoverhauled.Constants;
import johnsmith.configoverhauled.api.core.property.AbstractProperty;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.core.property.PropertySpec;
import johnsmith.configoverhauled.api.data.BoundConflictPolicy;
import johnsmith.configoverhauled.api.data.ConfigScope;

import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.Nullable;

public abstract class DefaultProperty<T> extends AbstractProperty<T> {

    protected DefaultProperty(PropertySpec<T> spec) {
        super(spec);
    }

    protected DefaultProperty(java.lang.String resourceName, Group category, ConfigScope scope, java.lang.String comment, T defaultValue, Codec<T> codec, boolean isDynamic) {
        super(PropertySpec.builder(resourceName, category, scope, defaultValue, codec)
                .comment(comment)
                .dynamic(isDynamic)
                .build());
    }

    public static abstract class Bounded<T extends Number & Comparable<T>> extends DefaultProperty<T> {
        private record ResolvedBounds<T>(T rawLower, T rawUpper, T effectiveLower, T effectiveUpper, boolean conflicted) {}

        private final Supplier<T> lowerBoundSupplier;
        private final Supplier<T> upperBoundSupplier;
        private final boolean dynamicLower;
        private final boolean dynamicUpper;
        private final BoundConflictPolicy conflictPolicy;
        private final @Nullable T step;
        private final boolean preferSlider;
        private volatile boolean conflictLogged = false;

        protected Bounded(
                PropertySpec<T> spec,
                Supplier<T> lowerBoundSupplier,
                Supplier<T> upperBoundSupplier,
                boolean dynamicLower,
                boolean dynamicUpper,
                BoundConflictPolicy conflictPolicy,
                @Nullable T step,
                boolean preferSlider
        ) {
            super(spec);
            this.lowerBoundSupplier = Objects.requireNonNull(lowerBoundSupplier, "Lower bound supplier cannot be null");
            this.upperBoundSupplier = Objects.requireNonNull(upperBoundSupplier, "Upper bound supplier cannot be null");
            this.dynamicLower = dynamicLower;
            this.dynamicUpper = dynamicUpper;
            this.conflictPolicy = Objects.requireNonNull(conflictPolicy, "BoundConflictPolicy cannot be null");
            this.step = step;
            this.preferSlider = preferSlider;
        }

        protected Bounded(
                PropertySpec<T> spec,
                Supplier<T> lowerBoundSupplier,
                Supplier<T> upperBoundSupplier,
                boolean dynamicBounds,
                @Nullable T step,
                boolean preferSlider
        ) {
            this(spec, lowerBoundSupplier, upperBoundSupplier, dynamicBounds, dynamicBounds, BoundConflictPolicy.PREFER_LOWER, step, preferSlider);
        }

        public Bounded(java.lang.String resourceName, Group group, ConfigScope scope, java.lang.String comment, T defaultValue, T lowerBound, T upperBound, Codec<T> codec, boolean isDynamic) {
            this(
                    PropertySpec.builder(resourceName, group, scope, defaultValue, codec)
                            .comment(comment)
                            .dynamic(isDynamic)
                            .build(),
                    () -> lowerBound,
                    () -> upperBound,
                    false,
                    false,
                    BoundConflictPolicy.PREFER_LOWER,
                    null,
                    false
            );
        }

        protected int compareBounds(T first, T second) {
            return first.compareTo(second);
        }

        public T rawLowerBound() {
            return Objects.requireNonNull(this.lowerBoundSupplier.get(), "Dynamic lower bound supplier returned null for '" + this.getUniqueId() + "'");
        }

        public T rawUpperBound() {
            return Objects.requireNonNull(this.upperBoundSupplier.get(), "Dynamic upper bound supplier returned null for '" + this.getUniqueId() + "'");
        }

        private ResolvedBounds<T> resolveBounds() {
            T rawLower = this.rawLowerBound();
            T rawUpper = this.rawUpperBound();
            if (!this.hasDynamicBounds() || this.compareBounds(rawLower, rawUpper) <= 0) {
                return new ResolvedBounds<>(rawLower, rawUpper, rawLower, rawUpper, false);
            }
            T pinned = switch (this.conflictPolicy) {
                case PREFER_LOWER -> rawLower;
                case PREFER_UPPER -> rawUpper;
                case PREFER_STATIC -> {
                    if (!this.dynamicLower && this.dynamicUpper) {
                        yield rawLower;
                    }
                    if (this.dynamicLower && !this.dynamicUpper) {
                        yield rawUpper;
                    }
                    yield rawLower;
                }
            };
            if (!this.conflictLogged) {
                this.conflictLogged = true;
                Constants.LOG.warn(
                        "Dynamic bounds conflict on property '{}': lower ({}) > upper ({}). Resolving via {} to pinned range [{}..{}].",
                        this.getUniqueId(),
                        this.formatBound(rawLower),
                        this.formatBound(rawUpper),
                        this.conflictPolicy,
                        this.formatBound(pinned),
                        this.formatBound(pinned)
                );
            }
            return new ResolvedBounds<>(rawLower, rawUpper, pinned, pinned, true);
        }

        public T lowerBound() {
            return this.resolveBounds().effectiveLower();
        }

        public T upperBound() {
            return this.resolveBounds().effectiveUpper();
        }

        public boolean hasDynamicBounds() {
            return this.dynamicLower || this.dynamicUpper;
        }

        public boolean hasConflictingBounds() {
            return this.resolveBounds().conflicted();
        }

        public BoundConflictPolicy boundConflictPolicy() {
            return this.conflictPolicy;
        }

        public Optional<T> step() {
            return Optional.ofNullable(this.step);
        }

        public boolean preferSlider() {
            return this.preferSlider;
        }

        @Override
        public T get() {
            T value = super.get();
            return this.hasDynamicBounds() ? this.clampToBounds(value) : value;
        }

        public T effectiveDefaultValue() {
            return this.hasDynamicBounds() ? this.clampToBounds(this.defaultValue()) : this.defaultValue();
        }

        protected T clampToBounds(T value) {
            ResolvedBounds<T> resolved = this.resolveBounds();
            T lower = resolved.effectiveLower();
            T upper = resolved.effectiveUpper();
            if (this.compareBounds(value, lower) < 0) return lower;
            if (this.compareBounds(value, upper) > 0) return upper;
            return value;
        }

        @Override
        protected T coerce(T value) {
            return this.clampToBounds(value);
        }

        @Override
        protected Optional<java.lang.String> checkConstraints(T value) {
            ResolvedBounds<T> resolved = this.resolveBounds();
            T lower = resolved.effectiveLower();
            T upper = resolved.effectiveUpper();
            if (this.compareBounds(value, lower) < 0 || this.compareBounds(value, upper) > 0) {
                if (this.compareBounds(lower, upper) == 0) {
                    return Optional.of("Value is pinned to " + this.formatBound(lower));
                }
                return Optional.of("Value must be between " + this.formatBound(lower) + " and " + this.formatBound(upper));
            }
            return Optional.empty();
        }

        protected java.lang.String formatBound(T value) {
            return value + "";
        }

        @Override
        protected java.lang.String buildFormattedComment() {
            ResolvedBounds<T> resolved = this.resolveBounds();
            java.lang.String rangeLine = "\n Range: " + this.formatBound(resolved.effectiveLower()) + " to " + this.formatBound(resolved.effectiveUpper());
            if (this.hasDynamicBounds()) {
                rangeLine += " (dynamic)";
            }
            return super.buildFormattedComment() + rangeLine;
        }
    }

    public static final class Boolean extends DefaultProperty<java.lang.Boolean> {
        public Boolean(PropertySpec<java.lang.Boolean> spec) {
            super(spec);
        }

        public Boolean(java.lang.String resourceName, Group group, ConfigScope scope, java.lang.String comment, java.lang.Boolean defaultValue, boolean isDynamic) {
            super(resourceName, group, scope, comment, defaultValue, Codec.BOOL, isDynamic);
        }
    }

    public static final class RGBColor extends Bounded<java.lang.Integer> {
        public RGBColor(PropertySpec<java.lang.Integer> spec) {
            super(
                    spec,
                    () -> johnsmith.configoverhauled.api.data.Color.RGB_LOWER_BOUND,
                    () -> johnsmith.configoverhauled.api.data.Color.RGB_UPPER_BOUND,
                    false,
                    false,
                    BoundConflictPolicy.PREFER_LOWER,
                    null,
                    false
            );
        }

        public RGBColor(java.lang.String resourceName, Group group, ConfigScope scope, java.lang.String comment, java.lang.Integer defaultValue, boolean isDynamic) {
            super(resourceName, group, scope, comment, defaultValue, johnsmith.configoverhauled.api.data.Color.RGB_LOWER_BOUND, johnsmith.configoverhauled.api.data.Color.RGB_UPPER_BOUND, johnsmith.configoverhauled.api.data.Color.RGB_CODEC, isDynamic);
        }

        @Override
        protected int compareBounds(java.lang.Integer first, java.lang.Integer second) {
            return java.lang.Integer.compareUnsigned(first, second);
        }

        @Override
        protected java.lang.String formatBound(java.lang.Integer value) {
            return java.lang.String.format("#%06X", value);
        }

        @Override
        protected Optional<java.lang.String> checkConstraints(java.lang.Integer value) {
            java.lang.Integer lower = this.lowerBound();
            java.lang.Integer upper = this.upperBound();
            if (java.lang.Integer.compareUnsigned(value, lower) < 0 || java.lang.Integer.compareUnsigned(value, upper) > 0) {
                return Optional.of("Color must be between " + this.formatBound(lower) + " and " + this.formatBound(upper));
            }
            return Optional.empty();
        }
    }

    public static final class ARGBColor extends Bounded<java.lang.Integer> {
        public ARGBColor(PropertySpec<java.lang.Integer> spec) {
            super(
                    spec,
                    () -> johnsmith.configoverhauled.api.data.Color.ARGB_LOWER_BOUND,
                    () -> johnsmith.configoverhauled.api.data.Color.ARGB_UPPER_BOUND,
                    false,
                    false,
                    BoundConflictPolicy.PREFER_LOWER,
                    null,
                    false
            );
        }

        public ARGBColor(java.lang.String resourceName, Group group, ConfigScope scope, java.lang.String comment, java.lang.Integer defaultValue, boolean isDynamic) {
            super(resourceName, group, scope, comment, defaultValue, johnsmith.configoverhauled.api.data.Color.ARGB_LOWER_BOUND, johnsmith.configoverhauled.api.data.Color.ARGB_UPPER_BOUND, johnsmith.configoverhauled.api.data.Color.ARGB_CODEC, isDynamic);
        }

        @Override
        protected int compareBounds(java.lang.Integer first, java.lang.Integer second) {
            return java.lang.Integer.compareUnsigned(first, second);
        }

        @Override
        protected java.lang.String formatBound(java.lang.Integer value) {
            return java.lang.String.format("#%08X", value);
        }

        @Override
        protected Optional<java.lang.String> checkConstraints(java.lang.Integer value) {
            java.lang.Integer lower = this.lowerBound();
            java.lang.Integer upper = this.upperBound();
            if (java.lang.Integer.compareUnsigned(value, lower) < 0 || java.lang.Integer.compareUnsigned(value, upper) > 0) {
                return Optional.of("Color must be between " + this.formatBound(lower) + " and " + this.formatBound(upper));
            }
            return Optional.empty();
        }
    }

    public static final class Long extends Bounded<java.lang.Long> {
        public Long(PropertySpec<java.lang.Long> spec, Supplier<java.lang.Long> lowerBoundSupplier, Supplier<java.lang.Long> upperBoundSupplier, boolean dynamicLower, boolean dynamicUpper, BoundConflictPolicy conflictPolicy, @Nullable java.lang.Long step, boolean preferSlider) {
            super(spec, lowerBoundSupplier, upperBoundSupplier, dynamicLower, dynamicUpper, conflictPolicy, step, preferSlider);
        }

        public Long(PropertySpec<java.lang.Long> spec, Supplier<java.lang.Long> lowerBoundSupplier, Supplier<java.lang.Long> upperBoundSupplier, boolean dynamicBounds, @Nullable java.lang.Long step, boolean preferSlider) {
            super(spec, lowerBoundSupplier, upperBoundSupplier, dynamicBounds, step, preferSlider);
        }

        public Long(java.lang.String resourceName, Group group, ConfigScope scope, java.lang.String comment, java.lang.Long defaultValue, java.lang.Long lowerBound, java.lang.Long upperBound, boolean isDynamic) {
            super(resourceName, group, scope, comment, defaultValue, lowerBound, upperBound, Codec.LONG, isDynamic);
        }

        public Long(java.lang.String resourceName, Group group, ConfigScope scope, java.lang.String comment, java.lang.Long defaultValue, boolean isDynamic) {
            super(resourceName, group, scope, comment, defaultValue, java.lang.Long.MIN_VALUE, java.lang.Long.MAX_VALUE, Codec.LONG, isDynamic);
        }
    }

    public static final class Integer extends Bounded<java.lang.Integer> {
        public Integer(PropertySpec<java.lang.Integer> spec, Supplier<java.lang.Integer> lowerBoundSupplier, Supplier<java.lang.Integer> upperBoundSupplier, boolean dynamicLower, boolean dynamicUpper, BoundConflictPolicy conflictPolicy, @Nullable java.lang.Integer step, boolean preferSlider) {
            super(spec, lowerBoundSupplier, upperBoundSupplier, dynamicLower, dynamicUpper, conflictPolicy, step, preferSlider);
        }

        public Integer(PropertySpec<java.lang.Integer> spec, Supplier<java.lang.Integer> lowerBoundSupplier, Supplier<java.lang.Integer> upperBoundSupplier, boolean dynamicBounds, @Nullable java.lang.Integer step, boolean preferSlider) {
            super(spec, lowerBoundSupplier, upperBoundSupplier, dynamicBounds, step, preferSlider);
        }

        public Integer(java.lang.String resourceName, Group group, ConfigScope scope, java.lang.String comment, java.lang.Integer defaultValue, java.lang.Integer lowerBound, java.lang.Integer upperBound, boolean isDynamic) {
            super(resourceName, group, scope, comment, defaultValue, lowerBound, upperBound, Codec.INT, isDynamic);
        }

        public Integer(java.lang.String resourceName, Group group, ConfigScope scope, java.lang.String comment, java.lang.Integer defaultValue, boolean isDynamic) {
            super(resourceName, group, scope, comment, defaultValue, java.lang.Integer.MIN_VALUE, java.lang.Integer.MAX_VALUE, Codec.INT, isDynamic);
        }
    }

    public static final class Double extends Bounded<java.lang.Double> {
        public Double(PropertySpec<java.lang.Double> spec, Supplier<java.lang.Double> lowerBoundSupplier, Supplier<java.lang.Double> upperBoundSupplier, boolean dynamicLower, boolean dynamicUpper, BoundConflictPolicy conflictPolicy, @Nullable java.lang.Double step, boolean preferSlider) {
            super(spec, lowerBoundSupplier, upperBoundSupplier, dynamicLower, dynamicUpper, conflictPolicy, step, preferSlider);
        }

        public Double(PropertySpec<java.lang.Double> spec, Supplier<java.lang.Double> lowerBoundSupplier, Supplier<java.lang.Double> upperBoundSupplier, boolean dynamicBounds, @Nullable java.lang.Double step, boolean preferSlider) {
            super(spec, lowerBoundSupplier, upperBoundSupplier, dynamicBounds, step, preferSlider);
        }

        public Double(java.lang.String resourceName, Group group, ConfigScope scope, java.lang.String comment, java.lang.Double defaultValue, java.lang.Double lowerBound, java.lang.Double upperBound, boolean isDynamic) {
            super(resourceName, group, scope, comment, defaultValue, lowerBound, upperBound, Codec.DOUBLE, isDynamic);
        }

        public Double(java.lang.String resourceName, Group group, ConfigScope scope, java.lang.String comment, java.lang.Double defaultValue, boolean isDynamic) {
            super(resourceName, group, scope, comment, defaultValue, -java.lang.Double.MAX_VALUE, java.lang.Double.MAX_VALUE, Codec.DOUBLE, isDynamic);
        }
    }

    public static final class Float extends Bounded<java.lang.Float> {
        public Float(PropertySpec<java.lang.Float> spec, Supplier<java.lang.Float> lowerBoundSupplier, Supplier<java.lang.Float> upperBoundSupplier, boolean dynamicLower, boolean dynamicUpper, BoundConflictPolicy conflictPolicy, @Nullable java.lang.Float step, boolean preferSlider) {
            super(spec, lowerBoundSupplier, upperBoundSupplier, dynamicLower, dynamicUpper, conflictPolicy, step, preferSlider);
        }

        public Float(PropertySpec<java.lang.Float> spec, Supplier<java.lang.Float> lowerBoundSupplier, Supplier<java.lang.Float> upperBoundSupplier, boolean dynamicBounds, @Nullable java.lang.Float step, boolean preferSlider) {
            super(spec, lowerBoundSupplier, upperBoundSupplier, dynamicBounds, step, preferSlider);
        }

        public Float(java.lang.String resourceName, Group group, ConfigScope scope, java.lang.String comment, java.lang.Float defaultValue, java.lang.Float lowerBound, java.lang.Float upperBound, boolean isDynamic) {
            super(resourceName, group, scope, comment, defaultValue, lowerBound, upperBound, Codec.FLOAT, isDynamic);
        }

        public Float(java.lang.String resourceName, Group group, ConfigScope scope, java.lang.String comment, java.lang.Float defaultValue, boolean isDynamic) {
            super(resourceName, group, scope, comment, defaultValue, -java.lang.Float.MAX_VALUE, java.lang.Float.MAX_VALUE, Codec.FLOAT, isDynamic);
        }
    }

    public static final class String extends DefaultProperty<java.lang.String> {
        private final int maxLength;
        private final @Nullable Pattern pattern;
        private final @Nullable java.lang.String patternFailureMessage;

        public String(PropertySpec<java.lang.String> spec, int maxLength, @Nullable Pattern pattern, @Nullable java.lang.String patternFailureMessage) {
            super(spec);
            this.maxLength = maxLength;
            this.pattern = pattern;
            this.patternFailureMessage = patternFailureMessage;
        }

        public String(java.lang.String resourceName, Group group, ConfigScope scope, java.lang.String comment, java.lang.String defaultValue, boolean isDynamic) {
            super(resourceName, group, scope, comment, defaultValue, Codec.STRING, isDynamic);
            this.maxLength = java.lang.Integer.MAX_VALUE;
            this.pattern = null;
            this.patternFailureMessage = null;
        }

        public int maxLength() {
            return this.maxLength;
        }

        public Optional<Pattern> pattern() {
            return Optional.ofNullable(this.pattern);
        }

        @Override
        protected Optional<java.lang.String> checkConstraints(java.lang.String value) {
            if (this.maxLength < java.lang.Integer.MAX_VALUE && value.length() > this.maxLength) {
                return Optional.of("Length must be at most " + this.maxLength + " characters (got " + value.length() + ")");
            }
            if (this.pattern != null && !this.pattern.matcher(value).matches()) {
                java.lang.String msg = (this.patternFailureMessage != null && !this.patternFailureMessage.isBlank())
                        ? this.patternFailureMessage
                        : "Value must match pattern: " + this.pattern.pattern();
                return Optional.of(msg);
            }
            return Optional.empty();
        }

        @Override
        protected java.lang.String buildFormattedComment() {
            StringBuilder builder = new StringBuilder(super.buildFormattedComment());
            if (this.maxLength < java.lang.Integer.MAX_VALUE) {
                builder.append("\n Max Length: ").append(this.maxLength);
            }
            if (this.pattern != null) {
                builder.append("\n Pattern: ").append(this.pattern.pattern());
            }
            return builder.toString();
        }
    }

    public static final class Enum<E extends java.lang.Enum<E>> extends DefaultProperty<E> {
        public Enum(PropertySpec<E> spec) {
            super(spec);
        }

        public Enum(java.lang.String resourceName, Group group, ConfigScope scope, java.lang.String comment, E defaultValue, Codec<E> codec, boolean isDynamic) {
            super(resourceName, group, scope, comment, defaultValue, codec, isDynamic);
        }

        public static <E extends java.lang.Enum<E>> Codec<E> createDefaultCodec(E defaultValue) {
            Objects.requireNonNull(defaultValue, "Enum default value cannot be null");
            Class<E> enumClass = defaultValue.getDeclaringClass();
            E[] constants = enumClass.getEnumConstants();
            return Codec.STRING.comapFlatMap(
                    raw -> {
                        if (raw == null) {
                            return DataResult.error(() -> "Enum value cannot be null");
                        }
                        for (E constant : constants) {
                            if (constant instanceof StringRepresentable sr && sr.getSerializedName().equalsIgnoreCase(raw)) {
                                return DataResult.success(constant);
                            }
                            if (constant.name().equalsIgnoreCase(raw)) {
                                return DataResult.success(constant);
                            }
                        }
                        java.lang.String allowed = Arrays.stream(constants)
                                .map(c -> c instanceof StringRepresentable sr ? sr.getSerializedName() : c.name())
                                .collect(Collectors.joining(", "));
                        return DataResult.error(() -> "Unknown enum value '" + raw + "' for " + enumClass.getSimpleName() + ". Allowed: [" + allowed + "]");
                    },
                    value -> value instanceof StringRepresentable sr ? sr.getSerializedName() : value.name()
            );
        }
    }

    public static class List<E> extends DefaultProperty<java.util.List<E>> {
        private final Codec<E> elementCodec;
        private final int minSize;
        private final int maxSize;
        private final boolean unique;

        public List(PropertySpec<java.util.List<E>> spec, Codec<E> elementCodec, int minSize, int maxSize, boolean unique) {
            super(spec);
            this.elementCodec = Objects.requireNonNull(elementCodec, "Element codec cannot be null");
            this.minSize = minSize;
            this.maxSize = maxSize;
            this.unique = unique;
        }

        public List(java.lang.String resourceName, Group group, ConfigScope scope, java.lang.String comment, java.util.List<E> defaultValue, Codec<E> elementCodec, boolean isDynamic) {
            super(resourceName, group, scope, comment, defaultValue, elementCodec.listOf(), isDynamic);
            this.elementCodec = Objects.requireNonNull(elementCodec, "Element codec cannot be null");
            this.minSize = 0;
            this.maxSize = java.lang.Integer.MAX_VALUE;
            this.unique = false;
        }

        public Codec<E> elementCodec() {
            return this.elementCodec;
        }

        public int minSize() {
            return this.minSize;
        }

        public int maxSize() {
            return this.maxSize;
        }

        public boolean isUnique() {
            return this.unique;
        }

        @Override
        protected Optional<java.lang.String> checkConstraints(java.util.List<E> value) {
            if (value.size() < this.minSize) {
                return Optional.of("List must contain at least " + this.minSize + (this.minSize == 1 ? " element" : " elements"));
            }
            if (value.size() > this.maxSize) {
                return Optional.of("List must contain at most " + this.maxSize + (this.maxSize == 1 ? " element" : " elements"));
            }
            if (this.unique) {
                Set<E> seen = new HashSet<>(value.size());
                for (E element : value) {
                    if (!seen.add(element)) {
                        return Optional.of("List elements must be unique (duplicate entries are not allowed)");
                    }
                }
            }
            return Optional.empty();
        }

        @Override
        protected void appendDefaultValueComment(StringBuilder builder) {
            this.codec().encodeStart(JsonOps.INSTANCE, this.defaultValue())
                    .result()
                    .ifPresent(jsonElement -> builder.append(" Default: ").append(jsonElement.toString()));
        }

        @Override
        protected java.lang.String buildFormattedComment() {
            StringBuilder builder = new StringBuilder(super.buildFormattedComment());
            if (this.minSize > 0 && this.maxSize < java.lang.Integer.MAX_VALUE) {
                builder.append("\n Size: ").append(this.minSize).append(" to ").append(this.maxSize);
            } else if (this.minSize > 0) {
                builder.append("\n Min Size: ").append(this.minSize);
            } else if (this.maxSize < java.lang.Integer.MAX_VALUE) {
                builder.append("\n Max Size: ").append(this.maxSize);
            }
            if (this.unique) {
                builder.append("\n Unique elements required");
            }
            return builder.toString();
        }
    }

    public static final class Block extends DefaultProperty<net.minecraft.world.level.block.Block> {
        public Block(PropertySpec<net.minecraft.world.level.block.Block> spec) {
            super(spec);
        }

        public Block(java.lang.String resourceName, Group group, ConfigScope scope, java.lang.String comment, net.minecraft.world.level.block.Block defaultValue, boolean isDynamic) {
            super(resourceName, group, scope, comment, defaultValue, net.minecraft.core.registries.BuiltInRegistries.BLOCK.byNameCodec(), isDynamic);
        }
    }

    public static final class Item extends DefaultProperty<net.minecraft.world.item.Item> {
        public Item(PropertySpec<net.minecraft.world.item.Item> spec) {
            super(spec);
        }

        public Item(java.lang.String resourceName, Group group, ConfigScope scope, java.lang.String comment, net.minecraft.world.item.Item defaultValue, boolean isDynamic) {
            super(resourceName, group, scope, comment, defaultValue, net.minecraft.core.registries.BuiltInRegistries.ITEM.byNameCodec(), isDynamic);
        }
    }

    public static final class Blocks extends List<net.minecraft.world.level.block.Block> {
        public Blocks(PropertySpec<java.util.List<net.minecraft.world.level.block.Block>> spec, int minSize, int maxSize, boolean unique) {
            super(spec, net.minecraft.core.registries.BuiltInRegistries.BLOCK.byNameCodec(), minSize, maxSize, unique);
        }

        public Blocks(java.lang.String resourceName, Group group, ConfigScope scope, java.lang.String comment, java.util.List<net.minecraft.world.level.block.Block> defaultValue, boolean isDynamic) {
            super(resourceName, group, scope, comment, defaultValue, net.minecraft.core.registries.BuiltInRegistries.BLOCK.byNameCodec(), isDynamic);
        }
    }

    public static final class Items extends List<net.minecraft.world.item.Item> {
        public Items(PropertySpec<java.util.List<net.minecraft.world.item.Item>> spec, int minSize, int maxSize, boolean unique) {
            super(spec, net.minecraft.core.registries.BuiltInRegistries.ITEM.byNameCodec(), minSize, maxSize, unique);
        }

        public Items(java.lang.String resourceName, Group group, ConfigScope scope, java.lang.String comment, java.util.List<net.minecraft.world.item.Item> defaultValue, boolean isDynamic) {
            super(resourceName, group, scope, comment, defaultValue, net.minecraft.core.registries.BuiltInRegistries.ITEM.byNameCodec(), isDynamic);
        }
    }

    public static final class KeyBind extends DefaultProperty<johnsmith.configoverhauled.api.data.KeyBind> {
        private final Set<johnsmith.configoverhauled.api.data.KeyCategory> excludedCategories;
        private final Set<java.lang.String> excludedKeys;
        private final boolean allowModifiers;
        private final boolean allowUnbound;

        public KeyBind(
                PropertySpec<johnsmith.configoverhauled.api.data.KeyBind> spec,
                Set<johnsmith.configoverhauled.api.data.KeyCategory> excludedCategories,
                Set<java.lang.String> excludedKeys,
                boolean allowModifiers,
                boolean allowUnbound
        ) {
            super(spec);
            this.excludedCategories = excludedCategories.isEmpty()
                    ? java.util.Collections.emptySet()
                    : java.util.Collections.unmodifiableSet(java.util.EnumSet.copyOf(excludedCategories));
            this.excludedKeys = excludedKeys.isEmpty()
                    ? java.util.Collections.emptySet()
                    : Set.copyOf(excludedKeys);
            this.allowModifiers = allowModifiers;
            this.allowUnbound = allowUnbound;
        }

        public Set<johnsmith.configoverhauled.api.data.KeyCategory> excludedCategories() {
            return this.excludedCategories;
        }

        public Set<java.lang.String> excludedKeys() {
            return this.excludedKeys;
        }

        public boolean allowModifiers() {
            return this.allowModifiers;
        }

        public boolean allowUnbound() {
            return this.allowUnbound;
        }

        public boolean isKeyAllowed(java.lang.String keyCode) {
            if (johnsmith.configoverhauled.api.data.KeyCodes.isUnbound(keyCode)) {
                return this.allowUnbound;
            }
            java.lang.String normalized = johnsmith.configoverhauled.api.data.KeyCodes.normalize(keyCode).orElse(keyCode);
            if (this.excludedKeys.contains(normalized)) {
                return false;
            }
            if (johnsmith.configoverhauled.api.data.KeyCodes.isVirtualAnyModifier(normalized)) {
                java.lang.String left = johnsmith.configoverhauled.api.data.KeyCodes.toLeftModifier(normalized);
                java.lang.String right = johnsmith.configoverhauled.api.data.KeyCodes.toRightModifier(normalized);
                if (this.excludedKeys.contains(left) || this.excludedKeys.contains(right)) {
                    return false;
                }
            }
            for (johnsmith.configoverhauled.api.data.KeyCategory category : this.excludedCategories) {
                if (category.matches(normalized)) {
                    return false;
                }
            }
            return true;
        }

        @Override
        protected Optional<java.lang.String> checkConstraints(johnsmith.configoverhauled.api.data.KeyBind value) {
            if (value.isUnbound()) {
                if (!this.allowUnbound) {
                    return Optional.of("Key binding cannot be left unbound");
                }
                return Optional.empty();
            }
            if (!this.allowModifiers && value.hasModifiers()) {
                return Optional.of("Modifier combinations are not allowed for this key binding");
            }
            java.lang.String code = value.keyCode();
            if (this.excludedKeys.contains(code)) {
                return Optional.of("Key '" + johnsmith.configoverhauled.api.data.KeyCodes.fallbackDisplayName(code) + "' is not allowed");
            }
            if (value.isVirtualAnyModifier()) {
                java.lang.String left = johnsmith.configoverhauled.api.data.KeyCodes.toLeftModifier(code);
                java.lang.String right = johnsmith.configoverhauled.api.data.KeyCodes.toRightModifier(code);
                if (this.excludedKeys.contains(left) || this.excludedKeys.contains(right)) {
                    return Optional.of("Key '" + johnsmith.configoverhauled.api.data.KeyCodes.fallbackDisplayName(code) + "' includes a disallowed modifier key");
                }
            }
            for (johnsmith.configoverhauled.api.data.KeyCategory category : this.excludedCategories) {
                if (category.matches(code)) {
                    return Optional.of("Key '" + johnsmith.configoverhauled.api.data.KeyCodes.fallbackDisplayName(code)
                            + "' is disallowed (excluded: " + category.displayName() + ")");
                }
            }
            return Optional.empty();
        }

        @Override
        protected java.lang.String buildFormattedComment() {
            StringBuilder builder = new StringBuilder(super.buildFormattedComment());
            builder.append("\n Format: [ctrl+][shift+][alt+][super+]<key> or \"unbound\"");
            if (!this.allowModifiers) {
                builder.append("\n Modifiers: Disallowed (single key only)");
            }
            if (!this.allowUnbound) {
                builder.append("\n Required: Must be bound");
            }
            if (!this.excludedCategories.isEmpty()) {
                java.lang.String cats = this.excludedCategories.stream()
                        .map(johnsmith.configoverhauled.api.data.KeyCategory::displayName)
                        .collect(Collectors.joining(", "));
                builder.append("\n Excluded Categories: ").append(cats);
            }
            if (!this.excludedKeys.isEmpty()) {
                java.lang.String keys = this.excludedKeys.stream()
                        .sorted()
                        .map(johnsmith.configoverhauled.api.data.KeyCodes::fallbackDisplayName)
                        .collect(Collectors.joining(", "));
                builder.append("\n Excluded Keys: ").append(keys);
            }
            return builder.toString();
        }
    }
}