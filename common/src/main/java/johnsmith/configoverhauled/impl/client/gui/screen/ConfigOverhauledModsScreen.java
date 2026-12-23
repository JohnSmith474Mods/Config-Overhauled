package johnsmith.configoverhauled.impl.client.gui.screen;

import johnsmith.configoverhauled.Config;
import johnsmith.configoverhauled.Constants;
import johnsmith.configoverhauled.api.client.mods.CatalogMode;
import johnsmith.configoverhauled.api.client.mods.DiscoveredMod;
import johnsmith.configoverhauled.api.client.mods.ModBadge;
import johnsmith.configoverhauled.api.client.mods.ModCatalog;
import johnsmith.configoverhauled.api.client.mods.ModLink;
import johnsmith.configoverhauled.impl.client.gui.FestiveSnowOverlay;
import johnsmith.configoverhauled.impl.client.gui.LandmarkFocusController;
import johnsmith.configoverhauled.impl.client.gui.entry.MarqueeTextRenderer;
import johnsmith.configoverhauled.impl.client.gui.manifest.ModIconCache;
import johnsmith.configoverhauled.impl.client.gui.popup.ModDropModalOverlay;
import johnsmith.configoverhauled.impl.client.gui.widget.SquareIconButton;
import johnsmith.configoverhauled.impl.client.mods.ClientServices;
import johnsmith.configoverhauled.impl.client.mods.DefaultDiscoveredMod;
import johnsmith.configoverhauled.impl.client.mods.DefaultModCatalog;
import johnsmith.configoverhauled.impl.client.mods.IModDiscoveryAdapter;
import johnsmith.configoverhauled.impl.client.mods.ModDescriptionFormatter;
import johnsmith.configoverhauled.impl.client.mods.ModIconSource;
import johnsmith.configoverhauled.impl.client.mods.ModsScreenCoordinator;
import johnsmith.configoverhauled.impl.client.mods.drop.DropValidationReport;
import johnsmith.configoverhauled.impl.client.mods.drop.DroppedModManifest;
import johnsmith.configoverhauled.impl.client.mods.drop.ModDropPipeline;
import johnsmith.configoverhauled.impl.client.mods.drop.SessionDropLog;
import johnsmith.configoverhauled.impl.platform.Services;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import org.jetbrains.annotations.Nullable;
import com.mojang.blaze3d.platform.InputConstants;

import java.nio.file.Files;
import java.net.URI;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Unified, 100% narrated, keyboard-first Mods screen aligned pixel-for-pixel with
 * {@link DefaultConfigLandingScreen}.
 */
public final class ConfigOverhauledModsScreen extends Screen {
    private static final Identifier MENU_LIST_BACKGROUND = Identifier.withDefaultNamespace("textures/gui/menu_list_background.png");
    private static final Identifier INWORLD_MENU_LIST_BACKGROUND = Identifier.withDefaultNamespace("textures/gui/inworld_menu_list_background.png");
    private static final Identifier INWORLD_HEADER_SEPARATOR = Identifier.withDefaultNamespace("textures/gui/inworld_header_separator.png");
    private static final Identifier INWORLD_FOOTER_SEPARATOR = Identifier.withDefaultNamespace("textures/gui/inworld_footer_separator.png");
    private static final Identifier SELECT_SPRITE = Identifier.withDefaultNamespace("transferable_list/select");
    private static final Identifier SELECT_HIGHLIGHTED_SPRITE = Identifier.withDefaultNamespace("transferable_list/select_highlighted");
    private static final Identifier ICON_HOMEPAGE = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/icon/homepage.png");
    private static final Identifier ICON_ISSUES = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/icon/issues.png");
    private static final Identifier ICON_SOURCE = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/icon/source.png");
    private static final Identifier ICON_WIKI = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/icon/wiki.png");
    private static final Identifier ICON_CONFIGURE = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/icon/configure.png");
    private static final Identifier ICON_FILTER_ALL = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/icon/all.png");
    private static final Identifier ICON_FILTER_CONFIGURABLE = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/icon/configurable.png");
    private static final Identifier ICON_LIBS_SHOW = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/icon/show.png");
    private static final Identifier ICON_LIBS_HIDE = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/icon/hide.png");
    private static final Identifier ICON_WARNINGS = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/icon/warnings.png");

    // Exact layout constants matching DefaultConfigLandingScreen
    private static final int OUTER_MARGIN = 12;
    private static final int TOP_MARGIN = 10;
    private static final int FOOTER_HEIGHT = 30;
    private static final int MAX_CONTENT_WIDTH = 520;
    private static final int PANEL_GAP = 8;
    private static final int PANEL_PADDING = 8;
    private static final int HEADER_HEIGHT = 54;
    private static final int ROW_HEIGHT = 30;
    private static final int ICON_BOX_SIZE = 24;
    private static final int LIST_HEADER_HEIGHT = 18;
    private static final int SEARCH_ROW_HEIGHT = 20;
    private static final int SCROLLBAR_WIDTH = 4;
    private static final int NAV_ROW_SIDE_MARGIN = 7;
    private static final int NAV_ICON_INSET = 2; // 1px outline border + 1px inner margin
    private static final int NAV_NESTING_BAR_WIDTH = 2;
    private static final int NAV_NESTING_BAR_ICON_GAP = 1;
    private static final int NAV_CHILD_ICON_INSET = NAV_ICON_INSET + NAV_NESTING_BAR_WIDTH + NAV_NESTING_BAR_ICON_GAP;
    private static final int NAV_ICON_TEXT_GAP = 4;
    private static final int MAX_ICON_DECODES_PER_FRAME = 6;
    private static final long DOUBLE_CLICK_WINDOW_MS = 400L;

    private static final int DIVIDER_COLOR = 0x66FFFFFF;
    private static final int ROW_SELECTED_BG = 0xFF000000;
    private static final int ROW_SELECTED_FOCUSED_OUTLINE = 0xFFFFFFFF;
    private static final int ROW_GREY_OUTLINE = 0xFF808080;
    private static final int ICON_HOVER_SCRIM = -1601138544; // 0xA0909090 vanilla transferable list scrim
    private static final int NAV_SUBTITLE_COLOR = 0xFF8C8C8C;
    private static final int NAV_SUBTITLE_COLLAPSED_COLOR = 0xFFB8A26A;
    private static final int NESTING_BAR_COLOR = 0x44FFFFFF;
    private static final int NESTING_BAR_SELECTED_COLOR = 0xFFFFFFFF;
    private static final int SCROLLBAR_TRACK_COLOR = 0x44222222;
    private static final int SCROLLBAR_THUMB_COLOR = 0xAA9A9A9A;

    private enum FilterMode {
        ALL("config_overhauled.mods.filter.all"),
        CONFIGURABLE("config_overhauled.mods.filter.configurable"),
        CONFIG_OVERHAULED("config_overhauled.mods.filter.config_overhauled");

        final String translationKey;

        FilterMode(String translationKey) {
            this.translationKey = translationKey;
        }

        FilterMode next(CatalogMode catalogMode) {
            if (catalogMode == CatalogMode.CONFIG_OVERHAULED_ONLY) {
                return ALL;
            }
            return switch (this) {
                case ALL -> CONFIGURABLE;
                case CONFIGURABLE -> CONFIG_OVERHAULED;
                case CONFIG_OVERHAULED -> ALL;
            };
        }
    }

    private enum StatusTone {
        SUCCESS(Constants.Gui.COLOR_STATUS_SUCCESS),
        ERROR(Constants.Gui.COLOR_STATUS_ERROR);

        final int color;

        StatusTone(int color) {
            this.color = color;
        }
    }

    private record HeaderStatus(String message, StatusTone tone) {}

    private record CanonicalLinkSlot(ModLink.LinkKind kind, String labelKey, Identifier iconTexture) {}

    private static final List<CanonicalLinkSlot> CANONICAL_LINK_SLOTS = List.of(
            new CanonicalLinkSlot(ModLink.LinkKind.HOMEPAGE, "config_overhauled.mods.link.homepage", ICON_HOMEPAGE),
            new CanonicalLinkSlot(ModLink.LinkKind.ISSUES, "config_overhauled.mods.link.issues", ICON_ISSUES),
            new CanonicalLinkSlot(ModLink.LinkKind.SOURCES, "config_overhauled.mods.link.sources", ICON_SOURCE),
            new CanonicalLinkSlot(ModLink.LinkKind.WIKI, "config_overhauled.mods.link.wiki", ICON_WIKI)
    );

    private record VisibleRow(DiscoveredMod mod, boolean isChild, boolean hasChildren, boolean collapsed) {}

    private record WrappedDescLine(FormattedCharSequence text, int indentPx) {}

    private final @Nullable Screen parent;
    private ModCatalog catalog;
    private FilterMode filterMode = FilterMode.ALL;
    private boolean showLibraries = false;
    private String searchQuery = "";
    private final Set<String> collapsedParents = new HashSet<>();
    private List<VisibleRow> visibleRows = List.of();

