package johnsmith.configoverhauled.impl.client.gui.registry;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import johnsmith.configoverhauled.Constants;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.core.property.PropertyType;
import johnsmith.configoverhauled.api.client.gui.entry.ConfigEntry;
import johnsmith.configoverhauled.api.client.gui.factory.WidgetFactory;
import johnsmith.configoverhauled.api.client.gui.registry.WidgetRegistry;
import johnsmith.configoverhauled.api.client.gui.screen.ConfigScreen;
import johnsmith.configoverhauled.impl.client.gui.entry.*;
import johnsmith.configoverhauled.impl.client.gui.entry.bounded.*;
import johnsmith.configoverhauled.impl.client.gui.entry.registry.BlockEntry;
import johnsmith.configoverhauled.impl.client.gui.entry.registry.BlockListEntry;
import johnsmith.configoverhauled.impl.client.gui.entry.registry.ItemEntry;
import johnsmith.configoverhauled.impl.client.gui.entry.registry.ItemListEntry;
import johnsmith.configoverhauled.impl.core.state.DefaultProperty;

import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;

public class DefaultWidgetRegistry implements WidgetRegistry {
    private static final DefaultWidgetRegistry GLOBAL = createGlobal();
    private static final Map<String, DefaultWidgetRegistry> MOD_REGISTRIES = new ConcurrentHashMap<>();

    private final @Nullable DefaultWidgetRegistry parent;
    private final boolean globalScope;
    private final Set<Class<?>> lockedClasses = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Map<Class<?>, WidgetFactory<?>> classRegistry = new ConcurrentHashMap<>();
    private final Map<PropertyType<?, ?>, WidgetFactory<?>> typeRegistry = new ConcurrentHashMap<>();
    private final Map<Class<?>, Optional<WidgetFactory<?>>> classLookupCache = new ConcurrentHashMap<>();
    private final AtomicLong mutationCounter = new AtomicLong();
    private volatile long seenParentVersion = -1L;

    private static DefaultWidgetRegistry createGlobal() {
        DefaultWidgetRegistry global = new DefaultWidgetRegistry(null, true);
        global.registerDefaults();
        return global;
    }

    public static WidgetRegistry global() {
        return GLOBAL;
    }

    public static WidgetRegistry forMod(String modId) {
        return forModInternal(modId);
    }

    private static DefaultWidgetRegistry forModInternal(String modId) {
        if (modId == null || modId.isBlank()) {
            throw new IllegalArgumentException("modId cannot be null or blank");
        }
        return MOD_REGISTRIES.computeIfAbsent(modId, id -> new DefaultWidgetRegistry(GLOBAL, false));
    }

    /**
     * Creates a screen-local registry chained as {@code Screen -> Mod (forMod(modId)) -> Global}.
     */
    public static DefaultWidgetRegistry createScreenRegistry(String modId) {
        return new DefaultWidgetRegistry(forModInternal(modId), false);
    }

    /**
     * Creates a screen-local registry that inherits all built-in and globally registered factories
     * from {@link WidgetRegistry#global()}, while allowing per-screen overrides without mutating global state.
     */
    public DefaultWidgetRegistry() {
        this(GLOBAL, false);
    }

    public DefaultWidgetRegistry(@Nullable DefaultWidgetRegistry parent) {
        this(parent, false);
    }

    private DefaultWidgetRegistry(@Nullable DefaultWidgetRegistry parent, boolean globalScope) {
        this.parent = parent;
        this.globalScope = globalScope;
    }

    @Override
    public <P extends Property<?>> void register(Class<P> propertyClass, WidgetFactory<? super P> factory) {
        Objects.requireNonNull(propertyClass, "Property class cannot be null");
        Objects.requireNonNull(factory, "Widget factory cannot be null");
        if (this.globalScope && this.lockedClasses.contains(propertyClass)) {
            throw new IllegalArgumentException(
                    "Cannot globally overwrite built-in widget registration for '" + propertyClass.getName()
                            + "'. Use WidgetRegistry.forMod(modId).register(...) to customize built-in widgets for your own mod."
            );
        }
        WidgetFactory<?> previous = this.classRegistry.put(propertyClass, factory);
        if (this.globalScope && previous != null && previous != factory) {
            Constants.LOG.warn(
                    "Global WidgetRegistry collision for property class '{}': replacing factory {} with {}. "
                            + "To avoid collisions between unrelated mods, define a dedicated Property subclass/PropertyType or use WidgetRegistry.forMod(modId).",
                    propertyClass.getName(),
                    previous.getClass().getName(),
                    factory.getClass().getName()
            );
        }
        this.classLookupCache.clear();
        this.mutationCounter.incrementAndGet();
    }

