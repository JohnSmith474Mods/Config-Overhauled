package johnsmith.configoverhauled.impl.client.mods;

import johnsmith.configoverhauled.Constants;
import johnsmith.configoverhauled.api.client.mods.DiscoveredMod;
import johnsmith.configoverhauled.api.client.mods.DiscoverySource;
import johnsmith.configoverhauled.api.client.mods.ModBadge;
import johnsmith.configoverhauled.api.client.mods.ModLink;

import net.minecraft.client.gui.screens.Screen;

import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Immutable default implementation of {@link DiscoveredMod}.
 */
public final class DefaultDiscoveredMod implements DiscoveredMod {
    private final String modId;
    private final String displayName;
    private final String version;
    private final String summary;
    private final String description;
    private final List<String> authors;
    private final List<String> contributors;
    private final List<ModLink> links;
    private final Set<ModBadge> badges;
    private final @Nullable String parentId;
    private final List<String> childIds;
    private final ModIconSource iconSource;
    private final @Nullable ModConfigOpener configOpener;
    private final DiscoverySource source;

    public DefaultDiscoveredMod(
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
            List<String> childIds,
            ModIconSource iconSource,
            @Nullable ModConfigOpener configOpener,
            DiscoverySource source
    ) {
        this.modId = modId;
        this.displayName = displayName;
        this.version = version;
        this.summary = summary;
        this.description = description;
        this.authors = List.copyOf(authors);
        this.contributors = List.copyOf(contributors);
        this.links = List.copyOf(links);
        this.badges = badges.isEmpty()
                ? Set.of()
                : Collections.unmodifiableSet(EnumSet.copyOf(badges));
        this.parentId = (parentId == null || parentId.isBlank()) ? null : parentId;
        this.childIds = List.copyOf(childIds);
        this.iconSource = iconSource != null ? iconSource : ModIconSource.None.INSTANCE;
        this.configOpener = configOpener;
        this.source = source;
    }

    @Override
    public String modId() {
        return modId;
    }

    @Override
    public String displayName() {
        return displayName;
    }

    @Override
    public String version() {
        return version;
    }

    @Override
    public String summary() {
        return summary;
    }

    @Override
    public String description() {
        return description;
    }

    @Override
    public List<String> authors() {
        return authors;
    }

    @Override
    public List<String> contributors() {
        return contributors;
    }

    @Override
    public List<ModLink> links() {
        return links;
    }

    @Override
    public Set<ModBadge> badges() {
        return badges;
    }

    @Override
    public Optional<String> parentId() {
        return Optional.ofNullable(parentId);
    }

    @Override
    public List<String> childIds() {
        return childIds;
    }

    @Override
    public DiscoverySource source() {
        return source;
    }

    public ModIconSource iconSource() {
        return iconSource;
    }

    @Override
    public boolean hasConfigScreen() {
        return configOpener != null;
    }

    @Override
    public @Nullable Screen createConfigScreen(@Nullable Screen parent) {
        if (configOpener == null) {
            return null;
        }
        try {
            return configOpener.create(parent);
        } catch (Throwable t) {
            Constants.LOG.error("Failed to open configuration screen for mod '{}': {}", modId, t.getMessage(), t);
            return null;
        }
    }
}
