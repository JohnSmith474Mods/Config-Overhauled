package johnsmith.configoverhauled.api.core.property;

import johnsmith.configoverhauled.api.core.Group;

import com.mojang.serialization.Codec;
import johnsmith.configoverhauled.api.data.ConfigScope;
import net.minecraft.network.chat.Style;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Immutable composition object encapsulating all structural metadata, serialization settings,
 * validation rules, and initial lifecycle listeners required to construct a {@link Property}.
 * <p>
 * Replaces positional multi-argument constructors so built-in and third-party {@link AbstractProperty}
 * subclasses remain concise and resilient to future metadata additions.
 *
 * @param <T> The underlying value type managed by the property.
 */
public final class PropertySpec<T> {
    private final String resourceName;
    private final Group parentGroup;
    private final ConfigScope scope;
    private final T defaultValue;
    private final Codec<T> codec;
    private final @Nullable String comment;
    private final @Nullable String customTranslationKey;
    private final Style labelStyle;
    private final List<ValidationRule<T>> validators;
    private final List<Property.Listener> initialListeners;
    private final List<Consumer<T>> initialValueListeners;
    private final List<BiConsumer<T, T>> initialTransitionListeners;
    private final boolean dynamic;
    private final @Nullable PropertyType<?, ?> propertyType;

    private PropertySpec(Builder<T> builder) {
        this.resourceName = Objects.requireNonNull(builder.resourceName, "Property resourceName cannot be null");
        this.parentGroup = Objects.requireNonNull(builder.parentGroup, "Property parentGroup cannot be null");
        this.scope = Objects.requireNonNull(builder.scope, "Property scope cannot be null");
        this.defaultValue = Objects.requireNonNull(builder.defaultValue, "Property defaultValue cannot be null");
        this.codec = Objects.requireNonNull(builder.codec, "Property codec cannot be null");
        this.comment = builder.comments.isEmpty() ? null : String.join("\n", builder.comments);
        this.customTranslationKey = (builder.customTranslationKey == null || builder.customTranslationKey.isBlank())
                ? null
                : builder.customTranslationKey;
        this.labelStyle = builder.labelStyle != null ? builder.labelStyle : Style.EMPTY;
        this.validators = List.copyOf(builder.validators);
        this.initialListeners = List.copyOf(builder.initialListeners);
        this.initialValueListeners = List.copyOf(builder.initialValueListeners);
        this.initialTransitionListeners = List.copyOf(builder.initialTransitionListeners);
        this.dynamic = builder.dynamic;
        this.propertyType = builder.propertyType;
    }

    public String resourceName() {
        return this.resourceName;
    }

    public Group parentGroup() {
        return this.parentGroup;
    }

    public ConfigScope scope() {
        return this.scope;
    }

    public T defaultValue() {
        return this.defaultValue;
    }

    public Codec<T> codec() {
        return this.codec;
    }

    public @Nullable String comment() {
        return this.comment;
    }

    public @Nullable String customTranslationKey() {
        return this.customTranslationKey;
    }

    public Style labelStyle() {
        return this.labelStyle;
    }

    public List<ValidationRule<T>> validators() {
        return this.validators;
    }

    public List<Property.Listener> initialListeners() {
        return this.initialListeners;
    }

    public List<Consumer<T>> initialValueListeners() {
        return this.initialValueListeners;
    }

    public List<BiConsumer<T, T>> initialTransitionListeners() {
        return this.initialTransitionListeners;
    }

    public boolean isDynamic() {
        return this.dynamic;
    }

    public Optional<PropertyType<?, ?>> propertyType() {
        return Optional.ofNullable(this.propertyType);
    }

    public static <T> Builder<T> builder(
            String resourceName,
            Group parentGroup,
            ConfigScope scope,
            T defaultValue,
            Codec<T> codec
    ) {
        return new Builder<>(resourceName, parentGroup, scope, defaultValue, codec);
    }

