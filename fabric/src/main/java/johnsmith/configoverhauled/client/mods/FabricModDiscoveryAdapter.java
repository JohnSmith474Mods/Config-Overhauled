package johnsmith.configoverhauled.client.mods;

import johnsmith.configoverhauled.api.client.mods.CatalogMode;
import johnsmith.configoverhauled.api.client.mods.DiscoverySource;
import johnsmith.configoverhauled.api.client.mods.ModBadge;
import johnsmith.configoverhauled.api.client.mods.ModLink;
import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.registry.ConfigRegistry;
import johnsmith.configoverhauled.impl.client.mods.IModDiscoveryAdapter;
import johnsmith.configoverhauled.impl.client.mods.ModIconSource;
import johnsmith.configoverhauled.impl.client.mods.RawDiscoveredMod;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ContactInformation;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.fabricmc.loader.api.metadata.Person;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Fabric {@link IModDiscoveryAdapter} supporting both:
 * <ul>
 *     <li>Soft opt-in Mod Menu integration ({@link CatalogMode#ALL_MODS}) via isolated {@link ModMenuBridge}.</li>
 *     <li>Standalone Config Overhauled-only mode ({@link CatalogMode#CONFIG_OVERHAULED_ONLY}) when Mod Menu is absent.</li>
 * </ul>
 */
public final class FabricModDiscoveryAdapter implements IModDiscoveryAdapter {

    public static boolean isModMenuLoaded() {
        return FabricLoader.getInstance().isModLoaded("modmenu");
    }

    @Override
    public DiscoverySource source() {
        return isModMenuLoaded() ? DiscoverySource.FABRIC_MOD_MENU : DiscoverySource.FABRIC_CO_ONLY;
    }

    @Override
    public CatalogMode mode() {
        return isModMenuLoaded() ? CatalogMode.ALL_MODS : CatalogMode.CONFIG_OVERHAULED_ONLY;
    }

    @Override
    public boolean supportsNativeScreenSwap() {
        return isModMenuLoaded();
    }

    @Override
    public List<RawDiscoveredMod> discoverMods() {
        if (isModMenuLoaded()) {
            return ModMenuBridge.discoverMods();
        }
        return discoverConfigOverhauledOnly();
    }

    @Override
    public boolean isNativeModsScreen(@Nullable Screen screen) {
        return isModMenuLoaded() && ModMenuBridge.isNativeModsScreen(screen);
    }

    @Override
    public @Nullable Screen createNativeModsScreen(@Nullable Screen parent) {
        return isModMenuLoaded() ? ModMenuBridge.createNativeModsScreen(parent) : null;
    }

    @Override
    public ModIconSource nativeSwapIcon() {
        return isModMenuLoaded() ? ModMenuBridge.nativeSwapIcon() : ModIconSource.None.INSTANCE;
    }

    @Override
    public String nativeScreenName() {
        return "Mod Menu";
    }

    private static List<RawDiscoveredMod> discoverConfigOverhauledOnly() {
        List<RawDiscoveredMod> result = new ArrayList<>();
        for (ConfigManager manager : ConfigRegistry.getAllManagers()) {
            String modId = manager.modId();
            Optional<ModContainer> containerOpt = FabricLoader.getInstance().getModContainer(modId);

            String displayName = modId;
            String version = "";
            String description = "";
            List<String> authors = List.of();
            List<String> contributors = List.of();
            List<ModLink> links = new ArrayList<>();
            ModIconSource iconSource = ModIconSource.None.INSTANCE;

            if (containerOpt.isPresent()) {
                ModContainer container = containerOpt.get();
                ModMetadata meta = container.getMetadata();
                displayName = meta.getName() != null && !meta.getName().isBlank() ? meta.getName() : modId;
                version = meta.getVersion() != null ? meta.getVersion().getFriendlyString() : "";
                description = meta.getDescription() != null ? meta.getDescription() : "";
                authors = meta.getAuthors().stream().map(Person::getName).toList();
                contributors = meta.getContributors().stream().map(Person::getName).toList();

                ContactInformation contact = meta.getContact();
                contact.get("homepage").filter(ModLink::isSafeUrl).ifPresent(url ->
                        links.add(new ModLink(ModLink.LinkKind.HOMEPAGE, Component.translatable("config_overhauled.mods.link.homepage"), url.trim())));
                contact.get("issues").filter(ModLink::isSafeUrl).ifPresent(url ->
                        links.add(new ModLink(ModLink.LinkKind.ISSUES, Component.translatable("config_overhauled.mods.link.issues"), url.trim())));
                contact.get("sources").filter(ModLink::isSafeUrl).ifPresent(url ->
                        links.add(new ModLink(ModLink.LinkKind.SOURCES, Component.translatable("config_overhauled.mods.link.sources"), url.trim())));

                iconSource = new ModIconSource.LazyBytes(() -> meta.getIconPath(64)
                        .flatMap(container::findPath)
                        .flatMap(path -> {
                            try {
                                return Optional.of(Files.readAllBytes(path));
                            } catch (IOException | RuntimeException ignored) {
                                return Optional.empty();
                            }
                        }));
            }

            Set<ModBadge> badges = EnumSet.of(ModBadge.CONFIG_OVERHAULED);
            result.add(new RawDiscoveredMod(
                    modId,
                    displayName,
                    version,
                    "",
                    description,
                    authors,
                    contributors,
                    links,
                    badges,
                    null,
                    iconSource,
                    manager::createScreen,
                    DiscoverySource.FABRIC_CO_ONLY
            ));
        }
        return result;
    }
}
