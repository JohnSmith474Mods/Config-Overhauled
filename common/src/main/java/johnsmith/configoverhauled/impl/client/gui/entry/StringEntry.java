package johnsmith.configoverhauled.impl.client.gui.entry;

import java.util.ArrayList;
import java.util.List;

import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.client.gui.screen.ConfigScreen;
import johnsmith.configoverhauled.impl.client.gui.popup.StringDetailPopup;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import org.jetbrains.annotations.NotNull;

public class StringEntry extends AbstractTextEntry<String> {
    public StringEntry(Property<String> property, ConfigScreen parentScreen, Minecraft minecraft, Runnable onValueChanged) {
        super(property, parentScreen, minecraft, onValueChanged);
        this.updateWidgetValue();
    }

    @Override
    protected void setupEditBox(EditBox box) {
        box.setResponder(s -> box.setTextColor(this.property.isValidValue(s) ? 0xFFFFFFFF : 0xFFFF0000));
    }

    @Override
    protected void applyInput(String input) {
        if (this.property.isValidValue(input)) {
            this.setValue(input);
            this.widget.setTextColor(0xFFFFFFFF);
        } else {
            this.restoreCurrentValue();
        }
    }

    @Override
    protected void updateWidgetValue() {
        this.widget.setValue(this.property.get());
        this.widget.setTextColor(0xFFFFFFFF);
        this.widget.setCursorPosition(0);
        this.widget.setHighlightPos(0);
    }

    @Override
    protected void openDetailPopup() {
        this.parentScreen.openPopup(new StringDetailPopup(
                this.parentScreen,
                this.minecraft,
                this.property,
                this.widget.getValue(),
                this.isLocked,
                this::applyPopupValue
        ));
    }

    @Override
    protected Component getDefaultValueTooltip() {
        return Component.literal("Default: \"" + this.property.defaultValue() + "\"");
    }

    protected Component getContentPreview() {
        return Component.literal("\"" + this.property.get() + "\"");
    }

    @Override
    public void extractContent(@NotNull GuiGraphicsExtractor guiGraphicsExtractor, int mouseX, int mouseY, boolean isHovering, float partialTick) {
        super.extractContent(guiGraphicsExtractor, mouseX, mouseY, isHovering, partialTick);

        if (this.widget.isMouseOver(mouseX, mouseY)) {
            List<FormattedCharSequence> tooltip = new ArrayList<>(2);
            tooltip.add(this.getContentPreview().getVisualOrderText());
            this.property.validateValue(this.widget.getValue()).ifPresent(error ->
                    tooltip.add(Component.literal(error).withStyle(ChatFormatting.RED).getVisualOrderText())
            );
            this.parentScreen.setDeferredTooltip(tooltip);
        }
    }
}