package johnsmith.configoverhauled.api.listener;

import johnsmith.configoverhauled.api.data.ConfigDescription;
import johnsmith.configoverhauled.api.registry.DynamicPropertyTypeRegistry;

public class DoublePropertyListener extends BoundedPropertyListener<Double> {
    public DoublePropertyListener(ConfigDescription description, Double defaultValue, Double lowerBound, Double upperBound) {
        super(description, DynamicPropertyTypeRegistry.DOUBLE, defaultValue, lowerBound, upperBound);
    }

    public DoublePropertyListener(ConfigDescription description, Double defaultValue) {
        super(description, DynamicPropertyTypeRegistry.DOUBLE, defaultValue, -Double.MAX_VALUE, Double.MAX_VALUE);
    }
}
