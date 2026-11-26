package johnsmith.configoverhauled.impl.client.gui.entry;

import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.client.gui.entry.AbstractTextOptionEntry;
import johnsmith.configoverhauled.api.client.gui.screen.ConfigScreen;

import net.minecraft.client.Minecraft;

/**
 * Internal compatibility alias extending the public {@link AbstractTextOptionEntry} base class.
 *
 * @param <T> The property's value type.
 */
public abstract class AbstractTextEntry<T> extends AbstractTextOptionEntry<T> {
    public AbstractTextEntry(Property<T> property, ConfigScreen parentScreen, Minecraft minecraft, Runnable onValueChanged) {
        super(property, parentScreen, minecraft, onValueChanged);
    }
}