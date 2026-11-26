package johnsmith.configoverhauled.impl.client.gui.popup;

import johnsmith.configoverhauled.api.client.gui.ConfigTextResolver;
import johnsmith.configoverhauled.api.client.gui.popup.AbstractConfigPopup;
import johnsmith.configoverhauled.api.client.gui.screen.ConfigScreen;
import johnsmith.configoverhauled.api.client.input.KeyBindHelper;
import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.ConfigContainer;
import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.data.KeyBind;
import johnsmith.configoverhauled.api.data.KeyCategory;
import johnsmith.configoverhauled.api.data.KeyCodes;
import johnsmith.configoverhauled.api.data.KeyModifier;
import johnsmith.configoverhauled.impl.core.state.DefaultProperty;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;

import com.mojang.blaze3d.platform.InputConstants;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Interactive modal editor for {@link KeyBind} properties.
 * <p>
 * Supports live keyboard, mouse button, modifier-only (Left / Right / Any), and modifier chord capture,
 * manual modifier toggle chips (useful for OS-intercepted shortcuts), Left/Right/Any side cycling for
 * modifier-only bindings, unbinding, constraint validation, and non-blocking same-{@link ConfigManager}
 * conflict warnings.
 */
public class KeyBindPopup extends AbstractConfigPopup<KeyBind> {
    private static final int CAPTURE_BG_IDLE = 0xFF161616;
    private static final int CAPTURE_BG_HOVER = 0xFF1E1E1E;
    private static final int CAPTURE_BG_RECORDING = 0xFF1A2230;
    private static final int CAPTURE_BG_INVALID = 0xFF241414;

    private static final int BORDER_IDLE = 0xFF777777;
    private static final int BORDER_HOVER = 0xFFFFFFFF;
    private static final int BORDER_RECORDING = 0xFFFFCC33;
    private static final int BORDER_INVALID = 0xFFFF5555;

    private static final int VALID_TEXT_COLOR = 0xFFFFFFFF;
    private static final int UNBOUND_TEXT_COLOR = 0xFF888888;
    private static final int RECORDING_TEXT_COLOR = 0xFFFFDD55;
    private static final int INVALID_TEXT_COLOR = 0xFFFF5555;
    private static final int WARNING_TEXT_COLOR = 0xFFFFAA00;
    private static final int INFO_TEXT_COLOR = 0xFF999999;

    private final boolean allowModifiers;
    private final boolean allowUnbound;
    private final Set<KeyCategory> excludedCategories;
    private final Set<String> excludedKeys;

    private KeyBind workingValue;
    private @Nullable Component validationError;
    private List<Component> conflictingPropertyLabels = List.of();

    // Capture state machine
    private boolean recording = false;
    private @Nullable String pendingModifierKeyCode = null;
    private final EnumSet<KeyModifier> pendingExtraModifiers = EnumSet.noneOf(KeyModifier.class);
    private final Set<String> heldModifierKeys = new LinkedHashSet<>();

    // Layout geometry
    private int captureLeft;
    private int captureTop;
    private int captureWidth;
    private int captureHeight;
    private int statusY;
    private int infoY;
    private int rightInfoLeft;
    private int rightInfoRight;

    // Controls
    private final Map<KeyModifier, Button> modifierButtons = new EnumMap<>(KeyModifier.class);
    private @Nullable Button recordButton;
    private @Nullable Button sideButton;
    private @Nullable Button unbindButton;

    public KeyBindPopup(
            ConfigScreen parentScreen,
            Minecraft minecraft,
            Property<KeyBind> property,
            @Nullable KeyBind initialValue,
            boolean isLocked,
            Consumer<KeyBind> onApply
    ) {
        super(parentScreen, minecraft, property, isLocked, onApply);
        if (property instanceof DefaultProperty.KeyBind kbProp) {
            this.allowModifiers = kbProp.allowModifiers();
            this.allowUnbound = kbProp.allowUnbound();
            this.excludedCategories = kbProp.excludedCategories();
            this.excludedKeys = kbProp.excludedKeys();
        } else {
            this.allowModifiers = true;
            this.allowUnbound = true;
            this.excludedCategories = Set.of();
            this.excludedKeys = Set.of();
        }
        KeyBind seed = initialValue != null ? initialValue : property.get();
        this.workingValue = seed != null ? seed : KeyBind.UNBOUND;
    }

