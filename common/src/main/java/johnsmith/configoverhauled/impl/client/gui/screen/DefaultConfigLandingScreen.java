package johnsmith.configoverhauled.impl.client.gui.screen;

import johnsmith.configoverhauled.Config;
import johnsmith.configoverhauled.Constants;
import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.ConfigContainer;
import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.impl.client.gui.ConfigTranslationHelper;
import johnsmith.configoverhauled.impl.client.gui.FestiveSnowOverlay;
import johnsmith.configoverhauled.impl.client.gui.LandmarkFocusController;
import johnsmith.configoverhauled.impl.client.gui.entry.MarqueeTextRenderer;
import johnsmith.configoverhauled.impl.client.gui.manifest.ConfigNavigationTarget;
import johnsmith.configoverhauled.impl.client.gui.manifest.GuidedManifestEditor;
import johnsmith.configoverhauled.impl.client.gui.manifest.ManifestParser;
import johnsmith.configoverhauled.impl.client.gui.manifest.ManifestStorage;
import johnsmith.configoverhauled.impl.client.gui.manifest.ManifestTextWidget;
import johnsmith.configoverhauled.impl.client.gui.manifest.ManifestTreeGenerator;
import johnsmith.configoverhauled.impl.client.gui.manifest.ModIconCache;
import johnsmith.configoverhauled.impl.platform.Services;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.components.events.AbstractContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarrationTrigger;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import com.mojang.blaze3d.platform.InputConstants;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Dedicated multi-config landing screen featuring:
 * <ul>
 *     <li>Centered header panel with mod icon, title, version, and optional interactive Introduction.</li>
 *     <li>Left navigation column with collapse-all/search/clear bar, square item icons with vanilla
 *         transfer-arrow hover overlays, and collapsible config groups.</li>
 *     <li>Right manifest viewport displaying explicit localized manifests, auto-generated clickable
 *         ASCII tree overviews, or an in-game Guided/Raw dev manifest editor with {@code @}-mention completion.</li>
 *     <li>Bottom footer bar with context-aware {@code Open Config} / {@code Open Category} and {@code Done}.</li>
 * </ul>
 */
public class DefaultConfigLandingScreen extends Screen {
    private static final Identifier SELECT_SPRITE = Identifier.withDefaultNamespace("transferable_list/select");
    private static final Identifier SELECT_HIGHLIGHTED_SPRITE = Identifier.withDefaultNamespace("transferable_list/select_highlighted");
    private static final Identifier MENU_LIST_BACKGROUND = Identifier.withDefaultNamespace("textures/gui/menu_list_background.png");
    private static final Identifier INWORLD_MENU_LIST_BACKGROUND = Identifier.withDefaultNamespace("textures/gui/inworld_menu_list_background.png");
    private static final Identifier INWORLD_HEADER_SEPARATOR = Identifier.withDefaultNamespace("textures/gui/inworld_header_separator.png");
    private static final Identifier INWORLD_FOOTER_SEPARATOR = Identifier.withDefaultNamespace("textures/gui/inworld_footer_separator.png");
    private static final Identifier BUNDLED_CONFIG_FALLBACK_TEXTURE = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/default_config_icon.png");
    private static final Identifier BUNDLED_CATEGORY_FALLBACK_TEXTURE = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/default_category_icon.png");

    private static final int OUTER_MARGIN = 12;
    private static final int TOP_MARGIN = 10;
    private static final int FOOTER_HEIGHT = 30;
    private static final int MAX_CONTENT_WIDTH = 520;
    private static final int PANEL_GAP = 8;
    private static final int PANEL_PADDING = 8;
    private static final int MAX_INTRO_HEIGHT = 56;
    private static final int CONFIG_ROW_HEIGHT = 30;
    private static final int CATEGORY_ROW_HEIGHT = 30;
    private static final int ICON_BOX_SIZE = 24;
    private static final int LIST_HEADER_HEIGHT = 18;
    private static final int SEARCH_ROW_HEIGHT = 20;
    private static final int SCROLLBAR_WIDTH = 4;
    private static final int NAV_ROW_SIDE_MARGIN = 7;
    private static final int NAV_ICON_INSET = 2; // 1px outline border + 1px inner margin (matches top/bottom)
    private static final int NAV_NESTING_BAR_WIDTH = 2;
    private static final int NAV_NESTING_BAR_ICON_GAP = 1;
    private static final int NAV_CATEGORY_ICON_INSET = NAV_ICON_INSET + NAV_NESTING_BAR_WIDTH + NAV_NESTING_BAR_ICON_GAP;
    private static final int NAV_ICON_TEXT_GAP = 4;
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

    private enum SelectionKind {
        INTRODUCTION,
        CONTAINER,
        CATEGORY
    }

    private enum EditMode {
        GUIDED,
        RAW
    }

    private final Screen parentScreen;
    private final ConfigManager manager;
    private final boolean devEnvironment;

    private String modDisplayName;
    private String modVersion;
    private @Nullable ModIconCache.ModIcon modIcon;

    // Layout geometry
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
    private int leftSearchY;
    private int rightPaneX;
    private int rightPaneWidth;
    private int rightBodyTop;
    private int rightBodyHeight;
    private int rightHeaderButtonsLeft;

    // Navigation & collapse state
    private final List<NavItem> visibleNavItems = new ArrayList<>();
    private final NavListFocusGroup navListFocusGroup = new NavListFocusGroup();
    private final Set<String> collapsedContainers = new HashSet<>();
    private final Map<Identifier, Boolean> textureExistsCache = new HashMap<>();
    private final Map<Identifier, ItemStack> iconStackCache = new HashMap<>();
    private String searchQuery = "";
    private double leftScrollAmount = 0.0;
    private int leftContentHeight = 0;

    // Selection, double-click & dev authoring state
    private @Nullable Selection selected;
    private @Nullable Selection lastClickedNavSelection;
    private long lastNavClickMs = 0L;
    private boolean devEditing = false;
    private EditMode editMode = EditMode.GUIDED;
    private String devDraftText = "";
    private @Nullable Component devStatusMessage;
    private boolean devStatusError = false;

    // Interactive widgets
    private Button collapseAllButton;
    private EditBox searchBox;
    private Button clearSearchButton;
    private Button editIntroButton;
    private Button rightEditButton;
    private Button rightModeCycleButton;
    private Button rightSaveButton;
    private Button rightCloseEditButton;
    private Button boldButton;
    private Button italicButton;
    private Button underlineButton;
    private Button mentionButton;
    private MultiLineEditBox rawEditorBox;
    private GuidedManifestEditor guidedEditor;
    private Button doneButton;
    private Button openTargetButton;
    private @Nullable Button snowToggleButton;
    private LandmarkFocusController landmarks;
    private LandmarkFocusController.Continent outlinerContinent;
    private ManifestTextWidget introTextWidget;
    private ManifestTextWidget manifestTextWidget;

    private @Nullable List<FormattedCharSequence> deferredTooltip;

    public DefaultConfigLandingScreen(Screen parentScreen, ConfigManager manager) {
        super(Component.literal(Services.PLATFORM.getModDisplayName(manager.modId())));
        this.parentScreen = parentScreen;
        this.manager = manager;
        this.devEnvironment = Services.PLATFORM.isDevelopmentEnvironment();
        this.modDisplayName = Services.PLATFORM.getModDisplayName(manager.modId());
        this.modVersion = Services.PLATFORM.getModVersion(manager.modId());
    }

    @Override
    protected void init() {
        this.modDisplayName = Services.PLATFORM.getModDisplayName(this.manager.modId());
        this.modVersion = Services.PLATFORM.getModVersion(this.manager.modId());
        this.modIcon = ModIconCache.getIcon(this.manager);
        this.textureExistsCache.clear();
        this.iconStackCache.clear();

        if (this.introTextWidget == null) {
            this.introTextWidget = new ManifestTextWidget(this.font, this::navigateToTarget);
        }
        this.introTextWidget.setRegionTitle(Component.translatable("config_overhauled.landing.introduction_title"));
        this.introTextWidget.setOnNarrationChanged(() -> this.triggerImmediateNarration(true));

        if (this.manifestTextWidget == null) {
            this.manifestTextWidget = new ManifestTextWidget(this.font, this::navigateToTarget);
        }
        this.manifestTextWidget.setOnNarrationChanged(() -> this.triggerImmediateNarration(true));
        if (this.guidedEditor == null) {
            this.guidedEditor = new GuidedManifestEditor(
                    this.font,
                    this.manager,
                    this.manager.mainConfig(),
                    null,
                    updated -> {
                        this.devDraftText = updated;
                        this.devStatusMessage = null;
                    }
            );
        }

        this.rebuildNavItems();

        if (this.selected == null) {
            this.selected = this.pickInitialSelection();
            this.syncSelectionState(true);
        }

        this.computeLayout();
        this.buildWidgets();
        this.syncManifestDocuments();
    }

    private void computeLayout() {
        this.contentWidth = Math.max(280, Math.min(this.width - OUTER_MARGIN * 2, MAX_CONTENT_WIDTH));
        this.contentLeft = (this.width - this.contentWidth) / 2;
        this.headerTop = TOP_MARGIN;

        int titleRowHeight = 26;
        int introInnerWidth = Math.max(80, this.contentWidth - PANEL_PADDING * 2);
        int introHeight = 0;

        if (this.manager.introductionKey().isPresent()) {
            String introKey = this.manager.introductionKey().get();
            String introRaw = ManifestStorage.resolve(introKey, null);
            if (introRaw != null && !introRaw.isBlank()) {
                ManifestParser.Document introDoc = ManifestParser.parse(introRaw, this.manager, this.manager.mainConfig(), null);
                this.introTextWidget.setDocument(introDoc);
                introHeight = Math.min(MAX_INTRO_HEIGHT, Math.max(this.font.lineHeight + 2, this.introTextWidget.measureContentHeight(introInnerWidth)));
            } else if (this.devEnvironment) {
                introHeight = this.font.lineHeight + 4;
            }
        }

        this.headerHeight = PANEL_PADDING + titleRowHeight + (introHeight > 0 ? 4 + introHeight : 0) + PANEL_PADDING;
        this.introTextWidget.setBounds(
                this.contentLeft + PANEL_PADDING,
                this.headerTop + PANEL_PADDING + titleRowHeight + 4,
                introInnerWidth,
                introHeight
        );

        this.splitTop = this.headerTop + this.headerHeight + PANEL_GAP;
        this.splitBottom = Math.max(this.splitTop + 90, this.height - FOOTER_HEIGHT - PANEL_GAP);

        this.leftColWidth = Math.clamp((int) (this.contentWidth * 0.38f), 140, 190);
        this.leftColX = this.contentLeft;
        this.leftSearchY = this.splitBottom - SEARCH_ROW_HEIGHT;
        this.leftPanelTop = this.splitTop;
        this.leftPanelBottom = Math.max(this.leftPanelTop + LIST_HEADER_HEIGHT + 40, this.leftSearchY - 6);
        this.leftListTop = this.leftPanelTop + LIST_HEADER_HEIGHT;
        this.leftListHeight = Math.max(40, this.leftPanelBottom - this.leftListTop);

        this.rightPaneX = this.leftColX + this.leftColWidth + PANEL_GAP;
        this.rightPaneWidth = Math.max(130, this.contentLeft + this.contentWidth - this.rightPaneX);

        int rightTitleHeight = 22;
        this.rightBodyTop = this.splitTop + PANEL_PADDING + rightTitleHeight + 6;
        this.rightBodyHeight = Math.max(36, (this.splitBottom - PANEL_PADDING) - this.rightBodyTop);

        this.manifestTextWidget.setBounds(
                this.rightPaneX + PANEL_PADDING,
                this.rightBodyTop,
                Math.max(40, this.rightPaneWidth - PANEL_PADDING * 2),
                this.rightBodyHeight
        );

        this.clampLeftScroll();
    }

