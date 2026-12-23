package johnsmith.configoverhauled.impl.client.mods;

import johnsmith.configoverhauled.Constants;
import johnsmith.configoverhauled.api.client.mods.CatalogMode;
import johnsmith.configoverhauled.api.client.mods.DiscoveredMod;
import johnsmith.configoverhauled.api.client.mods.DiscoverySource;
import johnsmith.configoverhauled.api.client.mods.ModBadge;
import johnsmith.configoverhauled.api.client.mods.ModCatalog;
import johnsmith.configoverhauled.api.client.mods.ModLink;
import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.registry.ConfigRegistry;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Lazily-built, cached {@link ModCatalog} that reconciles loader discovery with {@link ConfigRegistry}
 * and normalizes parent/child relationships safely.
 */
public final class DefaultModCatalog implements ModCatalog {
    private static volatile @Nullable DefaultModCatalog cachedInstance;
    private static volatile int cachedManagerCount = -1;

    private final CatalogMode mode;
    private final DiscoverySource source;
    private final boolean hasHierarchy;
    private final boolean hasLibraries;
    private final Map<String, DiscoveredMod> modsById;
    private final List<DiscoveredMod> topLevelMods;
    private final Map<String, List<DiscoveredMod>> childrenByParentId;

    private DefaultModCatalog(
            CatalogMode mode,
            DiscoverySource source,
            boolean hasHierarchy,
            boolean hasLibraries,
            Map<String, DiscoveredMod> modsById,
            List<DiscoveredMod> topLevelMods,
            Map<String, List<DiscoveredMod>> childrenByParentId
    ) {
        this.mode = mode;
        this.source = source;
        this.hasHierarchy = hasHierarchy;
        this.hasLibraries = hasLibraries;
        this.modsById = Collections.unmodifiableMap(modsById);
        this.topLevelMods = List.copyOf(topLevelMods);
        this.childrenByParentId = Collections.unmodifiableMap(childrenByParentId);
    }

    /**
     * Returns the cached catalog snapshot, performing lazy discovery on first access or when
     * {@link ConfigRegistry} manager count changes.
     */
    public static DefaultModCatalog get() {
        int currentManagerCount = ConfigRegistry.getAllManagers().size();
        DefaultModCatalog instance = cachedInstance;
        if (instance != null && cachedManagerCount == currentManagerCount) {
            return instance;
        }
        synchronized (DefaultModCatalog.class) {
            currentManagerCount = ConfigRegistry.getAllManagers().size();
            instance = cachedInstance;
            if (instance == null || cachedManagerCount != currentManagerCount) {
                instance = buildFromAdapter(ClientServices.MOD_DISCOVERY);
                cachedInstance = instance;
                cachedManagerCount = currentManagerCount;
            }
            return instance;
        }
    }

    /**
     * Clears the cached snapshot so the next access re-runs discovery.
     */
    public static void invalidate() {
        synchronized (DefaultModCatalog.class) {
            cachedInstance = null;
            cachedManagerCount = -1;
        }
    }

    private static DefaultModCatalog buildFromAdapter(IModDiscoveryAdapter adapter) {
        List<RawDiscoveredMod> rawMods;
        try {
            rawMods = adapter.discoverMods();
        } catch (Throwable t) {
            Constants.LOG.error("Mod discovery adapter '{}' failed: {}", adapter.source(), t.getMessage(), t);
            rawMods = List.of();
        }

        // 1. Deduplicate by modId and reconcile with ConfigRegistry
        Map<String, RawDiscoveredMod> deduped = new LinkedHashMap<>();
        for (RawDiscoveredMod raw : rawMods) {
            if (raw == null || raw.modId() == null || raw.modId().isBlank()) {
                continue;
            }
            deduped.putIfAbsent(raw.modId(), raw);
        }

        // Map reconciled raw records (enriching CO badge, explicit icon, fallback config opener)
        Map<String, RawDiscoveredMod> reconciled = new LinkedHashMap<>();
        for (Map.Entry<String, RawDiscoveredMod> entry : deduped.entrySet()) {
            String modId = entry.getKey();
            RawDiscoveredMod raw = entry.getValue();
            ConfigManager manager = ConfigRegistry.getManager(modId);
            reconciled.put(modId, reconcileWithConfigManager(raw, manager));
        }

        // 2. Validate parentId links (promote orphans, break cycles deterministically)
        Map<String, @Nullable String> validParent = new HashMap<>();
        for (String modId : reconciled.keySet()) {
            RawDiscoveredMod raw = reconciled.get(modId);
            String parent = normalizeParent(modId, raw.parentId(), reconciled);
            validParent.put(modId, parent);
        }

        Map<String, List<String>> childIdsMap = new HashMap<>();
        for (Map.Entry<String, @Nullable String> entry : validParent.entrySet()) {
            String childId = entry.getKey();
            String parentId = entry.getValue();
            if (parentId != null) {
                childIdsMap.computeIfAbsent(parentId, ignored -> new ArrayList<>()).add(childId);
            }
        }

        Comparator<String> idByDisplayName = Comparator.comparing(
                (String id) -> reconciled.get(id).displayName().toLowerCase(Locale.ROOT)
        ).thenComparing(Comparator.naturalOrder());

        // 3. Build immutable DiscoveredMod instances
        Map<String, DiscoveredMod> modsById = new LinkedHashMap<>();
        boolean anyHierarchy = false;
        boolean anyLibrary = false;

        List<String> sortedAllIds = new ArrayList<>(reconciled.keySet());
        sortedAllIds.sort(idByDisplayName);

        for (String modId : sortedAllIds) {
            RawDiscoveredMod raw = reconciled.get(modId);
            String parentId = validParent.get(modId);
            if (parentId != null) {
                anyHierarchy = true;
            }
            if (raw.badges().contains(ModBadge.LIBRARY)) {
                anyLibrary = true;
            }
            List<String> children = childIdsMap.getOrDefault(modId, List.of());
            if (children.size() > 1) {
                children = new ArrayList<>(children);
                children.sort(idByDisplayName);
            }
            modsById.put(modId, new DefaultDiscoveredMod(
                    raw.modId(),
                    raw.displayName(),
                    raw.version(),
                    raw.summary(),
                    raw.description(),
                    raw.authors(),
                    raw.contributors(),
                    raw.links(),
                    raw.badges(),
                    parentId,
                    children,
                    raw.iconSource(),
                    raw.configOpener(),
                    raw.source()
            ));
        }

        // 4. Build top-level list and parent -> child list lookup
        List<DiscoveredMod> topLevel = new ArrayList<>();
        Map<String, List<DiscoveredMod>> childrenLookup = new HashMap<>();
        for (DiscoveredMod mod : modsById.values()) {
            if (mod.parentId().isEmpty()) {
                topLevel.add(mod);
            } else {
                childrenLookup.computeIfAbsent(mod.parentId().get(), ignored -> new ArrayList<>()).add(mod);
            }
        }
        Map<String, List<DiscoveredMod>> immutableChildren = new HashMap<>();
        for (Map.Entry<String, List<DiscoveredMod>> entry : childrenLookup.entrySet()) {
            immutableChildren.put(entry.getKey(), List.copyOf(entry.getValue()));
        }

        return new DefaultModCatalog(
                adapter.mode(),
                adapter.source(),
                anyHierarchy,
                anyLibrary,
                modsById,
                topLevel,
                immutableChildren
        );
    }

