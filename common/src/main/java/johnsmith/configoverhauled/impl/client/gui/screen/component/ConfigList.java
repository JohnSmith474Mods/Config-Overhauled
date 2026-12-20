package johnsmith.configoverhauled.impl.client.gui.screen.component;

import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.client.gui.entry.AbstractConfigEntry;
import johnsmith.configoverhauled.api.client.gui.entry.AbstractOptionEntry;
import johnsmith.configoverhauled.api.client.gui.entry.ConfigEntry;
import johnsmith.configoverhauled.api.client.gui.screen.ConfigScreen;
import johnsmith.configoverhauled.api.data.ConfigScope;
import johnsmith.configoverhauled.impl.client.gui.entry.CategoryEntry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import com.mojang.blaze3d.platform.InputConstants;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ConfigList extends ContainerObjectSelectionList<AbstractConfigEntry> {
    private static final long SMOOTH_SCROLL_MIN_DURATION_MS = 280L;
    private static final long SMOOTH_SCROLL_MAX_DURATION_MS = 520L;
    final Category category;
    final ConfigManager manager;
    private final ConfigScreen configScreen;

    private final Set<Group> collapsedGroups = new HashSet<>();
    private final Set<Group> searchCollapsedGroups = new HashSet<>();
    private final List<Group> renderedGroups = new ArrayList<>();
    private final List<Group> allMatchingGroups = new ArrayList<>();
    private final List<ConfigEntry> activeMatchingEntries = new ArrayList<>();

    private String currentQuery = "";
    private ConfigSearchQuery parsedQuery = ConfigSearchQuery.EMPTY;

    private boolean smoothScrolling = false;
    private double smoothScrollStart = 0.0;
    private double smoothScrollTarget = 0.0;
    private long smoothScrollStartMs = -1L;
    private long smoothScrollDurationMs = 0L;
    private @Nullable AbstractConfigEntry pendingHighlightEntry = null;

    public ConfigList(ConfigScreen screen, Minecraft minecraft, Category category, ConfigManager manager) {
        super(minecraft, 0, 0, 0, 20);
        this.category = category;
        this.manager = manager;
        this.configScreen = screen;

        this.rebuildEntries(true, null);
    }

    public Category getCategory() {
        return this.category;
    }

    public ConfigManager getManager() {
        return this.manager;
    }

    public void filter(String query) {
        String normalized = query == null ? "" : query;
        boolean queryChanged = !normalized.equals(this.currentQuery);
        this.currentQuery = normalized;
        this.parsedQuery = ConfigSearchQuery.parse(normalized);

        if (queryChanged) {
            this.searchCollapsedGroups.clear();
        }

        this.rebuildEntries(queryChanged, null);
    }

    public boolean isGroupCollapsed(Group group) {
        if (!this.parsedQuery.isEmpty()) {
            return this.searchCollapsedGroups.contains(group);
        }
        return this.collapsedGroups.contains(group);
    }

    public void toggleGroup(Group group) {
        boolean wasFocused = this.getFocused() instanceof CategoryEntry ce
                && ce.getGroup().equals(group)
                && ce.isHeaderFocused();
        Set<Group> targetSet = this.parsedQuery.isEmpty() ? this.collapsedGroups : this.searchCollapsedGroups;
        if (!targetSet.add(group)) {
            targetSet.remove(group);
        }
        this.rebuildEntries(false, wasFocused ? group : null);
    }

    public boolean hasVisibleGroups() {
        return !this.renderedGroups.isEmpty();
    }

    public boolean areAllVisibleGroupsCollapsed() {
        if (this.renderedGroups.isEmpty()) {
            return false;
        }
        for (Group group : this.renderedGroups) {
            if (!this.isGroupCollapsed(group)) {
                return false;
            }
        }
        return true;
    }

    public void setAllVisibleGroupsCollapsed(boolean collapsed) {
        if (this.allMatchingGroups.isEmpty()) {
            return;
        }
        Set<Group> targetSet = this.parsedQuery.isEmpty() ? this.collapsedGroups : this.searchCollapsedGroups;
        if (collapsed) {
            targetSet.addAll(this.allMatchingGroups);
        } else {
            targetSet.removeAll(this.allMatchingGroups);
        }
        this.rebuildEntries(false, null);
    }

    public int countResettableEntries() {
        return this.configScreen.getEditSession().callScoped(() -> {
            int count = 0;
            for (ConfigEntry entry : this.activeMatchingEntries) {
                if (entry instanceof AbstractOptionEntry<?, ?> optionEntry) {
                    if (optionEntry.canReset()) {
                        count++;
                    }
                } else if (entry.isModified()) {
                    count++;
                }
            }
            return count;
        });
    }

    /**
     * Returns all resettable properties currently matching this tab's active search filter.
     */
    public List<Property<?>> getMatchingResettableProperties() {
        return this.configScreen.getEditSession().callScoped(() -> {
            List<Property<?>> result = new ArrayList<>();
            for (ConfigEntry entry : this.activeMatchingEntries) {
                if (entry instanceof AbstractOptionEntry<?, ?> optionEntry && optionEntry.canReset()) {
                    result.add(optionEntry.getProperty());
                }
            }
            return result;
        });
    }

    /**
     * Returns all properties currently matching this tab's active search filter that have staged draft edits.
     */
    public List<Property<?>> getMatchingStagedProperties() {
        return this.configScreen.getEditSession().callScoped(() -> {
            List<Property<?>> result = new ArrayList<>();
            for (ConfigEntry entry : this.activeMatchingEntries) {
                if (entry instanceof AbstractOptionEntry<?, ?> optionEntry && optionEntry.isStaged()) {
                    result.add(optionEntry.getProperty());
                }
            }
            return result;
        });
    }

    public boolean hasModifiedEntries() {
        return this.countResettableEntries() > 0;
    }

    public void resetMatchingEntries() {
        this.configScreen.getEditSession().runScoped(() -> {
            List<ConfigEntry> deferredDynamic = new ArrayList<>();
            for (ConfigEntry entry : this.activeMatchingEntries) {
                if (entry instanceof AbstractOptionEntry<?, ?> optionEntry
                        && optionEntry.getProperty() instanceof johnsmith.configoverhauled.impl.core.state.DefaultProperty.Bounded<?> bounded
                        && bounded.hasDynamicBounds()) {
                    deferredDynamic.add(entry);
                } else {
                    entry.resetToDefault();
                }
            }
            for (ConfigEntry entry : deferredDynamic) {
                entry.resetToDefault();
            }
        });
    }

    /**
     * Refreshes all active entries in this list after a session commit/discard or external sync.
     */
    public void notifySessionChanged() {
        this.configScreen.getEditSession().runScoped(() -> {
            for (ConfigEntry entry : this.activeMatchingEntries) {
                entry.onSessionChanged();
            }
        });
    }

    /**
     * Releases all property listeners held by entries in this list.
     */
    public void dispose() {
        this.disposeActiveEntries();
        this.clearEntries();
        this.renderedGroups.clear();
        this.allMatchingGroups.clear();
    }

    private void disposeActiveEntries() {
        for (ConfigEntry entry : this.activeMatchingEntries) {
            entry.dispose();
        }
        this.activeMatchingEntries.clear();
    }

    public void navigateTo(johnsmith.configoverhauled.impl.client.gui.manifest.ConfigNavigationTarget target) {
        if (target == null) {
            return;
        }
        if (target.group() == null && target.property() == null) {
            return;
        }

        Group targetGroup;
        if (target.group() != null && this.category.equals(target.group().category())) {
            targetGroup = target.group();
        } else {
            targetGroup = target.property() != null ? target.property().parentGroup() : target.group();
        }
        Group cursor = targetGroup;
        while (cursor != null) {
            this.collapsedGroups.remove(cursor);
            this.searchCollapsedGroups.remove(cursor);
            cursor = cursor.parentGroup().orElse(null);
        }

        if (!this.currentQuery.isEmpty()) {
            this.currentQuery = "";
            this.parsedQuery = ConfigSearchQuery.EMPTY;
            this.searchCollapsedGroups.clear();
        }

        this.rebuildEntries(false, null);

        AbstractConfigEntry match = null;
        for (AbstractConfigEntry entry : this.children()) {
            if (target.property() != null) {
                if (entry instanceof AbstractOptionEntry<?, ?> optionEntry && target.property().equals(optionEntry.getProperty())) {
                    match = optionEntry;
                    break;
                }
            } else if (target.group() != null) {
                if (entry instanceof CategoryEntry categoryEntry && target.group().equals(categoryEntry.getGroup())) {
                    match = categoryEntry;
                    break;
                }
            }
        }

        if (match != null) {
            double startScroll = this.scrollAmount();
            this.centerScrollOn(match);
            double targetScroll = this.scrollAmount();
            double delta = Math.abs(targetScroll - startScroll);

            if (delta > 1.0) {
                this.setScrollAmount(startScroll);
                this.smoothScrolling = true;
                this.smoothScrollStart = startScroll;
                this.smoothScrollTarget = targetScroll;
                this.smoothScrollStartMs = -1L;
                this.smoothScrollDurationMs = Math.round(Math.clamp(
                        240.0 + delta * 1.4,
                        SMOOTH_SCROLL_MIN_DURATION_MS,
                        SMOOTH_SCROLL_MAX_DURATION_MS
                ));
                this.pendingHighlightEntry = match;
            } else {
                this.smoothScrolling = false;
                this.smoothScrollStartMs = -1L;
                this.pendingHighlightEntry = match;
            }
        }
    }

    public void updateNavigationAnimation() {
        if (this.smoothScrolling) {
            long now = System.currentTimeMillis();
            if (this.smoothScrollStartMs < 0L) {
                this.smoothScrollStartMs = now;
            }
            long elapsed = now - this.smoothScrollStartMs;
            if (elapsed >= this.smoothScrollDurationMs || this.smoothScrollDurationMs <= 0L) {
                this.setScrollAmount(this.smoothScrollTarget);
                this.smoothScrolling = false;
                this.smoothScrollStartMs = -1L;
                this.triggerPendingHighlight();
            } else {
                double t = (double) elapsed / (double) this.smoothScrollDurationMs;
                double eased = 1.0 - Math.pow(1.0 - t, 3.0);
                this.setScrollAmount(Mth.lerp(eased, this.smoothScrollStart, this.smoothScrollTarget));
            }
        } else if (this.pendingHighlightEntry != null) {
            this.triggerPendingHighlight();
        }
    }

    private void triggerPendingHighlight() {
        AbstractConfigEntry target = this.pendingHighlightEntry;
        this.pendingHighlightEntry = null;
        if (target instanceof AbstractOptionEntry<?, ?> optionEntry) {
            optionEntry.triggerHighlightBlink();
        } else if (target instanceof CategoryEntry categoryEntry) {
            categoryEntry.triggerHighlightBlink();
        }
    }

    private void cancelSmoothScroll() {
        if (this.smoothScrolling) {
            this.smoothScrolling = false;
            this.smoothScrollStartMs = -1L;
            this.triggerPendingHighlight();
        }
    }

    private void rebuildEntries(boolean resetScroll, Group groupToFocus) {
        this.configScreen.getEditSession().runScoped(() -> {
            this.smoothScrolling = false;
            this.smoothScrollStartMs = -1L;
            this.pendingHighlightEntry = null;
            double previousScroll = this.scrollAmount();
            this.disposeActiveEntries();
            this.clearEntries();
            this.renderedGroups.clear();
            this.allMatchingGroups.clear();

            boolean isIngame = this.minecraft.player != null;
            CategoryEntry[] headerToFocus = new CategoryEntry[1];

            for (Group topLevelGroup : this.category.groups()) {
                GroupRenderNode rootNode = buildRenderNode(topLevelGroup, isIngame);
                if (rootNode == null) continue;

                emitRenderNode(rootNode, true, groupToFocus, headerToFocus);
            }

            if (resetScroll) {
                this.setScrollAmount(0);
            } else {
                this.setScrollAmount(previousScroll);
            }

            if (headerToFocus[0] != null) {
                this.setFocused(headerToFocus[0]);
                headerToFocus[0].focusToggleButton();
            }
        });
    }

    private GroupRenderNode buildRenderNode(Group group, boolean isIngame) {
        List<Property<?>> matchingProperties = new ArrayList<>();
        for (Property<?> property : group.properties()) {
            if (property.scope() == ConfigScope.LEVEL && !isIngame) continue;
            if (this.parsedQuery.matches(group, property)) {
                matchingProperties.add(property);
            }
        }

        List<GroupRenderNode> matchingSubGroups = new ArrayList<>();
        for (Group subGroup : group.subGroups()) {
            GroupRenderNode subNode = buildRenderNode(subGroup, isIngame);
            if (subNode != null) {
                matchingSubGroups.add(subNode);
            }
        }

        if (matchingProperties.isEmpty() && matchingSubGroups.isEmpty()) {
            return null;
        }
        return new GroupRenderNode(group, matchingProperties, matchingSubGroups);
    }

    private AbstractConfigEntry emitRenderNode(
            GroupRenderNode node,
            boolean parentVisible,
            Group groupToFocus,
            CategoryEntry[] headerToFocus
    ) {
        this.allMatchingGroups.add(node.group);
        boolean collapsed = this.isGroupCollapsed(node.group);
        boolean isSubGroup = node.group.depth() > 0;

        AbstractConfigEntry lastVisibleEntry = null;
        if (parentVisible) {
            this.renderedGroups.add(node.group);
            CategoryEntry header = new CategoryEntry(
                    node.group,
                    this.minecraft,
                    collapsed,
                    () -> this.toggleGroup(node.group),
                    isSubGroup
            );
            this.addEntry(header);
            lastVisibleEntry = header;

            if (node.group.equals(groupToFocus)) {
                headerToFocus[0] = header;
            }
        }

        boolean childrenVisible = parentVisible && !collapsed;
        AbstractConfigEntry lastVisibleChild = null;

        for (Property<?> property : node.matchingProperties) {
            ConfigEntry widget = this.configScreen.createEntry(property);
            this.activeMatchingEntries.add(widget);

            if (childrenVisible) {
                AbstractConfigEntry entry = (AbstractConfigEntry) widget;
                this.addEntry(entry);
                lastVisibleChild = entry;
            }
        }

        for (GroupRenderNode subNode : node.matchingSubGroups) {
            AbstractConfigEntry subLastVisible = emitRenderNode(subNode, childrenVisible, groupToFocus, headerToFocus);
            if (subLastVisible != null) {
                lastVisibleChild = subLastVisible;
            }
        }

        if (childrenVisible && isSubGroup && lastVisibleChild != null) {
            markBottomDottedLine(lastVisibleChild);
        }

        return (lastVisibleChild != null) ? lastVisibleChild : lastVisibleEntry;
    }

    private static void markBottomDottedLine(AbstractConfigEntry entry) {
        if (entry instanceof AbstractOptionEntry<?, ?> optionEntry) {
            optionEntry.setDrawBottomDottedLine(true);
        } else if (entry instanceof CategoryEntry categoryEntry) {
            categoryEntry.setDrawBottomDottedLine(true);
        }
    }

    private record GroupRenderNode(
            Group group,
            List<Property<?>> matchingProperties,
            List<GroupRenderNode> matchingSubGroups
    ) {}

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.isMouseOver(event.x(), event.y())) {
            this.cancelSmoothScroll();
        }
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT && this.isMouseOver(event.x(), event.y())) {
            AbstractConfigEntry entry = this.getEntryAtPosition(event.x(), event.y());
            if (entry instanceof CategoryEntry categoryEntry && categoryEntry.mouseClicked(event, doubleClick)) {
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        this.cancelSmoothScroll();
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    protected void extractListSeparators(GuiGraphicsExtractor guiGraphicsExtractor) {
        // TabNavigationBar owns the top separator so the active tab connects seamlessly downward;
        // render only the bottom footer separator matching Key Binds / vanilla selection lists.
        Identifier footerSeparator = this.minecraft.level == null
                ? Screen.FOOTER_SEPARATOR
                : Identifier.withDefaultNamespace("textures/gui/inworld_footer_separator.png");
        guiGraphicsExtractor.blit(
                GuiPipeline.TEXTURED,
                footerSeparator,
                this.getX(),
                this.getBottom(),
                0.0F,
                0.0F,
                this.getWidth(),
                2,
                32,
                2
        );
    }

    @Override
    public void updateSizeAndPosition(int width, int height, int top) {
        this.setSize(width, height);
        this.setY(top);
        this.setScrollAmount(this.scrollAmount());
    }

    @Override
    public int getRowWidth() {
        return 340;
    }

    @Override
    protected int scrollBarX() {
        return Math.min(this.getRight() - 6, super.scrollBarX() - 3);
    }
}