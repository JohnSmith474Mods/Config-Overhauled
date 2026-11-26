package johnsmith.configoverhauled.impl.client.gui.manifest;

import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.ConfigContainer;
import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.impl.client.gui.ConfigTranslationHelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

import org.jetbrains.annotations.Nullable;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Interactive {@code @}-mention context menu for guided manifest construction.
 * Lets developers pick configs, categories, groups, or properties with live filtering
 * and type-filter tabs, then inserts the shortest valid scope-relative tag.
 */
public final class ManifestMentionPopup {
    private static final int MAX_VISIBLE_ROWS = 7;
    private static final int ROW_HEIGHT = 15;
    private static final int TAB_BAR_HEIGHT = 15;
    private static final int PADDING = 4;
    private static final int SCROLLBAR_WIDTH = 3;
    private static final int POPUP_WIDTH = 220;

    private static final int BG_COLOR = 0xF5111318;
    private static final int BORDER_COLOR = 0xFFA8A8A8;
    private static final int DIVIDER_COLOR = 0x55FFFFFF;
    private static final int SELECTED_BG = 0x4455FFFF;
    private static final int HOVER_BG = 0x22FFFFFF;
    private static final int TAB_ACTIVE_BG = 0x4455FFFF;
    private static final int TAB_INACTIVE_BG = 0x22000000;
    private static final int SCROLLBAR_TRACK = 0x44FFFFFF;
    private static final int SCROLLBAR_THUMB = 0xCCFFFFFF;

    public enum FilterKind {
        ALL("All", null),
        CONFIG("Cfg", "config"),
        CATEGORY("Cat", "category"),
        GROUP("Grp", "group"),
        PROPERTY("Prop", "property");

        final String label;
        final @Nullable String tagKind;

        FilterKind(String label, @Nullable String tagKind) {
            this.label = label;
            this.tagKind = tagKind;
        }
    }

    public record Candidate(
            String kind,
            String path,
            String rawTag,
            String displayName,
            String detail,
            String badge,
            int badgeColor,
            int priority
    ) {}

    private final Font font;
    private final List<Candidate> allCandidates = new ArrayList<>();
    private final List<Candidate> filtered = new ArrayList<>();
    private final Consumer<Candidate> onSelect;
    private final List<FilterKind> availableTabs = new ArrayList<>();

    private boolean visible = false;
    private FilterKind activeFilter = FilterKind.ALL;
    private String query = "";
    private int selectedIndex = 0;
    private int scrollOffset = 0;

    private int anchorX;
    private int anchorY;
    private int anchorLineHeight = 11;
    private int popupX;
    private int popupY;
    private int popupW = POPUP_WIDTH;
    private int popupH;

    public ManifestMentionPopup(
            Font font,
            ConfigManager manager,
            @Nullable ConfigContainer contextContainer,
            @Nullable Category contextCategory,
            Consumer<Candidate> onSelect
    ) {
        this.font = font;
        this.onSelect = onSelect;
        this.rebuildCandidates(manager, contextContainer, contextCategory);
    }

