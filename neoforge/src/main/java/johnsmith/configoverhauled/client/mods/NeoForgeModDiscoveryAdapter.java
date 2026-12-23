package johnsmith.configoverhauled.client.mods;

import johnsmith.configoverhauled.api.client.mods.CatalogMode;
import johnsmith.configoverhauled.api.client.mods.DiscoverySource;
import johnsmith.configoverhauled.api.client.mods.ModBadge;
import johnsmith.configoverhauled.api.client.mods.ModLink;
import johnsmith.configoverhauled.impl.client.mods.IModDiscoveryAdapter;
import johnsmith.configoverhauled.impl.client.mods.ModConfigOpener;
import johnsmith.configoverhauled.impl.client.mods.ModIconSource;
import johnsmith.configoverhauled.impl.client.mods.RawDiscoveredMod;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.modlist.ModListScreen;
import net.neoforged.neoforgespi.language.IModInfo;

import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * NeoForge {@link IModDiscoveryAdapter} backed by {@link ModList}, {@link IModInfo},
 * {@link IConfigScreenFactory}, and {@link ModListScreen}.
 */
public final class NeoForgeModDiscoveryAdapter implements IModDiscoveryAdapter {

    @Override
    public DiscoverySource source() {
        return DiscoverySource.NEOFORGE;
    }

    @Override
    public CatalogMode mode() {
        return CatalogMode.ALL_MODS;
    }

    @Override
    public boolean supportsNativeScreenSwap() {
        return true;
    }

    @Override
    public List<RawDiscoveredMod> discoverMods() {
        List<RawDiscoveredMod> result = new ArrayList<>();
        for (IModInfo modInfo : ModList.get().getMods()) {
            String modId = modInfo.getModId();
            if (modId == null || modId.isBlank()) {
                continue;
            }

            Optional<? extends ModContainer> containerOpt = ModList.get().getModContainerById(modId);
            ModConfigOpener configOpener = containerOpt
                    .flatMap(container -> container.getCustomExtension(IConfigScreenFactory.class)
                            .map(factory -> (ModConfigOpener) parent -> factory.createScreen(container, parent)))
                    .orElse(null);

            List<String> authors = parseCsvList(modInfo.getConfig().getConfigElement("authors").map(Object::toString).orElse(""));
            List<String> contributors = parseCsvList(modInfo.getConfig().getConfigElement("credits").map(Object::toString).orElse(""));

            List<ModLink> links = new ArrayList<>();
            modInfo.getModURL().ifPresent(url -> {
                String str = url.toString();
                if (ModLink.isSafeUrl(str)) {
                    links.add(new ModLink(ModLink.LinkKind.HOMEPAGE, Component.translatable("config_overhauled.mods.link.homepage"), str));
                }
            });
            modInfo.getOwningFile().getConfig().getConfigElement("issueTrackerURL")
                    .map(Object::toString)
                    .filter(ModLink::isSafeUrl)
                    .ifPresent(url -> links.add(new ModLink(
                            ModLink.LinkKind.ISSUES,
                            Component.translatable("config_overhauled.mods.link.issues"),
                            url.trim()
                    )));

            Set<ModBadge> badges = EnumSet.noneOf(ModBadge.class);
            if ("minecraft".equals(modId) || "neoforge".equals(modId)) {
                badges.add(ModBadge.BUILTIN);
            }

            result.add(new RawDiscoveredMod(
                    modId,
                    modInfo.getDisplayName() != null ? modInfo.getDisplayName() : modId,
                    modInfo.getVersion() != null ? modInfo.getVersion().toString() : "",
                    "",
                    modInfo.getDescription() != null ? modInfo.getDescription() : "",
                    authors,
                    contributors,
                    links,
                    badges,
                    null,
                    createLazyLogoSource(modInfo),
                    configOpener,
                    DiscoverySource.NEOFORGE
            ));
        }
        return result;
    }

    @Override
    public boolean isNativeModsScreen(@Nullable Screen screen) {
        return screen instanceof ModListScreen;
    }

    @Override
    public Screen createNativeModsScreen(@Nullable Screen parent) {
        return ModListScreen.create(parent);
    }

    @Override
    public ModIconSource nativeSwapIcon() {
        return ModList.get().getModContainerById("neoforge")
                .map(c -> createLazyLogoSource(c.getModInfo()))
                .orElse(ModIconSource.None.INSTANCE);
    }

    @Override
    public String nativeScreenName() {
        return "NeoForge Mods";
    }

    private static ModIconSource createLazyLogoSource(IModInfo modInfo) {
        // NeoForge 26.3+ separates square icons ("iconFile") from wide banners ("bannerFile").
        // Prefer square "iconFile" first, falling back to legacy "logoFile" (validated for 1:1 squareness by ModIconCache).
        Optional<String> iconOpt = modInfo.getConfig().getConfigElement("iconFile")
                .map(Object::toString)
                .map(String::trim)
                .filter(s -> !s.isBlank());
        if (iconOpt.isEmpty()) {
            iconOpt = modInfo.getLogoFile()
                    .map(String::trim)
                    .filter(s -> !s.isBlank());
        }
        if (iconOpt.isEmpty()) {
            return ModIconSource.None.INSTANCE;
        }
        String iconFile = iconOpt.get();
        return new ModIconSource.LazyBytes(() -> {
            try (InputStream stream = modInfo.getOwningFile().getFile().getContents().openFile(iconFile)) {
                if (stream != null) {
                    return Optional.of(stream.readAllBytes());
                }
            } catch (IOException | RuntimeException ignored) {
            }
            return Optional.empty();
        });
    }

    private static List<String> parseCsvList(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
