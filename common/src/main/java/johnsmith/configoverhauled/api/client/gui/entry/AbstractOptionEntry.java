package johnsmith.configoverhauled.api.client.gui.entry;

import com.google.common.collect.ImmutableList;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import johnsmith.configoverhauled.Constants;
import johnsmith.configoverhauled.api.core.ConfigEditSession;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.client.gui.screen.ConfigScreen;
import johnsmith.configoverhauled.api.data.ConfigScope;
import johnsmith.configoverhauled.impl.client.gui.ConfigTranslationHelper;
import johnsmith.configoverhauled.impl.client.gui.entry.CategoryEntry;
import johnsmith.configoverhauled.impl.client.gui.entry.MarqueeTextRenderer;
import johnsmith.configoverhauled.impl.client.gui.screen.component.ConfigSearchQuery;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarrationTrigger;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.util.FormattedCharSequence;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Public reusable base class for property row widgets inside a {@link ConfigScreen}.
 * <p>
 * Third-party mods registering custom widgets via
 * {@link johnsmith.configoverhauled.api.client.gui.registry.WidgetRegistry#registerGlobal(johnsmith.configoverhauled.api.core.property.PropertyType, johnsmith.configoverhauled.api.client.gui.factory.WidgetFactory)}
 * can extend this class to automatically inherit:
 * <ul>
 *     <li>Localized property labels with marquee scrolling, label styling, and smart comment-fallback tooltips</li>
 *     <li>Modified/staged indicator bar, square icon Revert &amp; Reset buttons, and footer integration</li>
 *     <li>Optional square icon detail-popup button hooks ({@link #hasDetailPopup()} / {@link #openDetailPopup()})</li>
 *     <li>Transactional {@link ConfigEditSession} staging via {@link #setValue(Object)}</li>
 *     <li>Smart search filtering, sub-group dotted framing, deep-link blink highlighting, and full narration</li>
 * </ul>
 *
 * @param <T> The property's value type.
 * @param <W> The primary interactive Minecraft widget displayed in the row.
 */
public abstract class AbstractOptionEntry<T, W extends AbstractWidget> extends AbstractConfigEntry implements ConfigEntry {
    protected static final Identifier EDIT_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/icon/edit.png");
    protected static final Identifier REVERT_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/icon/revert.png");
    protected static final Identifier RESET_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/icon/reset.png");

    private static final int ICON_BUTTON_SIZE = 20;
    private static final int ICON_TEXTURE_SIZE = 16;

    protected final ConfigScreen parentScreen;
    protected final Property<T> property;
    protected final Button revertButton;
    protected final Button resetButton;
    protected final @Nullable Button detailButton;
    protected final W widget;
    protected final NarratableEntry widgetNarrator;
    protected final Component labelComponent;
    protected final @Nullable Component descriptionComponent;
    protected final List<FormattedCharSequence> tooltip;
    protected final Minecraft minecraft;
    protected final Runnable onValueChanged;

    protected final boolean isLocked;
    private boolean drawBottomDottedLine = false;
    private long highlightStartMs = -1L;
    private boolean disposed = false;
    private final Property.Listener propertyListener;

    public AbstractOptionEntry(Property<T> property, ConfigScreen parentScreen, Minecraft minecraft, Runnable onValueChanged) {
        this.parentScreen = parentScreen;
        this.property = property;
        this.minecraft = minecraft;
        this.onValueChanged = onValueChanged;
        this.labelComponent = ConfigTranslationHelper.translateProperty(this.property);
        this.descriptionComponent = ConfigTranslationHelper.resolvePropertyDescription(this.property).orElse(null);

        this.isLocked = determineLockState(this.minecraft, this.property);
        List<FormattedCharSequence> extendedTooltip = new ArrayList<>();
        if (this.descriptionComponent != null) {
            extendedTooltip.addAll(minecraft.font.split(this.descriptionComponent, 200));
        }
        var screenManager = this.parentScreen.getConfigManager();
        var screenContainer = this.parentScreen.getConfigContainer();
        String ownerModId = this.property.parentGroup().manager().modId();
        if (screenManager != null && !screenManager.modId().equals(ownerModId)) {
            if (!extendedTooltip.isEmpty()) {
                extendedTooltip.add(FormattedCharSequence.EMPTY);
            }
            String ownerDisplayName = johnsmith.configoverhauled.impl.platform.Services.PLATFORM.getModDisplayName(ownerModId);
            extendedTooltip.add(Component.translatable("config_overhauled.entry.mirrored_from", ownerDisplayName)
                    .withStyle(ChatFormatting.AQUA)
                    .getVisualOrderText());
        } else if (screenContainer != null && !screenContainer.equals(this.property.container())) {
            if (!extendedTooltip.isEmpty()) {
                extendedTooltip.add(FormattedCharSequence.EMPTY);
            }
            Component ownerContainerName = ConfigTranslationHelper.translateContainer(this.property.container());
            extendedTooltip.add(Component.translatable("config_overhauled.entry.mirrored_from", ownerContainerName)
                    .withStyle(ChatFormatting.AQUA)
                    .getVisualOrderText());
        }
        if (this.isLocked) {
            if (!extendedTooltip.isEmpty()) {
                extendedTooltip.add(FormattedCharSequence.EMPTY);
            }
            extendedTooltip.add(Component.translatable("config_overhauled.config.locked").withStyle(ChatFormatting.RED).getVisualOrderText());
        }
        this.tooltip = List.copyOf(extendedTooltip);

        this.revertButton = Button.builder(Component.empty(), b -> this.revertStagedChange())
                .bounds(0, 0, ICON_BUTTON_SIZE, ICON_BUTTON_SIZE)
                .createNarration(supplier -> Component.translatable(
                        "gui.narrate.button",
                        Component.translatable("config_overhauled.narration.revert_property", this.labelComponent)
                ))
                .build();
        this.resetButton = Button.builder(Component.empty(), b -> resetToDefault())
                .bounds(0, 0, ICON_BUTTON_SIZE, ICON_BUTTON_SIZE)
                .createNarration(supplier -> Component.translatable(
                        "gui.narrate.button",
                        Component.translatable("config_overhauled.narration.reset_property", this.labelComponent)
                ))
                .build();
        this.detailButton = this.hasDetailPopup() ? this.createDetailButton() : null;
        this.widget = createWidget();
        this.widgetNarrator = new PropertyWidgetNarrator(this.widget);

        this.widget.active = !this.isLocked;
        updateResetButton();

        this.propertyListener = new Property.Listener() {
            @Override
            public void onPropertyInvalidated() {
            }

            @Override
            public void onPropertyChanged() {
                if (AbstractOptionEntry.this.disposed) {
                    return;
                }
                AbstractOptionEntry.this.minecraft.execute(() -> {
                    if (AbstractOptionEntry.this.disposed) {
                        return;
                    }
                    AbstractOptionEntry.this.parentScreen.getEditSession().pruneMatchingCommitted();
                    AbstractOptionEntry.this.parentScreen.getEditSession().runScoped(() -> {
                        AbstractOptionEntry.this.updateWidgetValue();
                        AbstractOptionEntry.this.updateResetButton();
                        AbstractOptionEntry.this.onValueChanged.run();
                    });
                });
            }
        };
        this.property.addListener(this.propertyListener);
    }

    /**
     * Whether this entry exposes a 20x20 square detail-editor button to the left of its primary widget.
     * <p>
     * Invoked during {@link AbstractOptionEntry} construction; subclasses overriding this method should return a
     * constant value without depending on subclass fields initialized after {@code super(...)}.
     */
    protected boolean hasDetailPopup() {
        return false;
    }

    /**
     * Opens the detailed modal editor popup for this entry via {@link ConfigScreen#openPopup}.
     */
    protected void openDetailPopup() {
    }

    protected Button createDetailButton() {
        Component label = this.getDetailButtonIcon() != null ? Component.empty() : this.getDetailButtonLabel();
        return Button.builder(label, b -> this.openDetailPopup())
                .bounds(0, 0, ICON_BUTTON_SIZE, ICON_BUTTON_SIZE)
                .createNarration(supplier -> Component.translatable(
                        "gui.narrate.button",
                        Component.translatable("config_overhauled.narration.detail_property", this.labelComponent, this.getDetailButtonTooltip())
                ))
                .build();
    }

    /**
     * Returns the 16x16 icon texture rendered inside the detail-editor button, or {@code null} to render
     * {@link #getDetailButtonLabel()} text instead.
     */
    protected @Nullable Identifier getDetailButtonIcon() {
        return EDIT_ICON;
    }

    protected @Nullable Component buildPropertyHintNarration() {
        if (this.descriptionComponent != null && this.isLocked) {
            return CommonComponents.joinForNarration(
                    this.descriptionComponent,
                    Component.translatable("config_overhauled.config.locked")
            );
        }
        if (this.isLocked) {
            return Component.translatable("config_overhauled.config.locked");
        }
        return this.descriptionComponent;
    }

    protected Component getDetailButtonLabel() {
        return Component.literal("...");
    }

    protected Component getDetailButtonTooltip() {
        return Component.translatable(this.isLocked
                ? "config_overhauled.popup.inspect_detail"
                : "config_overhauled.popup.open_detail");
    }

    @Override
    public boolean matchesSearch(String query) {
        return ConfigSearchQuery.parse(query).matches(this.property.parentGroup(), this.property, this.isLocked);
    }

    @Override
    public void resetToDefault() {
        if (this.isLocked) return;
        this.setValueAndRefresh(this.property.defaultValue());
    }

    @Override
    public boolean isModified() {
        return !this.isDefault();
    }

    public static boolean determineLockState(Minecraft minecraft, Property<?> property) {
        if (property.scope() == ConfigScope.CLIENT) return false;
        if (minecraft == null || minecraft.player == null) return property.scope() == ConfigScope.LEVEL;
        if (minecraft.hasSingleplayerServer()) return false;
        return !minecraft.player.permissions().hasPermission(Permissions.COMMANDS_ADMIN);
    }

    /**
     * Constructs the primary interactive widget for this property row (width will be laid out to 75px by default).
     */
    protected abstract W createWidget();

    /**
     * Synchronizes the primary widget's visual state with the current {@link Property#get()} value.
     */
    protected abstract void updateWidgetValue();

    public void setDrawBottomDottedLine(boolean drawBottomDottedLine) {
        this.drawBottomDottedLine = drawBottomDottedLine;
    }

    public Property<T> getProperty() {
        return this.property;
    }

    public void triggerHighlightBlink() {
        this.highlightStartMs = System.currentTimeMillis();
    }

    /**
     * Returns the current effective value of the bound property, resolving any uncommitted draft
     * value staged in the parent screen's {@link ConfigEditSession} before falling back to the
     * committed value.
     */
    protected T getEffectiveValue() {
        return this.parentScreen.getEditSession().callScoped(this.property::get);
    }

    /**
     * Stages a validated new value for the bound property inside the screen's transactional
     * {@link johnsmith.configoverhauled.api.core.ConfigEditSession}. Changes are persisted to disk or
     * transmitted as a batch update packet only when the user commits the session.
     */
    protected void setValue(T newValue) {
        if (this.isLocked) return;

        this.parentScreen.getEditSession().runScoped(() -> {
            if (Objects.equals(this.property.get(), newValue)) {
                return;
            }

            this.parentScreen.stageValue(this.property, newValue);
            this.updateResetButton();
            this.onValueChanged.run();
        });
    }

    /**
     * Stages a validated new value inside the parent screen's {@link ConfigEditSession} and
     * immediately refreshes this entry's primary widget within the same session scope so
     * {@link #updateWidgetValue()} observes the newly staged value even when invoked from
     * external callbacks (such as child selection screens or modal popups).
     */
    protected void setValueAndRefresh(T newValue) {
        if (this.isLocked) return;

        this.parentScreen.getEditSession().runScoped(() -> {
            this.setValue(newValue);
            this.updateWidgetValue();
        });
    }

    /**
     * Returns {@code true} if this entry currently has an uncommitted staged draft value in the
     * screen's {@link ConfigEditSession}.
     */
    public boolean isStaged() {
        return this.parentScreen.getEditSession().isStaged(this.property);
    }

    /**
     * Returns {@code true} if this entry can currently discard a staged draft change back to its committed value.
     */
    public boolean canRevert() {
        return !this.isLocked && this.isStaged();
    }

    /**
     * Discards this entry's uncommitted staged draft value back to the property's committed value.
     */
    public void revertStagedChange() {
        if (!this.canRevert()) {
            return;
        }
        this.parentScreen.getEditSession().runScoped(() -> {
            this.parentScreen.unstageValue(this.property);
            this.updateWidgetValue();
            this.updateResetButton();
            this.onValueChanged.run();
        });
    }

    @Override
    public void onSessionChanged() {
        if (this.disposed) {
            return;
        }
        this.parentScreen.getEditSession().runScoped(() -> {
            this.updateWidgetValue();
            this.updateResetButton();
        });
    }

    @Override
    public void dispose() {
        if (!this.disposed) {
            this.disposed = true;
            this.property.removeListener(this.propertyListener);
        }
    }

    public boolean isDefault() {
        return Objects.equals(this.getEffectiveValue(), this.property.defaultValue());
    }

    public boolean canReset() {
        return !this.isLocked && !this.isDefault();
    }

    protected void updateResetButton() {
        this.resetButton.active = this.canReset();
        this.revertButton.active = this.canRevert();
    }

    /**
     * Formats a value of this property for concise display in tooltips (such as Revert / Reset previews).
     */
    protected String formatTooltipValue(T value) {
        return String.valueOf(value);
    }

    protected Component getDefaultValueTooltip() {
        return Component.translatable("config_overhauled.word.default")
                .append(Component.literal(": " + this.formatTooltipValue(this.property.defaultValue())));
    }

    protected List<FormattedCharSequence> getResetTooltipLines() {
        List<FormattedCharSequence> lines = new ArrayList<>(3);
        lines.add(Component.translatable("config_overhauled.entry.reset_tooltip").getVisualOrderText());
        lines.add(this.getDefaultValueTooltip().copy().withStyle(ChatFormatting.GRAY).getVisualOrderText());
        this.property.defaultOverrideOwner().ifPresent(ownerModId -> {
            String ownerDisplayName = johnsmith.configoverhauled.impl.platform.Services.PLATFORM.getModDisplayName(ownerModId);
            lines.add(Component.translatable("config_overhauled.entry.default_overridden_by", ownerDisplayName)
                    .withStyle(ChatFormatting.GOLD)
                    .getVisualOrderText());
        });
        return List.copyOf(lines);
    }

    protected List<FormattedCharSequence> getRevertTooltipLines() {
        if (!this.isStaged()) {
            return List.of(
                    Component.translatable("config_overhauled.entry.revert_none")
                            .withStyle(ChatFormatting.GRAY)
                            .getVisualOrderText()
            );
        }
        T committed = ConfigEditSession.readCommitted(this.property);
        return List.of(
                Component.translatable("config_overhauled.entry.revert_tooltip").getVisualOrderText(),
                Component.translatable("config_overhauled.word.saved")
                        .append(Component.literal(": " + this.formatTooltipValue(committed)))
                        .withStyle(ChatFormatting.GRAY)
                        .getVisualOrderText()
        );
    }

    protected int getMaxLabelWidth(int widgetX) {
        if (this.detailButton != null) {
            return widgetX - 4 - ICON_BUTTON_SIZE - this.getX() - 5;
        }
        return widgetX - this.getX() - 5;
    }

    protected static void extractButtonIcon(GuiGraphicsExtractor guiGraphics, Button button, Identifier icon) {
        int iconX = button.getX() + (button.getWidth() - ICON_TEXTURE_SIZE) / 2;
        int iconY = button.getY() + (button.getHeight() - ICON_TEXTURE_SIZE) / 2;
        if (button.active) {
            guiGraphics.blit(
                    GuiPipeline.TEXTURED,
                    icon,
                    iconX + 1,
                    iconY + 1,
                    0.0F,
                    0.0F,
                    ICON_TEXTURE_SIZE,
                    ICON_TEXTURE_SIZE,
                    ICON_TEXTURE_SIZE,
                    ICON_TEXTURE_SIZE,
                    0x66000000
            );
            int tint = (button.isHovered() || button.isFocused()) ? 0xFFFFFFA0 : 0xFFE0E0E0;
            guiGraphics.blit(
                    GuiPipeline.TEXTURED,
                    icon,
                    iconX,
                    iconY,
                    0.0F,
                    0.0F,
                    ICON_TEXTURE_SIZE,
                    ICON_TEXTURE_SIZE,
                    ICON_TEXTURE_SIZE,
                    ICON_TEXTURE_SIZE,
                    tint
            );
        } else {
            guiGraphics.blit(
                    GuiPipeline.TEXTURED,
                    icon,
                    iconX,
                    iconY,
                    0.0F,
                    0.0F,
                    ICON_TEXTURE_SIZE,
                    ICON_TEXTURE_SIZE,
                    ICON_TEXTURE_SIZE,
                    ICON_TEXTURE_SIZE,
                    0x70A0A0A0
            );
        }
    }

    @Override
    public void extractContent(@NotNull GuiGraphicsExtractor guiGraphicsExtractor, boolean isHovering) {
        int mouseX = guiGraphicsExtractor.mouseX();
        int mouseY = guiGraphicsExtractor.mouseY();
        int y = this.getY() + (this.getHeight() - ICON_BUTTON_SIZE) / 2;

        if (this.isStaged()) {
            guiGraphicsExtractor.fill(this.getX() - 5, this.getY() + 2, this.getX() - 3, this.getY() + this.getHeight() - 2, 0xFF55FF55);
        } else if (this.isModified()) {
            int barColor = this.isLocked ? 0xFF888888 : 0xFFFFAA00;
            guiGraphicsExtractor.fill(this.getX() - 5, this.getY() + 2, this.getX() - 3, this.getY() + this.getHeight() - 2, barColor);
        }

        int rightEdge = this.getX() + this.getWidth();
        int resetX = rightEdge - ICON_BUTTON_SIZE - 10;
        int revertX = resetX - 2 - ICON_BUTTON_SIZE;

        this.revertButton.setPosition(revertX, y);
        this.revertButton.extractRenderState(guiGraphicsExtractor);
        extractButtonIcon(guiGraphicsExtractor, this.revertButton, REVERT_ICON);

        this.resetButton.setPosition(resetX, y);
        this.resetButton.extractRenderState(guiGraphicsExtractor);
        extractButtonIcon(guiGraphicsExtractor, this.resetButton, RESET_ICON);

        int widgetWidth = 75;
        int widgetX = revertX - 4 - widgetWidth;

        this.widget.setX(widgetX);
        this.widget.setY(y);
        this.widget.setWidth(widgetWidth);
        this.widget.extractRenderState(guiGraphicsExtractor);

        boolean overDetailButton = false;
        if (this.detailButton != null) {
            int detailX = widgetX - 4 - ICON_BUTTON_SIZE;
            this.detailButton.setPosition(detailX, y);
            this.detailButton.extractRenderState(guiGraphicsExtractor);
            Identifier detailIcon = this.getDetailButtonIcon();
            if (detailIcon != null) {
                extractButtonIcon(guiGraphicsExtractor, this.detailButton, detailIcon);
            }
            overDetailButton = mouseX >= detailX && mouseX < detailX + ICON_BUTTON_SIZE
                    && mouseY >= y && mouseY < y + ICON_BUTTON_SIZE;
        }

        int maxLabelWidth = this.getMaxLabelWidth(widgetX);
        if (maxLabelWidth > 0) {
            Component displayLabel = this.labelComponent;
            int textColor = 0xFFFFFFFF;

            boolean isConnectedToRemoteServer = this.minecraft.player != null && !this.minecraft.hasSingleplayerServer();
            boolean isRemotelyControlled = this.property.scope() != ConfigScope.CLIENT && isConnectedToRemoteServer;

            if (isRemotelyControlled) {
                boolean isAdmin = this.minecraft.player.permissions().hasPermission(Permissions.COMMANDS_ADMIN);
                displayLabel = ConfigTranslationHelper.translateProperty(this.property)
                        .withStyle(ChatFormatting.ITALIC, isAdmin ? ChatFormatting.YELLOW : ChatFormatting.GRAY);
            }

            MarqueeTextRenderer.extractScrollingText(
                    guiGraphicsExtractor,
                    this.minecraft.font,
                    displayLabel,
                    this.getX(),
                    this.getY(),
                    this.getX() + maxLabelWidth,
                    this.getY() + this.getHeight(),
                    textColor,
                    false,
                    true
            );
        }

        if (this.drawBottomDottedLine) {
            int lineWidth = Math.max(0, this.getWidth() - 10);
            int lineY = (this.getHeight() > 20)
                    ? (this.getY() + this.getHeight() - 1)
                    : (this.getY() + this.getHeight() + 1);
            CategoryEntry.drawDottedLine(guiGraphicsExtractor, this.getX(), lineY, lineWidth, CategoryEntry.SUBGROUP_DOTTED_LINE_COLOR);
        }

        if (this.highlightStartMs >= 0L
                && !CategoryEntry.renderHighlightBlink(
                        guiGraphicsExtractor,
                        this.getX(),
                        this.getY(),
                        Math.max(0, this.getWidth() - 10),
                        this.getHeight(),
                        this.highlightStartMs
                )) {
            this.highlightStartMs = -1L;
        }

        boolean overResetButton = mouseX >= resetX && mouseX < resetX + ICON_BUTTON_SIZE
                && mouseY >= y && mouseY < y + ICON_BUTTON_SIZE;
        boolean overRevertButton = mouseX >= revertX && mouseX < revertX + ICON_BUTTON_SIZE
                && mouseY >= y && mouseY < y + ICON_BUTTON_SIZE;

        if (overResetButton) {
            this.parentScreen.setDeferredTooltip(this.getResetTooltipLines());
        } else if (overRevertButton) {
            this.parentScreen.setDeferredTooltip(this.getRevertTooltipLines());
        } else if (overDetailButton) {
            this.parentScreen.setDeferredTooltip(List.of(this.getDetailButtonTooltip().getVisualOrderText()));
        } else if (isHovering && !this.tooltip.isEmpty()) {
            this.parentScreen.setDeferredTooltip(this.tooltip);
        }
    }

    @Override
    public @NotNull List<? extends GuiEventListener> children() {
        return this.detailButton != null
                ? ImmutableList.of(this.detailButton, this.widget, this.revertButton, this.resetButton)
                : ImmutableList.of(this.widget, this.revertButton, this.resetButton);
    }

    @Override
    public @NotNull List<? extends NarratableEntry> narratables() {
        return this.detailButton != null
                ? ImmutableList.of(this.detailButton, this.widgetNarrator, this.revertButton, this.resetButton)
                : ImmutableList.of(this.widgetNarrator, this.revertButton, this.resetButton);
    }

    private final class PropertyWidgetNarrator implements NarratableEntry {
        private final AbstractWidget delegate;

        private PropertyWidgetNarrator(AbstractWidget delegate) {
            this.delegate = delegate;
        }

        @Override
        public @NotNull NarrationPriority narrationPriority(@NotNull NarrationTrigger trigger) {
            return this.delegate.narrationPriority(trigger);
        }

        @Override
        public boolean isActive() {
            return this.delegate.isActive();
        }

        @Override
        public void updateNarration(@NotNull NarrationElementOutput output) {
            this.delegate.updateNarration(output);
            Component hint = AbstractOptionEntry.this.buildPropertyHintNarration();
            if (hint != null) {
                output.add(NarratedElementType.HINT, hint);
            }
        }
    }
}