    public void rebuildCandidates(
            ConfigManager manager,
            @Nullable ConfigContainer contextContainer,
            @Nullable Category contextCategory
    ) {
        this.allCandidates.clear();
        this.availableTabs.clear();
        this.availableTabs.add(FilterKind.ALL);
        if (manager.hasSubConfigs()) {
            this.availableTabs.add(FilterKind.CONFIG);
        }
        this.availableTabs.add(FilterKind.CATEGORY);
        this.availableTabs.add(FilterKind.GROUP);
        this.availableTabs.add(FilterKind.PROPERTY);

        if (!this.availableTabs.contains(this.activeFilter)) {
            this.activeFilter = FilterKind.ALL;
        }

        // 1. Config containers
        for (ConfigContainer container : manager.getConfigs()) {
            String display = ConfigTranslationHelper.translateContainer(container).getString();
            int prio = (container.equals(contextContainer)) ? 1 : 0;
            this.allCandidates.add(new Candidate(
                    "config",
                    container.id(),
                    "<config:" + container.id() + "/>",
                    display,
                    container.id(),
                    "CFG",
                    0xFFFFCC55,
                    prio
            ));
        }

        // 2. Categories, groups, and properties across all containers (prioritizing current scope)
        for (ConfigContainer container : manager.getConfigs()) {
            boolean sameContainer = contextContainer != null && container.equals(contextContainer);
            boolean isMain = ConfigContainer.MAIN_ID.equals(container.id());
            boolean needContainerPrefix = !sameContainer && !(contextContainer == null && isMain);
            String containerPrefix = needContainerPrefix ? (container.id() + "/") : "";

            for (Category category : container.getCategories()) {
                boolean sameCategory = contextCategory != null && category.equals(contextCategory);
                String catPath = containerPrefix + category.id();
                String catDisplay = ConfigTranslationHelper.translateCategory(category).getString();
                int catPrio = sameCategory ? 0 : (sameContainer ? 1 : 3);

                this.allCandidates.add(new Candidate(
                        "category",
                        catPath,
                        "<category:" + catPath + "/>",
                        catDisplay,
                        catPath,
                        "CAT",
                        0xFF55FFFF,
                        catPrio
                ));

                for (Group group : category.groups()) {
                    addGroupRecursive(group, containerPrefix, category, sameContainer, sameCategory);
                }
            }
        }

        this.allCandidates.sort((a, b) -> {
            int cmp = Integer.compare(a.priority, b.priority);
            if (cmp != 0) return cmp;
            int kindCmp = Integer.compare(kindOrder(a.kind), kindOrder(b.kind));
            if (kindCmp != 0) return kindCmp;
            return a.displayName.compareToIgnoreCase(b.displayName);
        });

        this.applyFilter();
    }

    private void addGroupRecursive(
            Group group,
            String containerPrefix,
            Category category,
            boolean sameContainer,
            boolean sameCategory
    ) {
        String grpPath = sameCategory
                ? group.groupPath()
                : (containerPrefix + category.id() + "." + group.groupPath());
        String grpDisplay = ConfigTranslationHelper.translateGroup(group).getString();
        int grpPrio = sameCategory ? 0 : (sameContainer ? 2 : 4);

        this.allCandidates.add(new Candidate(
                "group",
                grpPath,
                "<group:" + grpPath + "/>",
                grpDisplay,
                grpPath,
                "GRP",
                0xFFFFFF55,
                grpPrio
        ));

        for (Property<?> prop : group.properties()) {
            String propPath = grpPath + "." + prop.resourceName();
            String propDisplay = ConfigTranslationHelper.translateProperty(prop).getString();
            int propPrio = sameCategory ? 1 : (sameContainer ? 2 : 4);

            this.allCandidates.add(new Candidate(
                    "property",
                    propPath,
                    "<property:" + propPath + "/>",
                    propDisplay,
                    propPath,
                    "PROP",
                    0xFF88FF88,
                    propPrio
            ));
        }

        for (Group sub : group.subGroups()) {
            addGroupRecursive(sub, containerPrefix, category, sameContainer, sameCategory);
        }
    }

    private static int kindOrder(String kind) {
        return switch (kind) {
            case "config" -> 0;
            case "category" -> 1;
            case "group" -> 2;
            case "property" -> 3;
            default -> 4;
        };
    }

    public void open(int caretX, int caretY, int lineHeight, String initialQuery) {
        this.anchorX = caretX;
        this.anchorY = caretY;
        this.anchorLineHeight = lineHeight;
        this.query = initialQuery != null ? initialQuery : "";
        this.visible = true;
        this.selectedIndex = 0;
        this.scrollOffset = 0;
        this.applyFilter();
    }

