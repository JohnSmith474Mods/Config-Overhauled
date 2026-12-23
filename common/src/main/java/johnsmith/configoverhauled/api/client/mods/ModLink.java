package johnsmith.configoverhauled.api.client.mods;

import net.minecraft.network.chat.Component;

import java.net.URI;
import java.util.Locale;
import java.util.Objects;

/**
 * Represents a validated external link associated with a {@link DiscoveredMod}.
 */
public record ModLink(LinkKind kind, Component label, String url) {

    public enum LinkKind {
        HOMEPAGE,
        ISSUES,
        SOURCES,
        WIKI,
        DISCORD,
        DONATE,
        CUSTOM
    }

    public ModLink {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(url, "url");
    }

    /**
     * Validates that a URL uses an allowed {@code http} or {@code https} scheme and parses as a valid URI.
     */
    public static boolean isSafeUrl(String candidate) {
        if (candidate == null || candidate.isBlank()) {
            return false;
        }
        String trimmed = candidate.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (!lower.startsWith("https://") && !lower.startsWith("http://")) {
            return false;
        }
        try {
            URI uri = URI.create(trimmed);
            return uri.getHost() != null && !uri.getHost().isBlank();
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }
}
