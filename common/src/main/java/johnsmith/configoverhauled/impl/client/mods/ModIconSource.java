package johnsmith.configoverhauled.impl.client.mods;

import net.minecraft.resources.Identifier;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Lazy square-icon source descriptor for a discovered mod.
 * Avoids eager disk reads or PNG decoding during mod discovery.
 */
public sealed interface ModIconSource permits ModIconSource.ResourceTexture, ModIconSource.LazyBytes, ModIconSource.None {

    /**
     * An explicit texture resource already addressable by an {@link Identifier} (e.g., {@code ConfigManager.modIcon()}).
     */
    record ResourceTexture(Identifier textureId) implements ModIconSource {
        public ResourceTexture {
            Objects.requireNonNull(textureId, "textureId");
        }
    }

    /**
     * Deferred raw image bytes loaded from a mod JAR or container on demand.
     */
    record LazyBytes(Supplier<Optional<byte[]>> byteSupplier) implements ModIconSource {
        public LazyBytes {
            Objects.requireNonNull(byteSupplier, "byteSupplier");
        }
    }

    /**
     * No icon declared; UI renders the uniform {@code Items.NAME_TAG} fallback.
     */
    enum None implements ModIconSource {
        INSTANCE
    }
}