    @Override
    protected int getPreferredWidth() {
        return 356;
    }

    @Override
    protected int getPreferredHeight() {
        return 228;
    }

    @Override
    public boolean closeOnEscape() {
        return !this.recording;
    }

    @Override
    public boolean closeOnOutsideClick() {
        return !this.recording;
    }

    @Override
    protected @Nullable Component getDefaultValueTooltip() {
        if (this.property == null) {
            return null;
        }
        return Component.translatable("config_overhauled.word.default")
                .append(Component.literal(": "))
                .append(KeyBindHelper.getDisplayName(this.property.defaultValue()));
    }

    @Override
    protected void initContent(int left, int top, int width, int height) {
        this.modifierButtons.clear();

        // Capture box
        this.captureLeft = left;
        this.captureTop = top + 2;
        this.captureWidth = width;
        this.captureHeight = 38;

        // Row 1: Modifier toggle chips (Ctrl, Shift, Alt, Super)
        int modRowY = this.captureTop + this.captureHeight + 8;
        int gap = 4;
        KeyModifier[] allMods = KeyModifier.values();
        int chipWidth = (width - gap * (allMods.length - 1)) / allMods.length;
        int curX = left;
        for (int i = 0; i < allMods.length; i++) {
            KeyModifier mod = allMods[i];
            int w = (i == allMods.length - 1) ? (left + width - curX) : chipWidth;
            Button chip = Button.builder(Component.empty(), b -> {
                if (!this.isLocked && this.allowModifiers && this.workingValue.isBound()) {
                    this.stopRecording();
                    this.setWorkingValue(this.workingValue.toggleModifier(mod));
                }
            }).bounds(curX, modRowY, w, 20).build();
            this.modifierButtons.put(mod, this.addRenderableWidget(chip));
            curX += w + gap;
        }

        // Row 2: Record / Side / Unbind controls
        int actionRowY = modRowY + 24;
        int actionGap = 4;
        int recordW = (width - actionGap * 2) / 3;
        int sideW = recordW;
        int unbindW = width - recordW - sideW - actionGap * 2;

        this.recordButton = this.addRenderableWidget(
                Button.builder(Component.empty(), b -> {
                    if (!this.isLocked) {
                        if (this.recording) {
                            this.stopRecording();
                        } else {
                            this.startRecording();
                        }
                    }
                }).bounds(left, actionRowY, recordW, 20).build()
        );

        this.sideButton = this.addRenderableWidget(
                Button.builder(Component.empty(), b -> {
                    if (!this.isLocked && this.workingValue.isModifierOnly()) {
                        this.stopRecording();
                        this.cycleModifierSide();
                    }
                }).bounds(left + recordW + actionGap, actionRowY, sideW, 20).build()
        );

        this.unbindButton = this.addRenderableWidget(
                Button.builder(Component.translatable("config_overhauled.popup.keybind.unbind"), b -> {
                    if (!this.isLocked && this.allowUnbound) {
                        this.stopRecording();
                        this.setWorkingValue(KeyBind.UNBOUND);
                    }
                }).bounds(left + recordW + actionGap + sideW + actionGap, actionRowY, unbindW, 20).build()
        );

        this.statusY = actionRowY + 26;
        this.infoY = top + height - this.font.lineHeight - 1;

        this.revalidate();
    }

    private void startRecording() {
        if (this.isLocked) {
            return;
        }
        this.recording = true;
        this.pendingModifierKeyCode = null;
        this.pendingExtraModifiers.clear();
        this.heldModifierKeys.clear();
        this.setFocusedWidget(null);
        this.syncControlStates();
    }

