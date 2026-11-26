package johnsmith.configoverhauled.impl.client.gui.entry;

import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.client.gui.entry.AbstractButtonOptionEntry;
import johnsmith.configoverhauled.api.client.gui.screen.ConfigScreen;
import johnsmith.configoverhauled.impl.client.gui.entry.registry.RenderableIcon;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;

import java.util.function.Function;

public abstract class AbstractRegistryEntry<T, V> extends AbstractButtonOptionEntry<V> {
    protected final Registry<T> registry;
    protected final Function<T, RenderableIcon> iconProvider;
    protected final Function<T, Component> nameProvider;

    public AbstractRegistryEntry(Property<V> property, ConfigScreen parentScreen, Minecraft minecraft, Runnable onValueChanged, Registry<T> registry, Function<T, RenderableIcon> iconProvider, Function<T, Component> nameProvider) {
        super(property, parentScreen, minecraft, onValueChanged);
        this.registry = registry;
        this.iconProvider = iconProvider;
        this.nameProvider = nameProvider;
    }
}