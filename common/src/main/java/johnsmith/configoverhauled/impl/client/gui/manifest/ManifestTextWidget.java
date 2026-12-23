package johnsmith.configoverhauled.impl.client.gui.manifest;

import johnsmith.configoverhauled.impl.platform.Services;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.Collections;
import java.util.function.Consumer;

/**
 * Scrollable, scissor-clipped rich text viewport for rendering parsed {@link ManifestParser.Document}s
 * with word-wrapped clickable deep-link spans, keyboard link navigation, and screen-reader narration.
 */
public final class ManifestTextWidget implements GuiEventListener, NarratableEntry {
    private static final int LINE_SPACING = 2;
    private static final int SCROLLBAR_WIDTH = 4;
    private static final int SCROLLBAR_GAP = 4;

    private static final int DEFAULT_TEXT_COLOR = 0xFFE6E6E6;
    private static final int LINK_COLOR = 0xFF55FFFF;
    private static final int LINK_HOVER_COLOR = 0xFFFFFF55;
    private static final int LINK_DISABLED_COLOR = 0xFF888888;
    private static final int UNRESOLVED_DEV_COLOR = 0xFFFF6666;
    private static final int FOCUS_OUTLINE_COLOR = 0x88FFFFFF;
    private static final int LINK_FOCUS_BG_COLOR = 0x33FFFF55;
    private static final int SCROLLBAR_TRACK_COLOR = 0x44222222;
    private static final int SCROLLBAR_THUMB_COLOR = 0xAA9A9A9A;

    private final Font font;
    private final Consumer<ConfigNavigationTarget> onNavigate;
    private @Nullable Runnable onNarrationChanged;

    private Component regionTitle = Component.empty();
    private ManifestParser.Document document = ManifestParser.Document.EMPTY;
    private String plainText = "";
    private List<WrappedLine> lines = List.of();
    private List<LinkEntry> linkEntries = List.of();
    private int contentHeight = 0;
    private int layoutWidth = -1;

    private int x;
    private int y;
    private int width;
    private int height;
    private double scrollAmount = 0.0;
    private boolean focused = false;
    private int focusedLinkIndex = -1;
    private @Nullable ManifestParser.Span hoveredLinkSpan = null;

    public ManifestTextWidget(Font font, Consumer<ConfigNavigationTarget> onNavigate) {
        this.font = font;
        this.onNavigate = onNavigate;
    }

    public void setOnNarrationChanged(@Nullable Runnable onNarrationChanged) {
        this.onNarrationChanged = onNarrationChanged;
    }

    public void setRegionTitle(Component regionTitle) {
        this.regionTitle = (regionTitle != null) ? regionTitle : Component.empty();
    }

    public void setBounds(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = Math.max(0, width);
        this.height = Math.max(0, height);
        int textWidth = Math.max(10, this.width - SCROLLBAR_WIDTH - SCROLLBAR_GAP);
        if (textWidth != this.layoutWidth) {
            this.rebuildLayout(textWidth);
        }
        this.clampScroll();
    }

    public void setDocument(ManifestParser.Document document) {
        this.document = (document != null) ? document : ManifestParser.Document.EMPTY;
        this.plainText = extractPlainText(this.document);
        this.scrollAmount = 0.0;
        this.focusedLinkIndex = -1;
        this.hoveredLinkSpan = null;
        int textWidth = Math.max(10, this.width - SCROLLBAR_WIDTH - SCROLLBAR_GAP);
        this.rebuildLayout(textWidth);
        this.clampScroll();
    }

    public int measureContentHeight(int availableWidth) {
        int textWidth = Math.max(10, availableWidth - SCROLLBAR_WIDTH - SCROLLBAR_GAP);
        if (textWidth != this.layoutWidth) {
            this.rebuildLayout(textWidth);
        }
        return this.contentHeight;
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return mouseX >= this.x && mouseX < this.x + this.width
                && mouseY >= this.y && mouseY < this.y + this.height;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
        if (!this.isMouseOver(mouseX, mouseY) || this.getMaxScroll() <= 0) {
            return false;
        }
        this.scrollAmount -= scrollY * (this.font.lineHeight + LINE_SPACING) * 2.0;
        this.clampScroll();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return this.mouseScrolled(mouseX, mouseY, scrollY);
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != InputConstants.MOUSE_BUTTON_LEFT || !this.isMouseOver(mouseX, mouseY)) {
            return false;
        }
        RenderedRun hovered = this.findHoveredRun(mouseX, mouseY);
        if (hovered != null && hovered.span.isLink()) {
            boolean isIngame = Minecraft.getInstance().player != null;
            if (hovered.span.target().isAvailable(isIngame)) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                this.onNavigate.accept(hovered.span.target());
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return this.mouseClicked(event.x(), event.y(), event.button());
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!this.focused) {
            return false;
        }
        int key = event.key();
        int lineStep = this.font.lineHeight + LINE_SPACING;