    private void stopRecording() {
        if (!this.recording) {
            return;
        }
        this.recording = false;
        this.pendingModifierKeyCode = null;
        this.pendingExtraModifiers.clear();
        this.heldModifierKeys.clear();
        this.syncControlStates();
    }

    private void setWorkingValue(KeyBind newValue) {
        this.workingValue = newValue != null ? newValue : KeyBind.UNBOUND;
        this.revalidate();
    }

    private void cycleModifierSide() {
        String code = this.workingValue.keyCode();
        String nextCode;
        if (KeyCodes.isLeftModifier(code)) {
            nextCode = KeyCodes.toRightModifier(code);
        } else if (KeyCodes.isRightModifier(code)) {
            nextCode = KeyCodes.toAnyModifier(code);
        } else {
            nextCode = KeyCodes.toLeftModifier(code);
        }
        this.setWorkingValue(this.workingValue.withKeyCode(nextCode));
    }

    private void revalidate() {
        if (this.property != null) {
            Optional<String> error = this.property.validateValue(this.workingValue);
            this.validationError = error.map(Component::literal).orElse(null);
        } else {
            this.validationError = null;
        }

        this.conflictingPropertyLabels = this.findSameManagerConflicts();
        this.syncControlStates();
        this.updateFooterButtons();
    }

    private void syncControlStates() {
        Optional<KeyModifier> primaryFamily = KeyCodes.modifierFamily(this.workingValue.keyCode());

        for (Map.Entry<KeyModifier, Button> entry : this.modifierButtons.entrySet()) {
            KeyModifier mod = entry.getKey();
            Button btn = entry.getValue();
            boolean isPrimaryFamily = primaryFamily.isPresent() && primaryFamily.get() == mod;
            boolean enabledOnBind = this.workingValue.hasModifier(mod);

            btn.active = !this.isLocked
                    && this.allowModifiers
                    && this.workingValue.isBound()
                    && !isPrimaryFamily;

            Component modName = Component.translatable(mod.translationKey());
            if (enabledOnBind) {
                btn.setMessage(Component.literal("✓ ").append(modName).withStyle(ChatFormatting.GREEN));
            } else if (isPrimaryFamily) {
                btn.setMessage(modName.copy().withStyle(ChatFormatting.DARK_GRAY));
            } else {
                btn.setMessage(modName);
            }
        }

        if (this.recordButton != null) {
            this.recordButton.active = !this.isLocked;
            this.recordButton.setMessage(this.recording
                    ? Component.translatable("config_overhauled.popup.keybind.cancel_record").withStyle(ChatFormatting.YELLOW)
                    : Component.translatable("config_overhauled.popup.keybind.record"));
        }

        if (this.sideButton != null) {
            boolean isModPrimary = this.workingValue.isModifierOnly();
            this.sideButton.active = !this.isLocked && isModPrimary;
            if (!isModPrimary) {
                this.sideButton.setMessage(Component.translatable("config_overhauled.popup.keybind.side_none"));
            } else if (KeyCodes.isLeftModifier(this.workingValue.keyCode())) {
                this.sideButton.setMessage(Component.translatable("config_overhauled.popup.keybind.side_left"));
            } else if (KeyCodes.isRightModifier(this.workingValue.keyCode())) {
                this.sideButton.setMessage(Component.translatable("config_overhauled.popup.keybind.side_right"));
            } else {
                this.sideButton.setMessage(Component.translatable("config_overhauled.popup.keybind.side_any"));
            }
        }

        if (this.unbindButton != null) {
            this.unbindButton.active = !this.isLocked && this.allowUnbound && this.workingValue.isBound();
        }
    }

