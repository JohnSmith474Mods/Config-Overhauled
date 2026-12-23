package johnsmith.configoverhauled.impl.client.gui.popup;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared modal frame chrome and scrollable colored text viewport used by both
 * {@link ModDropModalOverlay} and {@link johnsmith.configoverhauled.impl.client.gui.screen.QuitReminderScreen}.
 */
public final class ScrollableReportPanel {
    public static final int BACKDROP_COLOR = 0xB0000000;
    public static final int FRAME_BG_COLOR = 0xF5141414;
    public static final int HEADER_BG_COLOR = 0xFF1C1C1C;
    public static final int BORDER_COLOR = 0xFFA0A0A0;
    public static final int DIVIDER_COLOR = 0xFF444444;
    private static final int SCROLLBAR_TRACK = 0x44222222;
    private static final int SCROLLBAR_THUMB = 0xAA9A9A9A;
    public static final int HEADER_HEIGHT = 28;
    public static final int FOOTER_HEIGHT = 32;
    public static final int HORIZONTAL_PADDING = 12;

    public record DisplayLine(FormattedCharSequence text, int color) {}

    private int frameLeft;
    private int frameTop;
    private int frameWidth;
    private int frameHeight;
    private int bodyTop;
    private int bodyHeight;
    private double scrollAmount = 0.0;
    private List<DisplayLine> lines = List.of();

    public void computeBounds(int screenWidth, int screenHeight, int maxW, int maxH) {
        this.frameWidth = Math.min(maxW, screenWidth - 32);
        this.frameHeight = Math.min(maxH, screenHeight - 32);
        this.frameLeft = (screenWidth - this.frameWidth) / 2;
        this.frameTop = (screenHeight - this.frameHeight) / 2;
        this.bodyTop = this.frameTop + HEADER_HEIGHT + 6;
        this.bodyHeight = Math.max(40, this.frameHeight - HEADER_HEIGHT - FOOTER_HEIGHT - 12);
    }

    public int frameLeft() { return frameLeft; }
    public int frameTop() { return frameTop; }
    public int frameWidth() { return frameWidth; }
    public int frameHeight() { return frameHeight; }
    public int footerY() { return frameTop + frameHeight - FOOTER_HEIGHT + 6; }
    public int maxTextWidth() { return Math.max(80, frameWidth - HORIZONTAL_PADDING * 2 - 4); }

    public boolean isInsideFrame(double x, double y) {
        return x >= frameLeft && x <= frameLeft + frameWidth
                && y >= frameTop && y <= frameTop + frameHeight;
    }

    public void setLines(List<DisplayLine> lines, Font font) {
        this.lines = List.copyOf(lines);
        this.clampScroll(font);
    }

    public void scrollBy(double delta, Font font) {
        this.scrollAmount += delta;
        this.clampScroll(font);
    }

    private double getMaxScroll(Font font) {
        int lineH = font.lineHeight + 3;
        return Math.max(0.0, this.lines.size() * lineH - this.bodyHeight);
    }

    private void clampScroll(Font font) {
        this.scrollAmount = Math.clamp(this.scrollAmount, 0.0, this.getMaxScroll(font));
    }

    public void extractFrameChrome(GuiGraphicsExtractor guiGraphics) {
        guiGraphics.fill(frameLeft, frameTop, frameLeft + frameWidth, frameTop + frameHeight, FRAME_BG_COLOR);
        guiGraphics.fill(frameLeft + 1, frameTop + 1, frameLeft + frameWidth - 1, frameTop + HEADER_HEIGHT, HEADER_BG_COLOR);
        guiGraphics.outline(frameLeft, frameTop, frameWidth, frameHeight, BORDER_COLOR);
        guiGraphics.fill(frameLeft + 1, frameTop + HEADER_HEIGHT, frameLeft + frameWidth - 1, frameTop + HEADER_HEIGHT + 1, DIVIDER_COLOR);
        guiGraphics.fill(frameLeft + 1, frameTop + frameHeight - FOOTER_HEIGHT - 1, frameLeft + frameWidth - 1, frameTop + frameHeight - FOOTER_HEIGHT, DIVIDER_COLOR);
    }

    public void extractTitleAndBody(GuiGraphicsExtractor guiGraphics, Font font, Component title, int titleColor) {
        guiGraphics.text(font, title.copy().withStyle(ChatFormatting.BOLD), frameLeft + HORIZONTAL_PADDING, frameTop + 10, titleColor, true);

        int textLeft = frameLeft + HORIZONTAL_PADDING;
        int lineH = font.lineHeight + 3;
        guiGraphics.enableScissor(textLeft, bodyTop, frameLeft + frameWidth - HORIZONTAL_PADDING, bodyTop + bodyHeight);
        int y = bodyTop - (int) scrollAmount;
        for (DisplayLine line : lines) {
            if (y + lineH >= bodyTop && y <= bodyTop + bodyHeight) {
                guiGraphics.text(font, line.text(), textLeft, y, line.color(), false);
            }
            y += lineH;
        }
        guiGraphics.disableScissor();

        double maxScroll = getMaxScroll(font);
        if (maxScroll > 0.0) {
            int trackX = frameLeft + frameWidth - 10;
            guiGraphics.fill(trackX, bodyTop, trackX + 4, bodyTop + bodyHeight, SCROLLBAR_TRACK);
            int totalH = lines.size() * lineH;
            int thumbH = Math.max(14, (int) (bodyHeight * (bodyHeight / (double) totalH)));
            int thumbY = bodyTop + (int) ((bodyHeight - thumbH) * (scrollAmount / maxScroll));
            guiGraphics.fill(trackX, thumbY, trackX + 4, thumbY + thumbH, SCROLLBAR_THUMB);
        }
    }

    public static void appendWrapped(List<DisplayLine> out, Font font, Component text, int maxWidth, int color) {
        for (FormattedCharSequence seq : font.split(text, maxWidth)) {
            out.add(new DisplayLine(seq, color));
        }
    }

    public static void appendBlank(List<DisplayLine> out) {
        out.add(new DisplayLine(FormattedCharSequence.EMPTY, 0xFFE6E6E6));
    }

    public static List<DisplayLine> newList() {
        return new ArrayList<>();
    }
}
