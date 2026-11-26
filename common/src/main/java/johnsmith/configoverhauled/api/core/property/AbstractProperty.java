package johnsmith.configoverhauled.api.core.property;

import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.core.ConfigEditSession;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableCommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JavaOps;

import johnsmith.configoverhauled.Constants;
import johnsmith.configoverhauled.api.data.ConfigScope;

import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Style;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Public extensible base implementation of {@link Property} backed by a composed {@link PropertySpec}.
 * <p>
 * Third-party mods introducing custom property types via {@link PropertyType} can extend this class
 * directly to inherit full TOML persistence, NBT synchronization, hierarchical addressing,
 * multi-line comment formatting, composable validation, and weak-referenced listener broadcasting.
 *
 * @param <T> The underlying data type managed by this property.
 */
public abstract class AbstractProperty<T> implements Property<T> {
    private final PropertySpec<T> spec;
    private volatile @Nullable T overriddenDefaultValue = null;
    private volatile @Nullable String defaultOverrideOwner = null;
    private volatile boolean loadedFromDisk = false;
    private T diskValue;
    private volatile T runtimeValue;
    private boolean isSynced = false;
    private @Nullable String customTranslationKey;
    private final Set<Listener> listeners = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    // Strong references for builder-attached and Consumer/BiConsumer lambda listeners so they are not prematurely GC'd
    private final List<Listener> persistentListeners = Collections.synchronizedList(new ArrayList<>());

    protected AbstractProperty(PropertySpec<T> spec) {
        this.spec = Objects.requireNonNull(spec, "PropertySpec cannot be null");
        this.diskValue = spec.defaultValue();
        this.runtimeValue = spec.defaultValue();
        this.customTranslationKey = spec.customTranslationKey();
        for (Listener listener : spec.initialListeners()) {
            this.registerPersistentListener(listener);
        }
        for (Consumer<T> valueListener : spec.initialValueListeners()) {
            this.addListener(valueListener);
        }
        for (BiConsumer<T, T> transitionListener : spec.initialTransitionListeners()) {
            this.addListener(transitionListener);
        }
    }

    protected PropertySpec<T> spec() {
        return this.spec;
    }

    @Override
    public String resourceName() {
        return this.spec.resourceName();
    }

    @Override
    public Group parentGroup() {
        return this.spec.parentGroup();
    }

    @Override
    public T defaultValue() {
        T override = this.overriddenDefaultValue;
        return override != null ? override : this.spec.defaultValue();
    }

    @Override
    public T baseDefaultValue() {
        return this.spec.defaultValue();
    }

    @Override
    public Optional<String> defaultOverrideOwner() {
        return Optional.ofNullable(this.defaultOverrideOwner);
    }

    /**
     * Package-private hook invoked exclusively by {@link MirrorablePropertyHandle#overrideDefault(String, Object)}.
     * Validates {@code newDefault}, applies the default override, updates untouched/fresh values, and
     * re-saves the owning container scope if already initialized.
     */
    boolean applyDefaultOverride(String requestingModId, T newDefault) {
        if (requestingModId == null || requestingModId.isBlank()) {
            throw new IllegalArgumentException("Requesting mod ID cannot be null or blank");
        }
        if (newDefault == null) {
            Constants.LOG.warn(
                    "Rejected null default override from '{}' for '{}:{}'.",
                    requestingModId, this.parentGroup().manager().modId(), this.getUniqueId()
            );
            return false;
        }
        Optional<String> validationError = this.validateValue(newDefault);
        if (validationError.isPresent()) {
            Constants.LOG.warn(
                    "Rejected invalid default override '{}' from '{}' for '{}:{}': {}",
                    newDefault, requestingModId, this.parentGroup().manager().modId(), this.getUniqueId(), validationError.get()
            );
            return false;
        }

        T previousEffectiveDefault;
        T previousRuntime;
        boolean updatedRuntime = false;
        synchronized (this) {
            String previousOwner = this.defaultOverrideOwner;
            if (previousOwner != null && !previousOwner.equals(requestingModId)) {
                Constants.LOG.warn(
                        "Default value for '{}:{}' was already overridden by '{}' ({}); replacing with '{}' from '{}'.",
                        this.parentGroup().manager().modId(),
                        this.getUniqueId(),
                        previousOwner,
                        this.overriddenDefaultValue,
                        newDefault,
                        requestingModId
                );
            }

            previousEffectiveDefault = this.defaultValue();
            previousRuntime = this.runtimeValue;
            this.overriddenDefaultValue = newDefault;
            this.defaultOverrideOwner = requestingModId;

            if (!this.loadedFromDisk && Objects.equals(this.diskValue, previousEffectiveDefault)) {
                this.diskValue = newDefault;
                if (!this.isSynced && !Objects.equals(this.runtimeValue, newDefault)) {
                    this.runtimeValue = newDefault;
                    updatedRuntime = true;
                }
            }
        }

        if (updatedRuntime) {
            this.notifyChange(previousRuntime, this.runtimeValue);
        }
        this.container().resaveScopeIfInitialized(this.scope());
        return true;
    }

