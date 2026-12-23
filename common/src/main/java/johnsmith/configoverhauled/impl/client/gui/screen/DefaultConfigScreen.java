package johnsmith.configoverhauled.impl.client.gui.screen;

import johnsmith.configoverhauled.Constants;
import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.ConfigContainer;
import johnsmith.configoverhauled.api.core.ConfigEditSession;
import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.client.gui.ConfigTextResolver;
import johnsmith.configoverhauled.api.client.gui.entry.AbstractOptionEntry;
import johnsmith.configoverhauled.api.client.gui.registry.WidgetRegistry;
import johnsmith.configoverhauled.api.client.gui.screen.ConfigScreen;
import johnsmith.configoverhauled.api.data.ConfigScope;
import johnsmith.configoverhauled.impl.client.gui.ConfigTranslationHelper;
import johnsmith.configoverhauled.impl.client.gui.FestiveSnowOverlay;
import johnsmith.configoverhauled.impl.client.gui.manifest.ConfigNavigationTarget;
import johnsmith.configoverhauled.impl.client.gui.popup.ConfirmPopup;
import johnsmith.configoverhauled.impl.client.gui.popup.UnsavedChangesPopup;
import johnsmith.configoverhauled.impl.client.gui.registry.DefaultWidgetRegistry;
import johnsmith.configoverhauled.impl.client.gui.screen.component.ConfigList;
import johnsmith.configoverhauled.impl.client.gui.screen.component.ConfigTab;
import johnsmith.configoverhauled.impl.client.gui.screen.component.SearchSuggestionPopup;
import johnsmith.configoverhauled.impl.core.state.DefaultProperty;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.components.tabs.Tab;
import net.minecraft.client.gui.components.tabs.TabManager;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class DefaultConfigScreen extends AbstractConfigScreen implements ConfigScreen {
    public static final Identifier TAB_HEADER_BACKGROUND = Identifier.withDefaultNamespace("textures/gui/tab_header_background.png");
    private static final Identifier MENU_LIST_BACKGROUND = Identifier.withDefaultNamespace("textures/gui/menu_list_background.png");
    private static final Identifier INWORLD_MENU_LIST_BACKGROUND = Identifier.withDefaultNamespace("textures/gui/inworld_menu_list_background.png");
    private static final int MAX_TOOLTIP_PREVIEW_ITEMS = 8;

    private final ConfigManager manager;
    private final ConfigContainer container;
    private @Nullable ConfigNavigationTarget pendingTarget;
    private final TabManager tabManager = new TabManager(this::addRenderableWidget, this::removeWidget);
    private HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this);

    private TabNavigationBar tabNavigationBar;
    private final List<ConfigTab> tabs = new ArrayList<>();
    private Tab lastTab;
    private Button resetButton;
    private Button revertButton;
    private Button saveButton;
    private Button doneButton;
    private Button collapseToggleButton;
    private EditBox searchBox;
    private SearchSuggestionPopup suggestionPopup;
    private boolean lastShiftHeld = false;
    private boolean tabsDisposed = false;
    private double preservedScrollAmount = 0.0;

    public DefaultConfigScreen(Screen parentScreen, ConfigManager manager) {
        this(parentScreen, manager, manager.mainConfig(), null);
    }

    public DefaultConfigScreen(Screen parentScreen, ConfigManager manager, WidgetRegistry widgetRegistry) {
        this(parentScreen, manager, manager.mainConfig(), widgetRegistry, null);
    }

    public DefaultConfigScreen(Screen parentScreen, ConfigManager manager, ConfigContainer container) {
        this(parentScreen, manager, container, null);
    }

    public DefaultConfigScreen(
            Screen parentScreen,
            ConfigManager manager,
            ConfigContainer container,
            @Nullable ConfigNavigationTarget initialTarget
    ) {
        this(parentScreen, manager, container, DefaultWidgetRegistry.createScreenRegistry(manager.modId()), initialTarget);
    }

    public DefaultConfigScreen(
            Screen parentScreen,
            ConfigManager manager,
            ConfigContainer container,
            WidgetRegistry widgetRegistry,
            @Nullable ConfigNavigationTarget initialTarget
    ) {
        super(Component.translatable("config." + manager.modId() + ".title"), parentScreen, widgetRegistry);
        this.manager = manager;
        this.container = (container != null) ? container : manager.mainConfig();
        this.pendingTarget = initialTarget;
        this.layout.setHeaderHeight(24);
    }

    @Override
    public ConfigManager getConfigManager() {
        return this.manager;
    }

    @Override
    public ConfigContainer getConfigContainer() {
        return this.container;
    }

    public ConfigContainer getContainer() {
        return this.container;
    }

    private void disposeTabs() {
        for (ConfigTab tab : this.tabs) {
            tab.getList().dispose();
        }
        this.tabs.clear();
    }

    @Override
    protected void init() {
        this.disposeTabs();
        this.tabsDisposed = false;
        this.layout = new HeaderAndFooterLayout(this);
        this.layout.setHeaderHeight(24);
        String preservedSearch = this.searchBox != null ? this.searchBox.getValue() : "";
        double scrollToRestore = this.preservedScrollAmount;
        this.preservedScrollAmount = 0.0;
        int previousTabIndex = -1;
        if (this.lastTab instanceof ConfigTab previousConfigTab) {
            Category prevCat = previousConfigTab.getList().getCategory();
            List<Category> cats = this.container.getCategories();
            int idx = 0;
            for (Category c : cats) {
                if (ConfigTab.isAvailable(c)) {
                    if (c.equals(prevCat)) {
                        previousTabIndex = idx;
                        break;
                    }
                    idx++;
                }
            }
        }

        final int preservedTabIndex = previousTabIndex;
        this.getEditSession().runScoped(() -> {
            TabNavigationBar.Builder tabBuilder = TabNavigationBar.builder(this.tabManager, this.width);

            List<Category> availableCategories = new ArrayList<>();
            for (Category category : this.container.getCategories()) {
                if (ConfigTab.isAvailable(category)) {
                    availableCategories.add(category);
                }
            }

            int initialTabIndex = (preservedTabIndex >= 0 && preservedTabIndex < availableCategories.size())
                    ? preservedTabIndex
                    : 0;
            Category requestedCategory = (this.pendingTarget != null) ? this.pendingTarget.category() : null;

            for (int i = 0; i < availableCategories.size(); i++) {
                Category category = availableCategories.get(i);
                if (requestedCategory != null && requestedCategory.equals(category)) {
                    initialTabIndex = i;
                }
                Component tabTitle = ConfigTranslationHelper.translateCategory(category);
                ConfigTab tab = new ConfigTab(this, category, this.manager, tabTitle);
                this.tabs.add(tab);
                tabBuilder.addTabs(tab);
            }

            this.tabNavigationBar = tabBuilder.build();
            this.addRenderableWidget(this.tabNavigationBar);

            LinearLayout footerColumn = LinearLayout.vertical().spacing(6);

            LinearLayout searchRow = LinearLayout.horizontal().spacing(4);
            this.collapseToggleButton = Button.builder(Component.literal("[-]"), button -> this.toggleAllGroups())
                    .width(20)
                    .createNarration(supplier -> {
                        ConfigList list = this.getActiveConfigList();
                        boolean allCollapsed = list != null && list.areAllVisibleGroupsCollapsed();
                        return Component.translatable(
                                "gui.narrate.button",
                                Component.translatable(allCollapsed
                                        ? "config_overhauled.config.groups.expand_all"
                                        : "config_overhauled.config.groups.collapse_all")
                        );
                    })
                    .build();
            searchRow.addChild(this.collapseToggleButton);

            this.searchBox = new EditBox(this.font, 0, 0, 260, 20, Component.translatable("config_overhauled.config.search_by_name"));
            this.searchBox.setHint(Component.translatable("config_overhauled.config.search_by_name").withStyle(ChatFormatting.ITALIC, ChatFormatting.DARK_GRAY));
            if (!preservedSearch.isEmpty()) {
                this.searchBox.setValue(preservedSearch);
            }
            this.searchBox.setResponder(this::onSearchChange);
            searchRow.addChild(this.searchBox);

            this.suggestionPopup = new SearchSuggestionPopup(this.minecraft, this.font, this.searchBox, this::getActiveConfigList);

            Button clearButton = Button.builder(Component.literal("X"), button -> {
                this.searchBox.setValue("");
                this.setFocused(this.searchBox);
                this.searchBox.setFocused(true);
                this.suggestionPopup.onSearchTextChanged();
            }).width(20)
                    .createNarration(supplier -> Component.translatable("gui.narrate.button", Component.translatable("config_overhauled.narration.clear_search")))
                    .build();
            searchRow.addChild(clearButton);

            footerColumn.addChild(searchRow);

            LinearLayout buttonRow = LinearLayout.horizontal().spacing(4);
            this.resetButton = buttonRow.addChild(
                    Button.builder(Component.translatable("config_overhauled.config.reset_short"), button -> this.confirmReset(this.isShiftHeld())).width(74).build()
            );
            this.revertButton = buttonRow.addChild(
                    Button.builder(Component.translatable("config_overhauled.config.revert_short"), button -> this.confirmRevert(this.isShiftHeld())).width(74).build()
            );
            this.saveButton = buttonRow.addChild(
                    Button.builder(Component.translatable("config_overhauled.config.save_short"), button -> this.saveChanges(this.isShiftHeld())).width(74).build()
            );
            this.doneButton = buttonRow.addChild(
                    Button.builder(CommonComponents.GUI_DONE, button -> this.onClose()).width(74).build()
            );

            footerColumn.addChild(buttonRow);

            this.layout.addToFooter(footerColumn);
            this.layout.setFooterHeight(58);
            this.layout.visitWidgets(this::addRenderableWidget);

            Button snowToggle = FestiveSnowOverlay.createToggleButton(this.width, this.height, false);
            if (snowToggle != null) {
                this.addRenderableWidget(snowToggle);
            }

            if (!availableCategories.isEmpty()) {
                this.tabNavigationBar.selectTab(initialTabIndex, false);
            }
            this.lastTab = this.tabManager.getCurrentTab();
            this.repositionElements();

            ConfigList activeList = this.getActiveConfigList();
            if (!preservedSearch.isEmpty() && activeList != null) {
                activeList.filter(preservedSearch);
            }

            if (this.pendingTarget != null && activeList != null) {
                activeList.navigateTo(this.pendingTarget);
                this.pendingTarget = null;
            } else if (scrollToRestore > 0.0 && activeList != null) {
                activeList.setScrollAmount(scrollToRestore);
            }

            this.updateMasterResetButton();
            this.updateCollapseToggleButton();
        });
    }

    @Override
    public void added() {
        super.added();
        if (this.tabsDisposed) {
            this.tabsDisposed = false;
            this.rebuildWidgets();
        }
    }

    @Override
    public void removed() {
        ConfigList activeList = this.getActiveConfigList();
        if (activeList != null) {
            this.preservedScrollAmount = activeList.scrollAmount();
        }
        this.disposeTabs();
        this.tabsDisposed = true;
        super.removed();
    }

    private ConfigList getActiveConfigList() {
        if (this.tabManager.getCurrentTab() instanceof ConfigTab configTab) {
            return configTab.getList();
        }
        return null;
    }

    @Override
    protected void repositionElements() {
        if (this.tabNavigationBar != null) {
            this.tabNavigationBar.updateWidth(this.width);
            this.tabNavigationBar.arrangeElements();
            this.layout.setHeaderHeight(this.tabNavigationBar.getRectangle().bottom());
        }

        this.layout.arrangeElements();

        int tabTop = this.layout.getHeaderHeight();
        int tabHeight = this.layout.getContentHeight();

        ScreenRectangle tabArea = new ScreenRectangle(0, tabTop, this.width, tabHeight);
        this.tabManager.setTabArea(tabArea);
        this.repositionActivePopup();
    }

    private void toggleAllGroups() {
        ConfigList list = this.getActiveConfigList();
        if (list == null || !list.hasVisibleGroups()) {
            return;
        }
        boolean allCollapsed = list.areAllVisibleGroupsCollapsed();
        list.setAllVisibleGroupsCollapsed(!allCollapsed);
        this.updateCollapseToggleButton();
    }

    private void updateCollapseToggleButton() {
        if (this.collapseToggleButton == null) {
            return;
        }
        ConfigList list = this.getActiveConfigList();
        boolean hasGroups = list != null && list.hasVisibleGroups();
        boolean allCollapsed = hasGroups && list.areAllVisibleGroupsCollapsed();
        this.collapseToggleButton.active = hasGroups;
        this.collapseToggleButton.setMessage(Component.literal(allCollapsed ? "[+]" : "[-]"));
    }

    private boolean isShiftHeld() {
        if (this.minecraft == null || this.minecraft.getWindow() == null) {
            return false;
        }
        long window = this.minecraft.getWindow().handle();
        return GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
    }

    private List<Property<?>> getResetTargets(boolean globalMode) {
        return this.getEditSession().callScoped(() -> {
            if (!globalMode) {
                ConfigList activeList = this.getActiveConfigList();
                return activeList != null ? activeList.getMatchingResettableProperties() : List.of();
            }
            boolean isIngame = this.minecraft != null && this.minecraft.player != null;
            List<Property<?>> all = new ArrayList<>();
            for (ConfigTab tab : this.tabs) {
                for (Group rootGroup : tab.getList().getCategory().groups()) {
                    collectResettableProperties(rootGroup, isIngame, all);
                }
            }
            return all;
        });
    }

    private void collectResettableProperties(Group group, boolean isIngame, List<Property<?>> out) {
        for (Property<?> property : group.properties()) {
            if (property.scope() == ConfigScope.LEVEL && !isIngame) {
                continue;
            }
            if (AbstractOptionEntry.determineLockState(this.minecraft, property)) {
                continue;
            }
            if (!Objects.equals(property.get(), getEffectiveDefault(property))) {
                out.add(property);
            }
        }
        for (Group subGroup : group.subGroups()) {
            collectResettableProperties(subGroup, isIngame, out);
        }
    }

    private List<Property<?>> getStagedTargets(boolean globalMode) {
        return this.getEditSession().callScoped(() -> {
            if (!globalMode) {
                ConfigList activeList = this.getActiveConfigList();
                return activeList != null ? activeList.getMatchingStagedProperties() : List.of();
            }
            return new ArrayList<>(this.getEditSession().getStagedSnapshot().keySet());
        });
    }

    private static Object getEffectiveDefault(Property<?> property) {
        return property instanceof DefaultProperty.Bounded<?> bounded
                ? bounded.effectiveDefaultValue()
                : property.defaultValue();
    }

    private void confirmReset(boolean globalMode) {
        this.setFocused(null);
        List<Property<?>> targets = this.getResetTargets(globalMode);
        if (targets.isEmpty()) {
            return;
        }

        Component title = Component.translatable(globalMode
                ? "config_overhauled.popup.confirm_reset_all.title"
                : "config_overhauled.popup.confirm_reset.title");
        Component message = Component.translatable(globalMode
                ? "config_overhauled.popup.confirm_reset_all.message"
                : "config_overhauled.popup.confirm_reset.message", targets.size());
        Component confirmLabel = Component.translatable(globalMode
                ? "config_overhauled.config.reset_all"
                : "config_overhauled.config.reset_short");

        this.openPopup(new ConfirmPopup(
                this,
                this.minecraft,
                title,
                message,
                confirmLabel,
                () -> this.applyReset(globalMode)
        ));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void applyReset(boolean globalMode) {
        if (!globalMode) {
            ConfigList activeList = this.getActiveConfigList();
            if (activeList != null) {
                activeList.resetMatchingEntries();
            }
            this.updateMasterResetButton();
            return;
        }

        List<Property<?>> targets = this.getResetTargets(true);
        if (targets.isEmpty()) {
            return;
        }
        // Reset static-bound anchors before dynamic-bound properties so dependent defaults evaluate cleanly
        List<Property<?>> deferredDynamic = new ArrayList<>();
        this.getEditSession().runScoped(() -> {
            for (Property<?> property : targets) {
                if (property instanceof DefaultProperty.Bounded<?> bounded && bounded.hasDynamicBounds()) {
                    deferredDynamic.add(property);
                } else {
                    this.stageValue((Property) property, getEffectiveDefault(property));
                }
            }
            for (Property<?> property : deferredDynamic) {
                this.stageValue((Property) property, getEffectiveDefault(property));
            }
        });
        this.onSessionChanged();
    }

    private void confirmRevert(boolean globalMode) {
        this.setFocused(null);
        List<Property<?>> targets = this.getStagedTargets(globalMode);
        if (targets.isEmpty()) {
            return;
        }

        if (!globalMode && targets.size() == 1) {
            this.discardEditSession(targets);
            return;
        }

        Component title = Component.translatable(globalMode
                ? "config_overhauled.popup.confirm_revert_all.title"
                : "config_overhauled.popup.confirm_revert.title");
        Component message = Component.translatable(globalMode
                ? "config_overhauled.popup.confirm_revert_all.message"
                : "config_overhauled.popup.confirm_revert.message", targets.size());
        Component confirmLabel = Component.translatable(globalMode
                ? "config_overhauled.config.revert_all"
                : "config_overhauled.config.revert_short");

        this.openPopup(new ConfirmPopup(
                this,
                this.minecraft,
                title,
                message,
                confirmLabel,
                () -> {
                    if (globalMode) {
                        this.discardEditSession();
                    } else {
                        this.discardEditSession(targets);
                    }
                }
        ));
    }

    private void saveChanges(boolean globalMode) {
        // Blur any active EditBox first so in-progress valid input stages before committing
        this.setFocused(null);
        if (globalMode) {
            this.commitEditSession();
        } else {
            List<Property<?>> targets = this.getStagedTargets(false);
            if (!targets.isEmpty()) {
                this.commitEditSession(targets);
            }
        }
    }

    @Override
    public void onClose() {
        this.setFocused(null);
        int pendingCount = this.getEditSession().getPendingChangeCount();
        if (pendingCount > 0) {
            this.openPopup(new UnsavedChangesPopup(
                    this,
                    this.minecraft,
                    pendingCount,
                    () -> {
                        this.discardEditSession();
                        this.closeScreenNow();
                    },
                    () -> {
                        this.commitEditSession();
                        this.closeScreenNow();
                    }
            ));
            return;
        }
        this.closeScreenNow();
    }

    @Override
    protected void onSessionChanged() {
        this.getEditSession().runScoped(() -> {
            for (ConfigTab tab : this.tabs) {
                tab.getList().notifySessionChanged();
            }
            if (this.searchBox != null && !this.searchBox.getValue().isBlank()) {
                ConfigList activeList = this.getActiveConfigList();
                if (activeList != null) {
                    activeList.filter(this.searchBox.getValue());
                }
            }
            this.updateMasterResetButton();
            this.updateCollapseToggleButton();
        });
    }

    @Override
    public void updateMasterResetButton() {
        boolean globalMode = this.isShiftHeld();
        this.lastShiftHeld = globalMode;

        this.getEditSession().runScoped(() -> {
            if (this.resetButton != null) {
                this.resetButton.setMessage(globalMode
                        ? Component.translatable("config_overhauled.config.reset_all").withStyle(ChatFormatting.ITALIC)
                        : Component.translatable("config_overhauled.config.reset_short"));
                this.resetButton.active = !this.getResetTargets(globalMode).isEmpty();
            }

            boolean hasStagedTargets = !this.getStagedTargets(globalMode).isEmpty();
            if (this.revertButton != null) {
                this.revertButton.setMessage(globalMode
                        ? Component.translatable("config_overhauled.config.revert_all").withStyle(ChatFormatting.ITALIC)
                        : Component.translatable("config_overhauled.config.revert_short"));
                this.revertButton.active = hasStagedTargets;
            }
            if (this.saveButton != null) {
                this.saveButton.setMessage(globalMode
                        ? Component.translatable("config_overhauled.config.save_all").withStyle(ChatFormatting.ITALIC)
                        : Component.translatable("config_overhauled.config.save_short"));
                this.saveButton.active = hasStagedTargets;
            }
        });
    }

    private enum FooterActionKind {
        RESET,
        REVERT,
        SAVE
    }

    private List<FormattedCharSequence> buildFooterActionTooltip(FooterActionKind kind, boolean globalMode) {
        return this.getEditSession().callScoped(() -> {
            List<Property<?>> targets = (kind == FooterActionKind.RESET)
                    ? this.getResetTargets(globalMode)
                    : this.getStagedTargets(globalMode);
            List<Property<?>> globalTargets = globalMode
                    ? targets
                    : ((kind == FooterActionKind.RESET) ? this.getResetTargets(true) : this.getStagedTargets(true));

            List<FormattedCharSequence> lines = new ArrayList<>();
            if (targets.isEmpty()) {
                String emptyKey = switch (kind) {
                    case RESET -> globalMode ? "config_overhauled.footer.reset_all.empty" : "config_overhauled.footer.reset.empty";
                    case REVERT -> globalMode ? "config_overhauled.footer.revert_all.empty" : "config_overhauled.footer.revert.empty";
                    case SAVE -> globalMode ? "config_overhauled.footer.save_all.empty" : "config_overhauled.footer.save.empty";
                };
                lines.add(Component.translatable(emptyKey).withStyle(ChatFormatting.GRAY).getVisualOrderText());
            } else {
                String headerKey = switch (kind) {
                    case RESET -> globalMode ? "config_overhauled.footer.reset_all.header" : "config_overhauled.footer.reset.header";
                    case REVERT -> globalMode ? "config_overhauled.footer.revert_all.header" : "config_overhauled.footer.revert.header";
                    case SAVE -> globalMode ? "config_overhauled.footer.save_all.header" : "config_overhauled.footer.save.header";
                };
                lines.add(Component.translatable(headerKey, targets.size()).withStyle(ChatFormatting.WHITE).getVisualOrderText());

                ConfigList activeList = this.getActiveConfigList();
                Category activeCategory = activeList != null ? activeList.getCategory() : null;

                int shown = Math.min(targets.size(), MAX_TOOLTIP_PREVIEW_ITEMS);
                for (int i = 0; i < shown; i++) {
                    Property<?> prop = targets.get(i);
                    String label = ConfigTextResolver.resolvePropertyLabel(prop).getString();
                    Category propCategory = this.resolveDisplayCategory(prop);
                    String prefix = (activeCategory != null && !activeCategory.equals(propCategory))
                            ? "[" + ConfigTranslationHelper.translateCategory(propCategory).getString() + "] "
                            : "";

                    String transition = switch (kind) {
                        case RESET -> formatPreviewValue(prop, prop.get()) + " -> " + formatPreviewValue(prop, getEffectiveDefault(prop));
                        case REVERT -> formatPreviewValue(prop, prop.get()) + " -> " + formatPreviewValue(prop, ConfigEditSession.readCommitted(prop));
                        case SAVE -> formatPreviewValue(prop, ConfigEditSession.readCommitted(prop)) + " -> " + formatPreviewValue(prop, prop.get());
                    };
                    lines.add(Component.literal(" • " + prefix + label + ": ")
                            .withStyle(ChatFormatting.GRAY)
                            .append(Component.literal(transition).withStyle(ChatFormatting.YELLOW))
                            .getVisualOrderText());
                }

                if (targets.size() > shown) {
                    lines.add(Component.translatable("config_overhauled.footer.more_items", targets.size() - shown)
                            .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC)
                            .getVisualOrderText());
                }
            }

            if (globalMode) {
                lines.add(Component.translatable("config_overhauled.footer.shift_active_hint")
                        .withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC)
                        .getVisualOrderText());
            } else if (globalTargets.size() > targets.size()) {
                String hintKey = switch (kind) {
                    case RESET -> "config_overhauled.footer.shift_reset_hint_count";
                    case REVERT -> "config_overhauled.footer.shift_revert_hint_count";
                    case SAVE -> "config_overhauled.footer.shift_save_hint_count";
                };
                lines.add(Component.translatable(hintKey, globalTargets.size())
                        .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)
                        .getVisualOrderText());
            } else {
                lines.add(Component.translatable("config_overhauled.footer.shift_hint")
                        .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC)
                        .getVisualOrderText());
            }

            return lines;
        });
    }

    private Category resolveDisplayCategory(Property<?> property) {
        Property<?> canonical = property.canonicalProperty();
        for (ConfigTab tab : this.tabs) {
            Category tabCategory = tab.getList().getCategory();
            if (containsProperty(tabCategory, canonical)) {
                return tabCategory;
            }
        }
        return canonical.parentGroup().category();
    }

    private static boolean containsProperty(Category category, Property<?> canonical) {
        for (Group group : category.groups()) {
            if (containsProperty(group, canonical)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsProperty(Group group, Property<?> canonical) {
        for (Property<?> p : group.properties()) {
            if (p.canonicalProperty().equals(canonical)) {
                return true;
            }
        }
        for (Group sub : group.subGroups()) {
            if (containsProperty(sub, canonical)) {
                return true;
            }
        }
        return false;
    }

    private static String formatPreviewValue(Property<?> property, Object value) {
        if (value == null) {
            return "null";
        }
        String formatted;
        if (property instanceof DefaultProperty.ARGBColor && value instanceof Integer i) {
            formatted = String.format("#%08X", i);
        } else if (property instanceof DefaultProperty.RGBColor && value instanceof Integer i) {
            formatted = String.format("#%06X", i);
        } else if (value instanceof Enum<?> enumVal) {
            formatted = ConfigTextResolver.resolveEnumValue(property, enumVal).getString();
        } else {
            formatted = String.valueOf(value);
        }
        if (formatted.length() > 20) {
            return formatted.substring(0, 17) + "...";
        }
        return formatted;
    }

    private void onSearchChange(String query) {
        this.getEditSession().runScoped(() -> {
            if (this.tabManager.getCurrentTab() instanceof ConfigTab configTab) {
                configTab.getList().filter(query);
                this.updateMasterResetButton();
                this.updateCollapseToggleButton();
            }
            if (this.suggestionPopup != null) {
                this.suggestionPopup.onSearchTextChanged();
            }
        });
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!this.hasActivePopup() && this.suggestionPopup != null && this.suggestionPopup.keyPressed(event)) {
            this.triggerImmediateNarration(true);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    protected void updateNarrationState(NarrationElementOutput output) {
        super.updateNarrationState(output);
        if (!this.hasActivePopup() && this.suggestionPopup != null) {
            Component suggestionNarration = this.suggestionPopup.getSelectedSuggestionNarration();
            if (suggestionNarration != null) {
                output.nest().add(NarratedElementType.HINT, suggestionNarration);
            }
        }
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (!this.hasActivePopup() && this.suggestionPopup != null && this.suggestionPopup.charTyped(event)) {
            return true;
        }
        return super.charTyped(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!this.hasActivePopup() && this.suggestionPopup != null && this.suggestionPopup.mouseClicked(event)) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!this.hasActivePopup() && this.suggestionPopup != null && this.suggestionPopup.mouseScrolled(mouseX, mouseY, scrollY)) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void extractRenderState(@NotNull GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        if (this.tabManager.getCurrentTab() != this.lastTab) {
            this.lastTab = this.tabManager.getCurrentTab();
            if (this.searchBox != null) {
                this.onSearchChange(this.searchBox.getValue());
            } else {
                this.updateMasterResetButton();
            }
            if (this.suggestionPopup != null) {
                this.suggestionPopup.onTabChanged();
            }
        }

        boolean shiftHeld = this.isShiftHeld();
        if (shiftHeld != this.lastShiftHeld) {
            this.updateMasterResetButton();
        }

        this.updateCollapseToggleButton();

        ConfigList activeList = this.getActiveConfigList();
        if (activeList != null) {
            activeList.updateNavigationAnimation();
        }

        boolean modalOpen = this.hasActivePopup();
        boolean overSuggestion = !modalOpen && this.suggestionPopup != null && this.suggestionPopup.isMouseOver(mouseX, mouseY);
        int bgMouseX = overSuggestion ? -1 : mouseX;
        int bgMouseY = overSuggestion ? -1 : mouseY;

        if (!modalOpen && !overSuggestion) {
            if (this.collapseToggleButton != null
                    && this.collapseToggleButton.active
                    && this.collapseToggleButton.isMouseOver(mouseX, mouseY)) {
                ConfigList list = this.getActiveConfigList();
                boolean allCollapsed = list != null && list.areAllVisibleGroupsCollapsed();
                Component title = Component.translatable(allCollapsed
                        ? "config_overhauled.config.groups.expand_all"
                        : "config_overhauled.config.groups.collapse_all");
                Component hint = Component.translatable("config_overhauled.config.groups.collapse_right_click_hint")
                        .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
                this.setDeferredTooltip(List.of(title.getVisualOrderText(), hint.getVisualOrderText()));
            } else if (isWithinButtonBounds(this.resetButton, mouseX, mouseY)) {
                this.setDeferredTooltip(this.buildFooterActionTooltip(FooterActionKind.RESET, shiftHeld));
            } else if (isWithinButtonBounds(this.revertButton, mouseX, mouseY)) {
                this.setDeferredTooltip(this.buildFooterActionTooltip(FooterActionKind.REVERT, shiftHeld));
            } else if (isWithinButtonBounds(this.saveButton, mouseX, mouseY)) {
                this.setDeferredTooltip(this.buildFooterActionTooltip(FooterActionKind.SAVE, shiftHeld));
            }
        }

        super.extractRenderState(guiGraphics, bgMouseX, bgMouseY, partialTick);

        if (!modalOpen && this.suggestionPopup != null) {
            this.suggestionPopup.extractRenderState(guiGraphics, mouseX, mouseY);
        }
    }

    private static boolean isWithinButtonBounds(@Nullable Button button, int mouseX, int mouseY) {
        return button != null
                && button.visible
                && mouseX >= button.getX() && mouseX < button.getX() + button.getWidth()
                && mouseY >= button.getY() && mouseY < button.getY() + button.getHeight();
    }

    @Override
    protected void extractMenuBackground(GuiGraphicsExtractor guiGraphics) {
        int headerHeight = this.layout.getHeaderHeight();
        boolean inWorld = this.minecraft != null && this.minecraft.level != null;

        // Keep vanilla Create New World tab header background untouched to the left/right of the tabs
        guiGraphics.blit(RenderPipelines.GUI_TEXTURED, TAB_HEADER_BACKGROUND, 0, 0, 0.0F, 0.0F, this.width, headerHeight, 16, 16);

        // Apply the list dark shade strictly inside the selected tab's interior so it matches the darkened list seamlessly
        if (this.tabNavigationBar != null) {
            Identifier listBg = inWorld ? INWORLD_MENU_LIST_BACKGROUND : MENU_LIST_BACKGROUND;
            for (var child : this.tabNavigationBar.children()) {
                if (child instanceof TabButton tabButton && tabButton.isSelected()) {
                    int innerX = tabButton.getX() + 2;
                    int innerY = tabButton.getY() + 2;
                    int innerW = Math.max(0, tabButton.getWidth() - 4);
                    int innerH = Math.max(0, headerHeight - innerY);
                    if (innerW > 0 && innerH > 0) {
                        guiGraphics.blit(RenderPipelines.GUI_TEXTURED, listBg, innerX, innerY, 0.0F, 0.0F, innerW, innerH, 32, 32);
                    }
                    break;
                }
            }
        }

        // Standard vanilla menu background for the list region (darkened by ConfigList) and lighter footer
        this.extractMenuBackground(guiGraphics, 0, headerHeight, this.width, this.height - headerHeight);

        if (this.getActiveConfigList() == null) {
            Identifier footerSeparator = inWorld ? Screen.INWORLD_FOOTER_SEPARATOR : Screen.FOOTER_SEPARATOR;
            guiGraphics.blit(RenderPipelines.GUI_TEXTURED, footerSeparator, 0, this.height - this.layout.getFooterHeight(), 0.0F, 0.0F, this.width, 2, 32, 2);
        }
    }
}