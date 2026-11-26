package johnsmith.configoverhauled.api.core.property;

import johnsmith.configoverhauled.api.core.Group;

import com.mojang.serialization.Codec;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Style;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * Reusable F-Bounded base builder implementing all shared {@link Group.IOptionalStep} modifiers
 * (multi-line chained comments, translation key, label styling, composable validators, and listeners).
 * <p>
 * Both Config Overhauled's built-in specialized builders and third-party {@link PropertyType}
 * builders can extend this class so they only need to define their type-specific fluent methods
 * and {@link #buildProperty(PropertySpec)}.
 *
 * @param <T> The underlying data type managed by the property.
 * @param <B> The concrete F-Bounded builder self-type.
 */
public abstract class AbstractPropertyBuilder<T, B extends Group.IOptionalStep<T, B>> implements Group.IOptionalStep<T, B> {
    protected final PropertyBuildContext context;
    protected final T defaultValue;
    private final List<String> comments = new ArrayList<>();
    private @Nullable String customTranslationKey;
    private Style labelStyle = Style.EMPTY;
    private final List<PropertySpec.ValidationRule<T>> validators = new ArrayList<>();
    private final List<Property.Listener> listeners = new ArrayList<>();
    private final List<Consumer<T>> valueListeners = new ArrayList<>();
    private final List<BiConsumer<T, T>> transitionListeners = new ArrayList<>();

    protected AbstractPropertyBuilder(PropertyBuildContext context, T defaultValue) {
        this.context = Objects.requireNonNull(context, "PropertyBuildContext cannot be null");
        this.defaultValue = Objects.requireNonNull(defaultValue, "Default value cannot be null");
    }

    protected abstract B self();

    protected abstract Codec<T> resolveCodec();

    protected abstract Property<T> buildProperty(PropertySpec<T> spec);

    protected PropertySpec<T> buildSpec() {
        return this.context.specBuilder(this.defaultValue, this.resolveCodec())
                .comments(this.comments)
                .translationKey(this.customTranslationKey)
                .labelStyle(this.labelStyle)
                .validators(this.validators)
                .listeners(this.listeners)
                .valueListeners(this.valueListeners)
                .transitionListeners(this.transitionListeners)
                .build();
    }

    @Override
    public B withComment(String comment) {
        if (comment != null && !comment.isEmpty()) {
            this.comments.add(comment);
        }
        return this.self();
    }

    @Override
    public B withTranslationKey(String translationKey) {
        this.customTranslationKey = translationKey;
        return this.self();
    }

    @Override
    public B withLabelStyle(Style style) {
        if (style != null) {
            this.labelStyle = style.applyTo(this.labelStyle);
        }
        return this.self();
    }

    @Override
    public B withLabelStyle(UnaryOperator<Style> styleUpdater) {
        Objects.requireNonNull(styleUpdater, "Style updater cannot be null");
        Style updated = styleUpdater.apply(this.labelStyle);
        this.labelStyle = updated != null ? updated : Style.EMPTY;
        return this.self();
    }

    @Override
    public B withLabelStyle(ChatFormatting... formats) {
        if (formats != null && formats.length > 0) {
            this.labelStyle = this.labelStyle.applyFormats(formats);
        }
        return this.self();
    }

    @Override
    public B withValidator(Predicate<T> validator) {
        return this.withValidator(validator, null);
    }

    @Override
    public B withValidator(Predicate<T> validator, @Nullable String failureMessage) {
        Objects.requireNonNull(validator, "Validator predicate cannot be null");
        this.validators.add(new PropertySpec.ValidationRule<>(validator, failureMessage));
        return this.self();
    }

    @Override
    public B onChanged(Property.Listener listener) {
        Objects.requireNonNull(listener, "Property listener cannot be null");
        this.listeners.add(listener);
        return this.self();
    }

    @Override
    public B onChanged(Consumer<T> listener) {
        Objects.requireNonNull(listener, "Property value listener cannot be null");
        this.valueListeners.add(listener);
        return this.self();
    }

    @Override
    public B onChanged(BiConsumer<T, T> listener) {
        Objects.requireNonNull(listener, "Property transition listener cannot be null");
        this.transitionListeners.add(listener);
        return this.self();
    }

    @Override
    public Group.IMirrorableStep<T> allowMirroring() {
        return new MirrorableStep<>(this);
    }

    @Override
    public Property<T> register() {
        Property<T> property = this.buildProperty(this.buildSpec());
        return this.context.register(property);
    }

    private static final class MirrorableStep<T> implements Group.IMirrorableStep<T> {
        private final AbstractPropertyBuilder<T, ?> delegate;

        private MirrorableStep(AbstractPropertyBuilder<T, ?> delegate) {
            this.delegate = delegate;
        }

        @Override
        public Group.IMirrorableStep<T> withComment(String comment) {
            this.delegate.withComment(comment);
            return this;
        }

        @Override
        public Group.IMirrorableStep<T> withTranslationKey(String translationKey) {
            this.delegate.withTranslationKey(translationKey);
            return this;
        }

        @Override
        public Group.IMirrorableStep<T> withLabelStyle(Style style) {
            this.delegate.withLabelStyle(style);
            return this;
        }

        @Override
        public Group.IMirrorableStep<T> withLabelStyle(UnaryOperator<Style> styleUpdater) {
            this.delegate.withLabelStyle(styleUpdater);
            return this;
        }

        @Override
        public Group.IMirrorableStep<T> withLabelStyle(ChatFormatting... formats) {
            this.delegate.withLabelStyle(formats);
            return this;
        }

        @Override
        public Group.IMirrorableStep<T> withValidator(Predicate<T> validator) {
            this.delegate.withValidator(validator);
            return this;
        }

        @Override
        public Group.IMirrorableStep<T> withValidator(Predicate<T> validator, @Nullable String failureMessage) {
            this.delegate.withValidator(validator, failureMessage);
            return this;
        }

        @Override
        public Group.IMirrorableStep<T> onChanged(Property.Listener listener) {
            this.delegate.onChanged(listener);
            return this;
        }

        @Override
        public Group.IMirrorableStep<T> onChanged(Consumer<T> listener) {
            this.delegate.onChanged(listener);
            return this;
        }

        @Override
        public Group.IMirrorableStep<T> onChanged(BiConsumer<T, T> listener) {
            this.delegate.onChanged(listener);
            return this;
        }

        @Override
        public MirrorableProperty<T> register() {
            return new MirrorablePropertyHandle<>(this.delegate.register());
        }
    }
}
