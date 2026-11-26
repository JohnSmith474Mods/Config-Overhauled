package johnsmith.configoverhauled.api.client.gui.entry;

import net.minecraft.client.gui.components.events.GuiEventListener;

public interface ConfigEntry extends GuiEventListener {
    /** Evaluates if the widget matches the current search bar query. */
    boolean matchesSearch(String query);

    /** Restores the bound property to its defaultValue() and updates the UI state. */
    void resetToDefault();

    /** Evaluates if the current UI state differs from the property's defaultValue(). */
    boolean isModified();

    /**
     * Refreshes this entry's visual state after the screen's {@link johnsmith.configoverhauled.api.core.ConfigEditSession}
     * changes (e.g., after Discard or an external sync).
     */
    default void onSessionChanged() {
    }

    /**
     * Releases any property listeners or resources owned by this entry when the list rebuilds or screen closes.
     */
    default void dispose() {
    }
}