    /**
     * Pairs a custom validation predicate with an optional human-readable failure reason.
     *
     * @param predicate      Predicate returning {@code true} when the candidate value is valid.
     * @param failureMessage Optional reason displayed in logs or GUI tooltips on failure.
     * @param <T>            The validated value type.
     */
    public record ValidationRule<T>(Predicate<T> predicate, @Nullable String failureMessage) {
        public ValidationRule {
            Objects.requireNonNull(predicate, "Validation predicate cannot be null");
        }

        public String resolvedMessage() {
            return (this.failureMessage != null && !this.failureMessage.isBlank())
                    ? this.failureMessage
                    : "Value failed custom validation";
        }
    }

    /**
     * Mutable builder for constructing an immutable {@link PropertySpec}.
     *
     * @param <T> The underlying value type managed by the property.
     */
    public static final class Builder<T> {
        private final String resourceName;
        private final Group parentGroup;
        private final ConfigScope scope;
        private final T defaultValue;
        private final Codec<T> codec;
        private final List<String> comments = new ArrayList<>();
        private @Nullable String customTranslationKey;
        private Style labelStyle = Style.EMPTY;
        private final List<ValidationRule<T>> validators = new ArrayList<>();
        private final List<Property.Listener> initialListeners = new ArrayList<>();
        private final List<Consumer<T>> initialValueListeners = new ArrayList<>();
        private final List<BiConsumer<T, T>> initialTransitionListeners = new ArrayList<>();
        private boolean dynamic = false;
        private @Nullable PropertyType<?, ?> propertyType;

        private Builder(String resourceName, Group parentGroup, ConfigScope scope, T defaultValue, Codec<T> codec) {
            this.resourceName = resourceName;
            this.parentGroup = parentGroup;
            this.scope = scope;
            this.defaultValue = defaultValue;
            this.codec = codec;
        }

        public Builder<T> comment(@Nullable String comment) {
            if (comment != null && !comment.isEmpty()) {
                this.comments.add(comment);
            }
            return this;
        }

        public Builder<T> comments(List<String> comments) {
            if (comments != null) {
                for (String line : comments) {
                    this.comment(line);
                }
            }
            return this;
        }

        public Builder<T> translationKey(@Nullable String translationKey) {
            this.customTranslationKey = translationKey;
            return this;
        }

        public Builder<T> labelStyle(@Nullable Style labelStyle) {
            this.labelStyle = labelStyle != null ? labelStyle : Style.EMPTY;
            return this;
        }

        public Builder<T> validator(Predicate<T> predicate, @Nullable String failureMessage) {
            this.validators.add(new ValidationRule<>(predicate, failureMessage));
            return this;
        }

        public Builder<T> validators(List<ValidationRule<T>> rules) {
            if (rules != null) {
                this.validators.addAll(rules);
            }
            return this;
        }

        public Builder<T> listener(Property.Listener listener) {
            if (listener != null) {
                this.initialListeners.add(listener);
            }
            return this;
        }

        public Builder<T> listeners(List<Property.Listener> listeners) {
            if (listeners != null) {
                for (Property.Listener listener : listeners) {
                    this.listener(listener);
                }
            }
            return this;
        }

        public Builder<T> valueListener(Consumer<T> listener) {
            if (listener != null) {
                this.initialValueListeners.add(listener);
            }
            return this;
        }

        public Builder<T> valueListeners(List<Consumer<T>> listeners) {
            if (listeners != null) {
                for (Consumer<T> listener : listeners) {
                    this.valueListener(listener);
                }
            }
            return this;
        }

        public Builder<T> transitionListener(BiConsumer<T, T> listener) {
            if (listener != null) {
                this.initialTransitionListeners.add(listener);
            }
            return this;
        }

        public Builder<T> transitionListeners(List<BiConsumer<T, T>> listeners) {
            if (listeners != null) {
                for (BiConsumer<T, T> listener : listeners) {
                    this.transitionListener(listener);
                }
            }
            return this;
        }

        public Builder<T> dynamic(boolean dynamic) {
            this.dynamic = dynamic;
            return this;
        }

        public Builder<T> propertyType(@Nullable PropertyType<?, ?> propertyType) {
            this.propertyType = propertyType;
            return this;
        }

        public PropertySpec<T> build() {
            return new PropertySpec<>(this);
        }
    }
}
