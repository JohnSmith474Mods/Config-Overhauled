package johnsmith.configoverhauled.client.mods;

import com.terraformersmc.modmenu.ModMenu;
import com.terraformersmc.modmenu.gui.ModsScreen;
import com.terraformersmc.modmenu.util.mod.Mod;

import johnsmith.configoverhauled.api.client.mods.DiscoverySource;
import johnsmith.configoverhauled.api.client.mods.ModBadge;
import johnsmith.configoverhauled.api.client.mods.ModLink;
import johnsmith.configoverhauled.impl.client.mods.ModConfigOpener;
import johnsmith.configoverhauled.impl.client.mods.ModIconSource;
import johnsmith.configoverhauled.impl.client.mods.RawDiscoveredMod;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Isolated bridge to Mod Menu's runtime registry and {@link ModsScreen}.
 * Only class-loaded when {@code FabricLoader.getInstance().isModLoaded("modmenu")} is {@code true}.
 */
final class ModMenuBridge {
    private ModMenuBridge() {}

    static List<RawDiscoveredMod> discoverMods() {
        List<RawDiscoveredMod> result = new ArrayList<>();
        for (Mod mod : ModMenu.MODS.values()) {
            if (mod == null || mod.isHidden()) {
                continue;
            }
            String modId = mod.getId();
            if (modId == null || modId.isBlank()) {
                continue;
            }

            Set<ModBadge> badges = mapBadges(mod);
            if (FabricLoader.getInstance().getModContainer(modId).isEmpty() && !ModMenu.PARENT_MAP.get(mod).isEmpty()) {
                badges.add(ModBadge.SYNTHETIC_PARENT);
            }

            List<ModLink> links = extractLinks(mod);
            ModIconSource iconSource = createLazyFabricIcon(modId);
            ModConfigOpener configOpener = ModMenu.hasConfigScreen(modId)
                    ? parent -> ModMenu.getConfigScreen(modId, parent)
                    : null;

            result.add(new RawDiscoveredMod(
                    modId,
                    safeNonEmpty(mod.getTranslatedName(), mod.getName(), modId),
                    safeString(mod.getVersion()),
                    safeNonEmpty(mod.getTranslatedSummary(), mod.getSummary(), ""),
                    safeNonEmpty(mod.getTranslatedDescription(), mod.getDescription(), ""),
                    mod.getAuthors() != null ? List.copyOf(mod.getAuthors()) : List.of(),
                    mod.getContributors() != null ? List.copyOf(mod.getContributors().keySet()) : List.of(),
                    links,
                    badges,
                    mod.getParent(),
                    iconSource,
                    configOpener,
                    DiscoverySource.FABRIC_MOD_MENU
            ));
        }
        return result;
    }

    static boolean isNativeModsScreen(@Nullable Screen screen) {
        return screen instanceof ModsScreen;
    }

    static Screen createNativeModsScreen(@Nullable Screen parent) {
        return new ModsScreen(parent);
    }

    static ModIconSource nativeSwapIcon() {
        return createLazyFabricIcon("modmenu");
    }

    static ModIconSource createLazyFabricIcon(String modId) {
        if (FabricLoader.getInstance().getModContainer(modId).isEmpty()) {
            return ModIconSource.None.INSTANCE;
        }
        return new ModIconSource.LazyBytes(() -> FabricLoader.getInstance().getModContainer(modId)
                .flatMap(container -> container.getMetadata().getIconPath(64).flatMap(container::findPath))
                .flatMap(path -> {
                    try {
                        return Optional.of(Files.readAllBytes(path));
                    } catch (IOException | RuntimeException ignored) {
                        return Optional.empty();
                    }
                }));
    }

    private static Set<ModBadge> mapBadges(Mod mod) {
        Set<ModBadge> badges = EnumSet.noneOf(ModBadge.class);
        if (mod.getBadges() != null) {
            for (Mod.Badge badge : mod.getBadges()) {
                if (badge == null) {
                    continue;
                }
                switch (badge.name()) {
                    case "LIBRARY" -> badges.add(ModBadge.LIBRARY);
                    case "CLIENT" -> badges.add(ModBadge.CLIENT_ONLY);
                    case "DEPRECATED" -> badges.add(ModBadge.DEPRECATED);
                    case "MINECRAFT" -> badges.add(ModBadge.BUILTIN);
                    default -> {
                        // Ignore unknown/removed badges defensively across 26.x releases
                    }
                }
            }
        }
        String id = mod.getId();
        if ("minecraft".equals(id) || "java".equals(id) || "fabricloader".equals(id)) {
            badges.add(ModBadge.BUILTIN);
        }
        return badges;
    }

    private static List<ModLink> extractLinks(Mod mod) {
        List<ModLink> links = new ArrayList<>();
        addIfValid(links, ModLink.LinkKind.HOMEPAGE, Component.translatable("config_overhauled.mods.link.homepage"), mod.getWebsite());
        addIfValid(links, ModLink.LinkKind.ISSUES, Component.translatable("config_overhauled.mods.link.issues"), mod.getIssueTracker());
        addIfValid(links, ModLink.LinkKind.SOURCES, Component.translatable("config_overhauled.mods.link.sources"), mod.getSource());

        Map<String, String> extra = mod.getLinks();
        if (extra != null) {
            for (Map.Entry<String, String> entry : extra.entrySet()) {
                String key = entry.getKey();
                String url = entry.getValue();
                if (!ModLink.isSafeUrl(url)) {
                    continue;
                }
                ModLink.LinkKind kind = classifyLinkKey(key);
                Component label = key != null && !key.isBlank()
                        ? Component.translatable(key)
                        : Component.literal(url);
                links.add(new ModLink(kind, label, url.trim()));
            }
        }
        return links;
    }

    private static void addIfValid(List<ModLink> links, ModLink.LinkKind kind, Component label, @Nullable String url) {
        if (ModLink.isSafeUrl(url)) {
            links.add(new ModLink(kind, label, url.trim()));
        }
    }

    private static ModLink.LinkKind classifyLinkKey(@Nullable String key) {
        if (key == null) {
            return ModLink.LinkKind.CUSTOM;
        }
        String lower = key.toLowerCase(Locale.ROOT);
        if (lower.contains("wiki")) return ModLink.LinkKind.WIKI;
        if (lower.contains("discord")) return ModLink.LinkKind.DISCORD;
        if (lower.contains("donate") || lower.contains("patreon") || lower.contains("kofi")) return ModLink.LinkKind.DONATE;
        if (lower.contains("issue")) return ModLink.LinkKind.ISSUES;
        if (lower.contains("source") || lower.contains("github")) return ModLink.LinkKind.SOURCES;
        if (lower.contains("homepage") || lower.contains("website")) return ModLink.LinkKind.HOMEPAGE;
        return ModLink.LinkKind.CUSTOM;
    }

    private static String safeNonEmpty(@Nullable String first, @Nullable String second, String fallback) {
        if (first != null && !first.isBlank()) return first;
        if (second != null && !second.isBlank()) return second;
        return fallback;
    }

    private static String safeString(@Nullable String value) {
        return value != null ? value : "";
    }
}