    private List<Component> findSameManagerConflicts() {
        if (this.workingValue.isUnbound() || this.property == null) {
            return List.of();
        }
        ConfigManager manager = this.parentScreen.getConfigManager();
        if (manager == null) {
            return List.of();
        }

        Property<?> selfCanonical = this.property.canonicalProperty();
        Set<Property<?>> visited = new HashSet<>();
        List<Component> conflicts = new ArrayList<>();

        this.parentScreen.getEditSession().runScoped(() -> {
            for (ConfigContainer container : manager.getConfigs()) {
                for (Category category : container.getCategories()) {
                    for (Group group : category.groups()) {
                        this.collectConflictsInGroup(group, selfCanonical, visited, conflicts);
                    }
                }
            }
        });
        return conflicts;
    }

    private void collectConflictsInGroup(
            Group group,
            Property<?> selfCanonical,
            Set<Property<?>> visited,
            List<Component> conflicts
    ) {
        for (Property<?> candidate : group.properties()) {
            Property<?> canonical = candidate.canonicalProperty();
            if (canonical == selfCanonical || !visited.add(canonical)) {
                continue;
            }
            Object raw = canonical.get();
            if (raw instanceof KeyBind otherBind && otherBind.isBound() && otherBind.equals(this.workingValue)) {
                conflicts.add(ConfigTextResolver.resolvePropertyLabel(canonical));
            }
        }
        for (Group subGroup : group.subGroups()) {
            this.collectConflictsInGroup(subGroup, selfCanonical, visited, conflicts);
        }
    }

    private boolean isInsideCaptureBox(double mouseX, double mouseY) {
        return mouseX >= this.captureLeft && mouseX < this.captureLeft + this.captureWidth
                && mouseY >= this.captureTop && mouseY < this.captureTop + this.captureHeight;
    }

    @Override
    protected boolean isWorkingValueValid() {
        return this.validationError == null;
    }

    @Override
    protected boolean canResetWorkingValue() {
        return this.property != null && !Objects.equals(this.workingValue, this.property.defaultValue());
    }

    @Override
    protected void resetWorkingValue() {
        if (this.property != null) {
            this.stopRecording();
            this.setWorkingValue(this.property.defaultValue());
        }
    }

