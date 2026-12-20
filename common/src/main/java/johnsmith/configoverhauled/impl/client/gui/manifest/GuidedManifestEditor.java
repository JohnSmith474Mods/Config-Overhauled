package johnsmith.configoverhauled.impl.client.gui.manifest;

import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.ConfigContainer;
import johnsmith.configoverhauled.api.core.ConfigManager;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarrationTrigger;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Guided WYSIWYG manifest editor that doubles as a live formatted preview.
 * <p>
 * Renders {@code <b>}, {@code <i>}, {@code <u>} styling and resolved inline deep-link tags
 * directly as the developer types, supports {@code @} mention autocomplete via
 * {@link ManifestMentionPopup}, and round-trips losslessly to canonical raw manifest markup.
 */
public final class GuidedManifestEditor implements NarratableEntry {
    private static final int PADDING = 5;
    private static final int LINE_SPACING = 3;
    private static final int SCROLLBAR_WIDTH = 4;
    private static final int SCROLLBAR_GAP = 3;

    private static final int BG_COLOR = 0xCC0D0E12;
    private static final int BORDER_IDLE = 0xFF707070;
    private static final int BORDER_FOCUSED = 0xFFFFFFFF;
    private static final int TEXT_COLOR = 0xFFEAEAEA;
    private static final int PLACEHOLDER_COLOR = 0xFF777777;
    private static final int SELECTION_BG = 0x663388FF;
    private static final int LINK_COLOR = 0xFF55FFFF;
    private static final int LINK_PILL_BG = 0x2655FFFF;
    private static final int UNRESOLVED_COLOR = 0xFFFF6666;
    private static final int UNRESOLVED_PILL_BG = 0x26FF5555;
    private static final int CARET_COLOR = 0xFFFFFFFF;
    private static final int SCROLLBAR_TRACK = 0x44222222;
    private static final int SCROLLBAR_THUMB = 0xAA9A9A9A;

    private sealed interface Token permits CharToken, NewlineToken, TagToken {
        boolean bold();
        boolean italic();
        boolean underline();
    }

    private record CharToken(char ch, boolean bold, boolean italic, boolean underline) implements Token {}

    private record NewlineToken() implements Token {
        @Override public boolean bold() { return false; }
        @Override public boolean italic() { return false; }
        @Override public boolean underline() { return false; }
    }

    private record TagToken(
            String rawTag,
            String kind,
            String path,
            @Nullable String customLabel,
            boolean bold,
            boolean italic,
            boolean underline
    ) implements Token {}

    private record VisualItem(
            int tokenIndex,
            int lineIndex,
            int x,
            int y,
            int width,
            String displayText,
            boolean isTag,
            boolean isUnresolved,
            @Nullable ConfigNavigationTarget target,
            Token token
    ) {}

    private final Font font;
    private final ConfigManager manager;
    private @Nullable ConfigContainer contextContainer;
    private @Nullable Category contextCategory;
    private final Consumer<String> onRawChange;
    private final ManifestMentionPopup mentionPopup;

    private final List<Token> tokens = new ArrayList<>();
    private final List<VisualItem> visualItems = new ArrayList<>();
    private final List<Integer> lineStartToken = new ArrayList<>();
    private final List<Integer> lineEndToken = new ArrayList<>();

    private int x;
    private int y;
    private int width;
    private int height;

    private boolean focused = false;
    private boolean dragging = false;
    private int cursor = 0;
    private int selectionAnchor = 0;
    private double scrollAmount = 0.0;
    private int contentHeight = 0;

    private boolean typingBold = false;
    private boolean typingItalic = false;
    private boolean typingUnderline = false;

    private int mentionStartToken = -1;
    private long lastFocusChangeMs = System.currentTimeMillis();

    public GuidedManifestEditor(
            Font font,
            ConfigManager manager,
            @Nullable ConfigContainer contextContainer,
            @Nullable Category contextCategory,
            Consumer<String> onRawChange
    ) {
        this.font = font;
        this.manager = manager;
        this.contextContainer = contextContainer;
        this.contextCategory = contextCategory;
        this.onRawChange = onRawChange;
        this.mentionPopup = new ManifestMentionPopup(font, manager, contextContainer, contextCategory, this::insertMentionCandidate);
    }

    public void setContext(@Nullable ConfigContainer container, @Nullable Category category) {
        this.contextContainer = container;
        this.contextCategory = category;
        this.mentionPopup.rebuildCandidates(this.manager, container, category);
        this.rebuildVisualLayout();
    }

    public void setBounds(int x, int y, int width, int height) {
        boolean widthChanged = (this.width != width);
        this.x = x;
        this.y = y;
        this.width = Math.max(40, width);
        this.height = Math.max(30, height);
        if (widthChanged) {
            this.rebuildVisualLayout();
        }
        this.clampScroll();
    }

