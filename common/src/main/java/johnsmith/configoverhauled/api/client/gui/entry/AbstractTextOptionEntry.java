package johnsmith.configoverhauled.api.client.gui.entry;

import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.client.gui.screen.ConfigScreen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import com.mojang.blaze3d.platform.InputConstants;

/**
 * Public reusable base class for text-input property rows backed by an inline {@link EditBox}
 * and an optional detailed editor popup.
 *
 * @param <T> The property's value type.
 */
public abstract class AbstractTextOptionEntry<T> extends AbstractOptionEntry<T, EditBox> {
    public AbstractTextOptionEntry(Property<T> property, ConfigScreen parentScreen, Minecraft minecraft, Runnable onValueChanged) {
        super(property, parentScreen, minecraft, onValueChanged);
    }

    @Override
    protected EditBox createWidget() {
        EditBox box = new EditBox(this.minecraft.font, 0, 0, 75, 20, this.labelComponent) {
            @Override
            public void setFocused(boolean focused) {
                super.setFocused(focused);
                if (!focused) {
                    applyInput(this.getValue());
                }
            }

            @Override
            public boolean keyPressed(KeyEvent event) {
                if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
                    applyInput(this.getValue());
                    return true;
                }
                return super.keyPressed(event);
            }
        };
        box.setMaxLength(32767);
        this.setupEditBox(box);
        return box;
    }

    /**
     * Attaches live responders or input filters to the {@link EditBox} (e.g., coloring text red on invalid input).
     */
    protected abstract void setupEditBox(EditBox box);

    /**
     * Called when the user commits their input (presses Enter or unfocuses the text field).
     */
    protected abstract void applyInput(String input);

    /**
     * Reverts the inline text field back to the property's current valid value.
     */
    protected void restoreCurrentValue() {
        this.updateWidgetValue();
    }

    @Override
    protected boolean hasDetailPopup() {
        return true;
    }

    protected void applyPopupValue(T value) {
        this.setValue(value);
        this.updateWidgetValue();
    }
}
