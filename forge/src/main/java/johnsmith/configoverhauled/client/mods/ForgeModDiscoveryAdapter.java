package johnsmith.configoverhauled.client.mods;

import johnsmith.configoverhauled.api.client.mods.CatalogMode;
import johnsmith.configoverhauled.api.client.mods.DiscoverySource;
import johnsmith.configoverhauled.api.client.mods.ModBadge;
import johnsmith.configoverhauled.api.client.mods.ModLink;
import johnsmith.configoverhauled.impl.client.mods.IModDiscoveryAdapter;
import johnsmith.configoverhauled.impl.client.mods.ModConfigOpener;
import johnsmith.configoverhauled.impl.client.mods.ModIconSource;
import johnsmith.configoverhauled.impl.client.mods.RawDiscoveredMod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.gui.ModListScreen;
import net.minecraftforge.fml.ModContainer;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.forgespi.language.IModInfo;

import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Forge {@link IModDiscoveryAdapter} backed by {@link ModList}, {@link IModInfo},
 * {@link ConfigScreenHandler.ConfigScreenFactory}, and {@link ModListScreen}.
 */
public final class ForgeModDiscoveryAdapter implements IModDiscoveryAdapter {

    @Override
    public DiscoverySource source() {
        return DiscoverySource.FORGE;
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
        for (IModInfo modInfo : ModList.getMods()) {
            String modId = modInfo.getModId();
            if (modId == null || modId.isBlank()) {
                continue;
            }

            Optional<? extends ModContainer> containerOpt = ModList.getModContainerById(modId);
            ModConfigOpener configOpener = containerOpt
                    .flatMap(c -> c.getCustomExtension(ConfigScreenHandler.ConfigScreenFactory.class))
                    .<ModConfigOpener>map(factory -> parent -> factory.screenFunction().apply(Minecraft.getInstance(), parent))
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
            if ("minecraft".equals(modId) || "forge".equals(modId)) {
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
                    DiscoverySource.FORGE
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
        return new ModListScreen(parent);
    }

    @Override
    public ModIconSource nativeSwapIcon() {
        return ModList.getModContainerById("forge")
                .map(c -> createLazyLogoSource(c.getModInfo()))
                .orElse(ModIconSource.None.INSTANCE);
    }

    @Override
    public String nativeScreenName() {
        return "Forge Mods";
    }

    private static ModIconSource createLazyLogoSource(IModInfo modInfo) {
        Optional<String> logoOpt = modInfo.getLogoFile();
        if (logoOpt.isEmpty() || logoOpt.get().isBlank()) {
            return ModIconSource.None.INSTANCE;
        }
        String logoFile = logoOpt.get();
        return new ModIconSource.LazyBytes(() -> {
            try {
                Path logoPath = modInfo.getOwningFile().getFile().findResource(logoFile.split("/"));
                if (Files.exists(logoPath)) {
                    return Optional.of(Files.readAllBytes(logoPath));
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