    private int getNavRowX() {
        return this.leftColX + NAV_ROW_SIDE_MARGIN;
    }

    private int getNavRowWidth() {
        return Math.max(10, this.leftColWidth - NAV_ROW_SIDE_MARGIN * 2);
    }

    private void buildWidgets() {
        this.clearWidgets();

        // 0. Focusable & narratable introduction text area (when declared)
        if (this.manager.introductionKey().isPresent() && this.introTextWidget != null) {
            this.addWidget(this.introTextWidget);
        }

        // 1. Top-right "Edit Intro" button in dev environment when introduction is declared
        this.editIntroButton = null;
        if (this.devEnvironment && this.manager.introductionKey().isPresent()) {
            int btnWidth = 62;
            this.editIntroButton = Button.builder(
                    Component.translatable("config_overhauled.landing.edit_intro"),
                    b -> this.selectIntroductionForDevEdit()
            ).bounds(
                    this.contentLeft + this.contentWidth - PANEL_PADDING - btnWidth,
                    this.headerTop + PANEL_PADDING + 3,
                    btnWidth,
                    18
            ).build();
            this.addRenderableWidget(this.editIntroButton);
        }

        // 2a. Focusable left navigation list (above the search bar for visual & Tab parity)
        this.navListFocusGroup.syncRows(this.visibleNavItems);
        this.addWidget(this.navListFocusGroup);

        // 2b. Left column search bar row below the Configs scroll window: [collapseAll] [searchBox] [clear]
        int smallBtnW = SEARCH_ROW_HEIGHT;
        int gap = 2;
        int searchX = this.leftColX + smallBtnW + gap;
        int searchW = Math.max(40, this.leftColWidth - smallBtnW * 2 - gap * 2);
        int clearX = searchX + searchW + gap;

        this.collapseAllButton = Button.builder(
                Component.literal(this.areAllCollapsibleConfigsCollapsed() ? "[+]" : "[-]"),
                b -> this.toggleAllConfigsCollapsed()
        ).bounds(this.leftColX, this.leftSearchY, smallBtnW, SEARCH_ROW_HEIGHT)
                .createNarration(supplier -> Component.translatable(
                        "gui.narrate.button",
                        Component.translatable(this.areAllCollapsibleConfigsCollapsed()
                                ? "config_overhauled.landing.expand_all_configs"
                                : "config_overhauled.landing.collapse_all_configs")
                ))
                .build();
        this.addRenderableWidget(this.collapseAllButton);

        this.searchBox = new EditBox(this.font, searchX, this.leftSearchY, searchW, SEARCH_ROW_HEIGHT, Component.translatable("config_overhauled.landing.search"));
        this.searchBox.setHint(Component.translatable("config_overhauled.landing.search").withStyle(ChatFormatting.ITALIC, ChatFormatting.DARK_GRAY));
        this.searchBox.setValue(this.searchQuery);
        this.searchBox.setResponder(text -> {
            this.searchQuery = text != null ? text : "";
            this.leftScrollAmount = 0.0;
            this.rebuildNavItems();
            this.clampLeftScroll();
            this.updateCollapseAllButton();
        });
        this.addRenderableWidget(this.searchBox);

        this.clearSearchButton = Button.builder(Component.literal("X"), b -> {
            this.searchBox.setValue("");
            this.setFocused(this.searchBox);
            this.searchBox.setFocused(true);
        }).bounds(clearX, this.leftSearchY, smallBtnW, SEARCH_ROW_HEIGHT)
                .createNarration(supplier -> Component.translatable(
                        "gui.narrate.button",
                        Component.translatable("config_overhauled.narration.clear_search")
                ))
                .build();
        this.addRenderableWidget(this.clearSearchButton);
        this.updateCollapseAllButton();

        // 3. Right pane top-right header buttons (dev mode only)
        this.rightEditButton = null;
        this.rightModeCycleButton = null;
        this.rightSaveButton = null;
        this.rightCloseEditButton = null;
        this.boldButton = null;
        this.italicButton = null;
        this.underlineButton = null;
        this.mentionButton = null;
        this.rawEditorBox = null;

        int rightInnerRight = this.rightPaneX + this.rightPaneWidth - PANEL_PADDING;
        int headerBtnY = this.splitTop + PANEL_PADDING;
        this.rightHeaderButtonsLeft = rightInnerRight;

        boolean hasDevManifest = this.devEnvironment && this.selected != null && this.selected.manifestKey() != null;
        if (this.devEnvironment && this.devEditing && hasDevManifest) {
            int closeW = 18;
            int saveW = 42;
            int modeW = 48;
            int btnGap = 3;

            int closeX = rightInnerRight - closeW;
            int saveX = closeX - btnGap - saveW;
            int modeX = saveX - btnGap - modeW;
            this.rightHeaderButtonsLeft = modeX;

            Component modeLabel = this.editMode == EditMode.GUIDED
                    ? Component.translatable("config_overhauled.landing.mode_guided")
                    : Component.translatable("config_overhauled.landing.mode_raw");
            this.rightModeCycleButton = Button.builder(modeLabel, b -> this.toggleEditMode())
                    .bounds(modeX, headerBtnY, modeW, 18)
                    .build();
            this.addRenderableWidget(this.rightModeCycleButton);

            this.rightSaveButton = Button.builder(
                    Component.translatable("config_overhauled.landing.save_short"),
                    b -> this.saveCurrentDevManifest()
            ).bounds(saveX, headerBtnY, saveW, 18).build();
            this.addRenderableWidget(this.rightSaveButton);

            this.rightCloseEditButton = Button.builder(Component.literal("X"), b -> {
                this.devEditing = false;
                this.guidedEditor.setFocused(false);
                this.buildWidgets();
                this.syncManifestDocuments();
            }).bounds(closeX, headerBtnY, closeW, 18)
                    .createNarration(supplier -> Component.translatable(
                            "gui.narrate.button",
                            Component.translatable("config_overhauled.narration.close_editor")
                    ))
                    .build();
            this.addRenderableWidget(this.rightCloseEditButton);

            // Editor body widgets
            int innerLeft = this.rightPaneX + PANEL_PADDING;
            int innerWidth = Math.max(60, this.rightPaneWidth - PANEL_PADDING * 2);
            int statusReserve = (this.devStatusMessage != null) ? 14 : 0;

            if (this.editMode == EditMode.GUIDED) {
                int toolbarH = 18;
                int tbX = innerLeft;
                int tbY = this.rightBodyTop;

                this.boldButton = Button.builder(
                        Component.literal("B").withStyle(ChatFormatting.BOLD),
                        b -> {
                            this.guidedEditor.toggleBold();
                            this.refreshFormatButtonLabels();
                        }
                ).bounds(tbX, tbY, 18, 16)
                        .createNarration(supplier -> Component.translatable(
                                "gui.narrate.button",
                                Component.translatable("config_overhauled.narration.toggle_bold")
                        ))
                        .build();
                this.addRenderableWidget(this.boldButton);
                tbX += 20;

                this.italicButton = Button.builder(
                        Component.literal("I").withStyle(ChatFormatting.ITALIC),
                        b -> {
                            this.guidedEditor.toggleItalic();
                            this.refreshFormatButtonLabels();
                        }
                ).bounds(tbX, tbY, 18, 16)
                        .createNarration(supplier -> Component.translatable(
                                "gui.narrate.button",
                                Component.translatable("config_overhauled.narration.toggle_italic")
                        ))
                        .build();
                this.addRenderableWidget(this.italicButton);
                tbX += 20;

                this.underlineButton = Button.builder(
                        Component.literal("U").withStyle(ChatFormatting.UNDERLINE),
                        b -> {
                            this.guidedEditor.toggleUnderline();
                            this.refreshFormatButtonLabels();
                        }
                ).bounds(tbX, tbY, 18, 16)
                        .createNarration(supplier -> Component.translatable(
                                "gui.narrate.button",
                                Component.translatable("config_overhauled.narration.toggle_underline")
                        ))
                        .build();
                this.addRenderableWidget(this.underlineButton);
                tbX += 20;

                this.mentionButton = Button.builder(
                        Component.literal("@").withStyle(ChatFormatting.AQUA),
                        b -> this.guidedEditor.openMentionAtCursor()
                ).bounds(tbX, tbY, 18, 16)
                        .createNarration(supplier -> Component.translatable(
                                "gui.narrate.button",
                                Component.translatable("config_overhauled.narration.insert_link")
                        ))
                        .build();
                this.addRenderableWidget(this.mentionButton);

                this.refreshFormatButtonLabels();

                int editorTop = this.rightBodyTop + toolbarH + 2;
                int editorH = Math.max(36, this.rightBodyHeight - toolbarH - 2 - statusReserve);
                this.guidedEditor.setContext(this.selected.container(), this.selected.category());
                this.guidedEditor.setBounds(innerLeft, editorTop, innerWidth, editorH);
            } else {
                int guideHeight = 24;
                int boxTop = this.rightBodyTop + guideHeight;
                int boxH = Math.max(36, this.rightBodyHeight - guideHeight - statusReserve);

                this.rawEditorBox = MultiLineEditBox.builder()
                        .setX(innerLeft)
                        .setY(boxTop)
                        .setPlaceholder(Component.translatable("config_overhauled.landing.dev_placeholder"))
                        .build(this.font, innerWidth, boxH, Component.translatable("config_overhauled.landing.dev_placeholder"));
                this.rawEditorBox.setValue(this.devDraftText);
                this.rawEditorBox.setValueListener(value -> {
                    this.devDraftText = value;
                    this.devStatusMessage = null;
                });
                this.addRenderableWidget(this.rawEditorBox);
            }
        } else if (this.devEnvironment) {
            int editW = 46;
            int editX = rightInnerRight - editW;
            this.rightEditButton = Button.builder(
                    Component.translatable("config_overhauled.landing.edit_manifest"),
                    b -> {
                        if (this.selected == null || this.selected.manifestKey() == null) {
                            return;
                        }
                        this.devEditing = true;
                        this.devStatusMessage = null;
                        if (this.editMode == EditMode.GUIDED) {
                            this.guidedEditor.setContext(this.selected.container(), this.selected.category());
                            this.guidedEditor.setRawText(this.devDraftText);
                            this.guidedEditor.setFocused(true);
                        }
                        this.buildWidgets();
                    }
            ).bounds(editX, headerBtnY, editW, 18).build();
            this.addRenderableWidget(this.rightEditButton);
        }

        // 3b. Focusable & narratable manifest body text area (when viewing, not editing)
        if (!this.devEditing && this.manifestTextWidget != null) {
            this.addWidget(this.manifestTextWidget);
        }

        // 4. Bottom footer bar: [Open Config / Open Category] [Done]
        int footerY = this.height - FOOTER_HEIGHT + 4;
        int footerBtnGap = 8;
        int footerBtnW = Math.min(150, (this.contentWidth - footerBtnGap) / 2);
        int totalFooterW = footerBtnW * 2 + footerBtnGap;
        int footerLeft = (this.width - totalFooterW) / 2;

        this.openTargetButton = Button.builder(Component.translatable("config_overhauled.landing.open_config"), b -> {
            if (this.selected != null && this.selected.navigationTarget() != null) {
                this.navigateToTarget(this.selected.navigationTarget());
            }
        }).bounds(footerLeft, footerY, footerBtnW, 20).build();
        this.addRenderableWidget(this.openTargetButton);

        this.doneButton = Button.builder(CommonComponents.GUI_DONE, b -> this.onClose())
                .bounds(footerLeft + footerBtnW + footerBtnGap, footerY, footerBtnW, 20)
                .build();
        this.addRenderableWidget(this.doneButton);

        this.snowToggleButton = FestiveSnowOverlay.createToggleButton(this.width, this.height, false);
        if (this.snowToggleButton != null) {
            this.addRenderableWidget(this.snowToggleButton);
        }

        this.updateSelectionBoundWidgets();
        this.registerLandmarks();
    }