    @Override
    public Codec<T> codec() {
        return this.spec.codec();
    }

    @Override
    public ConfigScope scope() {
        return this.spec.scope();
    }

    @Override
    public String comment() {
        return this.spec.comment();
    }

    @Override
    public Style labelStyle() {
        return this.spec.labelStyle();
    }

    @Override
    public Optional<PropertyType<?, ?>> propertyType() {
        return this.spec.propertyType();
    }

    @Override
    public boolean isDynamic() {
        return this.spec.isDynamic();
    }

    protected void setCustomTranslationKey(@Nullable String customTranslationKey) {
        this.customTranslationKey = (customTranslationKey == null || customTranslationKey.isBlank())
                ? null
                : customTranslationKey;
    }

    @Override
    public String translationKey() {
        if (this.customTranslationKey != null) {
            return this.customTranslationKey;
        }
        return this.parentGroup().translationKey() + "." + this.resourceName();
    }

    @Override
    public String legacyTranslationKey() {
        if (this.customTranslationKey != null) {
            return this.customTranslationKey;
        }
        return this.parentGroup().legacyTranslationKey() + "." + this.resourceName();
    }

    @Override
    public String descriptionTranslationKey() {
        return this.translationKey() + ".tooltip";
    }

    @Override
    public String legacyDescriptionTranslationKey() {
        return this.legacyTranslationKey() + ".tooltip";
    }

    @Override
    public String configPath() {
        return this.parentGroup().category().id() + "." + this.parentGroup().groupPath() + "." + this.resourceName();
    }

    @Override
    public String getUniqueId() {
        return this.parentGroup().container().id() + "." + this.configPath();
    }

    @Override
    public T get() {
        T staged = ConfigEditSession.resolveActiveStagedValue(this);
        return staged != null ? staged : this.runtimeValue;
    }

    protected T rawRuntimeValue() {
        return this.runtimeValue;
    }

    protected T rawDiskValue() {
        return this.diskValue;
    }

    @Override
    public void set(T newValue) {
        T previousValue = this.runtimeValue;
        T validated = this.validate(newValue);
        this.diskValue = validated;
        if (!this.isSynced) {
            this.runtimeValue = validated;
        }
        this.notifyChange(previousValue, this.runtimeValue);
    }

    @Override
    public void acceptAuthoritativeUpdate(Tag tag) {
        this.codec().parse(NbtOps.INSTANCE, tag)
                .resultOrPartial(error -> Constants.LOG.error("Failed to apply OP edit to '{}': {}", this.getUniqueId(), error))
                .ifPresent(val -> {
                    T previousValue = this.runtimeValue;
                    T validated = this.validate(val);
                    this.diskValue = validated;
                    this.runtimeValue = validated;
                    this.notifyChange(previousValue, this.runtimeValue);
                });
    }