    private @Nullable String selectedModId;
    private @Nullable HeaderStatus headerStatus;
    private @Nullable List<FormattedCharSequence> deferredTooltip;
    private double listScroll = 0.0;
    private double detailScroll = 0.0;
    private long lastClickMs = 0L;
    private @Nullable String lastClickedModId;

    // Layout bounds (matching DefaultConfigLandingScreen)
    private int contentLeft;
    private int contentWidth;
    private int headerTop;
    private int headerHeight;
    private int splitTop;
    private int splitBottom;
    private int leftColX;
    private int leftColWidth;
    private int leftPanelTop;
    private int leftPanelBottom;
    private int leftListTop;
    private int leftListHeight;
    private int rightPaneX;
    private int rightPaneWidth;
    private int rightHeaderBottom;
    private int rightFooterDividerY;
    private int rightFooterButtonY;
    private int descTop;
    private int descHeight;

    // Widgets & Continents
    private LandmarkFocusController landmarks;
    private LandmarkFocusController.Continent headerContinent;
    private LandmarkFocusController.Continent outlinerContinent;
    private LandmarkFocusController.Continent contentsContinent;
    private LandmarkFocusController.Continent searchContinent;
    private LandmarkFocusController.Continent footerContinent;
    private @Nullable LandmarkFocusController.Continent swapContinent;

    private @Nullable SquareIconButton dropHistoryButton;
    private @Nullable Button collapseAllButton;
    private EditBox searchBox;
    private Button clearSearchButton;
    private @Nullable SquareIconButton filterButton;
    private @Nullable SquareIconButton librariesButton;
    private SquareIconButton configureButton;
    private Button openModsFolderButton;
    private Button doneButton;
    private @Nullable SquareIconButton swapButton;
    private @Nullable Button snowToggleButton;
    private final List<SquareIconButton> linkButtons = new ArrayList<>();
    private @Nullable ModDropModalOverlay activeModalOverlay;

    public ConfigOverhauledModsScreen(@Nullable Screen parent) {
        super(resolveScreenTitle());
        this.parent = parent;
        this.catalog = DefaultModCatalog.get();
        for (DiscoveredMod mod : this.catalog.topLevelMods()) {
            if (!mod.childIds().isEmpty()) {
                this.collapsedParents.add(mod.modId());
            }
        }
    }

    private static Component resolveScreenTitle() {
        ModCatalog cat = DefaultModCatalog.get();
        return cat.mode() == CatalogMode.CONFIG_OVERHAULED_ONLY
                ? Component.translatable("config_overhauled.mods.title_co_only")
                : Component.translatable("config_overhauled.mods.title");
    }

    @Override
    protected void init() {
        this.catalog = DefaultModCatalog.get();
        this.linkButtons.clear();

        this.contentWidth = Math.max(280, Math.min(this.width - OUTER_MARGIN * 2, MAX_CONTENT_WIDTH));
        this.contentLeft = (this.width - this.contentWidth) / 2;
        this.headerTop = TOP_MARGIN;
        this.headerHeight = HEADER_HEIGHT;

        this.splitTop = this.headerTop + this.headerHeight + PANEL_GAP;
        this.splitBottom = Math.max(this.splitTop + 90, this.height - FOOTER_HEIGHT - PANEL_GAP);

        this.leftColWidth = Math.clamp((int) (this.contentWidth * 0.38f), 140, 190);
        this.leftColX = this.contentLeft;
        this.rightPaneX = this.leftColX + this.leftColWidth + PANEL_GAP;
        this.rightPaneWidth = Math.max(130, this.contentLeft + this.contentWidth - this.rightPaneX);

        // Left column: integrated header + scrollable list above bottom-aligned search bar
        int leftSearchY = this.splitBottom - SEARCH_ROW_HEIGHT;
        this.leftPanelTop = this.splitTop;
        this.leftPanelBottom = Math.max(this.leftPanelTop + LIST_HEADER_HEIGHT + 40, leftSearchY - 6);
        this.leftListTop = this.leftPanelTop + LIST_HEADER_HEIGHT;
        this.leftListHeight = Math.max(40, this.leftPanelBottom - this.leftListTop);

        // Header panel right-side square icon controls: [Filter] [Libs]
        int headerBtnY = this.headerTop + PANEL_PADDING + 2;
        int headerBtnSize = SquareIconButton.DEFAULT_SIZE;
        int cursorRight = this.contentLeft + this.contentWidth - PANEL_PADDING;

        if (this.catalog.hasLibraries()) {
            cursorRight -= headerBtnSize;
            this.librariesButton = SquareIconButton.silhouette(
                    cursorRight,
                    headerBtnY,
                    headerBtnSize,
                    this.getLibrariesLabel(),
                    this.getLibrariesIcon(),
                    b -> {
                        this.showLibraries = !this.showLibraries;
                        this.syncLibrariesButton();
                        this.listScroll = 0.0;
                        this.rebuildVisibleRows();
                    }
            );
            this.syncLibrariesButton();
            this.addRenderableWidget(this.librariesButton);
            cursorRight -= 4;
        } else {
            this.librariesButton = null;
        }

        if (this.catalog.mode() != CatalogMode.CONFIG_OVERHAULED_ONLY) {
            cursorRight -= headerBtnSize;
            this.filterButton = SquareIconButton.silhouette(
                    cursorRight,
                    headerBtnY,
                    headerBtnSize,
                    this.getFilterLabel(),
                    this.getFilterIcon(),
                    b -> {
                        this.filterMode = this.filterMode.next(this.catalog.mode());
                        this.syncFilterButton();
                        this.listScroll = 0.0;
                        this.rebuildVisibleRows();
                    }
            );
            this.syncFilterButton();
            this.addRenderableWidget(this.filterButton);
            cursorRight -= 4;
        } else {
            this.filterButton = null;
        }

        // Session drop-history square button (visible once at least one mod was dropped this session)
        if (SessionDropLog.hasEntries()) {
            cursorRight -= headerBtnSize;
            this.dropHistoryButton = SquareIconButton.silhouette(
                    cursorRight,
                    headerBtnY,
                    headerBtnSize,
                    Component.translatable("config_overhauled.mods.drop.history.tooltip", SessionDropLog.entryCount()),
                    ICON_WARNINGS,
                    b -> this.openSessionHistoryModal()
            );
            this.addRenderableWidget(this.dropHistoryButton);
        } else {
            this.dropHistoryButton = null;
        }

        // Left column bottom search row (exact DefaultConfigLandingScreen parity: [collapseAll] [Search...] [X])
        int smallBtnW = SEARCH_ROW_HEIGHT;
        int searchGap = 2;
        int searchX = this.leftColX;
        if (this.catalog.hasHierarchy()) {
            this.collapseAllButton = Button.builder(Component.literal("[+]"), b -> this.toggleAllParentsCollapsed())
                    .bounds(searchX, leftSearchY, smallBtnW, SEARCH_ROW_HEIGHT)
                    .build();
            this.addRenderableWidget(this.collapseAllButton);
            searchX += smallBtnW + searchGap;
        } else {
            this.collapseAllButton = null;
        }

        int searchW = Math.max(40, (this.leftColX + this.leftColWidth) - searchX - smallBtnW - searchGap);
        this.searchBox = new EditBox(this.font, searchX, leftSearchY, searchW, SEARCH_ROW_HEIGHT, Component.translatable("config_overhauled.landing.search"));
        this.searchBox.setHint(Component.translatable("config_overhauled.landing.search").withStyle(ChatFormatting.ITALIC, ChatFormatting.DARK_GRAY));
        this.searchBox.setValue(this.searchQuery);
        this.searchBox.setResponder(value -> {
            this.searchQuery = value != null ? value : "";
            this.listScroll = 0.0;
            this.rebuildVisibleRows();
            this.updateClearButton();
        });
        this.addRenderableWidget(this.searchBox);

        this.clearSearchButton = Button.builder(Component.literal("X"), b -> {
            this.searchBox.setValue("");
            this.setFocused(this.searchBox);
        }).bounds(searchX + searchW + searchGap, leftSearchY, smallBtnW, SEARCH_ROW_HEIGHT).build();
        this.addRenderableWidget(this.clearSearchButton);
        this.updateClearButton();

        // Right detail panel header divider & bottom footer strip (5px symmetry to splitter and bottom edge)
        this.rightHeaderBottom = this.splitTop + PANEL_PADDING + ICON_BOX_SIZE + 6;
        int iconBtnSize = SquareIconButton.DEFAULT_SIZE;
        this.rightFooterButtonY = this.splitBottom - 5 - iconBtnSize;
        this.rightFooterDividerY = this.rightFooterButtonY - 6;

        int configureX = this.rightPaneX + this.rightPaneWidth - PANEL_PADDING - iconBtnSize;
        this.configureButton = SquareIconButton.silhouette(
                configureX,
                this.rightFooterButtonY,
                iconBtnSize,
                Component.translatable("config_overhauled.mods.configure"),
                ICON_CONFIGURE,
                b -> this.openSelectedConfig()
        );
        this.addRenderableWidget(this.configureButton);

        // Footer buttons (exact DefaultConfigLandingScreen parity: 150px wide, 8px gap, footerY = height - FOOTER_HEIGHT + 4)
        int footerY = this.height - FOOTER_HEIGHT + 4;
        int footerBtnGap = 8;
        int footerBtnW = Math.min(150, (this.contentWidth - footerBtnGap) / 2);
        int totalFooterW = footerBtnW * 2 + footerBtnGap;
        int footerLeft = (this.width - totalFooterW) / 2;

        this.openModsFolderButton = Button.builder(Component.translatable("config_overhauled.mods.open_mods_folder"), b -> ModsScreenCoordinator.openModsFolder())
                .bounds(footerLeft, footerY, footerBtnW, 20)
                .build();
        this.addRenderableWidget(this.openModsFolderButton);

        this.doneButton = Button.builder(CommonComponents.GUI_DONE, b -> this.onClose())
                .bounds(footerLeft + footerBtnW + footerBtnGap, footerY, footerBtnW, 20)
                .build();
        this.addRenderableWidget(this.doneButton);

        // Stable bottom-right swap button (hidden when Config.HIDE_MODS_SCREEN_CYCLE_BUTTON is enabled)
        IModDiscoveryAdapter adapter = ClientServices.MOD_DISCOVERY;
        if (adapter.supportsNativeScreenSwap() && !ModsScreenCoordinator.isCycleButtonHidden()) {
            int btnSize = SquareIconButton.DEFAULT_SIZE;
            this.swapButton = new SquareIconButton(
                    Math.max(6, this.width - btnSize - 6),
                    Math.max(6, this.height - btnSize - 6),
                    btnSize,
                    Component.translatable("config_overhauled.mods.swap_to_native", adapter.nativeScreenName()),
                    "native_swap_" + adapter.source().name().toLowerCase(Locale.ROOT),
                    adapter.nativeSwapIcon(),
                    button -> ModsScreenCoordinator.switchToNativeModsScreen(this.parent)
            );
            this.addRenderableWidget(this.swapButton);
        } else {
            this.swapButton = null;
        }

        this.snowToggleButton = FestiveSnowOverlay.createToggleButton(this.width, this.height, this.swapButton != null);
        if (this.snowToggleButton != null) {
            this.addRenderableWidget(this.snowToggleButton);
        }

        this.rebuildVisibleRows();
        this.updateCollapseAllButton();
        this.rebuildDetailLinkButtons();
        this.updateConfigureButton();
        this.registerLandmarks();

        if (this.activeModalOverlay != null) {
            this.activeModalOverlay.layout(this.width, this.height);
        }
    }