    private void registerLandmarks() {
        this.landmarks = new LandmarkFocusController();

        LandmarkFocusController.Continent headerC = this.landmarks.addContinent(LandmarkFocusController.ContinentSpec
                .of(() -> new ScreenRectangle(this.contentLeft, this.headerTop, this.contentWidth, this.headerHeight))
                .title(() -> Component.literal(this.modDisplayName))
                .subtitle(() -> !this.modVersion.isBlank() ? Component.literal(this.modVersion) : null)
                .content(() -> {
                    if (this.manager.introductionKey().isPresent()) {
                        String raw = ManifestStorage.resolve(this.manager.introductionKey().get(), null);
                        if (raw != null && !raw.isBlank()) {
                            return Component.literal(raw.replaceAll("<[^>]+>", "").trim());
                        }
                    }
                    return null;
                })
                .countries(() -> this.editIntroButton != null ? List.of(this.editIntroButton) : List.of()));
        this.addWidget(headerC);

        this.outlinerContinent = this.landmarks.addContinent(LandmarkFocusController.ContinentSpec
                .of(() -> new ScreenRectangle(this.leftColX, this.leftPanelTop, this.leftColWidth, this.leftPanelBottom - this.leftPanelTop))
                .title(() -> Component.translatable("config_overhauled.landing.configs_title"))
                .subtitle(this::getSelectedTitleComponent)
                .countries(() -> List.of(this.navListFocusGroup)));
        this.addWidget(this.outlinerContinent);

        LandmarkFocusController.Continent contentsC = this.landmarks.addContinent(LandmarkFocusController.ContinentSpec
                .of(() -> new ScreenRectangle(this.rightPaneX, this.splitTop, this.rightPaneWidth, this.splitBottom - this.splitTop))
                .title(this::getSelectedTitleComponent)
                .subtitle(() -> {
                    if (this.selected == null) return null;
                    return Component.literal(this.selected.category() != null
                            ? this.selected.category().id()
                            : this.selected.container().id());
                })
                .content(() -> {
                    if (this.selected != null && this.selected.manifestKey() != null) {
                        String raw = ManifestStorage.resolve(this.selected.manifestKey(), null);
                        if (raw != null && !raw.isBlank()) {
                            return Component.literal(raw.replaceAll("<[^>]+>", "").trim());
                        }
                    }
                    return null;
                })
                .countries(() -> {
                    List<GuiEventListener> list = new ArrayList<>();
                    if (this.rightEditButton != null) list.add(this.rightEditButton);
                    if (this.devEditing && this.editMode == EditMode.RAW && this.rawEditorBox != null) {
                        list.add(this.rawEditorBox);
                    }
                    if (!this.devEditing && this.manifestTextWidget != null) {
                        list.add(this.manifestTextWidget);
                    }
                    return list;
                })
                .onKeyPressed(event -> {
                    if (this.manifestTextWidget != null && !this.devEditing) {
                        int key = event.key();
                        if (key == InputConstants.KEY_DOWN) {
                            this.manifestTextWidget.mouseScrolled(this.rightPaneX + 10, this.rightBodyTop + 10, 0, -1.0);
                            return true;
                        }
                        if (key == InputConstants.KEY_UP) {
                            this.manifestTextWidget.mouseScrolled(this.rightPaneX + 10, this.rightBodyTop + 10, 0, 1.0);
                            return true;
                        }
                    }
                    return false;
                }));
        this.addWidget(contentsC);

        LandmarkFocusController.Continent searchC = this.landmarks.addContinent(LandmarkFocusController.ContinentSpec
                .of(() -> new ScreenRectangle(this.leftColX, this.leftSearchY, this.leftColWidth, SEARCH_ROW_HEIGHT))
                .title(() -> Component.translatable("config_overhauled.mods.narration.continent.search"))
                .countries(() -> java.util.Arrays.asList(this.collapseAllButton, this.searchBox, this.clearSearchButton)));
        this.addWidget(searchC);

        LandmarkFocusController.Continent footerC = this.landmarks.addContinent(LandmarkFocusController.ContinentSpec
                .of(() -> new ScreenRectangle(this.openTargetButton.getX(), this.openTargetButton.getY(),
                        (this.doneButton.getX() + this.doneButton.getWidth()) - this.openTargetButton.getX(), 20))
                .title(() -> Component.translatable("config_overhauled.mods.narration.continent.footer"))
                .countries(() -> java.util.Arrays.asList(this.openTargetButton, this.doneButton, this.snowToggleButton)));
        this.addWidget(footerC);
    }

    private @Nullable Component getSelectedTitleComponent() {
        if (this.selected == null) {
            return null;
        }
        if (this.selected.kind() == SelectionKind.INTRODUCTION) {
            return Component.translatable("config_overhauled.landing.introduction_title");
        }
        if (this.selected.category() != null) {
            return ConfigTranslationHelper.translateCategory(this.selected.category());
        }
        return ConfigTranslationHelper.translateContainer(this.selected.container());
    }

    private void updateSelectionBoundWidgets() {
        boolean hasOpenTarget = this.selected != null
                && this.selected.kind() != SelectionKind.INTRODUCTION
                && this.selected.navigationTarget() != null;
        if (this.openTargetButton != null) {
            Component openLabel = (hasOpenTarget && this.selected.kind() == SelectionKind.CATEGORY)
                    ? Component.translatable("config_overhauled.landing.open_category")
                    : Component.translatable("config_overhauled.landing.open_config");
            this.openTargetButton.setMessage(openLabel);
            this.openTargetButton.active = hasOpenTarget && this.selected.navigationTarget().isAvailable(this.isIngame());
        }

        if (!this.devEditing) {
            int rightInnerRight = this.rightPaneX + this.rightPaneWidth - PANEL_PADDING;
            boolean hasDevManifest = this.devEnvironment && this.selected != null && this.selected.manifestKey() != null;
            if (this.rightEditButton != null) {
                this.rightEditButton.setVisible(hasDevManifest);
                this.rightEditButton.active = hasDevManifest;
                this.rightHeaderButtonsLeft = hasDevManifest ? this.rightEditButton.getX() : rightInnerRight;
            } else {
                this.rightHeaderButtonsLeft = rightInnerRight;
            }
        }
    }

    private void selectNavItem(NavItem item, boolean allowAutoOpenDevEditor) {
        Selection nextSelection = item.toSelection();
        boolean wasEditing = this.devEditing;
        this.selected = nextSelection;
        this.syncSelectionState(allowAutoOpenDevEditor);
        if (wasEditing != this.devEditing) {
            this.buildWidgets();
        } else {
            this.updateSelectionBoundWidgets();
        }
        this.syncManifestDocuments();
    }

    private void focusNavRow(NavItem item) {
        NavRowWidget target = this.navListFocusGroup.findRow(item);
        if (target != null) {
            this.setFocused(this.navListFocusGroup);
            this.navListFocusGroup.setFocused(target);
        }
    }

    private boolean isNavItemFocused(NavItem item) {
        return this.getFocused() == this.navListFocusGroup
                && this.navListFocusGroup.getFocused() instanceof NavRowWidget focusedRow
                && focusedRow.item == item;
    }

    private void ensureNavRowVisible(int rowIndex) {
        if (rowIndex < 0 || rowIndex >= this.visibleNavItems.size()) {
            return;
        }
        int rowTop = 0;
        for (int i = 0; i < rowIndex; i++) {
            rowTop += this.visibleNavItems.get(i).height();
        }
        int rowBottom = rowTop + this.visibleNavItems.get(rowIndex).height();
        if (rowTop < this.leftScrollAmount) {
            this.leftScrollAmount = rowTop;
        } else if (rowBottom > this.leftScrollAmount + this.leftListHeight) {
            this.leftScrollAmount = rowBottom - this.leftListHeight;
        }
        this.clampLeftScroll();
    }

