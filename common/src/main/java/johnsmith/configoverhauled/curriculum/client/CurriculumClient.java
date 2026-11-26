package johnsmith.configoverhauled.curriculum.client;

import johnsmith.configoverhauled.api.client.gui.registry.WidgetRegistry;
import johnsmith.configoverhauled.curriculum.IntRangeProperty;

/**
 * Client-only initializer for Config Overhauled's Interactive Curriculum custom property example.
 * <p>
 * Demonstrates registering a custom {@link johnsmith.configoverhauled.api.core.property.PropertyType} widget once
 * during client initialization via
 * {@link WidgetRegistry#registerGlobal(johnsmith.configoverhauled.api.core.property.PropertyType, johnsmith.configoverhauled.api.client.gui.factory.WidgetFactory)}
 * so every {@code ConfigScreen} (including dependent mods using the same {@code PropertyType}) renders it
 * automatically with zero manual per-screen wiring and zero risk of mapping collisions.
 */
public final class CurriculumClient {
    private CurriculumClient() {}

    public static void init() {
        WidgetRegistry.registerGlobal(
                IntRangeProperty.TYPE,
                (property, screen, minecraft, onValueChanged) ->
                        new IntRangeEntry((IntRangeProperty) property, screen, minecraft, onValueChanged)
        );
    }
}