        if (key == InputConstants.KEY_UP) {
            if (this.getMaxScroll() > 0) {
                this.scrollAmount -= lineStep * 2.0;
                this.clampScroll();
                return true;
            }
            return false;
        }
        if (key == InputConstants.KEY_DOWN) {
            if (this.getMaxScroll() > 0) {
                this.scrollAmount += lineStep * 2.0;
                this.clampScroll();
                return true;
            }
            return false;
        }
        if (key == InputConstants.KEY_PAGEUP) {
            if (this.getMaxScroll() > 0) {
                this.scrollAmount -= Math.max(lineStep, this.height - lineStep);
                this.clampScroll();
                return true;
            }
            return false;
        }
        if (key == InputConstants.KEY_PAGEDOWN) {
            if (this.getMaxScroll() > 0) {
                this.scrollAmount += Math.max(lineStep, this.height - lineStep);
                this.clampScroll();
                return true;
            }
            return false;
        }
        if (key == InputConstants.KEY_RIGHT && !this.linkEntries.isEmpty()) {
            this.focusedLinkIndex = (this.focusedLinkIndex + 1) % this.linkEntries.size();
            this.ensureLinkVisible(this.linkEntries.get(this.focusedLinkIndex));
            this.notifyNarrationChanged();
            return true;
        }
        if (key == InputConstants.KEY_LEFT && !this.linkEntries.isEmpty()) {
            this.focusedLinkIndex = (this.focusedLinkIndex <= 0)
                    ? (this.linkEntries.size() - 1)
                    : (this.focusedLinkIndex - 1);
            this.ensureLinkVisible(this.linkEntries.get(this.focusedLinkIndex));
            this.notifyNarrationChanged();
            return true;
        }
        if ((key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER || key == InputConstants.KEY_SPACE)
                && this.focusedLinkIndex >= 0 && this.focusedLinkIndex < this.linkEntries.size()) {
            ManifestParser.Span link = this.linkEntries.get(this.focusedLinkIndex).span();
            boolean isIngame = Minecraft.getInstance().player != null;
            if (link.isLink() && link.target().isAvailable(isIngame)) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                this.onNavigate.accept(link.target());
            }
            return true;
        }
        return false;
    }

    @Override
    public void setFocused(boolean focused) {
        this.focused = focused;
        this.focusedLinkIndex = -1;
    }

    @Override
    public boolean isFocused() {
        return this.focused;
    }

    @Override
    public @Nullable ComponentPath nextFocusPath(@NotNull FocusNavigationEvent event) {
        if (this.focused || this.width <= 0 || this.height <= 0 || this.document.isEmpty()) {
            return null;
        }
        return ComponentPath.leaf(this);
    }

    @Override
    public @NotNull ScreenRectangle getRectangle() {
        return new ScreenRectangle(this.x, this.y, this.width, this.height);
    }

    @Override
    public @NotNull NarrationPriority narrationPriority() {
        if (this.focused) {
            return NarrationPriority.FOCUSED;
        }
        if (this.hoveredLinkSpan != null) {
            return NarrationPriority.HOVERED;
        }
        return NarrationPriority.NONE;
    }

    @Override
    public void updateNarration(@NotNull NarrationElementOutput output) {
        boolean isIngame = Minecraft.getInstance().player != null;
        if (this.focused && this.focusedLinkIndex >= 0 && this.focusedLinkIndex < this.linkEntries.size()) {
            ManifestParser.Span link = this.linkEntries.get(this.focusedLinkIndex).span();
            output.add(NarratedElementType.TITLE, Component.translatable("config_overhauled.narration.manifest_link", link.text()));
            output.add(NarratedElementType.POSITION, Component.translatable(
                    "narrator.position.object_list",
                    this.focusedLinkIndex + 1,
                    this.linkEntries.size()
            ));
            if (link.isLink() && link.target().isAvailable(isIngame)) {
                output.add(NarratedElementType.USAGE, Component.translatable(
                        "config_overhauled.narration.manifest_link_usage",
                        link.target().buildBreadcrumb()
                ));
            } else {
                output.add(NarratedElementType.USAGE, Component.translatable("config_overhauled.landing.in_world_only"));
            }
            return;
        }

        if (this.focused) {
            Component regionNarration = this.regionTitle.getString().isBlank()
                    ? Component.literal(this.plainText)
                    : Component.translatable("config_overhauled.narration.manifest_region", this.regionTitle, this.plainText);
            output.add(NarratedElementType.TITLE, regionNarration);
            if (!this.linkEntries.isEmpty()) {
                output.add(NarratedElementType.USAGE, Component.translatable(
                        "config_overhauled.narration.manifest_region_links_usage",
                        this.linkEntries.size()
                ));
            } else if (this.getMaxScroll() > 0) {
                output.add(NarratedElementType.USAGE, Component.translatable("config_overhauled.narration.manifest_scroll_usage"));
            }
            return;
        }

        if (this.hoveredLinkSpan != null && this.hoveredLinkSpan.isLink()) {
            output.add(NarratedElementType.TITLE, Component.translatable("config_overhauled.narration.manifest_link", this.hoveredLinkSpan.text()));
            ConfigNavigationTarget target = this.hoveredLinkSpan.target();
            if (target.isAvailable(isIngame)) {
                output.add(NarratedElementType.HINT, Component.translatable("config_overhauled.landing.jump_to", target.buildBreadcrumb()));
            } else {
                output.add(NarratedElementType.HINT, Component.translatable("config_overhauled.landing.in_world_only"));
            }
        }
    }

    public @Nullable List<FormattedCharSequence> extractRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        if (this.width <= 0 || this.height <= 0) {
            this.hoveredLinkSpan = null;
            return null;
        }

        boolean isIngame = Minecraft.getInstance().player != null;
        boolean devEnv = Services.PLATFORM.isDevelopmentEnvironment();
        RenderedRun hoveredRun = this.isMouseOver(mouseX, mouseY) ? this.findHoveredRun(mouseX, mouseY) : null;
        this.hoveredLinkSpan = (hoveredRun != null && hoveredRun.span.isLink()) ? hoveredRun.span : null;

        ManifestParser.Span keyboardFocusedLink = (this.focused
                && this.focusedLinkIndex >= 0
                && this.focusedLinkIndex < this.linkEntries.size())
                ? this.linkEntries.get(this.focusedLinkIndex).span()
                : null;

        if (this.focused) {
            guiGraphics.outline(this.x - 2, this.y - 2, this.width + 4, this.height + 4, FOCUS_OUTLINE_COLOR);
        }

        guiGraphics.enableScissor(this.x, this.y, this.x + this.width, this.y + this.height);
        int baseY = this.y - (int) Math.round(this.scrollAmount);
        int lineStep = this.font.lineHeight + LINE_SPACING;

        for (WrappedLine line : this.lines) {
            int lineY = baseY + line.yOffset;
            if (lineY + lineStep < this.y) {
                continue;
            }
            if (lineY > this.y + this.height) {
                break;
            }

            for (RenderedRun run : line.runs) {
                int drawX = this.x + run.xOffset;
                boolean isHovered = hoveredRun != null
                        && (run == hoveredRun || (run.span.isLink() && run.span == hoveredRun.span));
                boolean isKeyboardFocusedLink = keyboardFocusedLink != null && run.span == keyboardFocusedLink;
                int color = (run.span.customColor() != 0) ? run.span.customColor() : DEFAULT_TEXT_COLOR;
                boolean underline = run.span.underlined();
                boolean italic = run.span.italic();

                if (run.span.isLink()) {
                    boolean available = run.span.target().isAvailable(isIngame);
                    if (available) {
                        color = (isHovered || isKeyboardFocusedLink) ? LINK_HOVER_COLOR : LINK_COLOR;
                        underline = true;
                    } else {
                        color = LINK_DISABLED_COLOR;
                        italic = true;
                    }
                    if (isKeyboardFocusedLink) {
                        guiGraphics.fill(drawX - 1, lineY - 1, drawX + run.width + 1, lineY + this.font.lineHeight, LINK_FOCUS_BG_COLOR);
                    }
                } else if (run.span.isUnresolved() && devEnv) {
                    color = UNRESOLVED_DEV_COLOR;
                    underline = true;
                }

                MutableComponent styled = Component.literal(run.text);
                if (run.span.bold()) styled = styled.withStyle(ChatFormatting.BOLD);
                if (italic) styled = styled.withStyle(ChatFormatting.ITALIC);
                if (underline) styled = styled.withStyle(ChatFormatting.UNDERLINE);

                guiGraphics.text(this.font, styled, drawX, lineY, color, true);
            }
        }

        guiGraphics.disableScissor();

        int maxScroll = this.getMaxScroll();
        if (maxScroll > 0) {
            int trackX = this.x + this.width - SCROLLBAR_WIDTH;
            guiGraphics.fill(trackX, this.y, trackX + SCROLLBAR_WIDTH, this.y + this.height, SCROLLBAR_TRACK_COLOR);

            int thumbHeight = Math.max(16, (int) ((double) this.height * this.height / this.contentHeight));
            int thumbRange = Math.max(1, this.height - thumbHeight);
            int thumbY = this.y + (int) Math.round((this.scrollAmount / maxScroll) * thumbRange);
            guiGraphics.fill(trackX, thumbY, trackX + SCROLLBAR_WIDTH, thumbY + thumbHeight, SCROLLBAR_THUMB_COLOR);
        }

        if (hoveredRun != null) {
            if (hoveredRun.span.isLink()) {
                ConfigNavigationTarget target = hoveredRun.span.target();
                if (target.isAvailable(isIngame)) {
                    Component tip = Component.translatable("config_overhauled.landing.jump_to", target.buildBreadcrumb());
                    return this.font.split(tip, 240);
                } else {
                    Component tip = Component.translatable("config_overhauled.landing.in_world_only")
                            .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
                    return this.font.split(tip, 240);
                }
            } else if (hoveredRun.span.isUnresolved() && devEnv) {
                Component tip = Component.literal("Unresolved manifest reference: <" + hoveredRun.span.unresolvedReference() + "/>")
                        .withStyle(ChatFormatting.RED);
                return this.font.split(tip, 240);
            }
        }
        return null;
    }

    private void ensureLinkVisible(LinkEntry entry) {
        int lineStep = this.font.lineHeight + LINE_SPACING;
        int top = entry.firstYOffset();
        int bottom = top + lineStep;
        if (top < this.scrollAmount) {
            this.scrollAmount = top;
        } else if (bottom > this.scrollAmount + this.height) {
            this.scrollAmount = bottom - this.height;
        }
        this.clampScroll();
    }

    private void notifyNarrationChanged() {
        if (this.onNarrationChanged != null) {
            this.onNarrationChanged.run();
        }
    }

    private static String extractPlainText(ManifestParser.Document document) {
        if (document == null || document.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (ManifestParser.Span span : document.spans()) {
            sb.append(span.text());
        }
        return sb.toString().replaceAll("\\s+", " ").trim();
    }

    private int getMaxScroll() {
        return Math.max(0, this.contentHeight - this.height);
    }

    private void clampScroll() {
        this.scrollAmount = Mth.clamp(this.scrollAmount, 0.0, this.getMaxScroll());
    }

    private @Nullable RenderedRun findHoveredRun(double mouseX, double mouseY) {
        double contentX = mouseX - this.x;
        double contentY = mouseY - this.y + this.scrollAmount;
        int lineHeight = this.font.lineHeight;

        for (WrappedLine line : this.lines) {
            if (contentY >= line.yOffset && contentY < line.yOffset + lineHeight) {
                for (RenderedRun run : line.runs) {
                    if (contentX >= run.xOffset && contentX < run.xOffset + run.width) {
                        return run;
                    }
                }
                return null;
            }
        }
        return null;
    }

    private void rebuildLayout(int maxWidth) {
        this.layoutWidth = maxWidth;
        List<WrappedLine> builtLines = new ArrayList<>();
        List<RenderedRun> currentRuns = new ArrayList<>();
        int lineStep = this.font.lineHeight + LINE_SPACING;
        int cursorX = 0;
        int cursorY = 0;

        for (ManifestParser.Span span : this.document.spans()) {
            String[] hardLines = span.text().split("\n", -1);
            for (int h = 0; h < hardLines.length; h++) {
                if (h > 0) {
                    builtLines.add(new WrappedLine(cursorY, List.copyOf(currentRuns)));
                    currentRuns.clear();
                    cursorX = 0;
                    cursorY += lineStep;
                }

                String segment = hardLines[h];
                if (segment.isEmpty()) {
                    continue;
                }

                List<String> tokens = tokenizeWords(segment);
                for (String token : tokens) {
                    int tokenWidth = measureStyledWidth(token, span.bold(), span.italic());
                    if (cursorX > 0 && cursorX + tokenWidth > maxWidth) {
                        builtLines.add(new WrappedLine(cursorY, List.copyOf(currentRuns)));
                        currentRuns.clear();
                        cursorX = 0;
                        cursorY += lineStep;

                        String trimmed = token.stripLeading();
                        if (trimmed.isEmpty()) {
                            continue;
                        }
                        token = trimmed;
                        tokenWidth = measureStyledWidth(token, span.bold(), span.italic());
                    }

                    // If a single token still exceeds maxWidth on an empty line, split by character
                    if (cursorX == 0 && tokenWidth > maxWidth) {
                        String remaining = token;
                        while (!remaining.isEmpty()) {
                            String chunk = fitChunk(remaining, maxWidth, span.bold(), span.italic());
                            int chunkWidth = measureStyledWidth(chunk, span.bold(), span.italic());
                            currentRuns.add(new RenderedRun(chunk, cursorX, chunkWidth, span));
                            remaining = remaining.substring(chunk.length());
                            if (!remaining.isEmpty()) {
                                builtLines.add(new WrappedLine(cursorY, List.copyOf(currentRuns)));
                                currentRuns.clear();
                                cursorX = 0;
                                cursorY += lineStep;
                            } else {
                                cursorX = chunkWidth;
                            }
                        }
                    } else {
                        currentRuns.add(new RenderedRun(token, cursorX, tokenWidth, span));
                        cursorX += tokenWidth;
                    }
                }
            }
        }

        if (!currentRuns.isEmpty() || !builtLines.isEmpty()) {
            builtLines.add(new WrappedLine(cursorY, List.copyOf(currentRuns)));
            cursorY += lineStep;
        }

        List<LinkEntry> links = new ArrayList<>();
        Set<ManifestParser.Span> seenLinks = Collections.newSetFromMap(new IdentityHashMap<>());
        for (WrappedLine line : builtLines) {
            for (RenderedRun run : line.runs) {
                if (run.span.isLink() && seenLinks.add(run.span)) {
                    links.add(new LinkEntry(run.span, line.yOffset));
                }
            }
        }

        this.lines = List.copyOf(builtLines);
        this.linkEntries = List.copyOf(links);
        if (this.focusedLinkIndex >= this.linkEntries.size()) {
            this.focusedLinkIndex = -1;
        }
        this.contentHeight = Math.max(0, cursorY - (builtLines.isEmpty() ? 0 : LINE_SPACING));
    }

    private int measureStyledWidth(String text, boolean bold, boolean italic) {
        if (!bold && !italic) {
            return this.font.width(text);
        }
        MutableComponent comp = Component.literal(text);
        if (bold) comp = comp.withStyle(ChatFormatting.BOLD);
        if (italic) comp = comp.withStyle(ChatFormatting.ITALIC);
        return this.font.width(comp);
    }

    private String fitChunk(String text, int maxWidth, boolean bold, boolean italic) {
        int end = text.length();
        while (end > 1 && measureStyledWidth(text.substring(0, end), bold, italic) > maxWidth) {
            end--;
        }
        return text.substring(0, end);
    }

    private static List<String> tokenizeWords(String text) {
        List<String> tokens = new ArrayList<>();
        int start = 0;
        int len = text.length();
        while (start < len) {
            boolean space = Character.isWhitespace(text.charAt(start));
            int end = start + 1;
            while (end < len && Character.isWhitespace(text.charAt(end)) == space) {
                end++;
            }
            tokens.add(text.substring(start, end));
            start = end;
        }
        return tokens;
    }

    private record WrappedLine(int yOffset, List<RenderedRun> runs) {}

    private record RenderedRun(String text, int xOffset, int width, ManifestParser.Span span) {}

    private record LinkEntry(ManifestParser.Span span, int firstYOffset) {}
}