    private void refreshFormatButtonLabels() {
        if (this.boldButton != null) {
            this.boldButton.setMessage(Component.literal("B").withStyle(
                    ChatFormatting.BOLD,
                    this.guidedEditor.isBoldActive() ? ChatFormatting.YELLOW : ChatFormatting.WHITE
            ));
        }
        if (this.italicButton != null) {
            this.italicButton.setMessage(Component.literal("I").withStyle(
                    ChatFormatting.ITALIC,
                    this.guidedEditor.isItalicActive() ? ChatFormatting.YELLOW : ChatFormatting.WHITE
            ));
        }
        if (this.underlineButton != null) {
            this.underlineButton.setMessage(Component.literal("U").withStyle(
                    ChatFormatting.UNDERLINE,
                    this.guidedEditor.isUnderlineActive() ? ChatFormatting.YELLOW : ChatFormatting.WHITE
            ));
        }
    }

    private void toggleEditMode() {
        if (this.editMode == EditMode.GUIDED) {
            this.devDraftText = this.guidedEditor.toRawText();
            this.guidedEditor.setFocused(false);
            this.editMode = EditMode.RAW;
        } else {
            if (this.rawEditorBox != null) {
                this.devDraftText = this.rawEditorBox.getValue();
            }
            this.editMode = EditMode.GUIDED;
            if (this.selected != null) {
                this.guidedEditor.setContext(this.selected.container(), this.selected.category());
            }
            this.guidedEditor.setRawText(this.devDraftText);
            this.guidedEditor.setFocused(true);
        }
        this.buildWidgets();
    }

    private void selectIntroductionForDevEdit() {
        Optional<String> introKey = this.manager.introductionKey();
        if (introKey.isEmpty()) {
            return;
        }
        this.selected = Selection.ofIntroduction(introKey.get(), this.manager.mainConfig());
        this.syncSelectionState(true);
        this.devEditing = true;
        if (this.editMode == EditMode.GUIDED) {
            this.guidedEditor.setContext(this.manager.mainConfig(), null);
            this.guidedEditor.setRawText(this.devDraftText);
            this.guidedEditor.setFocused(true);
        }
        this.buildWidgets();
        this.syncManifestDocuments();
    }

    private void syncSelectionState(boolean allowAutoOpenDevEditor) {
        this.devStatusMessage = null;
        this.devStatusError = false;
        this.devEditing = false;
        this.devDraftText = "";

        if (this.selected == null) {
            return;
        }

        String key = this.selected.manifestKey();
        if (key == null) {
            return;
        }

        String resolved = ManifestStorage.resolve(key, this.selected.legacyManifestKey());
        if (resolved != null) {
            this.devDraftText = resolved;
        } else {
            this.devDraftText = "";
            if (this.devEnvironment && allowAutoOpenDevEditor) {
                this.devEditing = true;
            }
        }

        if (this.guidedEditor != null) {
            this.guidedEditor.setContext(this.selected.container(), this.selected.category());
            this.guidedEditor.setRawText(this.devDraftText);
            this.guidedEditor.setFocused(this.devEditing && this.editMode == EditMode.GUIDED);
        }
    }

    private void syncManifestDocuments() {
        if (this.manager.introductionKey().isPresent()) {
            String introKey = this.manager.introductionKey().get();
            String introRaw = ManifestStorage.resolve(introKey, null);
            if (introRaw != null && !introRaw.isBlank()) {
                this.introTextWidget.setDocument(ManifestParser.parse(introRaw, this.manager, this.manager.mainConfig(), null));
            } else {
                this.introTextWidget.setDocument(ManifestParser.Document.EMPTY);
            }
        } else {
            this.introTextWidget.setDocument(ManifestParser.Document.EMPTY);
        }

        if (this.selected == null) {
            this.manifestTextWidget.setRegionTitle(Component.empty());
            this.manifestTextWidget.setDocument(ManifestParser.Document.EMPTY);
            return;
        }
        this.manifestTextWidget.setRegionTitle(this.selected.title());

        if (this.selected.manifestKey() != null) {
            String text = !this.devDraftText.isEmpty()
                    ? this.devDraftText
                    : ManifestStorage.resolve(this.selected.manifestKey(), this.selected.legacyManifestKey());
            if (text != null && !text.isBlank()) {
                this.manifestTextWidget.setDocument(ManifestParser.parse(
                        text,
                        this.manager,
                        this.selected.container(),
                        this.selected.category()
                ));
                return;
            }
        }

        // Fallback: auto-generated clickable ASCII logical tree when no explicit manifest exists
        if (this.selected.kind() == SelectionKind.CATEGORY && this.selected.category() != null) {
            this.manifestTextWidget.setDocument(ManifestTreeGenerator.forCategory(this.selected.category(), this.isIngame()));
        } else if (this.selected.kind() == SelectionKind.CONTAINER && this.selected.container() != null) {
            this.manifestTextWidget.setDocument(ManifestTreeGenerator.forContainer(this.selected.container(), this.isIngame()));
        } else {
            this.manifestTextWidget.setDocument(ManifestParser.Document.EMPTY);
        }
    }

    private void saveCurrentDevManifest() {
        if (this.selected == null || this.selected.manifestKey() == null) {
            return;
        }
        String key = this.selected.manifestKey();
        String text;
        if (this.editMode == EditMode.GUIDED) {
            text = this.guidedEditor.toRawText();
        } else {
            text = (this.rawEditorBox != null) ? this.rawEditorBox.getValue() : this.devDraftText;
        }
        this.devDraftText = text;

        try {
            Path savedPath = ManifestStorage.saveDevManifest(this.manager, key, text);
            this.devStatusError = false;
            this.devStatusMessage = Component.translatable(
                    "config_overhauled.landing.saved_manifest",
                    savedPath.getFileName().toString()
            ).withStyle(ChatFormatting.GREEN);
            this.computeLayout();
            this.buildWidgets();
            this.syncManifestDocuments();
        } catch (IOException e) {
            this.devStatusError = true;
            this.devStatusMessage = Component.literal("Failed to save: " + e.getMessage()).withStyle(ChatFormatting.RED);
            this.manager.logError("Failed to save dev manifest '{}': {}", key, e.getMessage());
        }
    }

    private @Nullable Selection pickInitialSelection() {
        for (NavItem item : this.visibleNavItems) {
            if (item.hasExplicitManifest()) {
                return item.toSelection();
            }
        }
        if (this.devEnvironment && this.manager.introductionKey().isPresent()
                && ManifestStorage.isMissing(this.manager.introductionKey().get(), null)) {
            return Selection.ofIntroduction(this.manager.introductionKey().get(), this.manager.mainConfig());
        }
        if (!this.visibleNavItems.isEmpty()) {
            return this.visibleNavItems.get(0).toSelection();
        }
        return null;
    }

    private void rebuildNavItems() {
        this.visibleNavItems.clear();
        boolean isIngame = this.isIngame();
        String query = this.searchQuery.trim().toLowerCase(Locale.ROOT);
        boolean searching = !query.isEmpty();

        for (ConfigContainer container : this.manager.getConfigs()) {
            List<Category> availableCategories = new ArrayList<>();
            for (Category category : container.getCategories()) {
                if (ConfigNavigationTarget.isCategoryAvailable(category, isIngame)) {
                    availableCategories.add(category);
                }
            }
            if (availableCategories.isEmpty() && container.manifestKey().isEmpty()) {
                continue;
            }

            boolean containerMatches = !searching || matchesContainer(container, query);
            List<Category> matchingCategories = new ArrayList<>();
            for (Category cat : availableCategories) {
                if (containerMatches || matchesCategory(cat, query)) {
                    matchingCategories.add(cat);
                }
            }

            if (containerMatches || !matchingCategories.isEmpty()) {
                int childCount = availableCategories.size();
                boolean collapsed = !searching && this.collapsedContainers.contains(container.id());
                this.visibleNavItems.add(NavItem.ofContainer(container, childCount, collapsed));
                if (!collapsed) {
                    for (Category cat : matchingCategories) {
                        this.visibleNavItems.add(NavItem.ofCategory(cat));
                    }
                }
            }
        }

        int total = 0;
        for (NavItem item : this.visibleNavItems) {
            total += item.height();
        }
        this.leftContentHeight = total;
        this.navListFocusGroup.syncRows(this.visibleNavItems);
    }