    public void updateAnchorAndQuery(int caretX, int caretY, int lineHeight, String newQuery) {
        this.anchorX = caretX;
        this.anchorY = caretY;
        this.anchorLineHeight = lineHeight;
        String q = newQuery != null ? newQuery : "";
        if (!q.equals(this.query)) {
            this.query = q;
            this.selectedIndex = 0;
            this.scrollOffset = 0;
            this.applyFilter();
        }
    }

    public void close() {
        this.visible = false;
        this.query = "";
    }

    public boolean isVisible() {
        return this.visible;
    }

    public @Nullable Component getSelectedNarration() {
        if (!this.visible) {
            return null;
        }
        Component filterPart = Component.translatable("config_overhauled.narration.mention_filter", this.activeFilter.label);
        if (this.selectedIndex >= 0 && this.selectedIndex < this.filtered.size()) {
            Candidate c = this.filtered.get(this.selectedIndex);
            Component itemPart = Component.translatable("config_overhauled.narration.mention_candidate", c.kind, c.displayName);
            return net.minecraft.network.chat.CommonComponents.joinForNarration(itemPart, filterPart);
        }
        return filterPart;
    }

    public boolean isMouseOver(double mouseX, double mouseY) {
        return this.visible
                && mouseX >= this.popupX && mouseX < this.popupX + this.popupW
                && mouseY >= this.popupY && mouseY < this.popupY + this.popupH;
    }

    private void applyFilter() {
        this.filtered.clear();
        String q = this.query.trim().toLowerCase(Locale.ROOT);
        for (Candidate c : this.allCandidates) {
            if (this.activeFilter.tagKind != null && !this.activeFilter.tagKind.equals(c.kind)) {
                continue;
            }
            if (q.isEmpty()
                    || c.displayName.toLowerCase(Locale.ROOT).contains(q)
                    || c.path.toLowerCase(Locale.ROOT).contains(q)
                    || c.kind.startsWith(q)) {
                this.filtered.add(c);
            }
        }
        if (this.selectedIndex >= this.filtered.size()) {
            this.selectedIndex = Math.max(0, this.filtered.size() - 1);
        }
        int maxScroll = Math.max(0, this.filtered.size() - MAX_VISIBLE_ROWS);
        this.scrollOffset = Mth.clamp(this.scrollOffset, 0, maxScroll);
    }

