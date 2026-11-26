package johnsmith.configoverhauled.impl.client.gui.entry;

import java.util.List;

import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.client.gui.ConfigTextResolver;
import johnsmith.configoverhauled.api.client.gui.screen.ConfigScreen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import org.jetbrains.annotations.NotNull;

public class EnumEntry<E extends Enum<E>> extends OptionEntry<E, CycleButton<E>> {
    public EnumEntry(Property<E> property, ConfigScreen parentScreen, Minecraft minecraft, Runnable onValueChanged) {
        super(property, parentScreen, minecraft, onValueChanged);
        this.updateWidgetValue();
    }

    @Override
    protected CycleButton<E> createWidget() {
        E[] enumConstants = this.property.defaultValue().getDeclaringClass().getEnumConstants();

        CycleButton<E> button = CycleButton.builder((E e) -> ConfigTextResolver.resolveEnumValue(this.property, e), this.property.get())
                .withValues(enumConstants)
                .displayOnlyValue()
                .create(0, 0, 75, 20, this.labelComponent, (b, val) -> this.setValue(val));

        button.setValue(this.property.get());

        return button;
    }

    @Override
    protected void updateWidgetValue() {
        this.widget.setValue(this.property.get());
    }

    @Override
    protected String formatTooltipValue(E value) {
        return ConfigTextResolver.resolveEnumValue(this.property, value).getString();
    }

    @Override
    protected Component getDefaultValueTooltip() {
        return Component.translatable("config_overhauled.word.default")
                .append(Component.literal(": "))
                .append(ConfigTextResolver.resolveEnumValue(this.property, this.property.defaultValue()));
    }

    protected Component getValueRange() {
        E[] values = this.property.defaultValue().getDeclaringClass().getEnumConstants();
        String joinedValues = java.util.Arrays.stream(values)
                .map(e -> ConfigTextResolver.resolveEnumValue(this.property, e).getString())
                .collect(java.util.stream.Collectors.joining(", "));

        return Component.literal(joinedValues);
    }

    @Override
    public void extractContent(@NotNull GuiGraphicsExtractor guiGraphicsExtractor, int mouseX, int mouseY, boolean isHovering, float partialTick) {
        super.extractContent(guiGraphicsExtractor, mouseX, mouseY, isHovering, partialTick);

        if (this.widget.isMouseOver(mouseX, mouseY)) {
            List<FormattedCharSequence> boundsTooltip = List.of(this.getValueRange().getVisualOrderText());
            this.parentScreen.setDeferredTooltip(boundsTooltip);
        }
    }
}