    @Override
    protected KeyBind buildResultValue() {
        return this.workingValue;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.recording) {
            if (event.key() == InputConstants.KEY_ESCAPE) {
                this.stopRecording();
                this.playClickSound();
                return true;
            }
            String keyCode = KeyBindHelper.keyCodeFromKeyEvent(event);
            if (KeyCodes.isUnbound(keyCode)) {
                return true;
            }
            if (KeyCodes.isModifier(keyCode)) {
                this.heldModifierKeys.add(keyCode);
                Optional<KeyModifier> pressedFamily = KeyCodes.modifierFamily(keyCode);
                if (this.pendingModifierKeyCode == null) {
                    this.pendingModifierKeyCode = keyCode;
                } else {
                    Optional<KeyModifier> existingFamily = KeyCodes.modifierFamily(this.pendingModifierKeyCode);
                    if (existingFamily.isPresent() && pressedFamily.isPresent()
                            && existingFamily.get() != pressedFamily.get()) {
                        if (this.allowModifiers) {
                            this.pendingExtraModifiers.add(existingFamily.get());
                        }
                        this.pendingModifierKeyCode = keyCode;
                    }
                }
                return true;
            }

            // Non-modifier key completes capture immediately
            EnumSet<KeyModifier> mods = EnumSet.noneOf(KeyModifier.class);
            if (this.allowModifiers) {
                mods.addAll(KeyBindHelper.modifiersFromEvent(event));
                for (String heldKey : this.heldModifierKeys) {
                    KeyCodes.modifierFamily(heldKey).ifPresent(mods::add);
                }
            }
            this.stopRecording();
            this.setWorkingValue(KeyBind.of(keyCode, mods));
            this.playClickSound();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (this.recording && this.pendingModifierKeyCode != null) {
            String releasedCode = KeyBindHelper.keyCodeFromKeyEvent(event);
            if (KeyCodes.isModifier(releasedCode)) {
                String primaryMod = this.pendingModifierKeyCode;
                EnumSet<KeyModifier> extraMods = this.allowModifiers
                        ? EnumSet.copyOf(this.pendingExtraModifiers)
                        : EnumSet.noneOf(KeyModifier.class);
                this.stopRecording();
                this.setWorkingValue(KeyBind.of(primaryMod, extraMods));
                this.playClickSound();
                return true;
            }
        }
        return super.keyReleased(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        boolean insideCapture = this.isInsideCaptureBox(event.x(), event.y());

        if (this.recording) {
            if (insideCapture) {
                String mouseCode = KeyBindHelper.keyCodeFromMouseEvent(event);
                if (!KeyCodes.isUnbound(mouseCode)) {
                    EnumSet<KeyModifier> mods = EnumSet.noneOf(KeyModifier.class);
                    if (this.allowModifiers) {
                        mods.addAll(KeyBindHelper.modifiersFromEvent(event));
                        for (String heldKey : this.heldModifierKeys) {
                            KeyCodes.modifierFamily(heldKey).ifPresent(mods::add);
                        }
                    }
                    this.stopRecording();
                    this.setWorkingValue(KeyBind.of(mouseCode, mods));
                    this.playClickSound();
                }
                return true;
            }
            // Clicking outside the capture box cancels recording; allow clicks on popup controls
            // (other than the Record button itself, which would otherwise immediately re-arm!)
            boolean clickedRecordButton = this.recordButton != null && this.recordButton.isMouseOver(event.x(), event.y());
            this.stopRecording();
            if (clickedRecordButton || !this.isInsideFrame(event.x(), event.y())) {
                this.playClickSound();
                return true;
            }
            return super.mouseClicked(event, doubleClick);
        }

        if (insideCapture && event.button() == InputConstants.MOUSE_BUTTON_LEFT && !this.isLocked) {
            this.startRecording();
            this.playClickSound();
            return true;
        }

        return super.mouseClicked(event, doubleClick);
    }

    @Override
    protected void extractBody(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        boolean captureHovered = this.isInsideCaptureBox(mouseX, mouseY);

        int bgColor;
        int borderColor;
        if (this.recording) {
            bgColor = CAPTURE_BG_RECORDING;
            borderColor = BORDER_RECORDING;
        } else if (this.validationError != null) {
            bgColor = CAPTURE_BG_INVALID;
            borderColor = BORDER_INVALID;
        } else if (captureHovered && !this.isLocked) {
            bgColor = CAPTURE_BG_HOVER;
            borderColor = BORDER_HOVER;
        } else {
            bgColor = CAPTURE_BG_IDLE;
            borderColor = BORDER_IDLE;
        }

        guiGraphics.fill(
                this.captureLeft,
                this.captureTop,
                this.captureLeft + this.captureWidth,
                this.captureTop + this.captureHeight,
                bgColor
        );
        guiGraphics.outline(
                this.captureLeft,
                this.captureTop,
                this.captureWidth,
                this.captureHeight,
                borderColor
        );

        // Primary capture box label
        Component mainLabel;
        int mainColor;
        Component subHint;
        if (this.recording) {
            if (this.pendingModifierKeyCode != null) {
                mainLabel = this.buildPendingPreviewLabel();
            } else {
                mainLabel = Component.translatable("config_overhauled.popup.keybind.press_key");
            }
            mainColor = RECORDING_TEXT_COLOR;
            subHint = Component.translatable("config_overhauled.popup.keybind.esc_to_cancel");
        } else {
            if (this.workingValue.isUnbound()) {
                mainLabel = KeyBindHelper.getDisplayName(this.workingValue).copy().withStyle(ChatFormatting.ITALIC);
                mainColor = this.validationError != null ? INVALID_TEXT_COLOR : UNBOUND_TEXT_COLOR;
            } else {
                mainLabel = KeyBindHelper.getDisplayName(this.workingValue).copy().withStyle(ChatFormatting.BOLD);
                mainColor = this.validationError != null ? INVALID_TEXT_COLOR : VALID_TEXT_COLOR;
            }
            subHint = this.isLocked
                    ? Component.translatable("config_overhauled.config.locked")
                    : Component.translatable("config_overhauled.popup.keybind.click_to_record");
        }

        String trimmedMain = this.trimToWidth(mainLabel.getString(), this.captureWidth - 16);
        int mainW = this.font.width(trimmedMain);
        int mainX = this.captureLeft + (this.captureWidth - mainW) / 2;
        int mainY = this.captureTop + 8;
        if (this.workingValue.isUnbound() && !this.recording) {
            guiGraphics.text(this.font, Component.literal(trimmedMain).withStyle(ChatFormatting.ITALIC), mainX, mainY, mainColor, false);
        } else if (!this.recording) {
            guiGraphics.text(this.font, Component.literal(trimmedMain).withStyle(ChatFormatting.BOLD), mainX, mainY, mainColor, false);
        } else {
            guiGraphics.text(this.font, trimmedMain, mainX, mainY, mainColor, false);
        }

        String trimmedHint = this.trimToWidth(subHint.getString(), this.captureWidth - 12);
        int hintW = this.font.width(trimmedHint);
        int hintX = this.captureLeft + (this.captureWidth - hintW) / 2;
        int hintY = this.captureTop + 23;
        guiGraphics.text(this.font, trimmedHint, hintX, hintY, INFO_TEXT_COLOR, false);

        // Status line: validation error (red) or same-manager conflict warning (amber)
        if (this.validationError != null) {
            String trimmedError = this.trimToWidth(this.validationError.getString(), this.contentWidth);
            guiGraphics.text(this.font, trimmedError, this.contentLeft, this.statusY, INVALID_TEXT_COLOR, false);
        } else if (!this.conflictingPropertyLabels.isEmpty()) {
            Component conflictText = this.buildConflictSummary();
            String trimmedConflict = this.trimToWidth(conflictText.getString(), this.contentWidth);
            guiGraphics.text(this.font, trimmedConflict, this.contentLeft, this.statusY, WARNING_TEXT_COLOR, false);

            if (mouseX >= this.contentLeft && mouseX < this.contentLeft + this.contentWidth
                    && mouseY >= this.statusY && mouseY < this.statusY + this.font.lineHeight + 2) {
                List<FormattedCharSequence> lines = new ArrayList<>();
                lines.add(Component.translatable("config_overhauled.popup.keybind.conflict_header")
                        .withStyle(ChatFormatting.GOLD).getVisualOrderText());
                for (Component label : this.conflictingPropertyLabels) {
                    lines.add(Component.literal("• ").append(label).withStyle(ChatFormatting.GRAY).getVisualOrderText());
                }
                this.parentScreen.setDeferredTooltip(lines);
            }
        }

        // Bottom info line: default value on left, active restrictions summary on right
        Component restrictionSummary = this.buildRestrictionLabel();
        int rightWidth = 0;
        if (restrictionSummary != null) {
            String rightStr = this.trimToWidth(restrictionSummary.getString(), this.contentWidth / 2);
            rightWidth = this.font.width(rightStr);
            this.rightInfoLeft = this.contentLeft + this.contentWidth - rightWidth;
            this.rightInfoRight = this.contentLeft + this.contentWidth;
            guiGraphics.text(this.font, rightStr, this.rightInfoLeft, this.infoY, INFO_TEXT_COLOR, false);

            if (mouseX >= this.rightInfoLeft && mouseX < this.rightInfoRight
                    && mouseY >= this.infoY && mouseY < this.infoY + this.font.lineHeight + 2) {
                this.parentScreen.setDeferredTooltip(this.buildRestrictionTooltip());
            }
        } else {
            this.rightInfoLeft = 0;
            this.rightInfoRight = 0;
        }

        int leftAvailable = this.contentWidth - (rightWidth > 0 ? rightWidth + 8 : 0);
        if (leftAvailable > 16 && this.property != null) {
            Component defText = Component.translatable("config_overhauled.word.default")
                    .append(Component.literal(": "))
                    .append(KeyBindHelper.getDisplayName(this.property.defaultValue()));
            String leftStr = this.trimToWidth(defText.getString(), leftAvailable);
            guiGraphics.text(this.font, leftStr, this.contentLeft, this.infoY, INFO_TEXT_COLOR, false);
        }
    }

    @Override
    protected void extractForeground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        if (this.sideButton != null && this.sideButton.isMouseOver(mouseX, mouseY)) {
            if (this.workingValue.isModifierOnly()) {
                this.parentScreen.setDeferredTooltip(List.of(
                        Component.translatable("config_overhauled.popup.keybind.side_tooltip").getVisualOrderText()
                ));
            } else {
                this.parentScreen.setDeferredTooltip(List.of(
                        Component.translatable("config_overhauled.popup.keybind.side_disabled_tooltip")
                                .withStyle(ChatFormatting.GRAY).getVisualOrderText()
                ));
            }
        }
    }