    public boolean keyPressed(KeyEvent event) {
        if (!this.visible) {
            return false;
        }
        int key = event.key();
        if (key == InputConstants.KEY_ESCAPE) {
            this.close();
            return true;
        }
        if (key == InputConstants.KEY_UP) {
            this.moveSelection(-1);
            return true;
        }
        if (key == InputConstants.KEY_DOWN) {
            this.moveSelection(1);
            return true;
        }
        if (key == InputConstants.KEY_LEFT) {
            this.cycleFilterTab(-1);
            return true;
        }
        if (key == InputConstants.KEY_RIGHT) {
            this.cycleFilterTab(1);
            return true;
        }
        if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER || key == InputConstants.KEY_TAB) {
            if (!this.filtered.isEmpty() && this.selectedIndex >= 0 && this.selectedIndex < this.filtered.size()) {
                Candidate chosen = this.filtered.get(this.selectedIndex);
                this.close();
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                this.onSelect.accept(chosen);
                return true;
            }
            this.close();
            return true;
        }
        return false;
    }

    private void cycleFilterTab(int delta) {
        if (this.availableTabs.size() <= 1) {
            return;
        }
        int currentIdx = this.availableTabs.indexOf(this.activeFilter);
        if (currentIdx < 0) {
            currentIdx = 0;
        }
        int nextIdx = Math.floorMod(currentIdx + delta, this.availableTabs.size());
        this.activeFilter = this.availableTabs.get(nextIdx);
        this.selectedIndex = 0;
        this.scrollOffset = 0;
        this.applyFilter();
    }

    public boolean mouseClicked(MouseButtonEvent event) {
        if (!this.visible || event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        if (!this.isMouseOver(event.x(), event.y())) {
            this.close();
            return false;
        }

        // Check tab bar click
        int tabTop = this.popupY + 1;
        int tabBottom = tabTop + TAB_BAR_HEIGHT;
        if (event.y() >= tabTop && event.y() < tabBottom) {
            int tabCount = this.availableTabs.size();
            int tabW = (this.popupW - 2) / Math.max(1, tabCount);
            int tabIdx = (int) ((event.x() - (this.popupX + 1)) / Math.max(1, tabW));
            if (tabIdx >= 0 && tabIdx < tabCount) {
                this.activeFilter = this.availableTabs.get(tabIdx);
                this.selectedIndex = 0;
                this.scrollOffset = 0;
                this.applyFilter();
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            }
            return true;
        }

        // Check candidate row click
        int listTop = tabBottom + 1;
        int relY = (int) (event.y() - listTop);
        if (relY >= 0) {
            int rowIdx = this.scrollOffset + relY / ROW_HEIGHT;
            if (rowIdx >= 0 && rowIdx < this.filtered.size()) {
                Candidate chosen = this.filtered.get(rowIdx);
                this.close();
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                this.onSelect.accept(chosen);
                return true;
            }
        }
        return true;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
        if (!this.isMouseOver(mouseX, mouseY)) {
            return false;
        }
        int maxScroll = Math.max(0, this.filtered.size() - MAX_VISIBLE_ROWS);
        if (maxScroll > 0) {
            this.scrollOffset = Mth.clamp(this.scrollOffset + (scrollY > 0 ? -1 : 1), 0, maxScroll);
        }
        return true;
    }

    private void moveSelection(int delta) {
        if (this.filtered.isEmpty()) {
            return;
        }
        this.selectedIndex = Math.floorMod(this.selectedIndex + delta, this.filtered.size());
        if (this.selectedIndex < this.scrollOffset) {
            this.scrollOffset = this.selectedIndex;
        } else if (this.selectedIndex >= this.scrollOffset + MAX_VISIBLE_ROWS) {
            this.scrollOffset = this.selectedIndex - MAX_VISIBLE_ROWS + 1;
        }
    }

    public void extractRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, int screenWidth, int screenHeight) {
        if (!this.visible) {
            return;
        }

        int visibleRows = Math.max(1, Math.min(this.filtered.size(), MAX_VISIBLE_ROWS));
        this.popupW = Math.min(POPUP_WIDTH, Math.max(140, screenWidth - 16));
        this.popupH = 1 + TAB_BAR_HEIGHT + 1 + visibleRows * ROW_HEIGHT + 2;

        this.popupX = Mth.clamp(this.anchorX, 6, Math.max(6, screenWidth - this.popupW - 6));
        int belowY = this.anchorY + this.anchorLineHeight + 2;
        if (belowY + this.popupH <= screenHeight - 6) {
            this.popupY = belowY;
        } else {
            this.popupY = Math.max(6, this.anchorY - this.popupH - 2);
        }

        guiGraphics.nextStratum();

        guiGraphics.fill(this.popupX, this.popupY, this.popupX + this.popupW, this.popupY + this.popupH, BG_COLOR);
        guiGraphics.outline(this.popupX, this.popupY, this.popupW, this.popupH, BORDER_COLOR);

        // Render filter tabs
        int tabTop = this.popupY + 1;
        int tabCount = this.availableTabs.size();
        int innerW = this.popupW - 2;
        for (int i = 0; i < tabCount; i++) {
            FilterKind kind = this.availableTabs.get(i);
            int x0 = this.popupX + 1 + (innerW * i) / tabCount;
            int x1 = this.popupX + 1 + (innerW * (i + 1)) / tabCount;
            boolean active = (kind == this.activeFilter);
            boolean hovered = mouseX >= x0 && mouseX < x1 && mouseY >= tabTop && mouseY < tabTop + TAB_BAR_HEIGHT;

            guiGraphics.fill(x0, tabTop, x1, tabTop + TAB_BAR_HEIGHT, active ? TAB_ACTIVE_BG : (hovered ? HOVER_BG : TAB_INACTIVE_BG));
            int labelW = this.font.width(kind.label);
            int labelX = x0 + Math.max(1, (x1 - x0 - labelW) / 2);
            int labelColor = active ? 0xFFFFFFFF : 0xFFBBBBBB;
            guiGraphics.text(this.font, kind.label, labelX, tabTop + 3, labelColor, false);
        }

        int listTop = tabTop + TAB_BAR_HEIGHT + 1;
        guiGraphics.fill(this.popupX + 1, listTop - 1, this.popupX + this.popupW - 1, listTop, DIVIDER_COLOR);

        if (this.filtered.isEmpty()) {
            guiGraphics.text(this.font, "No matching targets", this.popupX + PADDING + 2, listTop + 3, 0xFF888888, false);
            return;
        }

        boolean hasScroll = this.filtered.size() > MAX_VISIBLE_ROWS;
        int contentRight = this.popupX + this.popupW - (hasScroll ? SCROLLBAR_WIDTH + 3 : 2);

        for (int r = 0; r < visibleRows; r++) {
            int idx = this.scrollOffset + r;
            if (idx >= this.filtered.size()) {
                break;
            }
            Candidate cand = this.filtered.get(idx);
            int rowY = listTop + r * ROW_HEIGHT;
            boolean selected = (idx == this.selectedIndex);
            boolean hovered = mouseX >= this.popupX + 1 && mouseX < contentRight
                    && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT;

            if (selected) {
                guiGraphics.fill(this.popupX + 1, rowY, contentRight, rowY + ROW_HEIGHT, SELECTED_BG);
            } else if (hovered) {
                guiGraphics.fill(this.popupX + 1, rowY, contentRight, rowY + ROW_HEIGHT, HOVER_BG);
            }

            int x = this.popupX + PADDING;
            int textY = rowY + (ROW_HEIGHT - this.font.lineHeight) / 2;

            // Badge
            String badgeText = "[" + cand.badge + "]";
            guiGraphics.text(this.font, badgeText, x, textY, cand.badgeColor, false);
            x += this.font.width(badgeText) + 4;

            // Display name + muted path suffix
            int avail = Math.max(10, contentRight - x - 2);
            String name = trim(cand.displayName, avail);
            guiGraphics.text(this.font, name, x, textY, selected ? 0xFFFFFF55 : 0xFFEAEAEA, false);
            int nameW = this.font.width(name);
            int rem = avail - nameW - 5;
            if (rem > 24 && !cand.detail.equalsIgnoreCase(cand.displayName)) {
                String pathTrim = trim(cand.detail, rem);
                guiGraphics.text(this.font, pathTrim, x + nameW + 5, textY, 0xFF888888, false);
            }
        }

        if (hasScroll) {
            int listH = visibleRows * ROW_HEIGHT;
            int trackX = this.popupX + this.popupW - SCROLLBAR_WIDTH - 2;
            guiGraphics.fill(trackX, listTop + 1, trackX + SCROLLBAR_WIDTH, listTop + listH - 1, SCROLLBAR_TRACK);
            int maxScroll = Math.max(1, this.filtered.size() - MAX_VISIBLE_ROWS);
            int thumbH = Math.max(12, (int) ((double) (listH - 2) * visibleRows / this.filtered.size()));
            int thumbY = listTop + 1 + (int) Math.round(((double) this.scrollOffset / maxScroll) * (listH - 2 - thumbH));
            guiGraphics.fill(trackX, thumbY, trackX + SCROLLBAR_WIDTH, thumbY + thumbH, SCROLLBAR_THUMB);
        }
    }

    private String trim(String text, int maxWidth) {
        if (this.font.width(text) <= maxWidth) {
            return text;
        }
        int ellW = this.font.width("...");
        if (maxWidth <= ellW) {
            return "...";
        }
        return this.font.plainSubstrByWidth(text, maxWidth - ellW) + "...";
    }
}