    private void registerLandmarks() {
        this.landmarks = new LandmarkFocusController();

        this.headerContinent = this.landmarks.addContinent(LandmarkFocusController.ContinentSpec
                .of(() -> new ScreenRectangle(this.contentLeft, this.headerTop, this.contentWidth, this.headerHeight))
                .title(() -> this.title)
                .subtitle(() -> this.visibleRows.size() == this.catalog.allMods().size()
                        ? Component.translatable("config_overhauled.mods.count", this.catalog.allMods().size())
                        : Component.translatable("config_overhauled.mods.count_filtered", this.visibleRows.size(), this.catalog.allMods().size()))
                .content(() -> this.headerStatus != null
                        ? Component.literal(this.headerStatus.message())
                        : Component.translatable("config_overhauled.mods.drop.hint"))
                .countries(() -> java.util.Arrays.asList(this.dropHistoryButton, this.filterButton, this.librariesButton)));
        this.addWidget(this.headerContinent);

        this.outlinerContinent = this.landmarks.addContinent(LandmarkFocusController.ContinentSpec
                .of(() -> new ScreenRectangle(this.leftColX, this.leftPanelTop, this.leftColWidth, this.leftPanelBottom - this.leftPanelTop))
                .title(() -> Component.translatable("config_overhauled.mods.list_header"))
                .subtitle(this::getSelectedOutlinerNarration)
                .onKeyPressed(this::handleOutlinerKeyPressed));
        this.addWidget(this.outlinerContinent);

        this.contentsContinent = this.landmarks.addContinent(LandmarkFocusController.ContinentSpec
                .of(() -> new ScreenRectangle(this.rightPaneX, this.splitTop, this.rightPaneWidth, this.splitBottom - this.splitTop))
                .title(() -> {
                    DiscoveredMod mod = this.getSelectedMod();
                    return mod != null ? Component.literal(mod.displayName()) : null;
                })
                .subtitle(() -> {
                    DiscoveredMod mod = this.getSelectedMod();
                    if (mod == null) return null;
                    return mod.version().isEmpty()
                            ? Component.literal(mod.modId())
                            : Component.translatable("config_overhauled.mods.version", mod.version());
                })
                .content(() -> {
                    DiscoveredMod mod = this.getSelectedMod();
                    if (mod == null) return null;
                    String raw = ModDescriptionFormatter.resolveRawDescription(mod.modId(), mod.description());
                    String clean = ModDescriptionFormatter.hasRichDescription(mod.modId())
                            ? ModDescriptionFormatter.stripTags(raw)
                            : raw;
                    return !clean.isBlank()
                            ? Component.literal(clean)
                            : Component.translatable("config_overhauled.mods.no_description");
                })
                .footer(() -> {
                    DiscoveredMod mod = this.getSelectedMod();
                    if (mod == null || mod.authors().isEmpty()) return null;
                    return Component.translatable("config_overhauled.mods.authors", String.join(", ", mod.authors()));
                })
                .countries(() -> {
                    List<GuiEventListener> list = new ArrayList<>(this.linkButtons);
                    list.add(this.configureButton);
                    return list;
                })
                .onKeyPressed(this::handleContentsScrollKeyPressed));
        this.addWidget(this.contentsContinent);

        this.searchContinent = this.landmarks.addContinent(LandmarkFocusController.ContinentSpec
                .of(() -> new ScreenRectangle(this.leftColX, this.splitBottom - SEARCH_ROW_HEIGHT, this.leftColWidth, SEARCH_ROW_HEIGHT))
                .title(() -> Component.translatable("config_overhauled.mods.narration.continent.search"))
                .countries(() -> java.util.Arrays.asList(this.collapseAllButton, this.searchBox, this.clearSearchButton)));
        this.addWidget(this.searchContinent);

        this.footerContinent = this.landmarks.addContinent(LandmarkFocusController.ContinentSpec
                .of(() -> new ScreenRectangle(this.openModsFolderButton.getX(), this.openModsFolderButton.getY(),
                        (this.doneButton.getX() + this.doneButton.getWidth()) - this.openModsFolderButton.getX(), 20))
                .title(() -> Component.translatable("config_overhauled.mods.narration.continent.footer"))
                .countries(() -> java.util.Arrays.asList(this.openModsFolderButton, this.doneButton, this.snowToggleButton)));
        this.addWidget(this.footerContinent);

        if (this.swapButton != null) {
            this.swapContinent = this.landmarks.addContinent(LandmarkFocusController.ContinentSpec
                    .of(() -> new ScreenRectangle(this.swapButton.getX(), this.swapButton.getY(), this.swapButton.getWidth(), this.swapButton.getHeight()))
                    .title(() -> Component.translatable("config_overhauled.mods.narration.continent.swap"))
                    .subtitle(() -> this.swapButton.getMessage())
                    .countries(() -> List.of(this.swapButton)));
            this.addWidget(this.swapContinent);
        } else {
            this.swapContinent = null;
        }
    }

    private @Nullable Component getSelectedOutlinerNarration() {
        if (this.selectedModId == null) {
            return null;
        }
        int idx = this.findRowIndex(this.selectedModId);
        if (idx < 0) {
            return null;
        }
        VisibleRow row = this.visibleRows.get(idx);
        DiscoveredMod mod = row.mod();
        Component configStatus = Component.translatable(mod.hasConfigScreen()
                ? "config_overhauled.mods.narration.configurable"
                : "config_overhauled.mods.narration.not_configurable");
        Component rowNarration = Component.translatable(
                "config_overhauled.mods.narration.row",
                mod.displayName(),
                mod.version(),
                configStatus
        );
        if (row.hasChildren()) {
            rowNarration = Component.translatable(
                    row.collapsed()
                            ? "config_overhauled.mods.narration.parent_collapsed"
                            : "config_overhauled.mods.narration.parent_expanded",
                    rowNarration,
                    mod.childIds().size()
            );
        }
        return rowNarration;
    }

