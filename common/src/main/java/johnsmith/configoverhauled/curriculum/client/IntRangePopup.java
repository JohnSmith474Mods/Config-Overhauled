package johnsmith.configoverhauled.curriculum.client;

import johnsmith.configoverhauled.api.client.gui.popup.AbstractConfigPopup;
import johnsmith.configoverhauled.api.client.gui.screen.ConfigScreen;
import johnsmith.configoverhauled.curriculum.IntRange;
import johnsmith.configoverhauled.curriculum.IntRangeProperty;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import org.jetbrains.annotations.Nullable;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Reference modal editor popup for {@link IntRangeProperty}, extending {@link AbstractConfigPopup}
 * purely from Config Overhauled's public {@code api} package (zero {@code impl} imports).
 * <p>
 * Provides paired {@code Min} and {@code Max} integer fields with live cross-field validation
 * against {@link johnsmith.configoverhauled.api.core.property.Property#validateValue(Object)}.
 */
public final class IntRangePopup extends AbstractConfigPopup<IntRange> {
    private static final String INT_FILTER = "^-?\\d*$";
    private static final int VALID_COLOR = 0xFFFFFFFF;
    private static final int INVALID_COLOR = 0xFFFF5555;
    private static final int LABEL_COLOR = 0xFFCCCCCC;
    private static final int INFO_COLOR = 0xFF999999;

    private final IntRangeProperty rangeProperty;
    private String minText;
    private String maxText;
    private String lastValidMin;
    private String lastValidMax;
    private @Nullable IntRange parsedRange;
    private @Nullable Component validationError;

    private EditBox minBox;
    private EditBox maxBox;
    private int minBoxX;
    private int maxBoxX;
    private int labelY;
    private boolean syncing = false;
    private boolean initialFocusApplied = false;

    public IntRangePopup(
            ConfigScreen parentScreen,
            Minecraft minecraft,
            IntRangeProperty property,
            boolean isLocked,
            Consumer<IntRange> onApply
    ) {
        super(parentScreen, minecraft, property, isLocked, onApply);
        this.rangeProperty = property;
        IntRange current = property.get();
        this.minText = Integer.toString(current.min());
        this.maxText = Integer.toString(current.max());
        this.lastValidMin = this.minText;
        this.lastValidMax = this.maxText;
    }

    @Override
    protected int getPreferredWidth() {
        return 340;
    }

    @Override
    protected int getPreferredHeight() {
        return 168;
    }

    @Override
    protected void initContent(int left, int top, int width, int height) {
        this.labelY = top + 2;
        int inputY = this.labelY + this.font.lineHeight + 4;
        int gap = 16;
        int fieldWidth = Math.max(60, (width - gap) / 2);
        this.minBoxX = left;
        this.maxBoxX = left + fieldWidth + gap;

        this.minBox = this.createEndpointBox(this.minBoxX, inputY, fieldWidth, Component.translatable("config_overhauled.popup.int_range.min"));
        this.minBox.setValue(this.minText);
        this.minBox.setResponder(this::onMinChanged);
        this.addRenderableWidget(this.minBox);

        this.maxBox = this.createEndpointBox(this.maxBoxX, inputY, fieldWidth, Component.translatable("config_overhauled.popup.int_range.max"));
        this.maxBox.setValue(this.maxText);
        this.maxBox.setResponder(this::onMaxChanged);
        this.addRenderableWidget(this.maxBox);

        this.revalidate();

        if (!this.initialFocusApplied) {
            this.initialFocusApplied = true;
            this.setFocusedWidget(this.minBox);
        }
    }

    private EditBox createEndpointBox(int x, int y, int width, Component narrationTitle) {
        EditBox box = new EditBox(this.font, x, y, width, 20, narrationTitle) {
            @Override
            public boolean keyPressed(KeyEvent event) {
                if ((event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER)
                        && !IntRangePopup.this.isLocked
                        && IntRangePopup.this.isWorkingValueValid()) {
                    IntRangePopup.this.applyAndClose();
                    return true;
                }
                return super.keyPressed(event);
            }
        };
        box.setMaxLength(12);
        box.setEditable(!this.isLocked);
        return box;
    }

    private void onMinChanged(String text) {
        if (this.syncing) return;
        if (!text.matches(INT_FILTER)) {
            this.syncing = true;
            try {
                this.minBox.setValue(this.lastValidMin);
            } finally {
                this.syncing = false;
            }
            return;
        }
        this.minText = text;
        this.lastValidMin = text;
        this.revalidate();
    }

    private void onMaxChanged(String text) {
        if (this.syncing) return;
        if (!text.matches(INT_FILTER)) {
            this.syncing = true;
            try {
                this.maxBox.setValue(this.lastValidMax);
            } finally {
                this.syncing = false;
            }
            return;
        }
        this.maxText = text;
        this.lastValidMax = text;
        this.revalidate();
    }

    private void revalidate() {
        this.parsedRange = null;
        this.validationError = null;

        if (isPartialInt(this.minText) || isPartialInt(this.maxText)) {
            this.validationError = Component.translatable("config_overhauled.popup.numeric.incomplete");
        } else {
            try {
                int min = Integer.parseInt(this.minText);
                int max = Integer.parseInt(this.maxText);
                IntRange candidate = new IntRange(min, max);
                Optional<String> error = this.rangeProperty.validateValue(candidate);
                if (error.isPresent()) {
                    this.validationError = Component.literal(error.get());
                } else {
                    this.parsedRange = candidate;
                }
            } catch (NumberFormatException e) {
                this.validationError = Component.translatable("config_overhauled.popup.numeric.invalid");
            }
        }

        int color = this.parsedRange != null ? VALID_COLOR : INVALID_COLOR;
        if (this.minBox != null) this.minBox.setTextColor(color);
        if (this.maxBox != null) this.maxBox.setTextColor(color);
        this.updateFooterButtons();
    }

    private static boolean isPartialInt(String text) {
        return text.isEmpty() || text.equals("-");
    }

    @Override
    protected void extractBody(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        guiGraphics.text(this.font, Component.translatable("config_overhauled.popup.int_range.min"), this.minBoxX, this.labelY, LABEL_COLOR, false);
        guiGraphics.text(this.font, Component.translatable("config_overhauled.popup.int_range.max"), this.maxBoxX, this.labelY, LABEL_COLOR, false);

        int errorY = this.labelY + this.font.lineHeight + 28;
        if (this.validationError != null) {
            String trimmed = this.trimToWidth(this.validationError.getString(), this.contentWidth);
            guiGraphics.text(this.font, trimmed, this.contentLeft, errorY, INVALID_COLOR, false);
        }

        int infoY = this.contentTop + this.contentHeight - this.font.lineHeight - 1;
        String rightText = "[" + this.rangeProperty.minAllowed() + ".." + this.rangeProperty.maxAllowed() + "]"
                + (this.rangeProperty.minSpan() > 0 ? " (span >= " + this.rangeProperty.minSpan() + ")" : "");
        int rightW = this.font.width(rightText);
        guiGraphics.text(this.font, rightText, this.contentLeft + this.contentWidth - rightW, infoY, INFO_COLOR, false);

        String leftText = Component.translatable("config_overhauled.word.default").getString()
                + ": " + this.rangeProperty.defaultValue();
        int leftAvail = Math.max(0, this.contentWidth - rightW - 8);
        guiGraphics.text(this.font, this.trimToWidth(leftText, leftAvail), this.contentLeft, infoY, INFO_COLOR, false);
    }

    @Override
    protected boolean isWorkingValueValid() {
        return this.validationError == null && this.parsedRange != null;
    }

    @Override
    protected boolean canResetWorkingValue() {
        IntRange def = this.rangeProperty.defaultValue();
        return !Objects.equals(this.minText, Integer.toString(def.min()))
                || !Objects.equals(this.maxText, Integer.toString(def.max()));
    }

    @Override
    protected void resetWorkingValue() {
        IntRange def = this.rangeProperty.defaultValue();
        this.minText = Integer.toString(def.min());
        this.maxText = Integer.toString(def.max());
        this.lastValidMin = this.minText;
        this.lastValidMax = this.maxText;
        this.syncing = true;
        try {
            if (this.minBox != null) this.minBox.setValue(this.minText);
            if (this.maxBox != null) this.maxBox.setValue(this.maxText);
        } finally {
            this.syncing = false;
        }
        this.revalidate();
    }

    @Override
    protected @Nullable IntRange buildResultValue() {
        return this.parsedRange;
    }
}