    @Override
    public <T> void register(PropertyType<T, ?> propertyType, WidgetFactory<Property<T>> factory) {
        Objects.requireNonNull(propertyType, "PropertyType cannot be null");
        Objects.requireNonNull(factory, "Widget factory cannot be null");
        WidgetFactory<?> previous = this.typeRegistry.put(propertyType, factory);
        if (this.globalScope && previous != null && previous != factory) {
            Constants.LOG.warn(
                    "Global WidgetRegistry collision for PropertyType '{}': replacing factory {} with {}.",
                    propertyType.getClass().getName(),
                    previous.getClass().getName(),
                    factory.getClass().getName()
            );
        }
        this.mutationCounter.incrementAndGet();
    }

    @Override
    public boolean hasFactory(Class<?> propertyClass) {
        if (propertyClass == null) {
            return false;
        }
        return this.resolveClassFactory(propertyClass) != null;
    }

    @Override
    public boolean hasFactory(PropertyType<?, ?> propertyType) {
        if (propertyType == null) {
            return false;
        }
        for (DefaultWidgetRegistry current = this; current != null; current = current.parent) {
            if (current.typeRegistry.containsKey(propertyType)) {
                return true;
            }
        }
        return false;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> ConfigEntry createEntry(Property<T> property, ConfigScreen screen, Minecraft mc, Runnable callback) {
        Objects.requireNonNull(property, "Property cannot be null");
        Property<T> canonical = property.canonicalProperty();
        WidgetFactory<Property<T>> factory = (WidgetFactory<Property<T>>) this.resolveFactory(canonical);
        if (factory == null) {
            throw new IllegalStateException("No widget factory registered for property type: " + canonical.getClass().getName());
        }
        return factory.create(canonical, screen, mc, callback);
    }

    private long effectiveVersion() {
        long own = this.mutationCounter.get();
        return this.parent == null ? own : own + 31L * this.parent.effectiveVersion();
    }

    private void syncCacheWithParent() {
        if (this.parent != null) {
            long currentParentVersion = this.parent.effectiveVersion();
            if (currentParentVersion != this.seenParentVersion) {
                this.classLookupCache.clear();
                this.seenParentVersion = currentParentVersion;
            }
        }
    }

    /**
     * Resolves a factory tier-by-tier ({@code Screen -> Screen Mod -> Owning Mod (when mirrored) -> Global}).
     * Within each tier, {@link PropertyType} token matches take precedence over class/supertype matches.
     */
    private @Nullable WidgetFactory<?> resolveFactory(Property<?> property) {
        Optional<PropertyType<?, ?>> token = property.propertyType();
        Class<?> propertyClass = property.getClass();

        DefaultWidgetRegistry ownerModRegistry = null;
        if (property.parentGroup() != null) {
            ownerModRegistry = MOD_REGISTRIES.get(property.parentGroup().manager().modId());
        }

        boolean visitedOwnerMod = false;
        for (DefaultWidgetRegistry tier = this; tier != null; tier = tier.parent) {
            if (tier.globalScope && ownerModRegistry != null && !visitedOwnerMod) {
                WidgetFactory<?> fromOwnerMod = lookupInTier(ownerModRegistry, token, propertyClass);
                if (fromOwnerMod != null) {
                    return fromOwnerMod;
                }
            }
            if (tier == ownerModRegistry) {
                visitedOwnerMod = true;
            }
            WidgetFactory<?> found = lookupInTier(tier, token, propertyClass);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static @Nullable WidgetFactory<?> lookupInTier(
            DefaultWidgetRegistry tier,
            Optional<PropertyType<?, ?>> token,
            Class<?> propertyClass
    ) {
        if (token.isPresent()) {
            WidgetFactory<?> byType = tier.typeRegistry.get(token.get());
            if (byType != null) {
                return byType;
            }
        }
        return lookupInMap(tier.classRegistry, propertyClass);
    }

    private @Nullable WidgetFactory<?> resolveClassFactory(Class<?> propertyClass) {
        this.syncCacheWithParent();
        return this.classLookupCache.computeIfAbsent(propertyClass, cls -> {
            WidgetFactory<?> local = lookupInMap(this.classRegistry, cls);
            if (local != null) {
                return Optional.of(local);
            }
            if (this.parent != null) {
                WidgetFactory<?> inherited = this.parent.resolveClassFactory(cls);
                if (inherited != null) {
                    return Optional.of(inherited);
                }
            }
            return Optional.empty();
        }).orElse(null);
    }

    private static @Nullable WidgetFactory<?> lookupInMap(Map<Class<?>, WidgetFactory<?>> map, Class<?> propertyClass) {
        if (map.isEmpty()) {
            return null;
        }
        // 1. Exact class match, then concrete superclass chain
        for (Class<?> current = propertyClass; current != null && current != Object.class; current = current.getSuperclass()) {
            WidgetFactory<?> exact = map.get(current);
            if (exact != null) {
                return exact;
            }
        }
        // 2. Breadth-first interface search across the class and its superclasses
        Deque<Class<?>> interfaceQueue = new ArrayDeque<>();
        Set<Class<?>> visited = new HashSet<>();
        for (Class<?> current = propertyClass; current != null && current != Object.class; current = current.getSuperclass()) {
            for (Class<?> iface : current.getInterfaces()) {
                if (visited.add(iface)) {
                    interfaceQueue.add(iface);
                }
            }
        }
        while (!interfaceQueue.isEmpty()) {
            Class<?> iface = interfaceQueue.poll();
            WidgetFactory<?> found = map.get(iface);
            if (found != null) {
                return found;
            }
            for (Class<?> superIface : iface.getInterfaces()) {
                if (visited.add(superIface)) {
                    interfaceQueue.add(superIface);
                }
            }
        }
        return null;
    }

    private <P extends Property<?>> void registerLockedBuiltin(Class<P> propertyClass, WidgetFactory<? super P> factory) {
        this.register(propertyClass, factory);
        this.lockedClasses.add(propertyClass);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void registerDefaults() {
        this.registerLockedBuiltin(DefaultProperty.Boolean.class, BooleanEntry::new);
        this.registerLockedBuiltin(DefaultProperty.RGBColor.class, RGBColorEntry::new);
        this.registerLockedBuiltin(DefaultProperty.ARGBColor.class, ARGBColorEntry::new);
        this.registerLockedBuiltin(DefaultProperty.Double.class, DoubleEntry::new);
        this.registerLockedBuiltin(DefaultProperty.Float.class, FloatEntry::new);
        this.registerLockedBuiltin(DefaultProperty.Integer.class, IntegerEntry::new);
        this.registerLockedBuiltin(DefaultProperty.Long.class, LongEntry::new);
        this.registerLockedBuiltin(DefaultProperty.String.class, StringEntry::new);
        this.registerLockedBuiltin(DefaultProperty.Enum.class, (WidgetFactory) EnumEntry::new);
        this.registerLockedBuiltin(DefaultProperty.List.class, (WidgetFactory) ListEntry::new);
        this.registerLockedBuiltin(DefaultProperty.Block.class, (WidgetFactory) BlockEntry::new);
        this.registerLockedBuiltin(DefaultProperty.Item.class, (WidgetFactory) ItemEntry::new);
        this.registerLockedBuiltin(DefaultProperty.Blocks.class, (WidgetFactory) BlockListEntry::new);
        this.registerLockedBuiltin(DefaultProperty.Items.class, (WidgetFactory) ItemListEntry::new);
        this.registerLockedBuiltin(DefaultProperty.KeyBind.class, KeyBindEntry::new);
    }
}