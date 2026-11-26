package johnsmith.configoverhauled.impl.client.gui.entry;

import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.client.gui.entry.AbstractOptionEntry;
import johnsmith.configoverhauled.api.client.gui.screen.ConfigScreen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;

/**
 * Internal compatibility alias extending the public {@link AbstractOptionEntry} base class.
 *
 * @param <T> The property's value type.
 * @param <W> The primary interactive Minecraft widget displayed in the row.
 */
public abstract class OptionEntry<T, W extends AbstractWidget> extends AbstractOptionEntry<T, W> {
    public OptionEntry(Property<T> property, ConfigScreen parentScreen, Minecraft minecraft, Runnable onValueChanged) {
        super(property, parentScreen, minecraft, onValueChanged);
    }
}