    private boolean hasCollapsibleConfigs() {
        boolean isIngame = this.isIngame();
        for (ConfigContainer container : this.manager.getConfigs()) {
            for (Category cat : container.getCategories()) {
                if (ConfigNavigationTarget.isCategoryAvailable(cat, isIngame)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean areAllCollapsibleConfigsCollapsed() {
        boolean isIngame = this.isIngame();
        boolean foundAny = false;
        for (ConfigContainer container : this.manager.getConfigs()) {
            boolean hasChild = false;
            for (Category cat : container.getCategories()) {
                if (ConfigNavigationTarget.isCategoryAvailable(cat, isIngame)) {
                    hasChild = true;
                    break;
                }
            }
            if (hasChild) {
                foundAny = true;
                if (!this.collapsedContainers.contains(container.id())) {
                    return false;
                }
            }
        }
        return foundAny;
    }

    private void toggleAllConfigsCollapsed() {
        boolean collapseAll = !this.areAllCollapsibleConfigsCollapsed();
        this.collapsedContainers.clear();
        if (collapseAll) {
            for (ConfigContainer container : this.manager.getConfigs()) {
                this.collapsedContainers.add(container.id());
            }
        }
        this.rebuildNavItems();
        this.clampLeftScroll();
        this.updateCollapseAllButton();
    }

    private void toggleConfigCollapsed(ConfigContainer container) {
        boolean navWasFocused = (this.getFocused() == this.navListFocusGroup);
        if (!this.collapsedContainers.add(container.id())) {
            this.collapsedContainers.remove(container.id());
        }
        this.rebuildNavItems();
        this.clampLeftScroll();
        this.updateCollapseAllButton();
        if (navWasFocused) {
            NavRowWidget row = this.navListFocusGroup.findContainerRow(container);
            if (row != null) {
                this.setFocused(this.navListFocusGroup);
                this.navListFocusGroup.setFocused(row);
            }
        }
    }

    private void updateCollapseAllButton() {
        if (this.collapseAllButton == null) {
            return;
        }
        boolean hasCollapsible = this.hasCollapsibleConfigs();
        boolean allCollapsed = hasCollapsible && this.areAllCollapsibleConfigsCollapsed();
        this.collapseAllButton.active = hasCollapsible;
        this.collapseAllButton.setMessage(Component.literal(allCollapsed ? "[+]" : "[-]"));
    }

    private static boolean matchesContainer(ConfigContainer container, String query) {
        if (container.id().toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        return ConfigTranslationHelper.translateContainer(container).getString().toLowerCase(Locale.ROOT).contains(query);
    }

    private static boolean matchesCategory(Category category, String query) {
        if (category.id().toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        if (ConfigTranslationHelper.translateCategory(category).getString().toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        for (Group group : category.groups()) {
            if (matchesGroup(group, query)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesGroup(Group group, String query) {
        if (group.id().toLowerCase(Locale.ROOT).contains(query)
                || ConfigTranslationHelper.translateGroup(group).getString().toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        for (Property<?> prop : group.properties()) {
            if (prop.resourceName().toLowerCase(Locale.ROOT).contains(query)
                    || ConfigTranslationHelper.translateProperty(prop).getString().toLowerCase(Locale.ROOT).contains(query)) {
                return true;
            }
        }
        for (Group sub : group.subGroups()) {
            if (matchesGroup(sub, query)) {
                return true;
            }
        }
        return false;
    }

    private void navigateToTarget(ConfigNavigationTarget target) {
        if (target == null || !target.isAvailable(this.isIngame())) {
            return;
        }
        this.minecraft.gui.setScreen(new DefaultConfigScreen(this, this.manager, target.container(), target));
    }

    private boolean isIngame() {
        return this.minecraft != null && this.minecraft.player != null;
    }

    private int getMaxLeftScroll() {
        return Math.max(0, this.leftContentHeight - this.leftListHeight);
    }

    private void clampLeftScroll() {
        this.leftScrollAmount = Math.clamp(this.leftScrollAmount, 0.0, this.getMaxLeftScroll());
    }

    private void renderNavIcon(GuiGraphicsExtractor guiGraphics, NavItem item, int iconX, int iconY) {
        // Only attempt ItemStack rendering when a world is loaded (MC 26.1 lazily populates item registries/models).
        if (this.minecraft != null && this.minecraft.level != null && this.tryRenderItemIconInWorld(guiGraphics, item, iconX, iconY)) {
            return;
        }

        Identifier texture = this.resolveSafeTexture(item);
        guiGraphics.blit(GuiPipeline.TEXTURED, texture, iconX, iconY, 0.0F, 0.0F, ICON_BOX_SIZE, ICON_BOX_SIZE, 16, 16, 16, 16);
    }

    private boolean tryRenderItemIconInWorld(GuiGraphicsExtractor guiGraphics, NavItem item, int drawX, int drawY) {
        try {
            ItemStack stack = null;
            Optional<ItemLike> directItem = item.iconItem();
            if (directItem.isPresent()) {
                Item asItem = directItem.get().asItem();
                if (asItem != null && asItem != Items.AIR) {
                    stack = asItem.getDefaultInstance();
                }
            } else {
                Optional<Identifier> itemId = item.iconItemId();
                if (itemId.isPresent()) {
                    stack = this.iconStackCache.computeIfAbsent(itemId.get(), id -> {
                        Item resolved = BuiltInRegistries.ITEM.getOptional(id).orElse(Items.AIR);
                        return (resolved != Items.AIR) ? resolved.getDefaultInstance() : ItemStack.EMPTY;
                    });
                }
            }
            if (stack != null && !stack.isEmpty()) {
                guiGraphics.pose().pushMatrix();
                guiGraphics.pose().translate(drawX, drawY);
                guiGraphics.pose().scale(1.5F, 1.5F);
                guiGraphics.item(stack, 0, 0);
                guiGraphics.pose().popMatrix();
                return true;
            }
        } catch (Throwable ignored) {
            // Fall through cleanly to the guaranteed texture fallback path
        }
        return false;
    }

    private Identifier resolveSafeTexture(NavItem item) {
        Identifier primary = item.iconTexture();
        if (this.textureExists(primary)) {
            return primary;
        }
        Identifier vanillaDefault = item.isCategory()
                ? Category.DEFAULT_ICON_TEXTURE
                : ConfigContainer.DEFAULT_ICON_TEXTURE;
        if (!vanillaDefault.equals(primary) && this.textureExists(vanillaDefault)) {
            return vanillaDefault;
        }
        return item.isCategory() ? BUNDLED_CATEGORY_FALLBACK_TEXTURE : BUNDLED_CONFIG_FALLBACK_TEXTURE;
    }

    private boolean textureExists(@Nullable Identifier textureId) {
        if (textureId == null || this.minecraft == null) {
            return false;
        }
        return this.textureExistsCache.computeIfAbsent(textureId, id ->
                this.minecraft.getResourceManager().getResource(id).isPresent()
        );
    }

    private record NavRowHit(NavItem item, int rowX, int rowY, int rowW, int rowH, int iconX, int iconY) {
        boolean isOnIcon(double mouseX, double mouseY) {
            return mouseX >= this.iconX && mouseX < this.iconX + ICON_BOX_SIZE
                    && mouseY >= this.iconY && mouseY < this.iconY + ICON_BOX_SIZE;
        }
    }

    private @Nullable NavRowHit hitTestNavRow(double mouseX, double mouseY) {
        if (mouseX < this.leftColX || mouseX >= this.leftColX + this.leftColWidth
                || mouseY < this.leftListTop || mouseY >= this.leftListTop + this.leftListHeight) {
            return null;
        }
        int rowX = this.getNavRowX();
        int rowW = this.getNavRowWidth();

        int cursorY = this.leftListTop - (int) Math.round(this.leftScrollAmount);
        for (NavItem item : this.visibleNavItems) {
            int h = item.height();
            if (mouseY >= cursorY && mouseY < cursorY + h) {
                int iconX = rowX + (item.isCategory() ? NAV_CATEGORY_ICON_INSET : NAV_ICON_INSET);
                int iconY = cursorY + (h - ICON_BOX_SIZE) / 2;
                return new NavRowHit(item, rowX, cursorY, rowW, h, iconX, iconY);
            }
            cursorY += h;
        }
        return null;
    }

    @Override
    protected void updateNarrationState(NarrationElementOutput output) {
        super.updateNarrationState(output);
        if (this.devEnvironment && this.devEditing && this.editMode == EditMode.GUIDED
                && this.guidedEditor != null && this.guidedEditor.isFocused()) {
            this.guidedEditor.updateNarration(output.nest());
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.devEnvironment && this.devEditing && this.editMode == EditMode.GUIDED
                && this.guidedEditor != null && this.guidedEditor.isFocused()) {
            if (this.guidedEditor.keyPressed(event)) {
                this.refreshFormatButtonLabels();
                this.triggerImmediateNarration(true);
                return true;
            }
        }
        if (this.getFocused() == this.searchBox
                && (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER)) {
            this.searchBox.setFocused(false);
            this.setFocused(this.navListFocusGroup);
            this.triggerImmediateNarration(true);
            return true;
        }
        if (this.landmarks != null && this.landmarks.handleKeyPressed(this, event, this.searchBox)) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (this.devEnvironment && this.devEditing && this.editMode == EditMode.GUIDED
                && this.guidedEditor != null && this.guidedEditor.isFocused()) {
            if (this.guidedEditor.charTyped(event)) {
                return true;
            }
        }
        return super.charTyped(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        // Give GuidedManifestEditor's @ mention popup highest priority over widgets beneath it
        if (this.devEnvironment && this.devEditing && this.editMode == EditMode.GUIDED && this.guidedEditor != null) {
            if (this.guidedEditor.isMentionPopupVisible() && this.guidedEditor.mouseClicked(event)) {
                return true;
            }
        }

        if (super.mouseClicked(event, doubleClick)) {
            if (this.guidedEditor != null && this.devEditing && this.editMode == EditMode.GUIDED
                    && !this.guidedEditor.isMouseOver(event.x(), event.y())) {
                // Keep focus when clicking formatting buttons
                boolean onFormatBtn = (this.boldButton != null && this.boldButton.isMouseOver(event.x(), event.y()))
                        || (this.italicButton != null && this.italicButton.isMouseOver(event.x(), event.y()))
                        || (this.underlineButton != null && this.underlineButton.isMouseOver(event.x(), event.y()))
                        || (this.mentionButton != null && this.mentionButton.isMouseOver(event.x(), event.y()));
                if (!onFormatBtn) {
                    this.guidedEditor.setFocused(false);
                }
            }
            return true;
        }

        if (this.devEnvironment && this.devEditing && this.editMode == EditMode.GUIDED && this.guidedEditor != null) {
            if (this.guidedEditor.mouseClicked(event)) {
                this.setFocused(null);
                this.refreshFormatButtonLabels();
                return true;
            }
        }

        // Right-clicking a Config button collapses or expands its nested categories
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            NavRowHit hit = this.hitTestNavRow(event.x(), event.y());
            if (hit != null && !hit.item().isCategory() && hit.item().hasChildren()) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
                this.toggleConfigCollapsed(hit.item().container());
                return true;
            }
            return false;
        }

        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            if (this.introTextWidget != null && this.introTextWidget.mouseClicked(event.x(), event.y(), event.button())) {
                this.setFocused(null);
                return true;
            }
            if (!this.devEditing && this.manifestTextWidget != null
                    && this.manifestTextWidget.mouseClicked(event.x(), event.y(), event.button())) {
                this.setFocused(null);
                return true;
            }

            NavRowHit hit = this.hitTestNavRow(event.x(), event.y());
            if (hit != null) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));

                // 1. Clicking the icon/transfer arrow directly opens the config or category
                if (hit.isOnIcon(event.x(), event.y())) {
                    this.lastClickedNavSelection = null;
                    this.lastNavClickMs = 0L;
                    this.navigateToTarget(hit.item().navigationTarget());
                    return true;
                }

                Selection nextSelection = hit.item().toSelection();
                long now = System.currentTimeMillis();
                boolean doubleClickEnabled = Boolean.TRUE.equals(Config.DOUBLE_CLICK_OPEN_CONFIG.get());
                boolean isDoubleClick = doubleClickEnabled && (doubleClick
                        || (nextSelection.equals(this.lastClickedNavSelection)
                        && (now - this.lastNavClickMs) <= DOUBLE_CLICK_WINDOW_MS));

                // 2. Double-clicking the button opens the config or category when accessibility flag is enabled
                if (isDoubleClick && hit.item().navigationTarget().isAvailable(this.isIngame())) {
                    this.lastClickedNavSelection = null;
                    this.lastNavClickMs = 0L;
                    this.navigateToTarget(hit.item().navigationTarget());
                    return true;
                }

                // 3. Single-clicking selects and focuses the button, showing its manifest (or auto tree)
                this.lastClickedNavSelection = nextSelection;
                this.lastNavClickMs = now;
                this.selectNavItem(hit.item(), true);
                if (!this.devEditing) {
                    this.focusNavRow(hit.item());
                }
                return true;
            }

            // Clicking outside widgets / nav rows clears focus so selected row drops to grey outline
            AbstractConfigScreen.clearFocusRecursive(this);
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (this.devEnvironment && this.devEditing && this.editMode == EditMode.GUIDED
                && this.guidedEditor != null && this.guidedEditor.mouseDragged(event)) {
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.devEnvironment && this.devEditing && this.editMode == EditMode.GUIDED
                && this.guidedEditor != null && this.guidedEditor.mouseReleased(event)) {
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.devEnvironment && this.devEditing && this.editMode == EditMode.GUIDED
                && this.guidedEditor != null && this.guidedEditor.mouseScrolled(mouseX, mouseY, scrollY)) {
            return true;
        }
        if (this.introTextWidget != null && this.introTextWidget.mouseScrolled(mouseX, mouseY, scrollY)) {
            return true;
        }
        if (!this.devEditing && this.manifestTextWidget != null && this.manifestTextWidget.mouseScrolled(mouseX, mouseY, scrollY)) {
            return true;
        }
        if (mouseX >= this.leftColX && mouseX < this.leftColX + this.leftColWidth
                && mouseY >= this.leftListTop && mouseY < this.leftListTop + this.leftListHeight
                && this.getMaxLeftScroll() > 0) {
            this.leftScrollAmount -= scrollY * 18.0;
            this.clampLeftScroll();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics) {
        super.extractBackground(guiGraphics);

        // Header panel backdrop
        this.extractVanillaPanel(guiGraphics, this.contentLeft, this.headerTop, this.contentWidth, this.headerHeight);

        // Left Configs scroll panel backdrop (spans integrated header + scrollable list above search row)
        int leftPanelHeight = Math.max(LIST_HEADER_HEIGHT, this.leftPanelBottom - this.leftPanelTop);
        this.extractVanillaPanel(guiGraphics, this.leftColX, this.leftPanelTop, this.leftColWidth, leftPanelHeight);

        // Right manifest pane backdrop
        int paneHeight = this.splitBottom - this.splitTop;
        this.extractVanillaPanel(guiGraphics, this.rightPaneX, this.splitTop, this.rightPaneWidth, paneHeight);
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

        boolean mentionPopupOpen = this.devEnvironment && this.devEditing
                && this.editMode == EditMode.GUIDED && this.guidedEditor != null
                && this.guidedEditor.isMentionPopupVisible();
        int bgMouseX = mentionPopupOpen ? -1 : mouseX;
        int bgMouseY = mentionPopupOpen ? -1 : mouseY;

        if (mentionPopupOpen) {
            guiGraphics.extractWithoutMouse(() -> super.extractRenderState(guiGraphics));
        } else {
            super.extractRenderState(guiGraphics);
        }

        this.renderHeaderPanel(guiGraphics, bgMouseX, bgMouseY);
        this.renderLeftNavigationPanel(guiGraphics, bgMouseX, bgMouseY);
        this.renderRightManifestPanel(guiGraphics, mouseX, mouseY);
        FestiveSnowOverlay.extractSnow(guiGraphics, this.width, this.height);

        if (this.landmarks != null) {
            for (LandmarkFocusController.Continent c : this.landmarks.continents()) {
                if (c.isFocused()) {
                    ScreenRectangle rect = c.getRectangle();
                    guiGraphics.outline(rect.left() - 1, rect.top() - 1, rect.width() + 2, rect.height() + 2, Constants.Gui.COLOR_FOCUS_OUTLINE);
                    break;
                }
            }
        }

        // Collapse-all button tooltip (with right-click hint for individual configs)
        if (!mentionPopupOpen && this.collapseAllButton != null && this.collapseAllButton.active
                && this.collapseAllButton.isMouseOver(mouseX, mouseY)) {
            boolean allCollapsed = this.areAllCollapsibleConfigsCollapsed();
            Component title = Component.translatable(allCollapsed
                    ? "config_overhauled.landing.expand_all_configs"
                    : "config_overhauled.landing.collapse_all_configs");
            Component hint = Component.translatable("config_overhauled.landing.collapse_right_click_hint")
                    .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
            this.deferredTooltip = List.of(title.getVisualOrderText(), hint.getVisualOrderText());
        }

        if (this.deferredTooltip != null && !this.deferredTooltip.isEmpty()) {
            guiGraphics.setTooltipForNextFrame(this.font, this.deferredTooltip, mouseX, mouseY);
            this.deferredTooltip = null;
        }
    }

    private void renderHeaderPanel(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        int cursorX = this.contentLeft + PANEL_PADDING;
        int titleTop = this.headerTop + PANEL_PADDING;

        if (this.modIcon != null) {
            int drawSize = 24;
            guiGraphics.blit(
                    GuiPipeline.TEXTURED,
                    this.modIcon.texture(),
                    cursorX,
                    titleTop,
                    0.0F,
                    0.0F,
                    drawSize,
                    drawSize,
                    this.modIcon.width(),
                    this.modIcon.height(),
                    this.modIcon.width(),
                    this.modIcon.height()
            );
            cursorX += drawSize + 8;
        }

        Component titleComponent = Component.literal(this.modDisplayName).withStyle(ChatFormatting.BOLD, ChatFormatting.WHITE);
        guiGraphics.text(this.font, titleComponent, cursorX, titleTop + 2, 0xFFFFFFFF, true);

        if (!this.modVersion.isBlank()) {
            Component versionComp = Component.literal(this.manager.modId() + " " + this.modVersion)
                    .withStyle(ChatFormatting.GRAY);
            guiGraphics.text(this.font, versionComp, cursorX, titleTop + 14, 0xFFAAAAAA, true);
        }

        if (this.manager.introductionKey().isPresent()) {
            String introKey = this.manager.introductionKey().get();
            String introRaw = ManifestStorage.resolve(introKey, null);
            if (introRaw != null && !introRaw.isBlank()) {
                List<FormattedCharSequence> tip = this.introTextWidget.extractRenderState(guiGraphics, mouseX, mouseY);
                if (tip != null) {
                    this.deferredTooltip = tip;
                }
            } else if (this.devEnvironment) {
                Component hint = Component.translatable("config_overhauled.landing.missing_intro_hint", introKey)
                        .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
                guiGraphics.text(
                        this.font,
                        hint,
                        this.contentLeft + PANEL_PADDING,
                        this.headerTop + PANEL_PADDING + 30,
                        0xFFAAAAAA,
                        true
                );
            }
        }
    }

    private void renderLeftNavigationPanel(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        // Integrated bold + underlined "Configs" header matching RegistryListSelectionScreen's Available / Selected
        Component configsTitle = Component.translatable("config_overhauled.landing.configs_title")
                .withStyle(ChatFormatting.BOLD, ChatFormatting.UNDERLINE);
        int headerTextY = this.leftPanelTop + (LIST_HEADER_HEIGHT - this.font.lineHeight) / 2;
        guiGraphics.centeredText(this.font, configsTitle, this.leftColX + this.leftColWidth / 2, headerTextY, 0xFFFFFFFF);

        int listBottom = this.leftListTop + this.leftListHeight;
        NavRowHit hoveredHit = this.hitTestNavRow(mouseX, mouseY);
        this.navListFocusGroup.setHoveredItem(hoveredHit != null ? hoveredHit.item() : null);
        int maxScroll = this.getMaxLeftScroll();
        boolean isIngame = this.isIngame();
        int rowX = this.getNavRowX();
        int rowW = this.getNavRowWidth();

        guiGraphics.enableScissor(this.leftColX, this.leftListTop, this.leftColX + this.leftColWidth, listBottom);

        NavRowHit pendingArrowOverlay = null;
        boolean pendingArrowHighlighted = false;

        // Pass 1 (background stratum): selected black fill, focused/unfocused/hover outlines, nesting bars, and icon hover scrim
        int cursorY = this.leftListTop - (int) Math.round(this.leftScrollAmount);
        for (NavItem item : this.visibleNavItems) {
            int h = item.height();
            if (cursorY + h >= this.leftListTop && cursorY <= listBottom) {
                boolean isSelected = this.selected != null && this.selected.equals(item.toSelection());
                boolean isHovered = (hoveredHit != null && hoveredHit.item() == item);
                boolean isFocused = this.isNavItemFocused(item);

                int outlineTop = cursorY + 1;
                int outlineH = h - 2;

                if (isSelected) {
                    guiGraphics.fill(rowX, outlineTop, rowX + rowW, outlineTop + outlineH, ROW_SELECTED_BG);
                    int outlineColor = isFocused ? ROW_SELECTED_FOCUSED_OUTLINE : ROW_GREY_OUTLINE;
                    guiGraphics.outline(rowX, outlineTop, rowW, outlineH, outlineColor);
                } else if (isHovered) {
                    guiGraphics.outline(rowX, outlineTop, rowW, outlineH, ROW_GREY_OUTLINE);
                }

                if (item.isCategory()) {
                    int barColor = isSelected ? NESTING_BAR_SELECTED_COLOR : NESTING_BAR_COLOR;
                    int barLeft = rowX + NAV_ICON_INSET;
                    guiGraphics.fill(barLeft, outlineTop + 2, barLeft + NAV_NESTING_BAR_WIDTH, outlineTop + outlineH - 2, barColor);
                }

                if (isHovered && item.navigationTarget().isAvailable(isIngame)) {
                    int iconX = rowX + (item.isCategory() ? NAV_CATEGORY_ICON_INSET : NAV_ICON_INSET);
                    int iconY = outlineTop + (outlineH - ICON_BOX_SIZE) / 2;
                    guiGraphics.fill(iconX, iconY, iconX + ICON_BOX_SIZE, iconY + ICON_BOX_SIZE, ICON_HOVER_SCRIM);

                    pendingArrowOverlay = hoveredHit;
                    pendingArrowHighlighted = hoveredHit.isOnIcon(mouseX, mouseY);
                    if (pendingArrowHighlighted) {
                        Component openTip = Component.translatable(
                                "config_overhauled.landing.open_item_tooltip",
                                item.plainName()
                        );
                        this.deferredTooltip = List.of(openTip.getVisualOrderText());
                    }
                }
            }
            cursorY += h;
        }

        // Pass 2 (icon & text stratum): 1.5x icons on top of hover scrim, vertically centered non-bold titles & darker subtitles
        // Vertical math inside 28px outline (1px top/bottom border + 26px inner height):
        // 5px top gap + 7px title (without shadow) + 2px gap + 7px subtitle (without shadow) + 5px bottom gap = 26px
        guiGraphics.nextStratum();
        cursorY = this.leftListTop - (int) Math.round(this.leftScrollAmount);
        for (NavItem item : this.visibleNavItems) {
            int h = item.height();
            if (cursorY + h >= this.leftListTop && cursorY <= listBottom) {
                int outlineTop = cursorY + 1;
                int outlineH = h - 2;
                int iconX = rowX + (item.isCategory() ? NAV_CATEGORY_ICON_INSET : NAV_ICON_INSET);
                int iconY = outlineTop + (outlineH - ICON_BOX_SIZE) / 2;

                this.renderNavIcon(guiGraphics, item, iconX, iconY);

                int textLeft = iconX + ICON_BOX_SIZE + NAV_ICON_TEXT_GAP;
                int textRight = rowX + rowW - 4;
                int titleY = outlineTop + 6;
                int subtitleY = titleY + 9;

                // Missing-manifest dev badge (!)
                if (this.devEnvironment && item.hasExplicitManifest() && item.isManifestMissing()) {
                    String badge = "!";
                    int badgeW = this.font.width(badge);
                    guiGraphics.text(this.font, badge, textRight - badgeW, titleY, 0xFFFFAA00, true);
                    textRight -= badgeW + 3;
                }

                if (textRight > textLeft) {
                    MarqueeTextRenderer.extractScrollingText(
                            guiGraphics,
                            this.font,
                            item.displayLabel(),
                            textLeft,
                            titleY,
                            textRight,
                            titleY + this.font.lineHeight,
                            0xFFFFFFFF,
                            false,
                            true
                    );

                    Component subtitle = item.subtitleLabel();
                    if (!subtitle.getString().isEmpty()) {
                        MarqueeTextRenderer.extractScrollingText(
                                guiGraphics,
                                this.font,
                                subtitle,
                                textLeft,
                                subtitleY,
                                textRight,
                                subtitleY + this.font.lineHeight,
                                item.subtitleColor(),
                                false,
                                true
                        );
                    }
                }
            }
            cursorY += h;
        }

        // Pass 3 (arrow stratum): render ONLY the vanilla transfer arrow cleanly above the hovered icon
        if (pendingArrowOverlay != null) {
            guiGraphics.nextStratum();
            int ax = pendingArrowOverlay.iconX();
            int ay = pendingArrowOverlay.iconY();
            Identifier arrowSprite = pendingArrowHighlighted ? SELECT_HIGHLIGHTED_SPRITE : SELECT_SPRITE;
            guiGraphics.blitSprite(GuiPipeline.TEXTURED, arrowSprite, ax, ay, ICON_BOX_SIZE, ICON_BOX_SIZE);
        }

        guiGraphics.disableScissor();

        if (maxScroll > 0) {
            int trackX = this.leftColX + this.leftColWidth - SCROLLBAR_WIDTH - 2;
            guiGraphics.fill(trackX, this.leftListTop + 2, trackX + SCROLLBAR_WIDTH, listBottom - 2, SCROLLBAR_TRACK_COLOR);

            int trackH = Math.max(1, this.leftListHeight - 4);
            int thumbH = Math.max(16, (int) ((double) trackH * this.leftListHeight / this.leftContentHeight));
            int thumbRange = Math.max(1, trackH - thumbH);
            int thumbY = this.leftListTop + 2 + (int) Math.round((this.leftScrollAmount / maxScroll) * thumbRange);
            guiGraphics.fill(trackX, thumbY, trackX + SCROLLBAR_WIDTH, thumbY + thumbH, SCROLLBAR_THUMB_COLOR);
        }
    }

    private void renderRightManifestPanel(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        int innerLeft = this.rightPaneX + PANEL_PADDING;
        int innerRight = this.rightPaneX + this.rightPaneWidth - PANEL_PADDING;
        int titleRight = Math.max(innerLeft + 24, this.rightHeaderButtonsLeft - 6);
        int titleY = this.splitTop + PANEL_PADDING;

        Component paneTitle = (this.selected != null)
                ? this.selected.title()
                : Component.literal(this.modDisplayName).withStyle(ChatFormatting.BOLD, ChatFormatting.WHITE);
        Component paneSubtitle = (this.selected != null) ? this.selected.subtitle() : Component.empty();

        MarqueeTextRenderer.extractScrollingText(
                guiGraphics,
                this.font,
                paneTitle,
                innerLeft,
                titleY,
                titleRight,
                titleY + 11,
                0xFFFFFFFF,
                false,
                true
        );
        if (!paneSubtitle.getString().isEmpty()) {
            MarqueeTextRenderer.extractScrollingText(
                    guiGraphics,
                    this.font,
                    paneSubtitle,
                    innerLeft,
                    titleY + 11,
                    titleRight,
                    titleY + 21,
                    0xFFAAAAAA,
                    false,
                    true
            );
        }

        int dividerY = this.rightBodyTop - 4;
        guiGraphics.fill(innerLeft, dividerY, innerRight, dividerY + 1, DIVIDER_COLOR);

        if (this.devEnvironment && this.devEditing && this.selected != null && this.selected.manifestKey() != null) {
            if (this.editMode == EditMode.GUIDED) {
                int hintX = innerLeft + 84;
                if (innerRight - hintX > 36) {
                    Component hint = Component.translatable("config_overhauled.landing.guided_hint")
                            .withStyle(ChatFormatting.GRAY);
                    MarqueeTextRenderer.extractScrollingText(
                            guiGraphics,
                            this.font,
                            hint,
                            hintX,
                            this.rightBodyTop + 3,
                            innerRight,
                            this.rightBodyTop + 14,
                            0xFFAAAAAA,
                            false,
                            true
                    );
                }

                List<FormattedCharSequence> tip = this.guidedEditor.extractRenderState(
                        guiGraphics,
                        mouseX,
                        mouseY,
                        this.width,
                        this.height
                );
                if (tip != null) {
                    this.deferredTooltip = tip;
                }
            } else {
                Component keyLine = Component.literal("Key: " + this.selected.manifestKey())
                        .withStyle(ChatFormatting.YELLOW);
                Component guideLine = Component.literal("Tags: <category:id/> <group:cat.grp/> <property:cat.grp.prop/> <b> <i> <u>")
                        .withStyle(ChatFormatting.GRAY);

                MarqueeTextRenderer.extractScrollingText(guiGraphics, this.font, keyLine, innerLeft, this.rightBodyTop, innerRight, this.rightBodyTop + 11, 0xFFFFFFFF, false, true);
                MarqueeTextRenderer.extractScrollingText(guiGraphics, this.font, guideLine, innerLeft, this.rightBodyTop + 11, innerRight, this.rightBodyTop + 22, 0xFFAAAAAA, false, true);
            }

            if (this.devStatusMessage != null) {
                int statusY = this.splitBottom - PANEL_PADDING - 11;
                int statusColor = this.devStatusError ? 0xFFFF5555 : 0xFF55FF55;
                MarqueeTextRenderer.extractScrollingText(guiGraphics, this.font, this.devStatusMessage, innerLeft, statusY, innerRight, statusY + 11, statusColor, false, true);
            }
        } else {
            List<FormattedCharSequence> tip = this.manifestTextWidget.extractRenderState(guiGraphics, mouseX, mouseY);
            if (tip != null) {
                this.deferredTooltip = tip;
            }
        }
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.parentScreen);
    }

    // -------------------------------------------------------------------------
    // Internal Navigation & Selection Models
    // -------------------------------------------------------------------------

    private record Selection(
            SelectionKind kind,
            ConfigContainer container,
            @Nullable Category category,
            @Nullable String manifestKey,
            @Nullable String legacyManifestKey
    ) {
        static Selection ofIntroduction(String introKey, ConfigContainer mainContainer) {
            return new Selection(SelectionKind.INTRODUCTION, mainContainer, null, introKey, null);
        }

        static Selection ofContainer(ConfigContainer container) {
            return new Selection(
                    SelectionKind.CONTAINER,
                    container,
                    null,
                    container.manifestKey().orElse(null),
                    container.legacyManifestKey().orElse(null)
            );
        }

        static Selection ofCategory(Category category) {
            return new Selection(
                    SelectionKind.CATEGORY,
                    category.container(),
                    category,
                    category.manifestKey().orElse(null),
                    category.legacyManifestKey().orElse(null)
            );
        }

        Component title() {
            return switch (this.kind) {
                case INTRODUCTION -> Component.translatable("config_overhauled.landing.introduction_title")
                        .withStyle(ChatFormatting.BOLD, ChatFormatting.GOLD);
                case CONTAINER -> ConfigTranslationHelper.translateContainer(this.container)
                        .withStyle(ChatFormatting.BOLD, ChatFormatting.YELLOW);
                case CATEGORY -> ConfigTranslationHelper.translateCategory(this.category)
                        .withStyle(ChatFormatting.BOLD, ChatFormatting.WHITE);
            };
        }

        Component subtitle() {
            return switch (this.kind) {
                case INTRODUCTION -> Component.literal(this.manifestKey != null ? this.manifestKey : "")
                        .withStyle(ChatFormatting.GRAY);
                case CONTAINER -> Component.literal(ManifestTreeGenerator.describeContainerSummary(this.container))
                        .withStyle(ChatFormatting.GRAY);
                case CATEGORY -> Component.literal(ManifestTreeGenerator.describeCategorySummary(this.category))
                        .withStyle(ChatFormatting.GRAY);
            };
        }

        @Nullable ConfigNavigationTarget navigationTarget() {
            return switch (this.kind) {
                case INTRODUCTION -> null;
                case CONTAINER -> ConfigNavigationTarget.ofContainer(this.container);
                case CATEGORY -> ConfigNavigationTarget.ofCategory(this.category);
            };
        }
    }

    private record NavItem(
            ConfigContainer container,
            @Nullable Category category,
            int availableCategoryCount,
            boolean collapsed
    ) {
        static NavItem ofContainer(ConfigContainer container, int availableCategoryCount, boolean collapsed) {
            return new NavItem(container, null, availableCategoryCount, collapsed);
        }

        static NavItem ofCategory(Category category) {
            return new NavItem(category.container(), category, 0, false);
        }

        boolean isCategory() {
            return this.category != null;
        }

        boolean hasChildren() {
            return this.availableCategoryCount > 0;
        }

        int height() {
            return isCategory() ? CATEGORY_ROW_HEIGHT : CONFIG_ROW_HEIGHT;
        }

        Identifier iconTexture() {
            return isCategory() ? this.category.iconTexture() : this.container.iconTexture();
        }

        Optional<Identifier> iconItemId() {
            return isCategory() ? this.category.iconItemId() : this.container.iconItemId();
        }

        Optional<ItemLike> iconItem() {
            return isCategory() ? this.category.iconItem() : this.container.iconItem();
        }

        boolean hasExplicitManifest() {
            return isCategory()
                    ? this.category.manifestKey().isPresent()
                    : this.container.manifestKey().isPresent();
        }

        boolean isManifestMissing() {
            if (isCategory()) {
                return this.category.manifestKey()
                        .map(k -> ManifestStorage.isMissing(k, this.category.legacyManifestKey().orElse(null)))
                        .orElse(false);
            }
            return this.container.manifestKey()
                    .map(k -> ManifestStorage.isMissing(k, this.container.legacyManifestKey().orElse(null)))
                    .orElse(false);
        }

        Component plainName() {
            return isCategory()
                    ? ConfigTranslationHelper.translateCategory(this.category)
                    : ConfigTranslationHelper.translateContainer(this.container);
        }

        Component displayLabel() {
            if (isCategory()) {
                return ConfigTranslationHelper.translateCategory(this.category).withStyle(ChatFormatting.WHITE);
            }
            return ConfigTranslationHelper.translateContainer(this.container).withStyle(ChatFormatting.YELLOW);
        }

        Component subtitleLabel() {
            if (isCategory()) {
                return Component.literal(ManifestTreeGenerator.describeCompactCategorySubtitle(this.category));
            }
            String countText = this.availableCategoryCount
                    + (this.availableCategoryCount == 1 ? " category" : " categories");
            if (this.collapsed && this.availableCategoryCount > 0) {
                return Component.literal("[+] " + countText);
            }
            return Component.literal(this.container.id() + " • " + countText);
        }

        int subtitleColor() {
            return (!isCategory() && this.collapsed && this.availableCategoryCount > 0)
                    ? NAV_SUBTITLE_COLLAPSED_COLOR
                    : NAV_SUBTITLE_COLOR;
        }

        Selection toSelection() {
            return isCategory() ? Selection.ofCategory(this.category) : Selection.ofContainer(this.container);
        }

        ConfigNavigationTarget navigationTarget() {
            return isCategory()
                    ? ConfigNavigationTarget.ofCategory(this.category)
                    : ConfigNavigationTarget.ofContainer(this.container);
        }
    }

    private final class NavListFocusGroup extends AbstractContainerEventHandler implements NarratableEntry {
        private final List<NavRowWidget> rows = new ArrayList<>();
        private boolean containerFocused = false;

        void syncRows(List<NavItem> items) {
            this.setFocused((GuiEventListener) null);
            this.rows.clear();
            for (int i = 0; i < items.size(); i++) {
                this.rows.add(new NavRowWidget(i, items.get(i)));
            }
        }

        void setHoveredItem(@Nullable NavItem hoveredItem) {
            for (NavRowWidget row : this.rows) {
                row.hovered = (hoveredItem != null && row.item == hoveredItem);
            }
        }

        @Nullable NavRowWidget findRow(NavItem item) {
            for (NavRowWidget row : this.rows) {
                if (row.item == item) {
                    return row;
                }
            }
            return null;
        }

        @Nullable NavRowWidget findContainerRow(ConfigContainer container) {
            for (NavRowWidget row : this.rows) {
                if (!row.item.isCategory() && row.item.container().equals(container)) {
                    return row;
                }
            }
            return null;
        }

        private @Nullable NavRowWidget findHighestPriorityRow() {
            if (this.containerFocused && this.getFocused() instanceof NavRowWidget focusedRow) {
                return focusedRow;
            }
            for (NavRowWidget row : this.rows) {
                if (row.hovered) {
                    return row;
                }
            }
            return null;
        }

        @Override
        public @NotNull List<? extends GuiEventListener> children() {
            return this.rows;
        }

        @Override
        public boolean isMouseOver(double mouseX, double mouseY) {
            // Left/right/double-click on nav rows is handled directly in DefaultConfigLandingScreen.mouseClicked
            return false;
        }

        @Override
        public void setFocused(boolean focused) {
            this.containerFocused = focused;
            if (!focused) {
                this.setFocused((GuiEventListener) null);
            }
        }

        @Override
        public boolean isFocused() {
            return this.containerFocused;
        }

        @Override
        public @NotNull ScreenRectangle getRectangle() {
            return new ScreenRectangle(
                    DefaultConfigLandingScreen.this.leftColX,
                    DefaultConfigLandingScreen.this.leftListTop,
                    DefaultConfigLandingScreen.this.leftColWidth,
                    DefaultConfigLandingScreen.this.leftListHeight
            );
        }

        @Override
        public @NotNull NarrationPriority narrationPriority(@NotNull NarrationTrigger trigger) {
            NavRowWidget activeRow = this.findHighestPriorityRow();
            return activeRow != null ? activeRow.narrationPriority(trigger) : NarrationPriority.NONE;
        }

        @Override
        public void updateNarration(@NotNull NarrationElementOutput output) {
            NavRowWidget activeRow = this.findHighestPriorityRow();
            if (activeRow != null) {
                activeRow.updateNarration(output);
            }
        }
    }

    private final class NavRowWidget implements GuiEventListener, NarratableEntry {
        final int index;
        final NavItem item;
        private boolean focused = false;
        private boolean hovered = false;

        NavRowWidget(int index, NavItem item) {
            this.index = index;
            this.item = item;
        }

        @Override
        public void setFocused(boolean focused) {
            this.focused = focused;
            if (focused) {
                DefaultConfigLandingScreen.this.ensureNavRowVisible(this.index);
                Selection target = this.item.toSelection();
                if (!target.equals(DefaultConfigLandingScreen.this.selected)) {
                    DefaultConfigLandingScreen.this.selectNavItem(this.item, false);
                }
            }
        }

        @Override
        public boolean isFocused() {
            return this.focused;
        }

        @Override
        public @Nullable ComponentPath nextFocusPath(@NotNull FocusNavigationEvent event) {
            return !this.focused ? ComponentPath.leaf(this) : null;
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            if (!this.focused) {
                return false;
            }
            int key = event.key();
            // Space = stationary UI mutation (collapse/expand parent config)
            if (key == InputConstants.KEY_SPACE) {
                if (!this.item.isCategory() && this.item.hasChildren()) {
                    Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
                    DefaultConfigLandingScreen.this.toggleConfigCollapsed(this.item.container());
                    DefaultConfigLandingScreen.this.triggerImmediateNarration(true);
                    return true;
                }
                return false;
            }
            // Enter = focus-consuming mutation (open config / category screen)
            if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
                ConfigNavigationTarget target = this.item.navigationTarget();
                if (target.isAvailable(DefaultConfigLandingScreen.this.isIngame())) {
                    Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
                    DefaultConfigLandingScreen.this.navigateToTarget(target);
                }
                return true;
            }
            if (key == InputConstants.KEY_UP) {
                if (this.index > 0) {
                    DefaultConfigLandingScreen.this.navListFocusGroup.setFocused(
                            DefaultConfigLandingScreen.this.navListFocusGroup.rows.get(this.index - 1)
                    );
                    DefaultConfigLandingScreen.this.triggerImmediateNarration(true);
                }
                return true;
            }
            if (key == InputConstants.KEY_DOWN) {
                if (this.index + 1 < DefaultConfigLandingScreen.this.navListFocusGroup.rows.size()) {
                    DefaultConfigLandingScreen.this.navListFocusGroup.setFocused(
                            DefaultConfigLandingScreen.this.navListFocusGroup.rows.get(this.index + 1)
                    );
                    DefaultConfigLandingScreen.this.triggerImmediateNarration(true);
                }
                return true;
            }
            // Arrow keys only move focus; never mutate UI collapse state
            if (key == InputConstants.KEY_LEFT && this.item.isCategory()) {
                NavRowWidget parentRow = DefaultConfigLandingScreen.this.navListFocusGroup.findContainerRow(this.item.container());
                if (parentRow != null) {
                    DefaultConfigLandingScreen.this.navListFocusGroup.setFocused(parentRow);
                    DefaultConfigLandingScreen.this.triggerImmediateNarration(true);
                    return true;
                }
            }
            return false;
        }

        @Override
        public @NotNull ScreenRectangle getRectangle() {
            int offset = 0;
            for (int i = 0; i < this.index && i < DefaultConfigLandingScreen.this.visibleNavItems.size(); i++) {
                offset += DefaultConfigLandingScreen.this.visibleNavItems.get(i).height();
            }
            int rowY = DefaultConfigLandingScreen.this.leftListTop
                    - (int) Math.round(DefaultConfigLandingScreen.this.leftScrollAmount)
                    + offset;
            return new ScreenRectangle(
                    DefaultConfigLandingScreen.this.getNavRowX(),
                    rowY,
                    DefaultConfigLandingScreen.this.getNavRowWidth(),
                    this.item.height()
            );
        }

        @Override
        public @NotNull NarrationPriority narrationPriority(@NotNull NarrationTrigger trigger) {
            return NarrationPriority.of(this.focused, this.hovered, trigger);
        }

        @Override
        public void updateNarration(@NotNull NarrationElementOutput output) {
            Component name = this.item.plainName();
            Component subtitle = this.item.subtitleLabel();
            if (this.item.isCategory()) {
                output.add(NarratedElementType.TITLE, Component.translatable("config_overhauled.narration.nav_category", name, subtitle));
                output.add(NarratedElementType.USAGE, Component.translatable("config_overhauled.narration.nav_category_usage"));
            } else if (this.item.hasChildren()) {
                String key = this.item.collapsed()
                        ? "config_overhauled.narration.nav_config_collapsed"
                        : "config_overhauled.narration.nav_config_expanded";
                output.add(NarratedElementType.TITLE, Component.translatable(key, name, subtitle));
                output.add(NarratedElementType.USAGE, Component.translatable("config_overhauled.narration.nav_config_usage"));
            } else {
                output.add(NarratedElementType.TITLE, Component.translatable("config_overhauled.narration.nav_config", name, subtitle));
                output.add(NarratedElementType.USAGE, Component.translatable("config_overhauled.narration.nav_category_usage"));
            }
            output.add(NarratedElementType.POSITION, Component.translatable(
                    "narrator.position.object_list",
                    this.index + 1,
                    DefaultConfigLandingScreen.this.visibleNavItems.size()
            ));
        }
    }
}
