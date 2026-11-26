package johnsmith.configoverhauled.api.core.property;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableCommentedConfig;
import com.mojang.serialization.Codec;

import johnsmith.configoverhauled.api.core.ConfigContainer;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.data.ConfigScope;

import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Style;

import java.util.Objects;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Package-private {@link MirrorableProperty} handle delegating to an opted-in canonical {@link Property}.
 * <p>
 * Kept package-private inside {@code api.core.property} so external code cannot fabricate mirrorable
 * handles or invoke {@link AbstractProperty#applyDefaultOverride(String, Object)} on properties
 * that were not opted in via {@link Group.IOptionalStep#allowMirroring()}.
 */
final class MirrorablePropertyHandle<T> implements MirrorableProperty<T> {
    private final Property<T> delegate;

    MirrorablePropertyHandle(Property<T> delegate) {
        Objects.requireNonNull(delegate, "Mirrorable property delegate cannot be null");
        this.delegate = delegate.canonicalProperty();
    }

    @Override
    public Property<T> canonicalProperty() {
        return this.delegate;
    }

    @Override
    public T baseDefaultValue() {
        return this.delegate.baseDefaultValue();
    }

    @Override
    public Optional<String> defaultOverrideOwner() {
        return this.delegate.defaultOverrideOwner();
    }

    @Override
    public boolean overrideDefault(String requestingModId, T newDefault) {
        if (this.delegate instanceof AbstractProperty<T> abstractProperty) {
            return abstractProperty.applyDefaultOverride(requestingModId, newDefault);
        }
        throw new UnsupportedOperationException(
                "Property '" + this.delegate.getUniqueId() + "' (" + this.delegate.getClass().getName()
                        + ") does not extend AbstractProperty and cannot accept default overrides."
        );
    }

    @Override public String resourceName() { return this.delegate.resourceName(); }
    @Override public Group parentGroup() { return this.delegate.parentGroup(); }
    @Override public ConfigContainer container() { return this.delegate.container(); }
    @Override public T defaultValue() { return this.delegate.defaultValue(); }
    @Override public Codec<T> codec() { return this.delegate.codec(); }
    @Override public ConfigScope scope() { return this.delegate.scope(); }
    @Override public String comment() { return this.delegate.comment(); }
    @Override public Style labelStyle() { return this.delegate.labelStyle(); }
    @Override public Optional<PropertyType<?, ?>> propertyType() { return this.delegate.propertyType(); }
    @Override public Optional<String> validateValue(T value) { return this.delegate.validateValue(value); }
    @Override public boolean isValidValue(T value) { return this.delegate.isValidValue(value); }
    @Override public boolean isDynamic() { return this.delegate.isDynamic(); }
    @Override public String translationKey() { return this.delegate.translationKey(); }
    @Override public String legacyTranslationKey() { return this.delegate.legacyTranslationKey(); }
    @Override public String descriptionTranslationKey() { return this.delegate.descriptionTranslationKey(); }
    @Override public String legacyDescriptionTranslationKey() { return this.delegate.legacyDescriptionTranslationKey(); }
    @Override public String configPath() { return this.delegate.configPath(); }
    @Override public String getUniqueId() { return this.delegate.getUniqueId(); }
    @Override public T get() { return this.delegate.get(); }
    @Override public void set(T newValue) { this.delegate.set(newValue); }
    @Override public void acceptAuthoritativeUpdate(Tag tag) { this.delegate.acceptAuthoritativeUpdate(tag); }
    @Override public void onSync(T serverValue) { this.delegate.onSync(serverValue); }
    @Override public void onDisconnect() { this.delegate.onDisconnect(); }
    @Override public void onServerDetach() { this.delegate.onServerDetach(); }
    @Override public Tag encodeValueToNbt() { return this.delegate.encodeValueToNbt(); }
    @Override public void decodeValueFromNbt(Tag tag) { this.delegate.decodeValueFromNbt(tag); }
    @Override public void load(UnmodifiableCommentedConfig config) { this.delegate.load(config); }
    @Override public void save(CommentedConfig config) { this.delegate.save(config); }
    @Override public void addListener(Listener listener) { this.delegate.addListener(listener); }
    @Override public Listener addListener(Consumer<T> listener) { return this.delegate.addListener(listener); }
    @Override public Listener addListener(BiConsumer<T, T> listener) { return this.delegate.addListener(listener); }
    @Override public void removeListener(Listener listener) { this.delegate.removeListener(listener); }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Property<?> other)) {
            return false;
        }
        return this.delegate.equals(other.canonicalProperty());
    }

    @Override
    public int hashCode() {
        return this.delegate.hashCode();
    }

    @Override
    public String toString() {
        return "MirrorableProperty[" + this.parentGroup().manager().modId() + ":" + this.getUniqueId() + "]";
    }
}
