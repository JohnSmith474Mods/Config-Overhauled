package johnsmith.configoverhauled.impl.client.gui.popup;

import johnsmith.configoverhauled.api.client.gui.popup.AbstractConfigPopup;
import johnsmith.configoverhauled.api.client.gui.screen.ConfigScreen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import org.jetbrains.annotations.Nullable;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.List;

/**
 * Three-action modal dialog displayed when the user attempts to exit a configuration screen
 * (via {@code Done} or {@code Esc}) while uncommitted staged edits remain.
 * <p>
 * Offers {@code Discard & Exit}, {@code Cancel} (stay on screen), and {@code Save & Exit}.
 */
public class UnsavedChangesPopup extends AbstractConfigPopup<Void> {
    private static final int MESSAGE_COLOR = 0xFFE0E0E0;

    private final Component message;
    private final Runnable onDiscardAndExit;
    private final Runnable onSaveAndExit;
    private List<FormattedCharSequence> wrappedMessage = List.of();
    private @Nullable Button discardExitButton;

    public UnsavedChangesPopup(
            ConfigScreen parentScreen,
            Minecraft minecraft,
            int pendingChangeCount,
            Runnable onDiscardAndExit,
            Runnable onSaveAndExit
    ) {
        super(
                parentScreen,
                minecraft,
                Component.translatable("config_overhauled.popup.unsaved_changes.title"),
                null,
                false,
                ignored -> onSaveAndExit.run()
        );
        this.message = Component.translatable("config_overhauled.popup.unsaved_changes.message", pendingChangeCount);
        this.onDiscardAndExit = onDiscardAndExit;
        this.onSaveAndExit = onSaveAndExit;
    }

    @Override
    protected int getPreferredWidth() {
        return 320;
    }

    @Override
    protected int getPreferredHeight() {
        return 124;
    }

    @Override
    protected boolean showResetButton() {
        return false;
    }

    @Override
    protected Component getPopupNarrationBody() {
        return this.message;
    }

    @Override
    protected void initContent(int left, int top, int width, int height) {
        this.wrappedMessage = this.font.split(this.message, Math.max(40, width));
    }

    @Override
    protected void initFooter() {
        int buttonY = this.frameTop + this.frameHeight - this.footerHeight + 6;

        int discardWidth = 92;
        int cancelWidth = 64;
        int saveWidth = 82;

        this.resetButton = null;
        this.discardExitButton = this.addRenderableWidget(
                Button.builder(Component.translatable("config_overhauled.popup.unsaved_changes.discard_exit"), b -> {
                    this.parentScreen.closePopup();
                    this.onDiscardAndExit.run();
                }).bounds(this.frameLeft + FRAME_PADDING, buttonY, discardWidth, 20).build()
        );

        int saveX = this.frameLeft + this.frameWidth - FRAME_PADDING - saveWidth;
        int cancelX = saveX - 6 - cancelWidth;

        this.cancelButton = this.addRenderableWidget(
                Button.builder(this.getCancelButtonLabel(), b -> this.dismiss())
                        .bounds(cancelX, buttonY, cancelWidth, 20)
                        .build()
        );

        this.applyButton = this.addRenderableWidget(
                Button.builder(Component.translatable("config_overhauled.popup.unsaved_changes.save_exit"), b -> {
                    this.parentScreen.closePopup();
                    this.onSaveAndExit.run();
                }).bounds(saveX, buttonY, saveWidth, 20).build()
        );
    }

    @Override
    protected void extractBody(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        if (this.wrappedMessage.isEmpty()) {
            return;
        }
        int lineStep = this.font.lineHeight + 3;
        int totalHeight = this.wrappedMessage.size() * lineStep - 3;
        int y = this.contentTop + Math.max(0, (this.contentHeight - totalHeight) / 2);

        for (FormattedCharSequence line : this.wrappedMessage) {
            guiGraphics.text(this.font, line, this.contentLeft, y, MESSAGE_COLOR, false);
            y += lineStep;
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if ((event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER)
                && this.getFocusedWidget() != this.cancelButton
                && this.getFocusedWidget() != this.discardExitButton) {
            this.parentScreen.closePopup();
            this.onSaveAndExit.run();
            return true;
        }
        return super.keyPressed(event);
    }
}
