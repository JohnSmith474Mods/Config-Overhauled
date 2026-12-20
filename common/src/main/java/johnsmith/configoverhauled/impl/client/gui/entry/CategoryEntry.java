package johnsmith.configoverhauled.impl.client.gui.entry;

import com.google.common.collect.ImmutableList;
import com.mojang.blaze3d.platform.InputConstants;

import johnsmith.configoverhauled.Config;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.client.gui.entry.AbstractConfigEntry;
import johnsmith.configoverhauled.impl.client.gui.ConfigTranslationHelper;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarrationTrigger;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class CategoryEntry extends AbstractConfigEntry {
    private static final int HOVER_BG_COLOR = 0x22FFFFFF;
    private static final int FOCUS_OUTLINE_COLOR = 0x88FFFF55;
    private static final int EXPANDED_LINE_COLOR = 0x88FFFF55;
    public static final int SUBGROUP_DOTTED_LINE_COLOR = 0x88FFFF55;
    private static final long HIGHLIGHT_BLINK_DURATION_MS = 1050L;

    private final Group group;
    private final Minecraft minecraft;
    private final Runnable onToggle;
    private final HeaderToggle headerToggle;
    private final Component groupLabel;
    private final @Nullable Component prefixedGroupLabel;
    private final boolean drawTopDottedLine;
    private boolean drawBottomDottedLine;
    private boolean collapsed;
    private long highlightStartMs = -1L;

    public CategoryEntry(Group group, Minecraft minecraft) {
        this(group, minecraft, false, () -> {}, false);
    }

    public CategoryEntry(Group group, Minecraft minecraft, boolean collapsed, Runnable onToggle) {
        this(group, minecraft, collapsed, onToggle, false);
    }

    public CategoryEntry(Group group, Minecraft minecraft, boolean collapsed, Runnable onToggle, boolean drawTopDottedLine) {
        this.group = group;
        this.minecraft = minecraft;
        this.collapsed = collapsed;
        this.onToggle = onToggle;
        this.drawTopDottedLine = drawTopDottedLine;

        this.groupLabel = ConfigTranslationHelper.translateGroup(this.group)
                .withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD);
        this.prefixedGroupLabel = this.group.parentGroup()
                .map(parent -> ConfigTranslationHelper.translateGroup(parent)
                        .append(Component.literal(": "))
                        .append(ConfigTranslationHelper.translateGroup(this.group))
                        .withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD))
                .orElse(null);
        this.headerToggle = new HeaderToggle();
    }

    public Group getGroup() {
        return this.group;
    }

    public boolean isCollapsed() {
        return this.collapsed;
    }

    public void setCollapsed(boolean collapsed) {
        this.collapsed = collapsed;
    }

    public void setDrawBottomDottedLine(boolean drawBottomDottedLine) {
        this.drawBottomDottedLine = drawBottomDottedLine;
    }

    public void triggerHighlightBlink() {
        this.highlightStartMs = System.currentTimeMillis();
    }

    public static boolean renderHighlightBlink(
            GuiGraphicsExtractor guiGraphics,
            int x,
            int y,
            int width,
            int height,
            long startMs
    ) {
        if (startMs < 0L || width <= 0 || height <= 0) {
            return false;
        }
        long elapsed = System.currentTimeMillis() - startMs;
        if (elapsed < 0L || elapsed >= HIGHLIGHT_BLINK_DURATION_MS) {
            return false;
        }
        double progress = (double) elapsed / (double) HIGHLIGHT_BLINK_DURATION_MS;
        double wave = Math.sin(progress * Math.PI);
        int fillAlpha = Math.max(0, Math.min(255, (int) Math.round(wave * 145.0)));
        int outlineAlpha = Math.max(0, Math.min(255, (int) Math.round(wave * 220.0)));
        if (fillAlpha > 0) {
            guiGraphics.fill(x, y, x + width, y + height, (fillAlpha << 24) | 0xFFFFAA);
        }
        if (outlineAlpha > 0) {
            guiGraphics.outline(x, y, width, height, (outlineAlpha << 24) | 0xFFFFDD);
        }
        return true;
    }

    public static void drawDottedLine(GuiGraphicsExtractor guiGraphicsExtractor, int x, int y, int width, int color) {
        if (width <= 0) {
            return;
        }
        int dashWidth = 2;
        int gapWidth = 2;
        int step = dashWidth + gapWidth;
        int endX = x + width;
        for (int cx = x; cx < endX; cx += step) {
            guiGraphicsExtractor.fill(cx, y, Math.min(cx + dashWidth, endX), y + 1, color);
        }
    }

    public void focusToggleButton() {
        this.setFocused(this.headerToggle);
        this.headerToggle.setFocused(true);
    }

    public boolean isHeaderFocused() {
        return this.headerToggle.isFocused();
    }

    private Component resolveDisplayLabel() {
        if (this.prefixedGroupLabel != null && Boolean.TRUE.equals(Config.PREFIX_SUB_GROUPS.get())) {
            return this.prefixedGroupLabel;
        }
        return this.groupLabel;
    }

    private Component buildIndicator(boolean hoveredOrFocused) {
        ChatFormatting color = hoveredOrFocused ? ChatFormatting.WHITE : ChatFormatting.YELLOW;
        return Component.literal(this.collapsed ? "[+]" : "[-]")
                .withStyle(color, ChatFormatting.BOLD);
    }

    private MutableComponent buildNarration() {
        String stateKey = this.collapsed
                ? "config_overhauled.config.group.collapsed"
                : "config_overhauled.config.group.expanded";
        return Component.translatable(stateKey, this.resolveDisplayLabel());
    }

    private void triggerToggle() {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
        this.onToggle.run();
    }

    @Override
    public void extractContent(@NotNull GuiGraphicsExtractor guiGraphicsExtractor, boolean isHovering) {
        int mouseX = guiGraphicsExtractor.mouseX();
        int mouseY = guiGraphicsExtractor.mouseY();
        int x = this.getX();
        int y = this.getY();
        int width = Math.max(0, this.getWidth() - 10);
        int height = this.getHeight();

        this.headerToggle.updateBounds(x, y, width, height);

        boolean hovered = this.headerToggle.isMouseOver(mouseX, mouseY);
        this.headerToggle.hovered = hovered;
        boolean focused = this.headerToggle.isFocused();

        if (width <= 0 || height <= 0) {
            return;
        }

        if (hovered) {
            guiGraphicsExtractor.fill(x, y, x + width, y + height, HOVER_BG_COLOR);
        }
        if (focused) {
            guiGraphicsExtractor.outline(x, y, width, height, FOCUS_OUTLINE_COLOR);
        }

        Component indicator = this.buildIndicator(hovered || focused);
        int indicatorWidth = this.minecraft.font.width(indicator);
        int indicatorX = x + width - indicatorWidth - 2;
        int textY = y + (height - this.minecraft.font.lineHeight) / 2;

        guiGraphicsExtractor.text(this.minecraft.font, indicator, indicatorX, textY, 0xFFFFFFFF, true);

        int labelMaxX = indicatorX - 6;
        if (labelMaxX > x) {
            MarqueeTextRenderer.extractScrollingText(
                    guiGraphicsExtractor,
                    this.minecraft.font,
                    this.resolveDisplayLabel(),
                    x,
                    y,
                    labelMaxX,
                    y + height,
                    0xFFFFFFFF,
                    false,
                    true
            );
        }

        if (this.drawTopDottedLine) {
            drawDottedLine(guiGraphicsExtractor, x, y, width, SUBGROUP_DOTTED_LINE_COLOR);
        }

        if (!this.collapsed) {
            guiGraphicsExtractor.fill(x, y + height - 1, x + width, y + height, EXPANDED_LINE_COLOR);
        } else if (this.drawBottomDottedLine) {
            drawDottedLine(guiGraphicsExtractor, x, y + height - 1, width, SUBGROUP_DOTTED_LINE_COLOR);
        }

        if (this.highlightStartMs >= 0L
                && !renderHighlightBlink(guiGraphicsExtractor, x, y, width, height, this.highlightStartMs)) {
            this.highlightStartMs = -1L;
        }
    }

    @Override
    public @NotNull List<? extends GuiEventListener> children() {
        return ImmutableList.of(this.headerToggle);
    }

    @Override
    public @NotNull List<? extends NarratableEntry> narratables() {
        return ImmutableList.of(this.headerToggle);
    }

    private final class HeaderToggle implements GuiEventListener, NarratableEntry {
        private int x;
        private int y;
        private int width;
        private int height;
        private boolean focused;
        private boolean hovered;

        private void updateBounds(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }

        @Override
        public boolean isMouseOver(double mouseX, double mouseY) {
            return mouseX >= this.x && mouseX < this.x + this.width
                    && mouseY >= this.y && mouseY < this.y + this.height;
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT && this.isMouseOver(event.x(), event.y())) {
                CategoryEntry.this.triggerToggle();
                return true;
            }
            return false;
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            if (this.focused && (event.key() == InputConstants.KEY_RETURN
                    || event.key() == InputConstants.KEY_NUMPADENTER
                    || event.key() == InputConstants.KEY_SPACE)) {
                CategoryEntry.this.triggerToggle();
                return true;
            }
            return false;
        }

        @Override
        public void setFocused(boolean focused) {
            this.focused = focused;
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
        public @NotNull ScreenRectangle getRectangle() {
            return new ScreenRectangle(this.x, this.y, this.width, this.height);
        }

        @Override
        public @NotNull NarrationPriority narrationPriority(@NotNull NarrationTrigger trigger) {
            return NarrationPriority.of(this.focused, this.hovered, trigger);
        }

        @Override
        public void updateNarration(@NotNull NarrationElementOutput output) {
            output.add(NarratedElementType.TITLE, CategoryEntry.this.buildNarration());
        }
    }
}