    @Override
    public void onSync(T serverValue) {
        if (this.scope() == ConfigScope.CLIENT) {
            Constants.LOG.warn("Ignored server attempt to sync CLIENT-scoped property '{}'.", this.getUniqueId());
            return;
        }
        T previousValue = this.runtimeValue;
        this.runtimeValue = this.validate(serverValue);
        this.isSynced = true;
        this.notifyChange(previousValue, this.runtimeValue);
    }

    @Override
    public void onDisconnect() {
        T previousValue = this.runtimeValue;
        boolean wasSynced = this.isSynced;
        this.runtimeValue = this.diskValue;
        this.isSynced = false;
        if (this.scope() == ConfigScope.LEVEL && this.isDynamic()) {
            this.invalidate();
            this.listeners.clear();
            this.persistentListeners.clear();
            Constants.LOG.info("Removing dynamic LEVEL scoped property: {}", this.getUniqueId());
            this.parentGroup().remove(this);
        } else if (wasSynced && !Objects.equals(previousValue, this.runtimeValue)) {
            this.notifyChange(previousValue, this.runtimeValue);
        }
    }

    @Override
    public void onServerDetach() {
        if (this.scope() != ConfigScope.LEVEL || this.isDynamic()) {
            return;
        }
        T previousValue;
        T resetValue;
        boolean changed = false;
        synchronized (this) {
            this.loadedFromDisk = false;
            resetValue = this.defaultValue();
            previousValue = this.runtimeValue;
            this.diskValue = resetValue;
            if (!this.isSynced && !Objects.equals(previousValue, resetValue)) {
                this.runtimeValue = resetValue;
                changed = true;
            }
        }
        if (changed) {
            this.notifyChange(previousValue, resetValue);
        }
    }

    @Override
    public Tag encodeValueToNbt() {
        return this.codec().encodeStart(NbtOps.INSTANCE, this.get())
                .getOrThrow(error -> new IllegalStateException("Failed to encode property " + this.getUniqueId() + ": " + error));
    }

    @Override
    public void decodeValueFromNbt(Tag tag) {
        this.codec().parse(NbtOps.INSTANCE, tag)
                .resultOrPartial(error -> Constants.LOG.error("Failed to decode property '{}': {}", this.getUniqueId(), error))
                .ifPresent(this::onSync);
    }

    /**
     * Optional subclass hook for coercing or clamping a candidate value (e.g., numeric range clamping)
     * prior to constraint and custom-validator evaluation.
     *
     * @param value The candidate value.
     * @return The coerced value.
     */
    protected T coerce(T value) {
        return value;
    }

    /**
     * Subclass hook for checking type-specific structural constraints (e.g., string max length/pattern,
     * list size bounds/uniqueness).
     *
     * @param value The candidate value.
     * @return {@link Optional#empty()} if valid, or a human-readable failure reason if invalid.
     */
    protected Optional<String> checkConstraints(T value) {
        return Optional.empty();
    }

    @Override
    public Optional<String> validateValue(T value) {
        if (value == null) {
            return Optional.of("Value cannot be null");
        }
        Optional<String> constraintError = this.checkConstraints(value);
        if (constraintError.isPresent()) {
            return constraintError;
        }
        for (PropertySpec.ValidationRule<T> rule : this.spec.validators()) {
            if (!rule.predicate().test(value)) {
                return Optional.of(rule.resolvedMessage());
            }
        }
        return Optional.empty();
    }

    /**
     * Validates and normalizes an incoming value before persisting it to runtime/disk state.
     * Applies {@link #coerce(Object)} first, then evaluates {@link #validateValue(Object)}; if rejected,
     * logs a warning and preserves the current value (or default value if none is valid).
     *
     * @param value The candidate value.
     * @return A valid value to store.
     */
    protected T validate(T value) {
        if (value == null) {
            Constants.LOG.warn("Rejected null value for '{}'; retaining fallback.", this.getUniqueId());
            return this.fallbackValue();
        }
        T coerced = this.coerce(value);
        Optional<String> error = this.validateValue(coerced);
        if (error.isPresent()) {
            Constants.LOG.warn("Rejected invalid value '{}' for '{}': {}", coerced, this.getUniqueId(), error.get());
            return this.fallbackValue();
        }
        return coerced;
    }

