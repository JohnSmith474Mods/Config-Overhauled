package johnsmith.configoverhauled.impl.client.gui.entry.registry;

import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.client.gui.screen.ConfigScreen;
import johnsmith.configoverhauled.impl.client.gui.entry.AbstractRegistryEntry;
import johnsmith.configoverhauled.impl.client.gui.screen.RegistrySelectionScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;

import java.util.function.Function;

public class RegistryEntry<T> extends AbstractRegistryEntry<T, T> {
    public RegistryEntry(Property<T> property, ConfigScreen parentScreen, Minecraft minecraft, Runnable onValueChanged, Registry<T> registry, Function<T, RenderableIcon> iconProvider, Function<T, Component> nameProvider) {
        super(property, parentScreen, minecraft, onValueChanged, registry, iconProvider, nameProvider);
    }

    @Override
    protected void openSelectionScreen(T currentValue) {
        this.minecraft.gui.setScreen(new RegistrySelectionScreen<>(
                (Screen) this.parentScreen,
                this.labelComponent,
                this.descriptionComponent,
                this.registry,
                currentValue,
                this::applySelection,
                this.iconProvider,
                this.nameProvider
        ));
    }

    @Override
    protected void updateWidgetValue() {
        this.widget.setMessage(this.nameProvider.apply(this.getEffectiveValue()));
    }

    @Override
    protected String formatTooltipValue(T value) {
        return value != null ? this.nameProvider.apply(value).getString() : "null";
    }

    @Override
    protected Component getDefaultValueTooltip() {
        return Component.literal("Default: ").append(this.nameProvider.apply(this.property.defaultValue()));
    }
}