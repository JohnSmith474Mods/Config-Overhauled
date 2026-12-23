package johnsmith.configoverhauled.impl.client.gui.popup;

import johnsmith.configoverhauled.Constants;
import johnsmith.configoverhauled.impl.client.mods.ModsScreenCoordinator;
import johnsmith.configoverhauled.impl.client.mods.drop.DropFinding;
import johnsmith.configoverhauled.impl.client.mods.drop.DropValidationReport;
import johnsmith.configoverhauled.impl.client.mods.drop.SessionDropLog;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import org.jetbrains.annotations.Nullable;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * True modal popup overlay rendered on a dedicated stratum above {@code ConfigOverhauledModsScreen},
 * sharing {@link ScrollableReportPanel} chrome with {@code QuitReminderScreen}.
 */
public final class ModDropModalOverlay {

    private enum Mode {
        CONFIRM_DROP,
        SESSION_HISTORY
    }

    private final Mode mode;
    private final Font font;
    private final Component title;
    private final @Nullable DropValidationReport confirmReport;
    private final @Nullable Consumer<Boolean> onConfirmResult;
    private final Runnable onDismiss;

    private final ScrollableReportPanel panel = new ScrollableReportPanel();
    private final List<Button> buttons = new ArrayList<>();
    private int focusedBtnIdx = 0;
    private String narrationSummary = "";

    private ModDropModalOverlay(
            Mode mode,
            Font font,
            Component title,
            @Nullable DropValidationReport confirmReport,
            @Nullable Consumer<Boolean> onConfirmResult,
            Runnable onDismiss
    ) {
        this.mode = mode;
        this.font = font;
        this.title = title;
        this.confirmReport = confirmReport;
        this.onConfirmResult = onConfirmResult;
        this.onDismiss = onDismiss;
    }

    public static ModDropModalOverlay forDropConfirmation(
            Font font,
            DropValidationReport report,
            Consumer<Boolean> onResult,
            Runnable onDismiss
    ) {
        return new ModDropModalOverlay(
                Mode.CONFIRM_DROP,
                font,
                Component.translatable("config_overhauled.mods.drop.title"),
                report,
                onResult,
                onDismiss
        );
    }

    public static ModDropModalOverlay forSessionHistory(Font font, Runnable onDismiss) {
        return new ModDropModalOverlay(
                Mode.SESSION_HISTORY,
                font,
                Component.translatable("config_overhauled.mods.drop.history.title"),
                null,
                null,
                onDismiss
        );
    }

    public void layout(int screenWidth, int screenHeight) {
        this.buttons.clear();
        this.panel.computeBounds(screenWidth, screenHeight, Constants.Gui.MODAL_MAX_WIDTH, Constants.Gui.MODAL_MAX_HEIGHT);
        this.rebuildLines();

        int footerY = this.panel.footerY();
        int btnGap = 6;
        int frameW = this.panel.frameWidth();
        int frameLeft = this.panel.frameLeft();

        if (this.mode == Mode.CONFIRM_DROP && this.confirmReport != null) {
            Component confirmLabel = Component.translatable(this.confirmReport.hasExistingInstalledMod()
                    ? "config_overhauled.mods.drop.action.add_alongside"
                    : "config_overhauled.mods.drop.action.add");

            if (this.confirmReport.hasExistingInstalledMod()) {
                int btnW = Math.min(118, (frameW - 24 - btnGap * 2) / 3);
                int startX = frameLeft + (frameW - (btnW * 3 + btnGap * 2)) / 2;

                this.buttons.add(Button.builder(confirmLabel, b -> this.finishConfirm(true))
                        .bounds(startX, footerY, btnW, 20).build());
                this.buttons.add(Button.builder(Component.translatable("config_overhauled.mods.open_mods_folder"), b -> ModsScreenCoordinator.openModsFolder())
                        .bounds(startX + btnW + btnGap, footerY, btnW, 20).build());
                this.buttons.add(Button.builder(CommonComponents.GUI_CANCEL, b -> this.finishConfirm(false))
                        .bounds(startX + (btnW + btnGap) * 2, footerY, btnW, 20).build());
            } else {
                int btnW = Math.min(130, (frameW - 24 - btnGap) / 2);
                int startX = frameLeft + (frameW - (btnW * 2 + btnGap)) / 2;

                this.buttons.add(Button.builder(confirmLabel, b -> this.finishConfirm(true))
                        .bounds(startX, footerY, btnW, 20).build());
                this.buttons.add(Button.builder(CommonComponents.GUI_CANCEL, b -> this.finishConfirm(false))
                        .bounds(startX + btnW + btnGap, footerY, btnW, 20).build());
            }
        } else {
            int btnW = Math.min(130, (frameW - 24 - btnGap) / 2);
            int startX = frameLeft + (frameW - (btnW * 2 + btnGap)) / 2;

            this.buttons.add(Button.builder(Component.translatable("config_overhauled.mods.open_mods_folder"), b -> ModsScreenCoordinator.openModsFolder())
                    .bounds(startX, footerY, btnW, 20).build());
            this.buttons.add(Button.builder(CommonComponents.GUI_DONE, b -> this.onDismiss.run())
                    .bounds(startX + btnW + btnGap, footerY, btnW, 20).build());
        }

        this.focusedBtnIdx = Math.min(this.focusedBtnIdx, Math.max(0, this.buttons.size() - 1));
        this.syncButtonFocus();
    }