    private T fallbackValue() {
        T current = this.runtimeValue;
        return current != null ? current : this.defaultValue();
    }

    @Override
    public void load(UnmodifiableCommentedConfig config) {
        String path = this.configPath();
        if (!config.contains(path)) {
            return;
        }
        Object rawValue = fromNightConfigValue(config.get(path));
        DataResult<T> result = this.codec().parse(JavaOps.INSTANCE, rawValue);

        result.resultOrPartial(error -> Constants.LOG.error("Failed to load config '{}': {}", this.getUniqueId(), error))
                .ifPresent(val -> {
                    T previousValue;
                    boolean changed = false;
                    synchronized (this) {
                        this.loadedFromDisk = true;
                        previousValue = this.runtimeValue;
                        this.diskValue = this.validate(val);
                        if (!this.isSynced) {
                            this.runtimeValue = this.diskValue;
                            changed = !Objects.equals(previousValue, this.runtimeValue);
                        }
                    }
                    if (changed) {
                        this.notifyChange(previousValue, this.runtimeValue);
                    }
                });
    }

    @Override
    public void save(CommentedConfig config) {
        if (config == null) {
            return;
        }
        String path = this.configPath();
        DataResult<Object> result = this.codec().encodeStart(JavaOps.INSTANCE, this.diskValue);

        result.resultOrPartial(error -> Constants.LOG.error("Failed to save config '{}': {}", this.getUniqueId(), error))
                .ifPresent(serialized -> {
                    config.set(path, toNightConfigValue(serialized, config));
                    config.setComment(path, this.buildFormattedComment());
                });
    }