    public void setRawText(String rawText) {
        this.tokens.clear();
        this.parseRawIntoTokens(rawText != null ? rawText : "");
        this.cursor = this.tokens.size();
        this.selectionAnchor = this.cursor;
        this.mentionStartToken = -1;
        this.mentionPopup.close();
        this.scrollAmount = 0.0;
        this.syncTypingStyleFromCursor();
        this.rebuildVisualLayout();
    }

    public String toRawText() {
        StringBuilder out = new StringBuilder();
        boolean curB = false;
        boolean curI = false;
        boolean curU = false;

        for (Token token : this.tokens) {
            if (token instanceof NewlineToken) {
                if (curU) { out.append("</u>"); curU = false; }
                if (curI) { out.append("</i>"); curI = false; }
                if (curB) { out.append("</b>"); curB = false; }
                out.append('\n');
                continue;
            }

            boolean wantB = token.bold();
            boolean wantI = token.italic();
            boolean wantU = token.underline();

            if (curU && !wantU) { out.append("</u>"); curU = false; }
            if (curI && !wantI) { out.append("</i>"); curI = false; }
            if (curB && !wantB) { out.append("</b>"); curB = false; }

            if (!curB && wantB) { out.append("<b>"); curB = true; }
            if (!curI && wantI) { out.append("<i>"); curI = true; }
            if (!curU && wantU) { out.append("<u>"); curU = true; }

            if (token instanceof CharToken ct) {
                out.append(ct.ch());
            } else if (token instanceof TagToken tt) {
                out.append(tt.rawTag());
            }
        }

        if (curU) out.append("</u>");
        if (curI) out.append("</i>");
        if (curB) out.append("</b>");
        return out.toString();
    }

    public boolean isFocused() {
        return this.focused;
    }

    public void setFocused(boolean focused) {
        if (this.focused != focused) {
            this.focused = focused;
            this.lastFocusChangeMs = System.currentTimeMillis();
            if (!focused) {
                this.dragging = false;
                this.mentionPopup.close();
                this.mentionStartToken = -1;
            }
        }
    }

    public boolean isMentionPopupVisible() {
        return this.mentionPopup.isVisible();
    }

    @Override
    public @NotNull NarrationPriority narrationPriority(@NotNull NarrationTrigger trigger) {
        return NarrationPriority.of(this.focused, false, trigger);
    }

