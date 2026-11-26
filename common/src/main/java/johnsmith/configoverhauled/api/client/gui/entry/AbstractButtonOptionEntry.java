package johnsmith.configoverhauled.api.client.gui.entry;

import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.client.gui.screen.ConfigScreen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

import org.jetbrains.annotations.NotNull;

/**
 * Public reusable base class for property rows whose primary control is a {@link Button}
 * that opens a custom modal popup or child selection screen.
 * <p>
 * Automatically handles:
 * <ul>
 *     <li>Standard 75x20 button creation with full accessibility narration</li>
 *     <li>Lazy first-render widget initialization inside {@link johnsmith.configoverhauled.api.core.ConfigEditSession} scope
 *         so subclass fields are safely initialized before {@link #updateWidgetValue()} runs</li>
 *     <li>Session-aware {@link #openSelectionScreen(Object)} invocation receiving {@link #getEffectiveValue()}</li>
 *     <li>Session-safe {@link #applySelection(Object)} callback delegating to {@link #setValueAndRefresh(Object)}</li>
 * </ul>
 *
 * @param <T> The property's value type.
 */
public abstract class AbstractButtonOptionEntry<T> extends AbstractOptionEntry<T, Button> {
    private boolean widgetInitialized = false;

    /**
     * Creates a button-backed option entry bound to {@code property}.
     *
     * @param property       The property edited by this row.
     * @param parentScreen   The owning configuration screen.
     * @param minecraft      The active Minecraft client instance.
     * @param onValueChanged Callback invoked after staging a new value.
     */
    public AbstractButtonOptionEntry(Property<T> property, ConfigScreen parentScreen, Minecraft minecraft, Runnable onValueChanged) {
        super(property, parentScreen, minecraft, onValueChanged);
    }

    @Override
    public void extractContent(@NotNull GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, boolean isHovering, float partialTick) {
        if (!this.widgetInitialized) {
            this.parentScreen.getEditSession().runScoped(this::updateWidgetValue);
            this.widgetInitialized = true;
        }
        super.extractContent(guiGraphics, mouseX, mouseY, isHovering, partialTick);
    }

    @Override
    protected Button createWidget() {
        return Button.builder(Component.empty(), button -> this.openSelectionScreen(this.getEffectiveValue()))
                .bounds(0, 0, 75, 20)
                .createNarration(supplier -> Component.translatable(
                        "gui.narrate.button",
                        Component.translatable(
                                "config_overhauled.narration.property_value",
                                this.labelComponent,
                                this.widget != null ? this.widget.getMessage() : Component.empty()
                        )
                ))
                .build();
    }

    /**
     * Convenience callback suitable for passing to child selection screens or modal popups
     * (e.g., {@code this::applySelection}). Stages {@code newValue} in the active
     * {@link johnsmith.configoverhauled.api.core.ConfigEditSession} and refreshes the button label
     * inside the same session scope.
     *
     * @param newValue The newly selected value to stage and display.
     */
    protected void applySelection(T newValue) {
        this.setValueAndRefresh(newValue);
    }

    /**
     * Invoked when the user activates this entry's primary button.
     *
     * @param currentValue The current session-aware effective value (including any uncommitted draft).
     */
    protected abstract void openSelectionScreen(T currentValue);
}
