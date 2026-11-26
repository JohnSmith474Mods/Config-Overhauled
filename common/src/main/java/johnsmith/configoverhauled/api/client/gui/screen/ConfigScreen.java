package johnsmith.configoverhauled.api.client.gui.screen;

import johnsmith.configoverhauled.api.core.ConfigContainer;
import johnsmith.configoverhauled.api.core.ConfigEditSession;
import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.core.property.PropertyType;
import johnsmith.configoverhauled.api.client.gui.entry.ConfigEntry;
import johnsmith.configoverhauled.api.client.gui.factory.WidgetFactory;
import johnsmith.configoverhauled.api.client.gui.popup.ConfigPopup;
import johnsmith.configoverhauled.api.client.gui.registry.WidgetRegistry;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;
import java.util.Collection;
import java.util.List;

/**
 * Represents the core API contract for a configuration screen.
 * <p>
 * Provides standardized methods for UI widgets to interact with the screen's lifecycle,
 * transactional {@link ConfigEditSession}, render cycle, and encapsulated widget generation logic.
 */
public interface ConfigScreen {

    /**
     * Retrieves the {@link ConfigManager} currently being presented by this screen, if any.
     * Used by option entries to detect cross-mod mirrored properties.
     *
     * @return The screen's {@link ConfigManager}, or {@code null} if not bound to a specific manager.
     */
    default @Nullable ConfigManager getConfigManager() {
        return null;
    }

    /**
     * Retrieves the {@link ConfigContainer} currently being presented by this screen, if any.
     * Used by option entries to detect same-mod cross-container mirrored properties.
     *
     * @return The screen's {@link ConfigContainer}, or {@code null} if not bound to a specific container.
     */
    default @Nullable ConfigContainer getConfigContainer() {
        return null;
    }

    /**
     * Flags the configuration state as modified, triggering reload alerts on close when applicable.
     */
    void markLevelConfigModified();

    /**
     * Retrieves the transactional {@link ConfigEditSession} owned by this screen.
     *
     * @return The active {@link ConfigEditSession}.
     */
    ConfigEditSession getEditSession();

    /**
     * Stages a draft value for {@code property} in this screen's {@link ConfigEditSession}
     * without immediately persisting to disk or transmitting network packets.
     *
     * @param property The property being edited.
     * @param newValue The candidate draft value.
     * @param <T>      The property value type.
     */
    <T> void stageValue(Property<T> property, T newValue);

    /**
     * Removes any staged draft value for a single {@code property}, reverting it back to its
     * committed value without touching other staged edits.
     *
     * @param property The property to revert.
     */
    default void unstageValue(Property<?> property) {
    }

    /**
     * Commits all pending staged edits in this screen's {@link ConfigEditSession},
     * saving dirty local scopes once and sending a single batch update packet for server-scoped edits.
     *
     * @return {@code true} if any staged edits were committed.
     */
    default boolean commitEditSession() {
        return false;
    }

    /**
     * Commits only the staged edits belonging to {@code properties}, leaving any other
     * staged properties in this screen's {@link ConfigEditSession} intact.
     *
     * @param properties The subset of properties to commit.
     * @return {@code true} if any staged edits were committed.
     */
    default boolean commitEditSession(Collection<? extends Property<?>> properties) {
        return false;
    }

    /**
     * Discards all uncommitted draft values in this screen's {@link ConfigEditSession}
     * and refreshes visible widgets to their committed values.
     */
    default void discardEditSession() {
    }

    /**
     * Discards only the uncommitted draft values belonging to {@code properties}
     * and refreshes visible widgets to reflect the updated session.
     *
     * @param properties The subset of properties to revert.
     */
    default void discardEditSession(Collection<? extends Property<?>> properties) {
    }

    /**
     * Passes a tooltip to the screen to be rendered at the highest Z-index during the render cycle.
     * @param tooltip The formatted lines of text to display.
     */
    void setDeferredTooltip(List<FormattedCharSequence> tooltip);

    /**
     * Dynamically resolves and constructs a UI widget for the specified property
     * using the screen's internal {@link johnsmith.configoverhauled.api.client.gui.registry.WidgetRegistry}.
     *
     * @param property The configuration property to create a widget for.
     * @param <T>      The underlying data type of the property.
     * @return A newly constructed {@link ConfigEntry} ready to be appended to the screen.
     */
    <T> ConfigEntry createEntry(Property<T> property);

    /**
     * Forces an evaluation of the global footer button states (Reset All, Discard, Save/Done).
     * Called whenever a child widget modifies its value.
     */
    void updateMasterResetButton();

    /**
     * Registers a custom widget factory for a specific property class on this screen.
     * Overrides the default widget if one already exists for the provided class.
     *
     * @param propertyClass The class of the property.
     * @param factory       The factory responsible for creating the widget.
     * @param <P>           The property type.
     */
    <P extends Property<?>> void registerWidget(Class<P> propertyClass, WidgetFactory<? super P> factory);

    /**
     * Registers a custom widget factory for a specific {@link PropertyType} token on this screen.
     *
     * @param propertyType The property type token.
     * @param factory      The factory responsible for creating the widget.
     * @param <T>          The underlying value type.
     */
    default <T> void registerWidget(PropertyType<T, ?> propertyType, WidgetFactory<Property<T>> factory) {
    }

    /**
     * Replaces the entire widget registry used by this screen.
     * Must be called before the screen initializes its internal lists.
     *
     * @param registry The custom registry implementation to use.
     */
    void setWidgetRegistry(WidgetRegistry registry);

    /**
     * Opens an overlay modal popup on top of this configuration screen without replacing the active screen.
     * If a popup is already open, it will be closed before opening the new one.
     *
     * @param popup The popup to display.
     */
    default void openPopup(ConfigPopup popup) {
    }

    /**
     * Closes the currently active overlay modal popup, if any.
     */
    default void closePopup() {
    }

    /**
     * Checks whether an overlay modal popup is currently open on this screen.
     *
     * @return {@code true} if a popup is currently active.
     */
    default boolean hasActivePopup() {
        return false;
    }
}