    private Component buildPendingPreviewLabel() {
        MutableComponent preview = Component.empty();
        if (this.allowModifiers) {
            for (KeyModifier mod : KeyModifier.values()) {
                if (this.pendingExtraModifiers.contains(mod)) {
                    preview.append(Component.translatable(mod.translationKey())).append(Component.literal(" + "));
                }
            }
        }
        if (this.pendingModifierKeyCode != null) {
            preview.append(KeyBindHelper.getKeyDisplayName(this.pendingModifierKeyCode));
            if (this.allowModifiers) {
                preview.append(Component.literal(" + ..."));
            }
        }
        return preview;
    }

    private Component buildConflictSummary() {
        if (this.conflictingPropertyLabels.size() == 1) {
            return Component.translatable(
                    "config_overhauled.popup.keybind.conflict_single",
                    this.conflictingPropertyLabels.get(0)
            );
        }
        return Component.translatable(
                "config_overhauled.popup.keybind.conflict_multiple",
                this.conflictingPropertyLabels.get(0),
                this.conflictingPropertyLabels.size() - 1
        );
    }

    private boolean hasRestrictions() {
        return !this.allowModifiers
                || !this.allowUnbound
                || !this.excludedCategories.isEmpty()
                || !this.excludedKeys.isEmpty();
    }

