package johnsmith.configoverhauled.curriculum;

import com.mojang.serialization.Codec;

import johnsmith.configoverhauled.api.core.property.AbstractProperty;
import johnsmith.configoverhauled.api.core.property.AbstractPropertyBuilder;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.core.property.PropertyBuildContext;
import johnsmith.configoverhauled.api.core.property.PropertySpec;
import johnsmith.configoverhauled.api.core.property.PropertyType;

import java.util.Optional;

/**
 * Reference implementation of a third-party custom property built strictly against Config Overhauled's
 * public {@code api} package (zero {@code impl} imports).
 * <p>
 * Demonstrates all four common-side extension facets:
 * <ol>
 *     <li>A custom immutable value record with a Mojang {@link Codec} ({@link IntRange}).</li>
 *     <li>An {@link AbstractProperty} subclass enforcing domain invariants in {@link #coerce} and {@link #checkConstraints}.</li>
 *     <li>An F-Bounded {@link AbstractPropertyBuilder} adding domain-specific fluent modifiers ({@link Builder#bounds} and {@link Builder#minSpan}).</li>
 *     <li>A {@link PropertyType} token ({@link #TYPE}) plugged into {@code group.define(...).asProperty().clientSide().as(IntRangeProperty.TYPE, ...)}.</li>
 * </ol>
 */
public final class IntRangeProperty extends AbstractProperty<IntRange> {
    /**
     * Reusable {@link PropertyType} token for {@link IntRange} properties.
     * Registering a client widget against this token via {@code WidgetRegistry.registerGlobal(IntRangeProperty.TYPE, ...)}
     * shares the widget automatically with every dependent mod without risk of mapping collisions.
     */
    public static final PropertyType<IntRange, Builder> TYPE = Builder::new;

    private final int minAllowed;
    private final int maxAllowed;
    private final int minSpan;

    private IntRangeProperty(PropertySpec<IntRange> spec, int minAllowed, int maxAllowed, int minSpan) {
        super(spec);
        this.minAllowed = minAllowed;
        this.maxAllowed = maxAllowed;
        this.minSpan = minSpan;
    }

    public int minAllowed() {
        return this.minAllowed;
    }

    public int maxAllowed() {
        return this.maxAllowed;
    }

    public int minSpan() {
        return this.minSpan;
    }

    @Override
    protected IntRange coerce(IntRange value) {
        int low = Math.min(value.min(), value.max());
        int high = Math.max(value.min(), value.max());
        low = Math.max(this.minAllowed, Math.min(this.maxAllowed, low));
        high = Math.max(this.minAllowed, Math.min(this.maxAllowed, high));
        if (high - low < this.minSpan) {
            high = Math.min(this.maxAllowed, low + this.minSpan);
            low = Math.max(this.minAllowed, high - this.minSpan);
        }
        return new IntRange(low, high);
    }

    @Override
    protected Optional<String> checkConstraints(IntRange value) {
        if (value.min() > value.max()) {
            return Optional.of("Minimum (" + value.min() + ") cannot exceed maximum (" + value.max() + ")");
        }
        if (value.min() < this.minAllowed || value.max() > this.maxAllowed) {
            return Optional.of("Both endpoints must stay within [" + this.minAllowed + ".." + this.maxAllowed + "]");
        }
        if (value.span() < this.minSpan) {
            return Optional.of("Range span must be at least " + this.minSpan);
        }
        return Optional.empty();
    }

    @Override
    protected String buildFormattedComment() {
        StringBuilder sb = new StringBuilder(super.buildFormattedComment());
        sb.append("\n Allowed Bounds: [").append(this.minAllowed).append("..").append(this.maxAllowed).append("]");
        if (this.minSpan > 0) {
            sb.append("\n Minimum Span: ").append(this.minSpan);
        }
        return sb.toString();
    }

    /**
     * Custom F-Bounded builder exposing {@link IntRange}-specific modifiers alongside all standard
     * {@link AbstractPropertyBuilder} modifiers ({@code withComment}, {@code withValidator}, {@code onChanged}, etc.).
     */
    public static final class Builder extends AbstractPropertyBuilder<IntRange, Builder> {
        private int minAllowed = Integer.MIN_VALUE;
        private int maxAllowed = Integer.MAX_VALUE;
        private int minSpan = 0;

        public Builder(PropertyBuildContext context, IntRange defaultValue) {
            super(context, defaultValue);
        }

        /**
         * Constrains both range endpoints to stay within {@code [minAllowed..maxAllowed]}.
         */
        public Builder bounds(int minAllowed, int maxAllowed) {
            if (minAllowed > maxAllowed) {
                throw new IllegalArgumentException("minAllowed (" + minAllowed + ") cannot exceed maxAllowed (" + maxAllowed + ")");
            }
            this.minAllowed = minAllowed;
            this.maxAllowed = maxAllowed;
            return this;
        }

        /**
         * Enforces a minimum distance {@code max - min >= minSpan}.
         */
        public Builder minSpan(int minSpan) {
            if (minSpan < 0) {
                throw new IllegalArgumentException("minSpan cannot be negative: " + minSpan);
            }
            this.minSpan = minSpan;
            return this;
        }

        @Override
        protected Builder self() {
            return this;
        }

        @Override
        protected Codec<IntRange> resolveCodec() {
            return IntRange.CODEC;
        }

        @Override
        protected Property<IntRange> buildProperty(PropertySpec<IntRange> spec) {
            if ((long) this.maxAllowed - (long) this.minAllowed < this.minSpan) {
                throw new IllegalArgumentException(
                        "Allowed bounds [" + this.minAllowed + ".." + this.maxAllowed
                                + "] are narrower than minSpan (" + this.minSpan + ") for '" + this.context.resourceName() + "'"
                );
            }
            return new IntRangeProperty(spec, this.minAllowed, this.maxAllowed, this.minSpan);
        }
    }
}