    /**
     * Bridges structured {@link JavaOps} values ({@link Map}s and nested {@link List}s produced by
     * {@code RecordCodecBuilder} or map codecs) into NightConfig {@link CommentedConfig} sub-tables
     * so TOML writers can serialize arbitrary custom {@link Codec} types natively.
     */
    public static Object toNightConfigValue(Object value, CommentedConfig parentConfig) {
        if (value instanceof Map<?, ?> map) {
            CommentedConfig subConfig = parentConfig.createSubConfig();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    subConfig.set(List.of(String.valueOf(entry.getKey())), toNightConfigValue(entry.getValue(), parentConfig));
                }
            }
            return subConfig;
        }
        if (value instanceof List<?> list) {
            List<Object> converted = new ArrayList<>(list.size());
            for (Object element : list) {
                converted.add(toNightConfigValue(element, parentConfig));
            }
            return converted;
        }
        return value;
    }

    /**
     * Bridges NightConfig {@link UnmodifiableConfig} sub-tables (and lists of tables) back into
     * standard {@link Map}s and {@link List}s understood by {@link JavaOps}.
     */
    public static Object fromNightConfigValue(Object value) {
        if (value instanceof UnmodifiableConfig subConfig) {
            Map<String, Object> rawMap = subConfig.valueMap();
            Map<String, Object> converted = new LinkedHashMap<>(rawMap.size());
            for (Map.Entry<String, Object> entry : rawMap.entrySet()) {
                converted.put(entry.getKey(), fromNightConfigValue(entry.getValue()));
            }
            return converted;
        }
        if (value instanceof List<?> list) {
            List<Object> converted = new ArrayList<>(list.size());
            for (Object element : list) {
                converted.add(fromNightConfigValue(element));
            }
            return converted;
        }
        return value;
    }

    protected String buildFormattedComment() {
        StringBuilder builder = new StringBuilder();
        String rawComment = this.comment();
        if (rawComment != null && !rawComment.isEmpty()) {
            String[] lines = rawComment.split("\\R", -1);
            for (String line : lines) {
                builder.append(" ").append(line).append("\n");
            }
        }
        this.appendDefaultValueComment(builder);
        return builder.toString();
    }

    protected void appendDefaultValueComment(StringBuilder builder) {
        builder.append(" Default: ").append(this.defaultValue());
        String owner = this.defaultOverrideOwner;
        if (owner != null) {
            builder.append(" (overridden by ").append(owner)
                    .append("; base default: ").append(this.baseDefaultValue()).append(")");
        }
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Property<?> other)) {
            return false;
        }
        Property<?> canonicalOther = other.canonicalProperty();
        return this.parentGroup().manager().modId().equals(canonicalOther.parentGroup().manager().modId())
                && this.getUniqueId().equals(canonicalOther.getUniqueId());
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.parentGroup().manager().modId(), this.getUniqueId());
    }

    private void registerPersistentListener(Listener listener) {
        if (listener != null) {
            this.persistentListeners.add(listener);
            this.listeners.add(listener);
        }
    }

    @Override
    public void addListener(Listener listener) {
        if (listener != null) {
            this.listeners.add(listener);
        }
    }

    @Override
    public Listener addListener(Consumer<T> listener) {
        Objects.requireNonNull(listener, "Property value listener cannot be null");
        Listener handle = new ValueListenerAdapter(listener);
        this.registerPersistentListener(handle);
        return handle;
    }

    @Override
    public Listener addListener(BiConsumer<T, T> listener) {
        Objects.requireNonNull(listener, "Property transition listener cannot be null");
        Listener handle = new TransitionListenerAdapter(listener, this.runtimeValue);
        this.registerPersistentListener(handle);
        return handle;
    }

    @Override
    public void removeListener(Listener listener) {
        if (listener != null) {
            this.listeners.remove(listener);
            this.persistentListeners.remove(listener);
        }
    }

    protected void invalidate() {
        List<Listener> snapshot;
        synchronized (this.listeners) {
            snapshot = new ArrayList<>(this.listeners);
        }
        for (Listener listener : snapshot) {
            if (listener != null) {
                listener.onPropertyInvalidated();
            }
        }
    }

    protected void notifyChange() {
        List<Listener> snapshot;
        synchronized (this.listeners) {
            snapshot = new ArrayList<>(this.listeners);
        }
        for (Listener listener : snapshot) {
            if (listener != null) {
                listener.onPropertyChanged();
            }
        }
    }

    protected void notifyChange(T oldValue, T newValue) {
        List<Listener> snapshot;
        synchronized (this.listeners) {
            snapshot = new ArrayList<>(this.listeners);
        }
        for (Listener listener : snapshot) {
            if (listener == null) {
                continue;
            }
            if (listener instanceof AbstractProperty<?>.ValueListenerAdapter valueAdapter) {
                @SuppressWarnings("unchecked")
                AbstractProperty<T>.ValueListenerAdapter typed = (AbstractProperty<T>.ValueListenerAdapter) valueAdapter;
                typed.onValue(newValue);
            } else if (listener instanceof AbstractProperty<?>.TransitionListenerAdapter transitionAdapter) {
                @SuppressWarnings("unchecked")
                AbstractProperty<T>.TransitionListenerAdapter typed = (AbstractProperty<T>.TransitionListenerAdapter) transitionAdapter;
                typed.onTransition(oldValue, newValue);
            } else {
                listener.onPropertyChanged();
            }
        }
    }

    private final class ValueListenerAdapter implements Listener {
        private final Consumer<T> delegate;

        private ValueListenerAdapter(Consumer<T> delegate) {
            this.delegate = delegate;
        }

        private void onValue(T newValue) {
            this.delegate.accept(newValue);
        }

        @Override
        public void onPropertyChanged() {
            this.delegate.accept(AbstractProperty.this.get());
        }
    }

    private final class TransitionListenerAdapter implements Listener {
        private final BiConsumer<T, T> delegate;
        private volatile T lastSeen;

        private TransitionListenerAdapter(BiConsumer<T, T> delegate, T initialValue) {
            this.delegate = delegate;
            this.lastSeen = initialValue;
        }

        private void onTransition(T oldValue, T newValue) {
            this.lastSeen = newValue;
            this.delegate.accept(oldValue, newValue);
        }

        @Override
        public void onPropertyChanged() {
            T previous = this.lastSeen;
            T current = AbstractProperty.this.get();
            this.lastSeen = current;
            this.delegate.accept(previous, current);
        }
    }
}