    private boolean handleOutlinerKeyPressed(KeyEvent event) {
        if (this.visibleRows.isEmpty()) {
            return false;
        }
        int currentIdx = this.selectedModId != null ? this.findRowIndex(this.selectedModId) : -1;
        int key = event.key();
        if (key == InputConstants.KEY_DOWN) {
            int next = Math.min(this.visibleRows.size() - 1, currentIdx + 1);
            this.selectMod(this.visibleRows.get(next).mod().modId());
            this.triggerImmediateNarration(true);
            return true;
        }
        if (key == InputConstants.KEY_UP) {
            int prev = Math.max(0, currentIdx <= 0 ? 0 : currentIdx - 1);
            this.selectMod(this.visibleRows.get(prev).mod().modId());
            this.triggerImmediateNarration(true);
            return true;
        }
        if (key == InputConstants.KEY_HOME) {
            this.selectMod(this.visibleRows.getFirst().mod().modId());
            this.triggerImmediateNarration(true);
            return true;
        }
        if (key == InputConstants.KEY_END) {
            this.selectMod(this.visibleRows.getLast().mod().modId());
            this.triggerImmediateNarration(true);
            return true;
        }
        if (currentIdx >= 0) {
            VisibleRow row = this.visibleRows.get(currentIdx);
            // Space = stationary UI mutation (collapse/expand parent mod)
            if (key == InputConstants.KEY_SPACE && row.hasChildren()) {
                this.toggleParentCollapsed(row.mod().modId());
                playClickSound();
                this.triggerImmediateNarration(true);
                return true;
            }
            // Enter = focus-consuming mutation (open config screen)
            if ((key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) && row.mod().hasConfigScreen()) {
                playClickSound();
                this.openSelectedConfig();
                return true;
            }
        }
        return false;
    }

    private boolean handleContentsScrollKeyPressed(KeyEvent event) {
        int key = event.key();
        if (key == InputConstants.KEY_DOWN) {
            this.detailScroll += Constants.Gui.SCROLL_STEP_PX;
            return true;
        }
        if (key == InputConstants.KEY_UP) {
            this.detailScroll = Math.max(0.0, this.detailScroll - Constants.Gui.SCROLL_STEP_PX);
            return true;
        }
        if (key == InputConstants.KEY_PAGEDOWN) {
            this.detailScroll += Math.max(36.0, this.descHeight - 16.0);
            return true;
        }
        if (key == InputConstants.KEY_PAGEUP) {
            this.detailScroll = Math.max(0.0, this.detailScroll - Math.max(36.0, this.descHeight - 16.0));
            return true;
        }
        if (key == InputConstants.KEY_HOME) {
            this.detailScroll = 0.0;
            return true;
        }
        return false;
    }

    private void openSessionHistoryModal() {
        this.activeModalOverlay = ModDropModalOverlay.forSessionHistory(this.font, () -> this.activeModalOverlay = null);
        this.activeModalOverlay.layout(this.width, this.height);
        this.triggerImmediateNarration(true);
    }

    private Component getFilterLabel() {
        return Component.translatable(this.filterMode.translationKey);
    }

    private Identifier getFilterIcon() {
        return switch (this.filterMode) {
            case ALL -> ICON_FILTER_ALL;
            case CONFIGURABLE -> ICON_FILTER_CONFIGURABLE;
            case CONFIG_OVERHAULED -> ModsScreenCoordinator.WIZARD_HAT_ICON;
        };
    }

    private void syncFilterButton() {
        if (this.filterButton == null) {
            return;
        }
        Component stateLabel = this.getFilterLabel();
        this.filterButton.setMessage(Component.translatable("config_overhauled.mods.filter.button"));
        this.filterButton.setDirectIcon(this.getFilterIcon(), this.filterMode != FilterMode.CONFIG_OVERHAULED);
        this.filterButton.setTooltip(Tooltip.create(Component.translatable("config_overhauled.mods.filter.cycle_tooltip", stateLabel)));
    }

    private Component getLibrariesLabel() {
        return Component.translatable(this.showLibraries
                ? "config_overhauled.mods.libraries.show"
                : "config_overhauled.mods.libraries.hide");
    }

    private Identifier getLibrariesIcon() {
        return this.showLibraries ? ICON_LIBS_SHOW : ICON_LIBS_HIDE;
    }

    private void syncLibrariesButton() {
        if (this.librariesButton == null) {
            return;
        }
        Component label = this.getLibrariesLabel();
        this.librariesButton.setMessage(label);
        this.librariesButton.setDirectIcon(this.getLibrariesIcon(), true);
        this.librariesButton.setTooltip(Tooltip.create(Component.empty()
                .append(label)
                .append(Component.literal("\n").append(Component.translatable("config_overhauled.mods.libraries.tooltip")).withStyle(ChatFormatting.GRAY))));
    }

    private void updateClearButton() {
        if (this.clearSearchButton != null) {
            this.clearSearchButton.active = !this.searchQuery.isEmpty();
        }
    }

