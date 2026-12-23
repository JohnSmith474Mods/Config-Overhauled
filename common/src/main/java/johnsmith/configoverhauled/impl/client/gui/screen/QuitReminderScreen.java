package johnsmith.configoverhauled.impl.client.gui.screen;

import johnsmith.configoverhauled.Constants;
import johnsmith.configoverhauled.impl.client.gui.popup.ScrollableReportPanel;
import johnsmith.configoverhauled.impl.client.mods.ModsScreenCoordinator;
import johnsmith.configoverhauled.impl.client.mods.drop.DropFinding;
import johnsmith.configoverhauled.impl.client.mods.drop.SessionDropLog;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Reminder modal shown when clicking {@code Quit Game} on {@code TitleScreen} while unresolved
 * mod-drop alerts matching {@code Config.DROP_REMINDER_LEVEL} exist in {@link SessionDropLog}.
 */
public final class QuitReminderScreen extends Screen {
    private final Screen parent;
    private final ScrollableReportPanel panel = new ScrollableReportPanel();

    public QuitReminderScreen(Screen parent) {
        super(Component.translatable("config_overhauled.mods.drop.quit.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.panel.computeBounds(this.width, this.height, Constants.Gui.MODAL_MAX_WIDTH, Constants.Gui.MODAL_MAX_HEIGHT);
        this.rebuildLines();

        int footerY = this.panel.footerY();
        int btnGap = 6;
        int frameW = this.panel.frameWidth();
        int btnW = Math.min(118, (frameW - 24 - btnGap * 2) / 3);
        int startX = this.panel.frameLeft() + (frameW - (btnW * 3 + btnGap * 2)) / 2;

        this.addRenderableWidget(Button.builder(Component.translatable("config_overhauled.mods.open_mods_folder"), b -> ModsScreenCoordinator.openModsFolder())
                .bounds(startX, footerY, btnW, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("config_overhauled.mods.drop.quit.quit_anyway"), b -> {
            SessionDropLog.acknowledgeQuitReminder();
            Minecraft.getInstance().stop();
        }).bounds(startX + btnW + btnGap, footerY, btnW, 20).build());
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> this.onClose())
                .bounds(startX + (btnW + btnGap) * 2, footerY, btnW, 20).build());
    }

    private void rebuildLines() {
        List<ScrollableReportPanel.DisplayLine> out = ScrollableReportPanel.newList();
        int maxTextW = this.panel.maxTextWidth();

        ScrollableReportPanel.appendWrapped(out, this.font, Component.translatable("config_overhauled.mods.drop.quit.subtitle"), maxTextW, Constants.Gui.COLOR_TEXT_BODY);
        ScrollableReportPanel.appendBlank(out);

        for (SessionDropLog.Entry entry : SessionDropLog.entries()) {
            for (DropFinding finding : entry.findings()) {
                Component prefixed = Component.literal(finding.severity().prefix).append(finding.message());
                ScrollableReportPanel.appendWrapped(out, this.font, prefixed, maxTextW, finding.severity().color);
            }
        }
        this.panel.setLines(out, this.font);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().gui.setScreen(this.parent);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        this.panel.scrollBy(-scrollY * Constants.Gui.SCROLL_STEP_PX, this.font);
        return true;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(guiGraphics, mouseX, mouseY, partialTick);
        this.panel.extractFrameChrome(guiGraphics);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);
        this.panel.extractTitleAndBody(guiGraphics, this.font, this.title, Constants.Gui.COLOR_STATUS_WARNING);
    }
}
