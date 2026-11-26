package johnsmith.configoverhauled.impl.client.gui.entry;

import johnsmith.configoverhauled.api.client.gui.entry.AbstractButtonOptionEntry;
import johnsmith.configoverhauled.api.client.gui.screen.ConfigScreen;
import johnsmith.configoverhauled.api.client.input.KeyBindHelper;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.data.KeyBind;
import johnsmith.configoverhauled.impl.client.gui.popup.KeyBindPopup;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * Config list row entry for {@link KeyBind} properties.
 * <p>
 * Displays the formatted binding directly on the primary button and opens {@link KeyBindPopup}
 * immediately on click (no separate detail pencil button).
 */
public class KeyBindEntry extends AbstractButtonOptionEntry<KeyBind> {
    private static final int BUTTON_TEXT_MAX_WIDTH = 65;

    public KeyBindEntry(Property<KeyBind> property, ConfigScreen parentScreen, Minecraft minecraft, Runnable onValueChanged) {
        super(property, parentScreen, minecraft, onValueChanged);
        this.widget.active = true;
    }

    @Override
    protected boolean hasDetailPopup() {
        return false;
    }

    @Override
    protected void updateWidgetValue() {
        if (this.widget == null) {
            return;
        }
        KeyBind current = this.property.get();
        Component fullLabel = KeyBindHelper.getDisplayName(current);
        String trimmed = this.ellipsize(fullLabel.getString(), BUTTON_TEXT_MAX_WIDTH);
        if (current == null || current.isUnbound()) {
            this.widget.setMessage(Component.literal(trimmed).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        } else {
            this.widget.setMessage(Component.literal(trimmed));
        }
    }

    @Override
    protected void openSelectionScreen(KeyBind currentValue) {
        this.parentScreen.openPopup(new KeyBindPopup(
                this.parentScreen,
                this.minecraft,
                this.property,
                currentValue,
                this.isLocked,
                this::applySelection
        ));
    }

    @Override
    protected String formatTooltipValue(KeyBind value) {
        return KeyBindHelper.getDisplayName(value).getString();
    }

    @Override
    public void extractContent(@NotNull GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, boolean isHovering, float partialTick) {
        super.extractContent(guiGraphics, mouseX, mouseY, isHovering, partialTick);

        if (this.widget.isMouseOver(mouseX, mouseY)) {
            KeyBind effective = this.getEffectiveValue();
            List<FormattedCharSequence> lines = new ArrayList<>(2);
            lines.add(Component.translatable("config_overhauled.word.value")
                    .append(Component.literal(": "))
                    .append(KeyBindHelper.getDisplayName(effective))
                    .getVisualOrderText());
            lines.add(Component.translatable(this.isLocked
                            ? "config_overhauled.popup.keybind.inspect_tooltip"
                            : "config_overhauled.popup.keybind.edit_tooltip")
                    .withStyle(ChatFormatting.GRAY)
                    .getVisualOrderText());
            this.parentScreen.setDeferredTooltip(lines);
        }
    }

    private String ellipsize(String text, int maxWidth) {
        if (text == null || text.isEmpty() || this.minecraft.font.width(text) <= maxWidth) {
            return text == null ? "" : text;
        }
        String ellipsis = "...";
        int ellipsisW = this.minecraft.font.width(ellipsis);
        if (maxWidth <= ellipsisW) {
            return this.minecraft.font.plainSubstrByWidth(text, maxWidth);
        }
        return this.minecraft.font.plainSubstrByWidth(text, maxWidth - ellipsisW).stripTrailing() + ellipsis;
    }
}