    @Override
    public void updateNarration(@NotNull NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, Component.translatable("config_overhauled.narration.guided_editor"));
        Component mentionNarration = this.mentionPopup.getSelectedNarration();
        if (mentionNarration != null) {
            output.add(NarratedElementType.HINT, mentionNarration);
        } else {
            output.add(NarratedElementType.HINT, Component.translatable("config_overhauled.landing.guided_hint"));
        }
    }

    public boolean isBoldActive() { return this.typingBold; }
    public boolean isItalicActive() { return this.typingItalic; }
    public boolean isUnderlineActive() { return this.typingUnderline; }

    public void toggleBold() {
        this.typingBold = !this.typingBold;
        this.applyStyleToSelection(this.typingBold, null, null);
        this.setFocused(true);
    }

    public void toggleItalic() {
        this.typingItalic = !this.typingItalic;
        this.applyStyleToSelection(null, this.typingItalic, null);
        this.setFocused(true);
    }

    public void toggleUnderline() {
        this.typingUnderline = !this.typingUnderline;
        this.applyStyleToSelection(null, null, this.typingUnderline);
        this.setFocused(true);
    }

    public void openMentionAtCursor() {
        this.setFocused(true);
        this.deleteSelectionIfAny();
        this.tokens.add(this.cursor, new CharToken('@', this.typingBold, this.typingItalic, this.typingUnderline));
        this.mentionStartToken = this.cursor;
        this.cursor++;
        this.selectionAnchor = this.cursor;
        this.onDocumentMutated();
        this.updateMentionPopupState();
    }

    private void applyStyleToSelection(@Nullable Boolean b, @Nullable Boolean i, @Nullable Boolean u) {
        if (!this.hasSelection()) {
            return;
        }
        int start = Math.min(this.cursor, this.selectionAnchor);
        int end = Math.max(this.cursor, this.selectionAnchor);
        for (int idx = start; idx < end; idx++) {
            Token t = this.tokens.get(idx);
            if (t instanceof CharToken ct) {
                this.tokens.set(idx, new CharToken(
                        ct.ch(),
                        b != null ? b : ct.bold(),
                        i != null ? i : ct.italic(),
                        u != null ? u : ct.underline()
                ));
            } else if (t instanceof TagToken tt) {
                this.tokens.set(idx, new TagToken(
                        tt.rawTag(), tt.kind(), tt.path(), tt.customLabel(),
                        b != null ? b : tt.bold(),
                        i != null ? i : tt.italic(),
                        u != null ? u : tt.underline()
                ));
            }
        }
        this.onDocumentMutated();
    }

    public boolean isMouseOver(double mouseX, double mouseY) {
        return mouseX >= this.x && mouseX < this.x + this.width
                && mouseY >= this.y && mouseY < this.y + this.height;
    }

    public boolean mouseClicked(MouseButtonEvent event) {
        if (this.mentionPopup.isVisible() && this.mentionPopup.mouseClicked(event)) {
            return true;
        }
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        if (!this.isMouseOver(event.x(), event.y())) {
            this.setFocused(false);
            return false;
        }

        this.setFocused(true);
        this.lastFocusChangeMs = System.currentTimeMillis();
        int clickedPos = this.hitTestTokenIndex(event.x(), event.y());
        boolean shift = event.hasShiftDown();
        this.cursor = clickedPos;
        if (!shift) {
            this.selectionAnchor = clickedPos;
        }
        this.dragging = true;
        this.syncTypingStyleFromCursor();
        this.updateMentionPopupState();
        return true;
    }

    public boolean mouseDragged(MouseButtonEvent event) {
        if (!this.dragging || !this.focused || event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        this.cursor = this.hitTestTokenIndex(event.x(), event.y());
        this.ensureCursorVisible();
        return true;
    }

    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.dragging && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            this.dragging = false;
            return true;
        }
        return false;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
        if (this.mentionPopup.isVisible() && this.mentionPopup.mouseScrolled(mouseX, mouseY, scrollY)) {
            return true;
        }
        if (!this.isMouseOver(mouseX, mouseY) || this.getMaxScroll() <= 0) {
            return false;
        }
        this.scrollAmount -= scrollY * (this.font.lineHeight + LINE_SPACING) * 2.0;
        this.clampScroll();
        return true;
    }

    public boolean keyPressed(KeyEvent event) {
        if (!this.focused) {
            return false;
        }
        if (this.mentionPopup.isVisible() && this.mentionPopup.keyPressed(event)) {
            return true;
        }

        int key = event.key();
        boolean ctrl = event.hasControlDownWithQuirk() || event.hasControlDown();
        boolean shift = event.hasShiftDown();

        this.lastFocusChangeMs = System.currentTimeMillis();

        if (ctrl) {
            if (key == InputConstants.KEY_A) {
                this.selectionAnchor = 0;
                this.cursor = this.tokens.size();
                this.mentionPopup.close();
                this.mentionStartToken = -1;
                return true;
            }
            if (key == InputConstants.KEY_C) {
                if (this.hasSelection()) {
                    Minecraft.getInstance().keyboardHandler.setClipboard(this.extractRawSubrange(
                            Math.min(this.cursor, this.selectionAnchor),
                            Math.max(this.cursor, this.selectionAnchor)
                    ));
                }
                return true;
            }
            if (key == InputConstants.KEY_X) {
                if (this.hasSelection()) {
                    Minecraft.getInstance().keyboardHandler.setClipboard(this.extractRawSubrange(
                            Math.min(this.cursor, this.selectionAnchor),
                            Math.max(this.cursor, this.selectionAnchor)
                    ));
                    this.deleteSelectionIfAny();
                    this.onDocumentMutated();
                }
                return true;
            }
            if (key == InputConstants.KEY_V) {
                String clip = Minecraft.getInstance().keyboardHandler.getClipboard();
                if (clip != null && !clip.isEmpty()) {
                    this.deleteSelectionIfAny();
                    List<Token> pasted = new ArrayList<>();
                    parseRawIntoList(clip, pasted);
                    this.tokens.addAll(this.cursor, pasted);
                    this.cursor += pasted.size();
                    this.selectionAnchor = this.cursor;
                    this.onDocumentMutated();
                    this.updateMentionPopupState();
                }
                return true;
            }
            if (key == InputConstants.KEY_B) {
                this.toggleBold();
                return true;
            }
            if (key == InputConstants.KEY_I) {
                this.toggleItalic();
                return true;
            }
            if (key == InputConstants.KEY_U) {
                this.toggleUnderline();
                return true;
            }
        }

        switch (key) {
            case InputConstants.KEY_BACKSPACE -> {
                if (this.hasSelection()) {
                    this.deleteSelectionIfAny();
                } else if (this.cursor > 0) {
                    this.tokens.remove(this.cursor - 1);
                    this.cursor--;
                    this.selectionAnchor = this.cursor;
                }
                this.onDocumentMutated();
                this.updateMentionPopupState();
                return true;
            }
            case InputConstants.KEY_DELETE -> {
                if (this.hasSelection()) {
                    this.deleteSelectionIfAny();
                } else if (this.cursor < this.tokens.size()) {
                    this.tokens.remove(this.cursor);
                }
                this.onDocumentMutated();
                this.updateMentionPopupState();
                return true;
            }
            case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> {
                this.deleteSelectionIfAny();
                this.tokens.add(this.cursor, new NewlineToken());
                this.cursor++;
                this.selectionAnchor = this.cursor;
                this.mentionStartToken = -1;
                this.mentionPopup.close();
                this.onDocumentMutated();
                return true;
            }
            case InputConstants.KEY_LEFT -> {
                if (!shift && this.hasSelection()) {
                    this.cursor = Math.min(this.cursor, this.selectionAnchor);
                    this.selectionAnchor = this.cursor;
                } else if (this.cursor > 0) {
                    this.cursor--;
                    if (!shift) this.selectionAnchor = this.cursor;
                }
                this.syncTypingStyleFromCursor();
                this.ensureCursorVisible();
                this.updateMentionPopupState();
                return true;
            }
            case InputConstants.KEY_RIGHT -> {
                if (!shift && this.hasSelection()) {
                    this.cursor = Math.max(this.cursor, this.selectionAnchor);
                    this.selectionAnchor = this.cursor;
                } else if (this.cursor < this.tokens.size()) {
                    this.cursor++;
                    if (!shift) this.selectionAnchor = this.cursor;
                }
                this.syncTypingStyleFromCursor();
                this.ensureCursorVisible();
                this.updateMentionPopupState();
                return true;
            }
            case InputConstants.KEY_UP -> {
                this.moveCursorVertically(-1, shift);
                return true;
            }
            case InputConstants.KEY_DOWN -> {
                this.moveCursorVertically(1, shift);
                return true;
            }
            case InputConstants.KEY_HOME -> {
                int line = this.findLineForCursor(this.cursor);
                if (line >= 0 && line < this.lineStartToken.size()) {
                    this.cursor = this.lineStartToken.get(line);
                    if (!shift) this.selectionAnchor = this.cursor;
                }
                this.syncTypingStyleFromCursor();
                this.ensureCursorVisible();
                this.updateMentionPopupState();
                return true;
            }
            case InputConstants.KEY_END -> {
                int line = this.findLineForCursor(this.cursor);
                if (line >= 0 && line < this.lineEndToken.size()) {
                    this.cursor = this.lineEndToken.get(line);
                    if (!shift) this.selectionAnchor = this.cursor;
                }
                this.syncTypingStyleFromCursor();
                this.ensureCursorVisible();
                this.updateMentionPopupState();
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    public boolean charTyped(CharacterEvent event) {
        if (!this.focused) {
            return false;
        }
        int cp = event.codepoint();
        if (cp < 32 || cp == 127) {
            return false;
        }
        char ch = (char) cp;
        this.lastFocusChangeMs = System.currentTimeMillis();
        this.deleteSelectionIfAny();
        this.tokens.add(this.cursor, new CharToken(ch, this.typingBold, this.typingItalic, this.typingUnderline));
        if (ch == '@') {
            this.mentionStartToken = this.cursor;
        }
        this.cursor++;
        this.selectionAnchor = this.cursor;
        this.onDocumentMutated();
        this.updateMentionPopupState();
        return true;
    }

    private void insertMentionCandidate(ManifestMentionPopup.Candidate cand) {
        int replaceStart = (this.mentionStartToken >= 0 && this.mentionStartToken < this.cursor)
                ? this.mentionStartToken
                : this.cursor;
        int replaceEnd = this.cursor;

        if (replaceEnd > replaceStart) {
            this.tokens.subList(replaceStart, replaceEnd).clear();
            this.cursor = replaceStart;
        }

        TagToken tag = new TagToken(
                cand.rawTag(),
                cand.kind(),
                cand.path(),
                null,
                this.typingBold,
                this.typingItalic,
                this.typingUnderline
        );
        this.tokens.add(this.cursor, tag);
        this.cursor++;
        this.selectionAnchor = this.cursor;
        this.mentionStartToken = -1;
        this.onDocumentMutated();
    }

    private void updateMentionPopupState() {
        if (!this.focused || this.mentionStartToken < 0 || this.mentionStartToken >= this.cursor
                || this.mentionStartToken >= this.tokens.size()) {
            this.mentionStartToken = -1;
            this.mentionPopup.close();
            return;
        }

        Token startTok = this.tokens.get(this.mentionStartToken);
        if (!(startTok instanceof CharToken ct) || ct.ch() != '@') {
            this.mentionStartToken = -1;
            this.mentionPopup.close();
            return;
        }

        StringBuilder q = new StringBuilder();
        for (int i = this.mentionStartToken + 1; i < this.cursor; i++) {
            Token t = this.tokens.get(i);
            if (t instanceof CharToken c && !Character.isWhitespace(c.ch())) {
                q.append(c.ch());
            } else {
                this.mentionStartToken = -1;
                this.mentionPopup.close();
                return;
            }
        }

        int[] caretPx = this.computeCaretScreenPosition();
        if (!this.mentionPopup.isVisible()) {
            this.mentionPopup.open(caretPx[0], caretPx[1], this.font.lineHeight, q.toString());
        } else {
            this.mentionPopup.updateAnchorAndQuery(caretPx[0], caretPx[1], this.font.lineHeight, q.toString());
        }
    }

    public @Nullable List<FormattedCharSequence> extractRenderState(
            GuiGraphicsExtractor guiGraphics,
            int mouseX,
            int mouseY,
            int screenWidth,
            int screenHeight
    ) {
        guiGraphics.fill(this.x, this.y, this.x + this.width, this.y + this.height, BG_COLOR);
        guiGraphics.outline(this.x, this.y, this.width, this.height, this.focused ? BORDER_FOCUSED : BORDER_IDLE);

        int innerX = this.x + PADDING;
        int innerY = this.y + PADDING;
        int innerRight = this.x + this.width - PADDING - SCROLLBAR_WIDTH - SCROLLBAR_GAP;
        int innerBottom = this.y + this.height - PADDING;
        int scrollY = (int) Math.round(this.scrollAmount);

        List<FormattedCharSequence> tooltip = null;

        guiGraphics.enableScissor(this.x + 1, this.y + 1, this.x + this.width - 1, this.y + this.height - 1);

        if (this.tokens.isEmpty()) {
            Component placeholder = Component.translatable("config_overhauled.landing.guided_placeholder")
                    .withStyle(ChatFormatting.ITALIC);
            guiGraphics.text(this.font, placeholder, innerX, innerY, PLACEHOLDER_COLOR, false);
        } else {
            int selStart = Math.min(this.cursor, this.selectionAnchor);
            int selEnd = Math.max(this.cursor, this.selectionAnchor);
            int lineH = this.font.lineHeight;

            for (VisualItem item : this.visualItems) {
                int drawX = innerX + item.x;
                int drawY = innerY + item.y - scrollY;
                if (drawY + lineH < this.y || drawY > this.y + this.height) {
                    continue;
                }

                boolean selected = (selStart != selEnd) && item.tokenIndex >= selStart && item.tokenIndex < selEnd;
                if (selected) {
                    guiGraphics.fill(drawX, drawY - 1, drawX + item.width, drawY + lineH + 1, SELECTION_BG);
                }

                if (item.isTag) {
                    int pillBg = item.isUnresolved ? UNRESOLVED_PILL_BG : LINK_PILL_BG;
                    guiGraphics.fill(drawX, drawY - 1, drawX + item.width, drawY + lineH + 1, pillBg);

                    int color = item.isUnresolved ? UNRESOLVED_COLOR : LINK_COLOR;
                    MutableComponent comp = Component.literal(item.displayText).withStyle(ChatFormatting.UNDERLINE);
                    if (item.token.bold()) comp = comp.withStyle(ChatFormatting.BOLD);
                    if (item.token.italic()) comp = comp.withStyle(ChatFormatting.ITALIC);
                    guiGraphics.text(this.font, comp, drawX + 1, drawY, color, true);

                    if (!this.mentionPopup.isVisible()
                            && mouseX >= drawX && mouseX < drawX + item.width
                            && mouseY >= drawY - 1 && mouseY < drawY + lineH + 1
                            && mouseY >= this.y && mouseY < this.y + this.height) {
                        TagToken tt = (TagToken) item.token;
                        if (item.target != null) {
                            List<FormattedCharSequence> lines = new ArrayList<>();
                            lines.addAll(this.font.split(item.target.buildBreadcrumb().copy().withStyle(ChatFormatting.AQUA), 240));
                            lines.addAll(this.font.split(Component.literal(tt.rawTag()).withStyle(ChatFormatting.GRAY), 240));
                            tooltip = lines;
                        } else {
                            tooltip = this.font.split(
                                    Component.literal("Unresolved tag: " + tt.rawTag()).withStyle(ChatFormatting.RED),
                                    240
                            );
                        }
                    }
                } else {
                    MutableComponent comp = Component.literal(item.displayText);
                    if (item.token.bold()) comp = comp.withStyle(ChatFormatting.BOLD);
                    if (item.token.italic()) comp = comp.withStyle(ChatFormatting.ITALIC);
                    if (item.token.underline()) comp = comp.withStyle(ChatFormatting.UNDERLINE);
                    guiGraphics.text(this.font, comp, drawX, drawY, TEXT_COLOR, true);
                }
            }
        }

        // Draw blinking caret
        if (this.focused && ((System.currentTimeMillis() - this.lastFocusChangeMs) / 450L) % 2L == 0L) {
            int[] caretPx = this.computeCaretScreenPosition();
            int cx = caretPx[0];
            int cy = caretPx[1];
            if (cy + this.font.lineHeight >= this.y && cy <= this.y + this.height) {
                guiGraphics.fill(cx, cy - 1, cx + 1, cy + this.font.lineHeight + 1, CARET_COLOR);
            }
        }

        guiGraphics.disableScissor();

        // Scrollbar
        int maxScroll = this.getMaxScroll();
        if (maxScroll > 0) {
            int trackX = innerRight + SCROLLBAR_GAP;
            int trackH = Math.max(1, innerBottom - innerY);
            guiGraphics.fill(trackX, innerY, trackX + SCROLLBAR_WIDTH, innerBottom, SCROLLBAR_TRACK);
            int thumbH = Math.max(14, (int) ((double) trackH * trackH / Math.max(trackH, this.contentHeight)));
            int thumbRange = Math.max(1, trackH - thumbH);
            int thumbY = innerY + (int) Math.round((this.scrollAmount / maxScroll) * thumbRange);
            guiGraphics.fill(trackX, thumbY, trackX + SCROLLBAR_WIDTH, thumbY + thumbH, SCROLLBAR_THUMB);
        }

        if (this.mentionPopup.isVisible()) {
            this.mentionPopup.extractRenderState(guiGraphics, mouseX, mouseY, screenWidth, screenHeight);
        }

        return tooltip;
    }

    private void onDocumentMutated() {
        this.rebuildVisualLayout();
        this.ensureCursorVisible();
        this.onRawChange.accept(this.toRawText());
    }

    private boolean hasSelection() {
        return this.cursor != this.selectionAnchor;
    }

    private void deleteSelectionIfAny() {
        if (!this.hasSelection()) {
            return;
        }
        int start = Math.min(this.cursor, this.selectionAnchor);
        int end = Math.max(this.cursor, this.selectionAnchor);
        this.tokens.subList(start, end).clear();
        this.cursor = start;
        this.selectionAnchor = start;
    }

    private void syncTypingStyleFromCursor() {
        if (this.cursor > 0 && this.cursor <= this.tokens.size()) {
            Token prev = this.tokens.get(this.cursor - 1);
            if (!(prev instanceof NewlineToken)) {
                this.typingBold = prev.bold();
                this.typingItalic = prev.italic();
                this.typingUnderline = prev.underline();
                return;
            }
        }
        if (this.cursor < this.tokens.size()) {
            Token next = this.tokens.get(this.cursor);
            if (!(next instanceof NewlineToken)) {
                this.typingBold = next.bold();
                this.typingItalic = next.italic();
                this.typingUnderline = next.underline();
            }
        }
    }

    private void rebuildVisualLayout() {
        this.visualItems.clear();
        this.lineStartToken.clear();
        this.lineEndToken.clear();

        int maxTextWidth = Math.max(20, this.width - PADDING * 2 - SCROLLBAR_WIDTH - SCROLLBAR_GAP);
        int lineStep = this.font.lineHeight + LINE_SPACING;

        int lineIdx = 0;
        int curX = 0;
        int curY = 0;
        this.lineStartToken.add(0);

        for (int i = 0; i < this.tokens.size(); i++) {
            Token token = this.tokens.get(i);
            if (token instanceof NewlineToken) {
                this.lineEndToken.add(i);
                lineIdx++;
                curX = 0;
                curY += lineStep;
                this.lineStartToken.add(i + 1);
                continue;
            }

            String display;
            int itemW;
            boolean isTag = false;
            boolean isUnresolved = false;
            ConfigNavigationTarget target = null;

            if (token instanceof TagToken tt) {
                isTag = true;
                target = ManifestParser.resolveTarget(tt.kind(), tt.path(), this.manager, this.contextContainer, this.contextCategory);
                if (target != null) {
                    display = (tt.customLabel() != null && !tt.customLabel().isBlank())
                            ? tt.customLabel()
                            : ManifestParser.resolveAutoLabel(tt.kind(), target);
                } else {
                    isUnresolved = true;
                    display = (tt.customLabel() != null && !tt.customLabel().isBlank())
                            ? tt.customLabel()
                            : tt.path();
                }
                itemW = measureStyledWidth(display, tt.bold(), tt.italic()) + 2;
            } else {
                CharToken ct = (CharToken) token;
                display = String.valueOf(ct.ch());
                itemW = measureStyledWidth(display, ct.bold(), ct.italic());
            }

            if (curX > 0 && curX + itemW > maxTextWidth) {
                this.lineEndToken.add(i);
                lineIdx++;
                curX = 0;
                curY += lineStep;
                this.lineStartToken.add(i);
            }

            this.visualItems.add(new VisualItem(i, lineIdx, curX, curY, itemW, display, isTag, isUnresolved, target, token));
            curX += itemW;
        }

        this.lineEndToken.add(this.tokens.size());
        this.contentHeight = (lineIdx + 1) * lineStep;
        this.clampScroll();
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

    private int[] computeCaretScreenPosition() {
        int innerX = this.x + PADDING;
        int innerY = this.y + PADDING;
        int scrollY = (int) Math.round(this.scrollAmount);
        int lineStep = this.font.lineHeight + LINE_SPACING;

        if (this.tokens.isEmpty() || this.cursor == 0) {
            return new int[]{innerX, innerY - scrollY};
        }

        // If cursor is directly on an item at the start of a line, place caret at that item's left edge
        int line = this.findLineForCursor(this.cursor);
        int lineY = innerY + line * lineStep - scrollY;

        if (this.cursor == this.lineStartToken.get(line)) {
            return new int[]{innerX, lineY};
        }

        // Find visual item for cursor - 1
        for (int i = this.visualItems.size() - 1; i >= 0; i--) {
            VisualItem item = this.visualItems.get(i);
            if (item.tokenIndex == this.cursor - 1) {
                return new int[]{innerX + item.x + item.width, innerY + item.y - scrollY};
            }
        }
        return new int[]{innerX, lineY};
    }

    private int findLineForCursor(int pos) {
        for (int l = this.lineStartToken.size() - 1; l >= 0; l--) {
            if (pos >= this.lineStartToken.get(l)) {
                return l;
            }
        }
        return 0;
    }

    private void moveCursorVertically(int deltaLine, boolean shift) {
        int curLine = this.findLineForCursor(this.cursor);
        int targetLine = Math.clamp(curLine + deltaLine, 0, Math.max(0, this.lineStartToken.size() - 1));
        if (targetLine == curLine) {
            return;
        }
        int[] curPx = this.computeCaretScreenPosition();
        int targetRelX = curPx[0] - (this.x + PADDING);

        int bestToken = this.lineStartToken.get(targetLine);
        int bestDist = Math.abs(targetRelX);

        for (VisualItem item : this.visualItems) {
            if (item.lineIndex != targetLine) {
                continue;
            }
            int leftDist = Math.abs(targetRelX - item.x);
            if (leftDist < bestDist) {
                bestDist = leftDist;
                bestToken = item.tokenIndex;
            }
            int rightDist = Math.abs(targetRelX - (item.x + item.width));
            if (rightDist < bestDist) {
                bestDist = rightDist;
                bestToken = item.tokenIndex + 1;
            }
        }

        this.cursor = bestToken;
        if (!shift) {
            this.selectionAnchor = this.cursor;
        }
        this.syncTypingStyleFromCursor();
        this.ensureCursorVisible();
        this.updateMentionPopupState();
    }

    private int hitTestTokenIndex(double mouseX, double mouseY) {
        int innerX = this.x + PADDING;
        int innerY = this.y + PADDING;
        int lineStep = this.font.lineHeight + LINE_SPACING;
        int relX = (int) Math.round(mouseX - innerX);
        int relY = (int) Math.round(mouseY - innerY + this.scrollAmount);

        int targetLine = Math.clamp(relY / Math.max(1, lineStep), 0, Math.max(0, this.lineStartToken.size() - 1));
        int bestToken = this.lineStartToken.get(targetLine);
        int bestDist = Math.abs(relX);

        for (VisualItem item : this.visualItems) {
            if (item.lineIndex != targetLine) {
                continue;
            }
            int leftDist = Math.abs(relX - item.x);
            if (leftDist < bestDist) {
                bestDist = leftDist;
                bestToken = item.tokenIndex;
            }
            int rightDist = Math.abs(relX - (item.x + item.width));
            if (rightDist < bestDist) {
                bestDist = rightDist;
                bestToken = item.tokenIndex + 1;
            }
        }
        return bestToken;
    }

    private int getMaxScroll() {
        int visibleH = Math.max(1, this.height - PADDING * 2);
        return Math.max(0, this.contentHeight - visibleH);
    }

    private void clampScroll() {
        this.scrollAmount = Math.clamp(this.scrollAmount, 0.0, this.getMaxScroll());
    }

    private void ensureCursorVisible() {
        int line = this.findLineForCursor(this.cursor);
        int lineStep = this.font.lineHeight + LINE_SPACING;
        int cursorTop = line * lineStep;
        int cursorBottom = cursorTop + lineStep;
        int visibleH = Math.max(1, this.height - PADDING * 2);

        if (cursorTop < this.scrollAmount) {
            this.scrollAmount = cursorTop;
        } else if (cursorBottom > this.scrollAmount + visibleH) {
            this.scrollAmount = cursorBottom - visibleH;
        }
        this.clampScroll();
    }

    private String extractRawSubrange(int start, int end) {
        GuidedManifestEditor temp = new GuidedManifestEditor(this.font, this.manager, this.contextContainer, this.contextCategory, s -> {});
        temp.tokens.addAll(this.tokens.subList(start, end));
        return temp.toRawText();
    }

    private void parseRawIntoTokens(String raw) {
        parseRawIntoList(raw, this.tokens);
    }

    private static void parseRawIntoList(String rawText, List<Token> out) {
        String normalized = rawText.replace("\r\n", "\n").replace('\r', '\n');
        int boldDepth = 0;
        int italicDepth = 0;
        int underlineDepth = 0;

        int len = normalized.length();
        int i = 0;
        while (i < len) {
            char c = normalized.charAt(i);
            if (c == '\n') {
                out.add(new NewlineToken());
                i++;
                continue;
            }
            if (c == '<') {
                int closeIdx = normalized.indexOf('>', i + 1);
                if (closeIdx > i + 1) {
                    String tagBody = normalized.substring(i + 1, closeIdx).trim();
                    if (tagBody.equalsIgnoreCase("b")) { boldDepth++; i = closeIdx + 1; continue; }
                    if (tagBody.equalsIgnoreCase("/b")) { boldDepth = Math.max(0, boldDepth - 1); i = closeIdx + 1; continue; }
                    if (tagBody.equalsIgnoreCase("i")) { italicDepth++; i = closeIdx + 1; continue; }
                    if (tagBody.equalsIgnoreCase("/i")) { italicDepth = Math.max(0, italicDepth - 1); i = closeIdx + 1; continue; }
                    if (tagBody.equalsIgnoreCase("u")) { underlineDepth++; i = closeIdx + 1; continue; }
                    if (tagBody.equalsIgnoreCase("/u")) { underlineDepth = Math.max(0, underlineDepth - 1); i = closeIdx + 1; continue; }

                    boolean selfClosing = tagBody.endsWith("/");
                    String cleanBody = selfClosing ? tagBody.substring(0, tagBody.length() - 1).trim() : tagBody;
                    int colonIdx = cleanBody.indexOf(':');
                    if (colonIdx > 0) {
                        String kind = cleanBody.substring(0, colonIdx).trim().toLowerCase(Locale.ROOT);
                        String rawPath = cleanBody.substring(colonIdx + 1).trim();
                        if (isReferenceKind(kind)) {
                            String customLabel = null;
                            int nextIndex = closeIdx + 1;
                            if (!selfClosing) {
                                String closing = "</" + kind + ">";
                                int endIdx = indexOfIgnoreCase(normalized, closing, closeIdx + 1);
                                if (endIdx >= 0) {
                                    customLabel = normalized.substring(closeIdx + 1, endIdx);
                                    nextIndex = endIdx + closing.length();
                                } else {
                                    selfClosing = true;
                                }
                            }
                            String rawTag = normalized.substring(i, nextIndex);
                            out.add(new TagToken(
                                    rawTag,
                                    kind,
                                    rawPath,
                                    customLabel,
                                    boldDepth > 0,
                                    italicDepth > 0,
                                    underlineDepth > 0
                            ));
                            i = nextIndex;
                            continue;
                        }
                    }
                }
            }
            out.add(new CharToken(c, boldDepth > 0, italicDepth > 0, underlineDepth > 0));
            i++;
        }
    }

    private static boolean isReferenceKind(String kind) {
        return kind.equals("config") || kind.equals("category") || kind.equals("group") || kind.equals("property");
    }

    private static int indexOfIgnoreCase(String haystack, String needle, int fromIndex) {
        int max = haystack.length() - needle.length();
        for (int i = fromIndex; i <= max; i++) {
            if (haystack.regionMatches(true, i, needle, 0, needle.length())) {
                return i;
            }
        }
        return -1;
    }
}
