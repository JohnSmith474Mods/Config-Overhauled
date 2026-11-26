package johnsmith.configoverhauled.api.client.gui.registry;

import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.core.property.PropertyType;
import johnsmith.configoverhauled.api.client.gui.entry.ConfigEntry;
import johnsmith.configoverhauled.api.client.gui.factory.WidgetFactory;
import johnsmith.configoverhauled.api.client.gui.screen.ConfigScreen;
import johnsmith.configoverhauled.impl.client.gui.registry.DefaultWidgetRegistry;

import net.minecraft.client.Minecraft;

/**
 * A client-side registry responsible for mapping {@link Property} types (or {@link PropertyType} tokens)
 * to their corresponding {@link WidgetFactory} implementations.
 * <p>
 * Resolution follows a 3-tier precedence chain:
 * <ol>
 *     <li><b>Screen-local registry</b> — per-screen overrides registered on a {@link ConfigScreen}.</li>
 *     <li><b>Mod-scoped registry</b> ({@link #forMod(String)}) — overrides scoped exclusively to a single mod's config screens.</li>
 *     <li><b>Global registry</b> ({@link #global()}) — built-in defaults (locked against global overwrite) plus
 *         third-party custom property factories shared automatically with dependent mods.</li>
 * </ol>
 * Within each tier, {@link PropertyType} token matches are checked before {@link Property} class/supertype matches,
 * eliminating mapping collisions on shared or generic Minecraft value types.
 */
public interface WidgetRegistry {

    /**
     * Retrieves the shared global client widget registry containing all built-in defaults
     * and third-party custom property factories.
     *
     * @return The global {@link WidgetRegistry} instance.
     */
    static WidgetRegistry global() {
        return DefaultWidgetRegistry.global();
    }

    /**
     * Retrieves (or lazily creates) the mod-scoped {@link WidgetRegistry} for the given {@code modId}.
     * <p>
     * Registrations in a mod-scoped registry override both built-in and global factories exclusively
     * within that mod's config screens, preventing collisions with unrelated mods.
     *
     * @param modId The owning mod's namespace ID.
     * @return The mod-scoped {@link WidgetRegistry}.
     */
    static WidgetRegistry forMod(String modId) {
        return DefaultWidgetRegistry.forMod(modId);
    }

    /**
     * Registers a {@link WidgetFactory} globally by concrete {@link Property} class or interface so every
     * {@link ConfigScreen} (including dependent mods' screens) renders instances automatically.
     * <p>
     * Built-in Config Overhauled property classes cannot be overwritten globally; use {@link #forMod(String)}
     * to customize built-in widgets for a specific mod.
     *
     * @param propertyClass The property class or interface to bind.
     * @param factory       The factory responsible for creating the widget entry.
     * @param <P>           The property type.
     */
    static <P extends Property<?>> void registerGlobal(Class<P> propertyClass, WidgetFactory<? super P> factory) {
        global().register(propertyClass, factory);
    }

    /**
     * Registers a {@link WidgetFactory} globally by {@link PropertyType} token identity so dependent mods
     * using {@link johnsmith.configoverhauled.api.core.Group.ITypeStep#as(PropertyType, Object)} inherit the widget
     * automatically with zero risk of colliding on erased generics or shared Minecraft value types.
     *
     * @param propertyType The custom {@link PropertyType} token.
     * @param factory      The factory responsible for creating the widget entry.
     * @param <T>          The property's underlying value type.
     */
    static <T> void registerGlobal(PropertyType<T, ?> propertyType, WidgetFactory<Property<T>> factory) {
        global().register(propertyType, factory);
    }

    /**
     * Binds a factory to generate widgets for a specific property class (or supertype/interface).
     *
     * @param propertyClass The class or interface of the property.
     * @param factory       The factory responsible for creating the widget for this property type.
     * @param <P>           The property type.
     */
    <P extends Property<?>> void register(Class<P> propertyClass, WidgetFactory<? super P> factory);

    /**
     * Binds a factory to generate widgets for properties constructed with the given {@link PropertyType} token.
     *
     * @param propertyType The {@link PropertyType} token.
     * @param factory      The factory responsible for creating the widget entry.
     * @param <T>          The property's underlying value type.
     */
    <T> void register(PropertyType<T, ?> propertyType, WidgetFactory<Property<T>> factory);

    /**
     * Checks whether a factory can be resolved for the given property class, including via
     * superclass, interface, or parent/global registry fallback.
     *
     * @param propertyClass The property class to inspect.
     * @return {@code true} if a matching factory exists.
     */
    boolean hasFactory(Class<?> propertyClass);

    /**
     * Checks whether a factory can be resolved for the given {@link PropertyType} token
     * across this registry and its parent chain.
     *
     * @param propertyType The {@link PropertyType} token to inspect.
     * @return {@code true} if a matching factory exists.
     */
    boolean hasFactory(PropertyType<?, ?> propertyType);

    /**
     * Looks up the registered factory for the given property (tier-first: Screen -> Mod -> Global;
     * within each tier: {@link PropertyType} token -> exact class -> superclass -> interface BFS)
     * and constructs a new UI entry.
     *
     * @param property The configuration property to create a widget for.
     * @param screen   The configuration screen hosting the widget.
     * @param mc       The active Minecraft client instance.
     * @param callback A callback triggered when the widget updates the property's value.
     * @param <T>      The underlying data type of the property.
     * @return A newly constructed {@link ConfigEntry}.
     * @throws IllegalStateException if no factory is registered for the property's type or class.
     */
    <T> ConfigEntry createEntry(Property<T> property, ConfigScreen screen, Minecraft mc, Runnable callback);
}