    private void rebuildLines() {
        List<ScrollableReportPanel.DisplayLine> out = ScrollableReportPanel.newList();
        StringBuilder narr = new StringBuilder(this.title.getString()).append(". ");
        int maxTextW = this.panel.maxTextWidth();

        if (this.mode == Mode.CONFIRM_DROP && this.confirmReport != null) {
            Component summary = Component.translatable("config_overhauled.mods.drop.confirm", this.confirmReport.manifests().size());
            narr.append(summary.getString()).append(' ');
            ScrollableReportPanel.appendWrapped(out, this.font, summary, maxTextW, Constants.Gui.COLOR_TEXT_BODY);

            if (!this.confirmReport.findings().isEmpty()) {
                ScrollableReportPanel.appendBlank(out);
                for (DropFinding finding : this.confirmReport.findings()) {
                    Component prefixed = Component.literal(finding.severity().prefix).append(finding.message());
                    narr.append(prefixed.getString()).append(' ');
                    ScrollableReportPanel.appendWrapped(out, this.font, prefixed, maxTextW, finding.severity().color);
                }
            }
            if (this.confirmReport.hasExistingInstalledMod()) {
                ScrollableReportPanel.appendBlank(out);
                Component lockHint = Component.translatable("config_overhauled.mods.drop.rule.existing_lock_hint")
                        .withStyle(ChatFormatting.ITALIC);
                narr.append(lockHint.getString());
                ScrollableReportPanel.appendWrapped(out, this.font, lockHint, maxTextW, Constants.Gui.COLOR_TEXT_MUTED);
            }
        } else {
            List<SessionDropLog.Entry> entries = SessionDropLog.entries();
            for (int i = 0; i < entries.size(); i++) {
                SessionDropLog.Entry entry = entries.get(i);
                if (i > 0) {
                    ScrollableReportPanel.appendBlank(out);
                }
                Component header = Component.literal("#" + (i + 1) + " • " + String.join(", ", entry.fileNames()))
                        .withStyle(ChatFormatting.BOLD);
                narr.append(header.getString()).append(". ");
                ScrollableReportPanel.appendWrapped(out, this.font, header, maxTextW, Constants.Gui.COLOR_WHITE);
                if (entry.findings().isEmpty()) {
                    ScrollableReportPanel.appendWrapped(out, this.font, Component.literal("  No warnings or errors."), maxTextW, Constants.Gui.COLOR_HISTORY_OK);
                } else {
                    for (DropFinding finding : entry.findings()) {
                        Component prefixed = Component.literal("  " + finding.severity().prefix).append(finding.message());
                        narr.append(prefixed.getString()).append(' ');
                        ScrollableReportPanel.appendWrapped(out, this.font, prefixed, maxTextW, finding.severity().color);
                    }
                }
            }
        }

        this.panel.setLines(out, this.font);
        this.narrationSummary = narr.toString();
    }

    private void syncButtonFocus() {
        for (int i = 0; i < this.buttons.size(); i++) {
            this.buttons.get(i).setFocused(i == this.focusedBtnIdx);
        }
    }

    private void finishConfirm(boolean confirmed) {
        this.onDismiss.run();
        if (this.onConfirmResult != null) {
            this.onConfirmResult.accept(confirmed);
        }
    }

    private void dismissCancel() {
        if (this.mode == Mode.CONFIRM_DROP) {
            this.finishConfirm(false);
        } else {
            this.onDismiss.run();
        }
    }

    public void extractRenderState(GuiGraphicsExtractor guiGraphics, int screenWidth, int screenHeight, int mouseX, int mouseY, float partialTick) {
        guiGraphics.nextStratum();
        guiGraphics.fill(0, 0, screenWidth, screenHeight, ScrollableReportPanel.BACKDROP_COLOR);
        this.panel.extractFrameChrome(guiGraphics);
        this.panel.extractTitleAndBody(guiGraphics, this.font, this.title, Constants.Gui.COLOR_WHITE);

        for (Button btn : this.buttons) {
            btn.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);
        }
    }

    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        for (int i = 0; i < this.buttons.size(); i++) {
            Button btn = this.buttons.get(i);
            if (btn.mouseClicked(event, isDoubleClick)) {
                this.focusedBtnIdx = i;
                this.syncButtonFocus();
                return true;
            }
        }
        if (!this.panel.isInsideFrame(event.x(), event.y())) {
            this.dismissCancel();
        }
        return true;
    }

    public boolean mouseScrolled(double scrollY) {
        this.panel.scrollBy(-scrollY * Constants.Gui.SCROLL_STEP_PX, this.font);
        return true;
    }

    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == InputConstants.KEY_ESCAPE) {
            this.dismissCancel();
            return true;
        }
        if (key == InputConstants.KEY_TAB && !this.buttons.isEmpty()) {
            boolean backward = (event.modifiers() & InputConstants.MOD_SHIFT) != 0;
            this.focusedBtnIdx = backward
                    ? (this.focusedBtnIdx - 1 + this.buttons.size()) % this.buttons.size()
                    : (this.focusedBtnIdx + 1) % this.buttons.size();
            this.syncButtonFocus();
            return true;
        }
        if (key == InputConstants.KEY_UP) {
            this.panel.scrollBy(-Constants.Gui.SCROLL_STEP_PX, this.font);
            return true;
        }
        if (key == InputConstants.KEY_DOWN) {
            this.panel.scrollBy(Constants.Gui.SCROLL_STEP_PX, this.font);
            return true;
        }
        if ((key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER || key == InputConstants.KEY_SPACE)
                && !this.buttons.isEmpty()) {
            this.buttons.get(this.focusedBtnIdx).onPress(event);
            return true;
        }
        return true;
    }

    public void updateNarration(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, Component.literal(this.narrationSummary));
    }
}
