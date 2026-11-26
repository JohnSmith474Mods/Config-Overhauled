package johnsmith.configoverhauled.impl.client.gui.entry.bounded;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import johnsmith.configoverhauled.api.client.gui.screen.ConfigScreen;
import johnsmith.configoverhauled.impl.client.gui.entry.AbstractTextEntry;
import johnsmith.configoverhauled.impl.client.gui.popup.NumericDetailPopup;
import johnsmith.configoverhauled.impl.core.state.DefaultProperty;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public abstract class BoundedEntry<T extends Number & Comparable<T>> extends AbstractTextEntry<T> {
    private static final int VALID_TEXT_COLOR = 0xFFFFFFFF;
    private static final int CONFLICT_TEXT_COLOR = 0xFFFFCC55;
    private static final int INVALID_TEXT_COLOR = 0xFFFF0000;

    private @Nullable T lastObservedValue;
    private @Nullable T lastObservedLowerBound;
    private @Nullable T lastObservedUpperBound;
    private boolean lastObservedConflicted;

    public BoundedEntry(DefaultProperty.Bounded<T> property, ConfigScreen parentScreen, Minecraft minecraft, Runnable onValueChanged) {
        super(property, parentScreen, minecraft, onValueChanged);
        this.snapshotDynamicState();
        this.refreshValidTextColor();
    }

    private void snapshotDynamicState() {
        DefaultProperty.Bounded<T> bounds = this.getBounds();
        this.lastObservedValue = this.property.get();
        this.lastObservedLowerBound = bounds.lowerBound();
        this.lastObservedUpperBound = bounds.upperBound();
        this.lastObservedConflicted = bounds.hasConflictingBounds();
    }

    private int validTextColor() {
        return this.getBounds().hasConflictingBounds() ? CONFLICT_TEXT_COLOR : VALID_TEXT_COLOR;
    }

    private void refreshValidTextColor() {
        if (this.widget != null) {
            this.widget.setTextColor(this.validTextColor());
        }
    }

    protected Boolean isWithinBounds(T value) {
        DefaultProperty.Bounded<T> bounds = this.getBounds();
        return value.compareTo(bounds.lowerBound()) >= 0 && value.compareTo(bounds.upperBound()) <= 0;
    }

    protected DefaultProperty.Bounded<T> getBounds() {
        return (DefaultProperty.Bounded<T>) this.property;
    }

    protected abstract T parse(String input) throws NumberFormatException;

    protected abstract String getRegexFilter();

    protected abstract boolean isPartialInput(String input);

    protected String formatValue(T value) {
        return String.valueOf(value);
    }

    @Override
    protected String formatTooltipValue(T value) {
        return this.formatValue(value);
    }

    @Override
    public boolean isDefault() {
        return Objects.equals(this.property.get(), this.getBounds().effectiveDefaultValue());
    }

    @Override
    public void resetToDefault() {
        if (this.isLocked) {
            return;
        }
        this.setValue(this.getBounds().effectiveDefaultValue());
        this.updateWidgetValue();
        this.snapshotDynamicState();
        this.refreshValidTextColor();
    }

    @Override
    protected Component getDefaultValueTooltip() {
        DefaultProperty.Bounded<T> bounds = this.getBounds();
        T rawDefault = bounds.defaultValue();
        T effectiveDefault = bounds.effectiveDefaultValue();
        if (bounds.hasDynamicBounds() && !Objects.equals(rawDefault, effectiveDefault)) {
            return Component.translatable("config_overhauled.word.default")
                    .append(Component.literal(": " + this.formatValue(effectiveDefault) + " (" + this.formatValue(rawDefault) + ")"));
        }
        return Component.translatable("config_overhauled.word.default")
                .append(Component.literal(": " + this.formatValue(rawDefault)));
    }

    @Override
    protected void openDetailPopup() {
        this.parentScreen.openPopup(new NumericDetailPopup<>(
                this.parentScreen,
                this.minecraft,
                this.getBounds(),
                this.widget.getValue(),
                this::parse,
                this::isPartialInput,
                this.getRegexFilter(),
                this::formatValue,
                this.isLocked,
                this::applyPopupValue
        ));
    }

    private String lastValidInput = "";

    @Override
    protected void setupEditBox(EditBox box) {
        this.lastValidInput = box.getValue();

        box.setResponder(s -> {
            if (!s.matches(this.getRegexFilter())) {
                box.setValue(this.lastValidInput);
                return;
            }

            this.lastValidInput = s;

            try {
                if (this.isPartialInput(s)) {
                    box.setTextColor(this.validTextColor());
                    return;
                }
                T val = this.parse(s);

                if (this.isWithinBounds(val) && this.property.isValidValue(val)) {
                    box.setTextColor(this.validTextColor());
                } else {
                    box.setTextColor(INVALID_TEXT_COLOR);
                }
            } catch (NumberFormatException ignored) {
                box.setTextColor(INVALID_TEXT_COLOR);
            }
        });
    }

    @Override
    protected void applyInput(String input) {
        try {
            if (this.isPartialInput(input)) {
                this.restoreCurrentValue();
                this.refreshValidTextColor();
                return;
            }
            T val = this.parse(input);

            if (this.isWithinBounds(val) && this.property.isValidValue(val)) {
                this.setValue(val);
                this.snapshotDynamicState();
                this.refreshValidTextColor();
            } else {
                this.restoreCurrentValue();
                this.refreshValidTextColor();
            }
        } catch (NumberFormatException ignored) {
            this.restoreCurrentValue();
            this.refreshValidTextColor();
        }
    }

    protected Component getCurrentValueTooltipText() {
        return Component.translatable("config_overhauled.word.value").append(Component.literal(": " + this.property.get()));
    }

    protected Component getBoundsTooltipText() {
        DefaultProperty.Bounded<T> bounds = this.getBounds();
        return Component.translatable("config_overhauled.word.range").append(Component.literal(String.format(": [ %s - %s ]", bounds.lowerBound(), bounds.upperBound())));
    }

    @Override
    public void extractContent(@NotNull GuiGraphicsExtractor guiGraphicsExtractor, int mouseX, int mouseY, boolean isHovering, float partialTick) {
        DefaultProperty.Bounded<T> bounds = this.getBounds();
        if (bounds.hasDynamicBounds() && !this.widget.isFocused()) {
            T liveValue = this.property.get();
            T liveLower = bounds.lowerBound();
            T liveUpper = bounds.upperBound();
            boolean liveConflicted = bounds.hasConflictingBounds();
            if (!Objects.equals(liveValue, this.lastObservedValue)
                    || !Objects.equals(liveLower, this.lastObservedLowerBound)
                    || !Objects.equals(liveUpper, this.lastObservedUpperBound)
                    || liveConflicted != this.lastObservedConflicted) {
                this.lastObservedValue = liveValue;
                this.lastObservedLowerBound = liveLower;
                this.lastObservedUpperBound = liveUpper;
                this.lastObservedConflicted = liveConflicted;
                this.updateWidgetValue();
                this.refreshValidTextColor();
                this.updateResetButton();
                this.onValueChanged.run();
            }
        }

        super.extractContent(guiGraphicsExtractor, mouseX, mouseY, isHovering, partialTick);

        if (this.widget.isMouseOver(mouseX, mouseY)) {
            List<FormattedCharSequence> boundsTooltip = new ArrayList<>(4);
            boundsTooltip.add(this.getBoundsTooltipText().getVisualOrderText());
            boundsTooltip.add(this.getCurrentValueTooltipText().getVisualOrderText());
            if (bounds.hasConflictingBounds()) {
                boundsTooltip.add(Component.translatable(
                        "config_overhauled.popup.numeric.bounds_conflict",
                        this.formatValue(bounds.rawLowerBound()),
                        this.formatValue(bounds.rawUpperBound()),
                        this.formatValue(bounds.lowerBound())
                ).withStyle(ChatFormatting.GOLD).getVisualOrderText());
            }
            String rawInput = this.widget.getValue();
            if (!this.isPartialInput(rawInput)) {
                try {
                    T candidate = this.parse(rawInput);
                    this.property.validateValue(candidate).ifPresent(error ->
                            boundsTooltip.add(Component.literal(error).withStyle(ChatFormatting.RED).getVisualOrderText())
                    );
                } catch (NumberFormatException ignored) {
                }
            }
            this.parentScreen.setDeferredTooltip(boundsTooltip);
        }
    }
}