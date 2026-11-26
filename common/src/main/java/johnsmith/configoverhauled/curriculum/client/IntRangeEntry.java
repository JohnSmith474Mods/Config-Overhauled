package johnsmith.configoverhauled.curriculum.client;

import johnsmith.configoverhauled.api.client.gui.entry.AbstractOptionEntry;
import johnsmith.configoverhauled.api.client.gui.screen.ConfigScreen;
import johnsmith.configoverhauled.curriculum.IntRange;
import johnsmith.configoverhauled.curriculum.IntRangeProperty;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Reference client-side row widget for {@link IntRangeProperty}, extending {@link AbstractOptionEntry}
 * purely from Config Overhauled's public {@code api} package (zero {@code impl} imports).
 * <p>
 * Displays the current interval inline (e.g. {@code 4 .. 12}) and opens {@link IntRangePopup} on click.
 */
public final class IntRangeEntry extends AbstractOptionEntry<IntRange, Button> {
    public IntRangeEntry(IntRangeProperty property, ConfigScreen parentScreen, Minecraft minecraft, Runnable onValueChanged) {
        super(property, parentScreen, minecraft, onValueChanged);
        // Keep the button clickable even when server-locked so players can inspect values in read-only mode
        this.widget.active = true;
        this.updateWidgetValue();
    }

    private IntRangeProperty rangeProperty() {
        return (IntRangeProperty) this.property;
    }

    @Override
    protected Button createWidget() {
        return Button.builder(this.formatButtonLabel(this.property.get()), b -> this.openPopup())
                .bounds(0, 0, 75, 20)
                .createNarration(supplier -> Component.translatable(
                        "gui.narrate.button",
                        Component.translatable(
                                "config_overhauled.narration.property_value",
                                this.labelComponent,
                                this.formatButtonLabel(this.property.get())
                        )
                ))
                .build();
    }

    @Override
    protected void updateWidgetValue() {
        if (this.widget != null) {
            this.widget.setMessage(this.formatButtonLabel(this.property.get()));
        }
    }

    private Component formatButtonLabel(IntRange range) {
        return Component.literal(range.min() + " .. " + range.max());
    }

    private void openPopup() {
        this.parentScreen.openPopup(new IntRangePopup(
                this.parentScreen,
                this.minecraft,
                this.rangeProperty(),
                this.isLocked,
                newRange -> {
                    this.setValue(newRange);
                    this.updateWidgetValue();
                }
        ));
    }

    @Override
    public void extractContent(@NotNull GuiGraphicsExtractor guiGraphicsExtractor, int mouseX, int mouseY, boolean isHovering, float partialTick) {
        super.extractContent(guiGraphicsExtractor, mouseX, mouseY, isHovering, partialTick);

        if (this.widget.isMouseOver(mouseX, mouseY)) {
            IntRange current = this.property.get();
            IntRangeProperty prop = this.rangeProperty();
            List<FormattedCharSequence> lines = new ArrayList<>(3);
            lines.add(Component.translatable("config_overhauled.word.value")
                    .append(Component.literal(": " + current)).getVisualOrderText());
            if (prop.minAllowed() > Integer.MIN_VALUE || prop.maxAllowed() < Integer.MAX_VALUE) {
                lines.add(Component.translatable("config_overhauled.word.range")
                        .append(Component.literal(": [ " + prop.minAllowed() + " - " + prop.maxAllowed() + " ]")).getVisualOrderText());
            }
            if (prop.minSpan() > 0) {
                lines.add(Component.translatable("config_overhauled.popup.int_range.min_span", prop.minSpan()).getVisualOrderText());
            }
            this.parentScreen.setDeferredTooltip(lines);
        }
    }
}