    private boolean hasCollapsibleParents() {
        for (DiscoveredMod mod : this.catalog.topLevelMods()) {
            if (!mod.childIds().isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private boolean areAllParentsCollapsed() {
        boolean any = false;
        for (DiscoveredMod mod : this.catalog.topLevelMods()) {
            if (!mod.childIds().isEmpty()) {
                any = true;
                if (!this.collapsedParents.contains(mod.modId())) {
                    return false;
                }
            }
        }
        return any;
    }

    private void toggleAllParentsCollapsed() {
        boolean collapseAll = !this.areAllParentsCollapsed();
        this.collapsedParents.clear();
        if (collapseAll) {
            for (DiscoveredMod mod : this.catalog.topLevelMods()) {
                if (!mod.childIds().isEmpty()) {
                    this.collapsedParents.add(mod.modId());
                }
            }
        }
        this.rebuildVisibleRows();
        this.updateCollapseAllButton();
    }

    private void updateCollapseAllButton() {
        if (this.collapseAllButton == null) {
            return;
        }
        boolean hasCollapsible = this.hasCollapsibleParents();
        boolean allCollapsed = hasCollapsible && this.areAllParentsCollapsed();
        this.collapseAllButton.active = hasCollapsible;
        this.collapseAllButton.setMessage(Component.literal(allCollapsed ? "[+]" : "[-]"));
    }

    private void rebuildVisibleRows() {
        List<VisibleRow> rows = new ArrayList<>();
        String needle = this.searchQuery.trim().toLowerCase(Locale.ROOT);
        boolean searching = !needle.isEmpty();

        for (DiscoveredMod topMod : this.catalog.topLevelMods()) {
            List<DiscoveredMod> children = this.catalog.getChildren(topMod.modId());
            List<DiscoveredMod> matchingChildren = new ArrayList<>();
            for (DiscoveredMod child : children) {
                if (this.matchesFilters(child, needle)) {
                    matchingChildren.add(child);
                }
            }

            boolean topMatches = this.matchesFilters(topMod, needle);
            if (!topMatches && matchingChildren.isEmpty()) {
                continue;
            }

            boolean hasVisibleChildren = !matchingChildren.isEmpty();
            boolean collapsed = hasVisibleChildren && !searching && this.collapsedParents.contains(topMod.modId());
            rows.add(new VisibleRow(topMod, false, hasVisibleChildren, collapsed));

            if (hasVisibleChildren && !collapsed) {
                for (DiscoveredMod child : matchingChildren) {
                    rows.add(new VisibleRow(child, true, false, false));
                }
            }
        }

        this.visibleRows = rows;
        this.clampListScroll();

        if (this.selectedModId == null || this.findRowIndex(this.selectedModId) < 0) {
            this.selectedModId = rows.isEmpty() ? null : rows.getFirst().mod().modId();
            this.detailScroll = 0.0;
            this.headerStatus = null;
        }
        this.rebuildDetailLinkButtons();
        this.updateConfigureButton();
    }

    private boolean matchesFilters(DiscoveredMod mod, String needle) {
        if (!this.showLibraries && mod.isLibrary() && !mod.isConfigOverhauled() && needle.isEmpty()) {
            return false;
        }
        if (this.filterMode == FilterMode.CONFIGURABLE && !mod.hasConfigScreen()) {
            return false;
        }
        if (this.filterMode == FilterMode.CONFIG_OVERHAULED && !mod.isConfigOverhauled()) {
            return false;
        }
        if (needle.isEmpty()) {
            return true;
        }
        if (mod.displayName().toLowerCase(Locale.ROOT).contains(needle)
                || mod.modId().toLowerCase(Locale.ROOT).contains(needle)
                || mod.summary().toLowerCase(Locale.ROOT).contains(needle)
                || mod.description().toLowerCase(Locale.ROOT).contains(needle)) {
            return true;
        }
        for (String author : mod.authors()) {
            if (author.toLowerCase(Locale.ROOT).contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private @Nullable DiscoveredMod getSelectedMod() {
        if (this.selectedModId == null) {
            return null;
        }
        return this.catalog.getMod(this.selectedModId).orElse(null);
    }

    private int findRowIndex(String modId) {
        for (int i = 0; i < this.visibleRows.size(); i++) {
            if (this.visibleRows.get(i).mod().modId().equals(modId)) {
                return i;
            }
        }
        return -1;
    }

    private void selectMod(String modId) {
        if (!modId.equals(this.selectedModId)) {
            this.selectedModId = modId;
            this.detailScroll = 0.0;
            this.headerStatus = null;
            this.rebuildDetailLinkButtons();
            this.updateConfigureButton();
        }
        this.ensureSelectedVisible();
    }

    private void rebuildDetailLinkButtons() {
        for (SquareIconButton old : this.linkButtons) {
            this.removeWidget(old);
        }
        this.linkButtons.clear();

        DiscoveredMod selected = this.getSelectedMod();
        int footerCeiling = this.rightFooterDividerY - 4;
        if (selected == null) {
            this.descTop = this.rightHeaderBottom + 8;
            this.descHeight = Math.max(24, footerCeiling - this.descTop);
            return;
        }

        int cursorY = this.rightHeaderBottom + 6;
        if (hasVisibleBadges(selected)) {
            cursorY += 15;
        }
        if (!selected.authors().isEmpty()) {
            cursorY += 12;
        }
        if (!selected.contributors().isEmpty()) {
            cursorY += 12;
        }

        this.descTop = cursorY + 4;
        this.descHeight = Math.max(24, footerCeiling - this.descTop);

        int btnX = this.rightPaneX + PANEL_PADDING;
        for (CanonicalLinkSlot slot : CANONICAL_LINK_SLOTS) {
            btnX = this.addCanonicalLinkButton(selected, slot, btnX);
        }
    }

    private int addCanonicalLinkButton(DiscoveredMod mod, CanonicalLinkSlot slot, int x) {
        ModLink matched = null;
        for (ModLink link : mod.links()) {
            if (link.kind() == slot.kind()) {
                matched = link;
                break;
            }
        }
        boolean devMode = Services.PLATFORM.isDevelopmentEnvironment();
        if (matched == null && !devMode) {
            return x;
        }

        Component baseLabel = Component.translatable(slot.labelKey());
        final @Nullable String url = matched != null ? matched.url() : null;
        SquareIconButton btn = SquareIconButton.silhouette(
                x,
                this.rightFooterButtonY,
                SquareIconButton.DEFAULT_SIZE,
                baseLabel,
                slot.iconTexture(),
                b -> {
                    if (url != null) {
                        try {
                            ConfirmLinkScreen.confirmLinkNow(this, URI.create(url));
                        } catch (IllegalArgumentException ignored) {
                        }
                    }
                }
        );
        if (url != null) {
            btn.active = true;
            btn.setTooltip(Tooltip.create(Component.empty().append(baseLabel).append(Component.literal("\n" + url).withStyle(ChatFormatting.GRAY))));
        } else {
            btn.active = false;
            btn.setTooltip(Tooltip.create(Component.translatable("config_overhauled.mods.link.missing_dev", baseLabel)));
        }
        this.addRenderableWidget(btn);
        this.linkButtons.add(btn);
        return x + SquareIconButton.DEFAULT_SIZE + 4;
    }

    private static boolean hasVisibleBadges(DiscoveredMod mod) {
        for (ModBadge badge : mod.badges()) {
            if (badge != ModBadge.SYNTHETIC_PARENT) {
                return true;
            }
        }
        return false;
    }

    private void updateConfigureButton() {
        if (this.configureButton == null) {
            return;
        }
        DiscoveredMod selected = this.getSelectedMod();
        boolean canConfigure = selected != null && selected.hasConfigScreen();
        this.configureButton.active = canConfigure;
        this.configureButton.setMessage(Component.translatable(canConfigure
                ? "config_overhauled.mods.configure"
                : "config_overhauled.mods.no_config"));
        this.configureButton.setTooltip(Tooltip.create(Component.translatable(canConfigure
                ? "config_overhauled.mods.configure"
                : "config_overhauled.mods.no_config_tooltip")));
    }

    private void openSelectedConfig() {
        DiscoveredMod selected = this.getSelectedMod();
        if (selected == null || !selected.hasConfigScreen()) {
            return;
        }
        Screen configScreen = selected.createConfigScreen(this);
        if (configScreen != null) {
            this.headerStatus = null;
            Minecraft.getInstance().gui.setScreen(configScreen);
        } else {
            this.headerStatus = new HeaderStatus(
                    Component.translatable("config_overhauled.mods.open_failed", selected.displayName()).getString(),
                    StatusTone.ERROR
            );
        }
    }

    private void toggleParentCollapsed(String parentModId) {
        if (!this.collapsedParents.add(parentModId)) {
            this.collapsedParents.remove(parentModId);
        }
        this.rebuildVisibleRows();
        this.updateCollapseAllButton();
    }

    private int getNavRowX() {
        return this.leftColX + NAV_ROW_SIDE_MARGIN;
    }

    private int getNavRowWidth() {
        return Math.max(40, this.leftColWidth - NAV_ROW_SIDE_MARGIN * 2);
    }

    private double getMaxListScroll() {
        return Math.max(0.0, this.visibleRows.size() * ROW_HEIGHT - this.leftListHeight);
    }

    private void clampListScroll() {
        this.listScroll = Math.clamp(this.listScroll, 0.0, this.getMaxListScroll());
    }

    private void ensureSelectedVisible() {
        if (this.selectedModId == null) {
            return;
        }
        int idx = this.findRowIndex(this.selectedModId);
        if (idx < 0) {
            return;
        }
        int rowTop = idx * ROW_HEIGHT;
        int rowBottom = rowTop + ROW_HEIGHT;
        if (rowTop < this.listScroll) {
            this.listScroll = rowTop;
        } else if (rowBottom > this.listScroll + this.leftListHeight) {
            this.listScroll = rowBottom - this.leftListHeight;
        }
        this.clampListScroll();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics) {
        super.extractBackground(guiGraphics);

        // Draw all 3 vanilla panels BEFORE child widgets so buttons/links inside panels render at full brightness
        this.extractVanillaPanel(guiGraphics, this.contentLeft, this.headerTop, this.contentWidth, this.headerHeight);
        int leftPanelHeight = Math.max(LIST_HEADER_HEIGHT, this.leftPanelBottom - this.leftPanelTop);
        this.extractVanillaPanel(guiGraphics, this.leftColX, this.leftPanelTop, this.leftColWidth, leftPanelHeight);
        this.extractVanillaPanel(guiGraphics, this.rightPaneX, this.splitTop, this.rightPaneWidth, this.splitBottom - this.splitTop);
    }

    private void extractVanillaPanel(GuiGraphicsExtractor guiGraphics, int x, int y, int width, int height) {
        boolean inWorld = this.minecraft != null && this.minecraft.level != null;
        Identifier listBg = inWorld ? INWORLD_MENU_LIST_BACKGROUND : MENU_LIST_BACKGROUND;
        Identifier headerSep = inWorld ? INWORLD_HEADER_SEPARATOR : Screen.HEADER_SEPARATOR;
        Identifier footerSep = inWorld ? INWORLD_FOOTER_SEPARATOR : Screen.FOOTER_SEPARATOR;

        guiGraphics.blit(GuiPipeline.TEXTURED, listBg, x, y, (float) (x + width), (float) (y + height), width, height, 32, 32);
        guiGraphics.blit(GuiPipeline.TEXTURED, headerSep, x, y - 2, 0.0F, 0.0F, width, 2, 32, 2);
        guiGraphics.blit(GuiPipeline.TEXTURED, footerSep, x, y + height, 0.0F, 0.0F, width, 2, 32, 2);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics) {
        int mouseX = guiGraphics.mouseX();
        int mouseY = guiGraphics.mouseY();
        this.deferredTooltip = null;
        int bgMouseX = this.activeModalOverlay != null ? -1 : mouseX;
        int bgMouseY = this.activeModalOverlay != null ? -1 : mouseY;
        if (this.activeModalOverlay != null) {
            guiGraphics.extractWithoutMouse(() -> super.extractRenderState(guiGraphics));
        } else {
            super.extractRenderState(guiGraphics);
        }

        this.renderHeaderPanel(guiGraphics);
        this.renderLeftModListPanel(guiGraphics, bgMouseX, bgMouseY);
        this.renderRightDetailPanel(guiGraphics);

        // Highlight focused top-level Continent when focused directly
        if (this.landmarks != null && this.activeModalOverlay == null) {
            for (LandmarkFocusController.Continent c : this.landmarks.continents()) {
                if (c.isFocused()) {
                    ScreenRectangle rect = c.getRectangle();
                    guiGraphics.outline(rect.left() - 1, rect.top() - 1, rect.width() + 2, rect.height() + 2, Constants.Gui.COLOR_FOCUS_OUTLINE);
                    break;
                }
            }
        }

        if (this.activeModalOverlay != null) {
            this.activeModalOverlay.extractRenderState(guiGraphics, this.width, this.height);
            return;
        }

        FestiveSnowOverlay.extractSnow(guiGraphics, this.width, this.height);

        if (this.collapseAllButton != null && this.collapseAllButton.active
                && this.collapseAllButton.isMouseOver(mouseX, mouseY)) {
            boolean allCollapsed = this.areAllParentsCollapsed();
            Component tipTitle = Component.translatable(allCollapsed
                    ? "config_overhauled.mods.expand_all"
                    : "config_overhauled.mods.collapse_all");
            Component hint = Component.translatable("config_overhauled.mods.collapse_right_click_hint")
                    .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
            this.deferredTooltip = List.of(tipTitle.getVisualOrderText(), hint.getVisualOrderText());
        }

        if (this.deferredTooltip != null && !this.deferredTooltip.isEmpty()) {
            guiGraphics.setTooltipForNextFrame(this.font, this.deferredTooltip, mouseX, mouseY);
            this.deferredTooltip = null;
        }
    }

    private void renderHeaderPanel(GuiGraphicsExtractor guiGraphics) {
        int cursorX = this.contentLeft + PANEL_PADDING;
        int iconY = this.headerTop + PANEL_PADDING;

        guiGraphics.blit(
                GuiPipeline.TEXTURED,
                ModsScreenCoordinator.modsMenuIcon(),
                cursorX,
                iconY,
                0.0F,
                0.0F,
                ICON_BOX_SIZE,
                ICON_BOX_SIZE,
                ICON_BOX_SIZE,
                ICON_BOX_SIZE,
                ICON_BOX_SIZE,
                ICON_BOX_SIZE
        );
        cursorX += ICON_BOX_SIZE + 8;

        Component boldTitle = this.title.copy().withStyle(ChatFormatting.BOLD, ChatFormatting.WHITE);
        guiGraphics.text(this.font, boldTitle, cursorX, iconY + 2, 0xFFFFFFFF, true);

        Component countLabel = this.visibleRows.size() == this.catalog.allMods().size()
                ? Component.translatable("config_overhauled.mods.count", this.catalog.allMods().size())
                : Component.translatable("config_overhauled.mods.count_filtered", this.visibleRows.size(), this.catalog.allMods().size());
        guiGraphics.text(this.font, countLabel, cursorX, iconY + 13, 0xFFAAAAAA, false);

        // Header bottom notice line: centered non-italic drag-and-drop hint or status alert
        int noticeY = this.headerTop + PANEL_PADDING + ICON_BOX_SIZE + 5;
        int noticeW = this.contentWidth - PANEL_PADDING * 2;
        int centerX = this.contentLeft + this.contentWidth / 2;
        if (this.headerStatus != null) {
            guiGraphics.centeredText(
                    this.font,
                    this.font.plainSubstrByWidth(this.headerStatus.message(), noticeW),
                    centerX,
                    noticeY,
                    this.headerStatus.tone().color
            );
        } else {
            Component hint = Component.translatable("config_overhauled.mods.drop.hint");
            guiGraphics.centeredText(this.font, hint, centerX, noticeY, 0xFFAAAAAA);
        }
    }

    private void renderLeftModListPanel(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        // Integrated bold + underlined "Mods" header matching DefaultConfigLandingScreen's "Configs" header
        Component listTitle = Component.translatable("config_overhauled.mods.list_header")
                .withStyle(ChatFormatting.BOLD, ChatFormatting.UNDERLINE);
        int headerTextY = this.leftPanelTop + (LIST_HEADER_HEIGHT - this.font.lineHeight) / 2;
        guiGraphics.centeredText(this.font, listTitle, this.leftColX + this.leftColWidth / 2, headerTextY, 0xFFFFFFFF);

        int listBottom = this.leftListTop + this.leftListHeight;
        int rowX = this.getNavRowX();
        int rowW = this.getNavRowWidth();
        boolean listFocused = this.getFocused() == this.outlinerContinent;

        guiGraphics.enableScissor(this.leftColX, this.leftListTop, this.leftColX + this.leftColWidth, listBottom);

        if (this.visibleRows.isEmpty()) {
            guiGraphics.disableScissor();
            return;
        }

        int hoveredIdx = -1;
        if (mouseX >= rowX && mouseX <= rowX + rowW && mouseY >= this.leftListTop && mouseY <= listBottom) {
            int candidate = (int) ((mouseY - this.leftListTop + this.listScroll) / ROW_HEIGHT);
            if (candidate >= 0 && candidate < this.visibleRows.size()) {
                hoveredIdx = candidate;
            }
        }

        int pendingArrowRowIdx = -1;
        int pendingArrowX = 0;
        int pendingArrowY = 0;
        boolean pendingArrowHighlighted = false;

        // Pass 1 (background stratum): selected black fill, outlines, nesting bars, and icon hover scrim BEHIND icon
        for (int i = 0; i < this.visibleRows.size(); i++) {
            int rowY = this.leftListTop + i * ROW_HEIGHT - (int) Math.round(this.listScroll);
            if (rowY + ROW_HEIGHT < this.leftListTop || rowY > listBottom) {
                continue;
            }
            VisibleRow row = this.visibleRows.get(i);
            DiscoveredMod mod = row.mod();
            boolean isSelected = mod.modId().equals(this.selectedModId);
            boolean isHovered = (i == hoveredIdx);

            int outlineTop = rowY + 1;
            int outlineH = ROW_HEIGHT - 2;

            if (isSelected) {
                guiGraphics.fill(rowX, outlineTop, rowX + rowW, outlineTop + outlineH, ROW_SELECTED_BG);
                int outlineColor = listFocused ? ROW_SELECTED_FOCUSED_OUTLINE : ROW_GREY_OUTLINE;
                guiGraphics.outline(rowX, outlineTop, rowW, outlineH, outlineColor);
            } else if (isHovered) {
                guiGraphics.outline(rowX, outlineTop, rowW, outlineH, ROW_GREY_OUTLINE);
            }

            if (row.isChild()) {
                int barColor = isSelected ? NESTING_BAR_SELECTED_COLOR : NESTING_BAR_COLOR;
                int barLeft = rowX + NAV_ICON_INSET;
                // Inset 2px inside outlineTop/outlineBottom so the bar never melds into the bounding box
                guiGraphics.fill(barLeft, outlineTop + 2, barLeft + NAV_NESTING_BAR_WIDTH, outlineTop + outlineH - 2, barColor);
            }

            if (isHovered && (mod.hasConfigScreen() || row.hasChildren())) {
                int iconX = rowX + (row.isChild() ? NAV_CHILD_ICON_INSET : NAV_ICON_INSET);
                int iconY = outlineTop + (outlineH - ICON_BOX_SIZE) / 2;
                guiGraphics.fill(iconX, iconY, iconX + ICON_BOX_SIZE, iconY + ICON_BOX_SIZE, ICON_HOVER_SCRIM);

                boolean onIcon = mouseX >= iconX && mouseX <= iconX + ICON_BOX_SIZE
                        && mouseY >= iconY && mouseY <= iconY + ICON_BOX_SIZE;
                if (mod.hasConfigScreen()) {
                    pendingArrowRowIdx = i;
                    pendingArrowX = iconX;
                    pendingArrowY = iconY;
                    pendingArrowHighlighted = onIcon;
                    if (onIcon) {
                        Component openTip = Component.translatable("config_overhauled.landing.open_item_tooltip", mod.displayName());
                        this.deferredTooltip = List.of(openTip.getVisualOrderText());
                    }
                } else if (onIcon && row.hasChildren()) {
                    Component toggleTip = Component.translatable("config_overhauled.mods.toggle_children_tooltip", mod.displayName());
                    this.deferredTooltip = List.of(toggleTip.getVisualOrderText());
                }
            }
        }

        // Pass 2 (icon & text stratum): square mod icons ON TOP of hover scrim + marquee titles/subtitles
        guiGraphics.nextStratum();
        int decodesRemaining = MAX_ICON_DECODES_PER_FRAME;
        for (int i = 0; i < this.visibleRows.size(); i++) {
            int rowY = this.leftListTop + i * ROW_HEIGHT - (int) Math.round(this.listScroll);
            if (rowY + ROW_HEIGHT < this.leftListTop || rowY > listBottom) {
                continue;
            }
            VisibleRow row = this.visibleRows.get(i);
            DiscoveredMod mod = row.mod();
            int outlineTop = rowY + 1;
            int outlineH = ROW_HEIGHT - 2;
            int iconX = rowX + (row.isChild() ? NAV_CHILD_ICON_INSET : NAV_ICON_INSET);
            int iconY = outlineTop + (outlineH - ICON_BOX_SIZE) / 2;

            decodesRemaining = this.renderSquareModIcon(guiGraphics, mod, iconX, iconY, ICON_BOX_SIZE, decodesRemaining);

            int textLeft = iconX + ICON_BOX_SIZE + NAV_ICON_TEXT_GAP;
            int textRight = rowX + rowW - 4;
            int titleY = outlineTop + 6;
            int subtitleY = titleY + 9;

            if (textRight > textLeft) {
                int titleColor = mod.isConfigOverhauled() ? 0xFF55FFFF : 0xFFFFFFFF;
                MarqueeTextRenderer.extractScrollingText(
                        guiGraphics,
                        this.font,
                        Component.literal(mod.displayName()),
                        textLeft,
                        titleY,
                        textRight,
                        titleY + this.font.lineHeight,
                        titleColor,
                        false,
                        true
                );

                String sub;
                int subColor;
                if (row.hasChildren() && row.collapsed()) {
                    int count = mod.childIds().size();
                    sub = "[+] " + count + (count == 1 ? " mod" : " mods");
                    subColor = NAV_SUBTITLE_COLLAPSED_COLOR;
                } else {
                    String baseSub = !mod.version().isEmpty() ? mod.version() : mod.modId();
                    if (row.hasChildren()) {
                        int count = mod.childIds().size();
                        sub = baseSub + " • " + count + (count == 1 ? " mod" : " mods");
                    } else {
                        sub = baseSub;
                    }
                    subColor = NAV_SUBTITLE_COLOR;
                }
                MarqueeTextRenderer.extractScrollingText(
                        guiGraphics,
                        this.font,
                        Component.literal(sub),
                        textLeft,
                        subtitleY,
                        textRight,
                        subtitleY + this.font.lineHeight,
                        subColor,
                        false,
                        true
                );
            }
        }

        // Pass 3 (overlay stratum): vanilla transfer arrow sprite on hovered configurable mod icon
        if (pendingArrowRowIdx >= 0) {
            guiGraphics.nextStratum();
            Identifier sprite = pendingArrowHighlighted ? SELECT_HIGHLIGHTED_SPRITE : SELECT_SPRITE;
            guiGraphics.blitSprite(GuiPipeline.TEXTURED, sprite, pendingArrowX, pendingArrowY, ICON_BOX_SIZE, ICON_BOX_SIZE);
        }

        // Scrollbar
        double maxScroll = this.getMaxListScroll();
        if (maxScroll > 0.0) {
            int trackX = this.leftColX + this.leftColWidth - SCROLLBAR_WIDTH - 2;
            guiGraphics.fill(trackX, this.leftListTop + 2, trackX + SCROLLBAR_WIDTH, listBottom - 2, SCROLLBAR_TRACK_COLOR);
            int trackH = this.leftListHeight - 4;
            int thumbH = Math.max(16, (int) (trackH * (this.leftListHeight / (double) (this.visibleRows.size() * ROW_HEIGHT))));
            int thumbY = this.leftListTop + 2 + (int) ((trackH - thumbH) * (this.listScroll / maxScroll));
            guiGraphics.fill(trackX, thumbY, trackX + SCROLLBAR_WIDTH, thumbY + thumbH, SCROLLBAR_THUMB_COLOR);
        }

        guiGraphics.disableScissor();
    }

    private void renderRightDetailPanel(GuiGraphicsExtractor guiGraphics) {
        DiscoveredMod selected = this.getSelectedMod();
        if (selected == null) {
            return;
        }

        int padX = this.rightPaneX + PANEL_PADDING;
        int topY = this.splitTop + PANEL_PADDING;
        int maxW = this.rightPaneWidth - PANEL_PADDING * 2;

        // Top header inside right pane (full width now that Configure lives in the consolidated footer)
        this.renderSquareModIcon(guiGraphics, selected, padX, topY, ICON_BOX_SIZE, 1);
        int textX = padX + ICON_BOX_SIZE + 6;
        int headerRightLimit = this.rightPaneX + this.rightPaneWidth - PANEL_PADDING;
        int headerTextW = Math.max(40, headerRightLimit - textX);

        String title = this.font.plainSubstrByWidth(selected.displayName(), headerTextW);
        guiGraphics.text(this.font, Component.literal(title).withStyle(ChatFormatting.BOLD), textX, topY + 2, 0xFFFFFFFF, true);

        String versionLine = selected.version().isEmpty()
                ? selected.modId()
                : selected.version() + " • " + selected.modId();
        guiGraphics.text(this.font, this.font.plainSubstrByWidth(versionLine, headerTextW), textX, topY + 13, 0xFFAAAAAA, false);

        // Divider line matching DefaultConfigLandingScreen
        guiGraphics.fill(padX, this.rightHeaderBottom, this.rightPaneX + this.rightPaneWidth - PANEL_PADDING, this.rightHeaderBottom + 1, DIVIDER_COLOR);

        int curY = this.rightHeaderBottom + 6;

        // Badges
        if (hasVisibleBadges(selected)) {
            int bx = padX;
            for (ModBadge badge : selected.badges()) {
                if (badge == ModBadge.SYNTHETIC_PARENT) {
                    continue;
                }
                Component badgeText = getBadgeLabel(badge);
                int badgeColor = getBadgeColor(badge);
                int bw = this.font.width(badgeText) + 8;
                if (bx + bw > this.rightPaneX + this.rightPaneWidth - PANEL_PADDING) {
                    break;
                }
                guiGraphics.fill(bx, curY, bx + bw, curY + 11, badgeColor);
                guiGraphics.text(this.font, badgeText, bx + 4, curY + 2, 0xFFFFFFFF, false);
                bx += bw + 4;
            }
            curY += 15;
        }

        // Authors & Contributors (pinned prefix + marquee-scrolling names list when overflowing)
        if (!selected.authors().isEmpty()) {
            String prefix = Component.translatable("config_overhauled.mods.authors", "").getString();
            int prefixW = this.font.width(prefix);
            guiGraphics.text(this.font, prefix, padX, curY, 0xFFCCCCCC, false);
            int listLeft = padX + prefixW;
            int listRight = padX + maxW;
            if (listRight > listLeft) {
                MarqueeTextRenderer.extractScrollingText(
                        guiGraphics,
                        this.font,
                        Component.literal(String.join(", ", selected.authors())),
                        listLeft,
                        curY,
                        listRight,
                        curY + this.font.lineHeight,
                        0xFFCCCCCC,
                        false,
                        true
                );
            }
            curY += 12;
        }
        if (!selected.contributors().isEmpty()) {
            String prefix = Component.translatable("config_overhauled.mods.contributors", "").getString();
            int prefixW = this.font.width(prefix);
            guiGraphics.text(this.font, prefix, padX, curY, 0xFFAAAAAA, false);
            int listLeft = padX + prefixW;
            int listRight = padX + maxW;
            if (listRight > listLeft) {
                MarqueeTextRenderer.extractScrollingText(
                        guiGraphics,
                        this.font,
                        Component.literal(String.join(", ", selected.contributors())),
                        listLeft,
                        curY,
                        listRight,
                        curY + this.font.lineHeight,
                        0xFFAAAAAA,
                        false,
                        true
                );
            }
        }

        // Scrollable description with optional CO rich-text tags + preserved leading indentation
        boolean hasRich = ModDescriptionFormatter.hasRichDescription(selected.modId());
        String rawDesc = ModDescriptionFormatter.resolveRawDescription(selected.modId(), selected.description());
        String descText = !rawDesc.isBlank()
                ? rawDesc
                : Component.translatable("config_overhauled.mods.no_description").getString();
        List<WrappedDescLine> lines = this.wrapPreservingIndentation(descText, Math.max(40, maxW - SCROLLBAR_WIDTH - 4), hasRich);
        int lineH = this.font.lineHeight + 2;
        int totalDescH = lines.size() * lineH;
        double maxDescScroll = Math.max(0.0, totalDescH - this.descHeight);
        this.detailScroll = Math.clamp(this.detailScroll, 0.0, maxDescScroll);

        guiGraphics.enableScissor(padX, this.descTop, this.rightPaneX + this.rightPaneWidth - PANEL_PADDING, this.descTop + this.descHeight);
        int lineY = this.descTop - (int) this.detailScroll;
        for (WrappedDescLine line : lines) {
            if (lineY + lineH >= this.descTop && lineY <= this.descTop + this.descHeight) {
                guiGraphics.text(this.font, line.text(), padX + line.indentPx(), lineY, Constants.Gui.COLOR_TEXT_BODY, false);
            }
            lineY += lineH;
        }
        guiGraphics.disableScissor();

        if (maxDescScroll > 0.0) {
            int trackX = this.rightPaneX + this.rightPaneWidth - PANEL_PADDING - SCROLLBAR_WIDTH;
            guiGraphics.fill(trackX, this.descTop, trackX + SCROLLBAR_WIDTH, this.descTop + this.descHeight, SCROLLBAR_TRACK_COLOR);
            int thumbH = Math.max(14, (int) (this.descHeight * (this.descHeight / (double) totalDescH)));
            int thumbY = this.descTop + (int) ((this.descHeight - thumbH) * (this.detailScroll / maxDescScroll));
            guiGraphics.fill(trackX, thumbY, trackX + SCROLLBAR_WIDTH, thumbY + thumbH, SCROLLBAR_THUMB_COLOR);
        }

        // Content footer separating line (mirrors top header divider)
        guiGraphics.fill(padX, this.rightFooterDividerY, this.rightPaneX + this.rightPaneWidth - PANEL_PADDING, this.rightFooterDividerY + 1, DIVIDER_COLOR);
    }

    private List<WrappedDescLine> wrapPreservingIndentation(String text, int maxWidth, boolean richEnabled) {
        List<WrappedDescLine> result = new ArrayList<>();
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n');
        String[] rawLines = normalized.split("\n", -1);
        ModDescriptionFormatter.ParseSession session = ModDescriptionFormatter.newSession();

        for (String rawLine : rawLines) {
            if (rawLine.isEmpty()) {
                result.add(new WrappedDescLine(FormattedCharSequence.EMPTY, 0));
                continue;
            }
            int idx = 0;
            StringBuilder indentBuilder = new StringBuilder();
            while (idx < rawLine.length()) {
                char c = rawLine.charAt(idx);
                if (c == ' ') {
                    indentBuilder.append(' ');
                    idx++;
                } else if (c == '\t') {
                    indentBuilder.append("    ");
                    idx++;
                } else {
                    break;
                }
            }
            String body = rawLine.substring(idx);
            if (body.isEmpty()) {
                result.add(new WrappedDescLine(FormattedCharSequence.EMPTY, 0));
                continue;
            }
            int indentPx = Math.min(maxWidth / 2, this.font.width(indentBuilder.toString()));
            int wrapWidth = Math.max(40, maxWidth - indentPx);
            Component styledLine = ModDescriptionFormatter.parseStyledLine(body, richEnabled, session);
            for (FormattedCharSequence wrapped : this.font.split(styledLine, wrapWidth)) {
                result.add(new WrappedDescLine(wrapped, indentPx));
            }
        }
        return result;
    }

    private int renderSquareModIcon(GuiGraphicsExtractor guiGraphics, DiscoveredMod mod, int x, int y, int size, int decodesRemaining) {
        Identifier texture = SquareIconButton.NAME_TAG_FALLBACK;
        int texW = 16;
        int texH = 16;

        if (mod instanceof DefaultDiscoveredMod defaultMod) {
            ModIconSource source = defaultMod.iconSource();
            if (!(source instanceof ModIconSource.None)) {
                String key = mod.modId();
                if (ModIconCache.isModListIconCached(key) || decodesRemaining > 0) {
                    if (!ModIconCache.isModListIconCached(key)) {
                        decodesRemaining--;
                    }
                    ModIconCache.ModIcon icon = ModIconCache.getModListIcon(key, source);
                    if (icon != null) {
                        texture = icon.texture();
                        texW = icon.width();
                        texH = icon.height();
                    }
                }
            }
        }

        guiGraphics.blit(GuiPipeline.TEXTURED, texture, x, y, 0.0F, 0.0F, size, size, texW, texH, texW, texH);
        return decodesRemaining;
    }

    private static Component getBadgeLabel(ModBadge badge) {
        return switch (badge) {
            case CONFIG_OVERHAULED -> Component.translatable("config_overhauled.mods.badge.config_overhauled");
            case LIBRARY -> Component.translatable("config_overhauled.mods.badge.library");
            case BUILTIN -> Component.translatable("config_overhauled.mods.badge.builtin");
            case CLIENT_ONLY -> Component.translatable("config_overhauled.mods.badge.client_only");
            case DEPRECATED -> Component.translatable("config_overhauled.mods.badge.deprecated");
            case SYNTHETIC_PARENT -> Component.empty();
        };
    }

    private static int getBadgeColor(ModBadge badge) {
        return switch (badge) {
            case CONFIG_OVERHAULED -> Constants.Gui.COLOR_BADGE_CO;
            case LIBRARY -> Constants.Gui.COLOR_BADGE_LIBRARY;
            case BUILTIN -> Constants.Gui.COLOR_BADGE_BUILTIN;
            case CLIENT_ONLY -> Constants.Gui.COLOR_BADGE_CLIENT;
            case DEPRECATED -> Constants.Gui.COLOR_BADGE_DEPRECATED;
            case SYNTHETIC_PARENT -> Constants.Gui.COLOR_BADGE_SYNTHETIC;
        };
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (this.activeModalOverlay != null) {
            return this.activeModalOverlay.mouseClicked(event, isDoubleClick);
        }
        if (super.mouseClicked(event, isDoubleClick)) {
            return true;
        }
        double mx = event.x();
        double my = event.y();
        int rowX = this.getNavRowX();
        int rowW = this.getNavRowWidth();
        if (mx >= rowX && mx <= rowX + rowW
                && my >= this.leftListTop && my <= this.leftListTop + this.leftListHeight) {
            int idx = (int) ((my - this.leftListTop + this.listScroll) / ROW_HEIGHT);
            if (idx >= 0 && idx < this.visibleRows.size()) {
                VisibleRow row = this.visibleRows.get(idx);
                DiscoveredMod mod = row.mod();
                this.setFocused(this.outlinerContinent);

                if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT && row.hasChildren()) {
                    this.toggleParentCollapsed(mod.modId());
                    playClickSound();
                    return true;
                }

                if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
                    int iconX = rowX + (row.isChild() ? NAV_CHILD_ICON_INSET : NAV_ICON_INSET);
                    int rowY = this.leftListTop + idx * ROW_HEIGHT - (int) Math.round(this.listScroll);
                    int outlineTop = rowY + 1;
                    int iconY = outlineTop + ((ROW_HEIGHT - 2) - ICON_BOX_SIZE) / 2;
                    boolean clickedIcon = mx >= iconX && mx <= iconX + ICON_BOX_SIZE
                            && my >= iconY && my <= iconY + ICON_BOX_SIZE;

                    long now = System.currentTimeMillis();
                    boolean doubleClicked = mod.modId().equals(this.lastClickedModId)
                            && (now - this.lastClickMs) <= DOUBLE_CLICK_WINDOW_MS;
                    this.lastClickMs = now;
                    this.lastClickedModId = mod.modId();

                    this.selectMod(mod.modId());
                    playClickSound();

                    if (mod.hasConfigScreen() && (clickedIcon || (doubleClicked && Boolean.TRUE.equals(Config.DOUBLE_CLICK_OPEN_CONFIG.get())))) {
                        this.openSelectedConfig();
                    } else if (row.hasChildren() && (clickedIcon || doubleClicked)) {
                        this.toggleParentCollapsed(mod.modId());
                    }
                    return true;
                }
            }
        }
        // Clicking on a non-interactable surface clears keyboard focus
        if (this.searchBox != null) {
            this.searchBox.setFocused(false);
        }
        this.setFocused(null);
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.activeModalOverlay != null) {
            return this.activeModalOverlay.mouseScrolled(scrollY);
        }
        if (mouseX >= this.leftColX && mouseX <= this.leftColX + this.leftColWidth
                && mouseY >= this.leftListTop && mouseY <= this.leftListTop + this.leftListHeight) {
            this.listScroll -= scrollY * (ROW_HEIGHT * 0.8);
            this.clampListScroll();
            return true;
        }
        if (mouseX >= this.rightPaneX && mouseX <= this.rightPaneX + this.rightPaneWidth
                && mouseY >= this.descTop && mouseY <= this.descTop + this.descHeight) {
            this.detailScroll -= scrollY * Constants.Gui.SCROLL_STEP_PX;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.activeModalOverlay != null) {
            return this.activeModalOverlay.keyPressed(event);
        }
        // Pressing Enter inside search box jumps focus straight to the Outliner
        if (this.getFocused() == this.searchBox
                && (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER)) {
            this.searchBox.setFocused(false);
            this.setFocused(this.outlinerContinent);
            this.triggerImmediateNarration(true);
            return true;
        }
        if (this.landmarks != null && this.landmarks.handleKeyPressed(this, event, this.searchBox)) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    protected void updateNarratedWidget(NarrationElementOutput output) {
        if (this.activeModalOverlay != null) {
            this.activeModalOverlay.updateNarration(output);
            return;
        }
        super.updateNarratedWidget(output);
    }

    @Override
    public void onFilesDrop(List<Path> packs) {
        DropValidationReport report = ModDropPipeline.evaluate(packs);
        if (report.manifests().isEmpty()) {
            return;
        }
        this.activeModalOverlay = ModDropModalOverlay.forDropConfirmation(
                this.font,
                report,
                confirmed -> {
                    if (confirmed) {
                        this.copyDroppedModJars(report.manifests());
                        SessionDropLog.record(report);
                        this.rebuildWidgets();
                    }
                },
                () -> this.activeModalOverlay = null
        );
        this.activeModalOverlay.layout(this.width, this.height);
        this.triggerImmediateNarration(true);
    }

    private void copyDroppedModJars(List<DroppedModManifest> manifests) {
        try {
            Path modsDir = Minecraft.getInstance().gameDirectory.toPath().resolve("mods");
            Files.createDirectories(modsDir);
            int copied = 0;
            for (DroppedModManifest item : manifests) {
                Path target = modsDir.resolve(item.fileName());
                if (Files.exists(target)) {
                    // Attempt in-place overwrite if unlocked; if locked by JVM on Windows, copy alongside
                    try {
                        Files.copy(item.jarPath(), target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
                        copied++;
                        continue;
                    } catch (Exception locked) {
                        String base = item.fileName().substring(0, item.fileName().length() - 4);
                        int suffix = 1;
                        while (Files.exists(target)) {
                            target = modsDir.resolve(base + "_" + suffix + ".jar");
                            suffix++;
                        }
                    }
                }
                Files.copy(item.jarPath(), target, StandardCopyOption.COPY_ATTRIBUTES);
                copied++;
            }
            this.headerStatus = new HeaderStatus(
                    Component.translatable("config_overhauled.mods.drop.copied", copied).getString(),
                    StatusTone.SUCCESS
            );
        } catch (Exception e) {
            johnsmith.configoverhauled.Constants.LOG.warn("Failed to copy dropped mod JAR(s): {}", e.getMessage());
            this.headerStatus = new HeaderStatus(
                    Component.translatable("config_overhauled.mods.drop.failed").getString(),
                    StatusTone.ERROR
            );
        }
    }

    @Override
    public void onClose() {
        ModsScreenCoordinator.endSession();
        Minecraft.getInstance().gui.setScreen(this.parent);
    }

    private static void playClickSound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
    }
}
