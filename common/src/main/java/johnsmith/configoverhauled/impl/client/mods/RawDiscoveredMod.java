package johnsmith.configoverhauled.impl.client.mods;

import johnsmith.configoverhauled.api.client.mods.DiscoverySource;
import johnsmith.configoverhauled.api.client.mods.ModBadge;
import johnsmith.configoverhauled.api.client.mods.ModLink;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;

/**
 * Raw loader-produced mod entry prior to {@link DefaultModCatalog} reconciliation and hierarchy normalization.
 */
public record RawDiscoveredMod(
        String modId,
        String displayName,
        String version,
        String summary,
        String description,
        List<String> authors,
        List<String> contributors,
        List<ModLink> links,
        Set<ModBadge> badges,
        @Nullable String parentId,
        ModIconSource iconSource,
        @Nullable ModConfigOpener configOpener,
        DiscoverySource source
) {}
