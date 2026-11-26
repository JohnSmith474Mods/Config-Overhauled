package johnsmith.configoverhauled.api.client.gui.entry;

import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.client.gui.screen.ConfigScreen;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Public reusable base class for list-backed property rows whose primary control is a summary
 * {@link net.minecraft.client.gui.components.Button} (e.g., {@code "3 Elements"}) that opens a
 * custom selection screen or list editor.
 * <p>
 * Subclasses only need to implement {@link #openSelectionScreen(Object) openSelectionScreen(List)} and invoke
 * {@link #applySelection(Object) this::applySelection} when the user confirms their edits.
 *
 * @param <E> The element type stored in the property's {@link List}.
 */
public abstract class AbstractListButtonEntry<E> extends AbstractButtonOptionEntry<List<E>> {
    /**
     * Creates a list-backed button option entry bound to {@code property}.
     *
     * @param property       The list property edited by this row.
     * @param parentScreen   The owning configuration screen.
     * @param minecraft      The active Minecraft client instance.
     * @param onValueChanged Callback invoked after staging a new value.
     */
    public AbstractListButtonEntry(Property<List<E>> property, ConfigScreen parentScreen, Minecraft minecraft, Runnable onValueChanged) {
        super(property, parentScreen, minecraft, onValueChanged);
    }

    /**
     * Formats the summary label rendered inside the primary button for the given list value.
     *
     * @param value The current effective list value.
     * @return The formatted button label component.
     */
    protected Component formatButtonLabel(List<E> value) {
        int count = value != null ? value.size() : 0;
        return Component.literal(count + " Elements");
    }

    @Override
    protected void updateWidgetValue() {
        this.widget.setMessage(this.formatButtonLabel(this.getEffectiveValue()));
    }

    @Override
    protected String formatTooltipValue(List<E> value) {
        return (value != null ? value.size() : 0) + " Elements";
    }

    @Override
    protected Component getDefaultValueTooltip() {
        return Component.translatable("config_overhauled.word.default")
                .append(Component.literal(": " + this.formatTooltipValue(this.property.defaultValue())));
    }
}