    private @Nullable Component buildRestrictionLabel() {
        if (!this.hasRestrictions()) {
            return null;
        }
        return Component.translatable("config_overhauled.popup.keybind.restrictions");
    }

    private List<FormattedCharSequence> buildRestrictionTooltip() {
        List<FormattedCharSequence> lines = new ArrayList<>();
        lines.add(Component.translatable("config_overhauled.popup.keybind.restrictions_header")
                .withStyle(ChatFormatting.YELLOW).getVisualOrderText());
        if (!this.allowModifiers) {
            lines.add(Component.translatable("config_overhauled.popup.keybind.restriction_no_modifiers")
                    .withStyle(ChatFormatting.GRAY).getVisualOrderText());
        }
        if (!this.allowUnbound) {
            lines.add(Component.translatable("config_overhauled.popup.keybind.restriction_required")
                    .withStyle(ChatFormatting.GRAY).getVisualOrderText());
        }
        if (!this.excludedCategories.isEmpty()) {
            String cats = this.excludedCategories.stream()
                    .map(KeyCategory::displayName)
                    .collect(Collectors.joining(", "));
            lines.add(Component.translatable("config_overhauled.popup.keybind.restriction_categories", cats)
                    .withStyle(ChatFormatting.GRAY).getVisualOrderText());
        }
        if (!this.excludedKeys.isEmpty()) {
            String keys = this.excludedKeys.stream()
                    .sorted()
                    .map(KeyCodes::fallbackDisplayName)
                    .collect(Collectors.joining(", "));
            lines.add(Component.translatable("config_overhauled.popup.keybind.restriction_keys", keys)
                    .withStyle(ChatFormatting.GRAY).getVisualOrderText());
        }
        return lines;
    }

    private void playClickSound() {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }
}
