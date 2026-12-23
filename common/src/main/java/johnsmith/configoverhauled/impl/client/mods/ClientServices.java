package johnsmith.configoverhauled.impl.client.mods;

import johnsmith.configoverhauled.Constants;
import johnsmith.configoverhauled.impl.client.mods.drop.IModJarInspector;

import java.util.ServiceLoader;

/**
 * Client-only service locator. Never reference this class from common/server initialization paths.
 */
public final class ClientServices {
    public static final IModDiscoveryAdapter MOD_DISCOVERY = load(IModDiscoveryAdapter.class);
    public static final IModJarInspector JAR_INSPECTOR = load(IModJarInspector.class);

    private ClientServices() {}

    private static <T> T load(Class<T> clazz) {
        final T loadedService = ServiceLoader.load(clazz)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Failed to load client service for " + clazz.getName()));
        Constants.LOG.debug("Loaded {} for client service {}", loadedService, clazz);
        return loadedService;
    }
}