    private static RawDiscoveredMod reconcileWithConfigManager(RawDiscoveredMod raw, @Nullable ConfigManager manager) {
        String displayName = (raw.displayName() == null || raw.displayName().isBlank()) ? raw.modId() : raw.displayName().trim();
        String version = raw.version() != null ? raw.version().trim() : "";
        String description = raw.description() != null ? raw.description().trim() : "";
        String summary = (raw.summary() != null && !raw.summary().isBlank())
                ? raw.summary().trim()
                : deriveSummary(description);

        List<ModLink> safeLinks = raw.links() == null ? List.of() : raw.links().stream()
                .filter(link -> link != null && ModLink.isSafeUrl(link.url()))
                .toList();

        Set<ModBadge> badges = raw.badges() == null || raw.badges().isEmpty()
                ? EnumSet.noneOf(ModBadge.class)
                : EnumSet.copyOf(raw.badges());

        ModIconSource iconSource = raw.iconSource() != null ? raw.iconSource() : ModIconSource.None.INSTANCE;
        ModConfigOpener opener = raw.configOpener();

        if (manager != null) {
            badges.add(ModBadge.CONFIG_OVERHAULED);
            if (manager.modIcon().isPresent()) {
                iconSource = new ModIconSource.ResourceTexture(manager.modIcon().get());
            }
            if (opener == null && manager.isAutoRegisterScreenEnabled()) {
                opener = manager::createScreen;
            }
        }

        return new RawDiscoveredMod(
                raw.modId(),
                displayName,
                version,
                summary,
                description,
                raw.authors() != null ? raw.authors() : List.of(),
                raw.contributors() != null ? raw.contributors() : List.of(),
                safeLinks,
                badges,
                raw.parentId(),
                iconSource,
                opener,
                raw.source()
        );
    }

    private static @Nullable String normalizeParent(String modId, @Nullable String candidateParent, Map<String, RawDiscoveredMod> all) {
        if (candidateParent == null || candidateParent.isBlank() || candidateParent.equals(modId)) {
            return null;
        }
        if (!all.containsKey(candidateParent)) {
            return null;
        }
        // Detect cycles
        Set<String> visited = new HashSet<>();
        visited.add(modId);
        String cursor = candidateParent;
        while (cursor != null) {
            if (!visited.add(cursor)) {
                return null;
            }
            RawDiscoveredMod parentMod = all.get(cursor);
            if (parentMod == null) {
                break;
            }
            String next = parentMod.parentId();
            if (next == null || next.isBlank() || !all.containsKey(next)) {
                break;
            }
            cursor = next;
        }
        return candidateParent;
    }

    public static String deriveSummary(String description) {
        if (description == null || description.isBlank()) {
            return "";
        }
        int nl = description.indexOf('\n');
        String firstLine = (nl >= 0 ? description.substring(0, nl) : description).trim();
        return firstLine;
    }

    @Override
    public CatalogMode mode() {
        return mode;
    }

    @Override
    public DiscoverySource source() {
        return source;
    }

    @Override
    public boolean hasHierarchy() {
        return hasHierarchy;
    }

    @Override
    public boolean hasLibraries() {
        return hasLibraries;
    }

    @Override
    public Collection<DiscoveredMod> allMods() {
        return modsById.values();
    }

    @Override
    public List<DiscoveredMod> topLevelMods() {
        return topLevelMods;
    }

    @Override
    public Optional<DiscoveredMod> getMod(String modId) {
        return Optional.ofNullable(modsById.get(modId));
    }

    @Override
    public List<DiscoveredMod> getChildren(String parentModId) {
        return childrenByParentId.getOrDefault(parentModId, List.of());
    }
}
