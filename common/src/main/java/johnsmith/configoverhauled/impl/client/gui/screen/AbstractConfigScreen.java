package johnsmith.configoverhauled.impl.client.gui.screen;

import johnsmith.configoverhauled.Config;
import johnsmith.configoverhauled.api.core.ConfigContainer;
import johnsmith.configoverhauled.api.core.ConfigEditSession;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.core.property.PropertyType;
import johnsmith.configoverhauled.api.client.gui.entry.ConfigEntry;
import johnsmith.configoverhauled.api.client.gui.factory.WidgetFactory;
import johnsmith.configoverhauled.api.client.gui.popup.ConfigPopup;
import johnsmith.configoverhauled.api.client.gui.registry.WidgetRegistry;
import johnsmith.configoverhauled.api.client.gui.screen.ConfigScreen;
import johnsmith.configoverhauled.api.data.ConfigScope;
import johnsmith.configoverhauled.impl.client.gui.FestiveSnowOverlay;
import johnsmith.configoverhauled.impl.client.gui.registry.DefaultWidgetRegistry;
import johnsmith.configoverhauled.impl.core.state.DefaultProperty;
import johnsmith.configoverhauled.impl.network.NetworkManager;
import johnsmith.configoverhauled.impl.network.common.packet.ConfigBatchUpdateRequestPacket;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.util.FormattedCharSequence;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public abstract class AbstractConfigScreen extends Screen implements ConfigScreen {
    private final ConfigEditSession editSession = new ConfigEditSession();
    private boolean levelConfigModified = false;
    private List<FormattedCharSequence> deferredTooltip;
    private WidgetRegistry widgetRegistry;
    private @Nullable ConfigPopup activePopup;
    private int lastPopupWidth = -1;
    private int lastPopupHeight = -1;
    private boolean lastInteractionWasKeyboard = false;
    private @Nullable List<GuiEventListener> savedKeyboardFocusPath = null;

    protected final Screen parentScreen;

    protected AbstractConfigScreen(Component title, Screen parentScreen) {
        super(title);
        this.parentScreen = parentScreen;
        this.widgetRegistry = new DefaultWidgetRegistry();
    }

    protected AbstractConfigScreen(Component title, Screen parentScreen, WidgetRegistry widgetRegistry) {
        super(title);
        this.parentScreen = parentScreen;
        this.widgetRegistry = widgetRegistry;
    }

    @Override
    public ConfigEditSession getEditSession() {
        return this.editSession;
    }

    @Override
    public <T> void stageValue(Property<T> property, T newValue) {
        if (this.editSession.stage(property, newValue)) {
            this.onValueChanged();
        }
    }

    @Override
    public void unstageValue(Property<?> property) {
        if (property != null && this.editSession.unstage(property)) {
            this.onValueChanged();
        }
    }

    @Override
    public boolean commitEditSession() {
        Map<Property<?>, Object> snapshot = this.editSession.getStagedSnapshot();
        return !snapshot.isEmpty() && this.commitEditSession(snapshot.keySet());
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public boolean commitEditSession(Collection<? extends Property<?>> properties) {
        if (properties == null || properties.isEmpty()) {
            return false;
        }
        Map<Property<?>, Object> snapshot = this.editSession.getStagedSnapshot();
        if (snapshot.isEmpty()) {
            return false;
        }

        Set<Property<?>> targetSet = new HashSet<>(properties);
        List<Map.Entry<Property<?>, Object>> ordered = new ArrayList<>();
        for (Map.Entry<Property<?>, Object> entry : snapshot.entrySet()) {
            if (targetSet.contains(entry.getKey())) {
                ordered.add(entry);
            }
        }
        if (ordered.isEmpty()) {
            return false;
        }

        // Order static-bound properties before dynamically bounded properties so dependent bounds
        // validate against newly committed anchor values regardless of edit order.
        ordered.sort((a, b) -> Boolean.compare(hasDynamicBounds(a.getKey()), hasDynamicBounds(b.getKey())));

        boolean isConnectedToServer = this.minecraft != null && this.minecraft.player != null;
        Map<ConfigContainer, Set<ConfigScope>> dirtyLocalScopes = new LinkedHashMap<>();
        Map<ContainerKey, CompoundTag> serverBatches = new LinkedHashMap<>();
        boolean touchedLevelScope = false;

        // Commit without overlay so dynamic bounds evaluate against true committed values
        // (including static anchors already committed earlier in this ordered batch).
        ConfigEditSession.callWithoutSession(() -> {
            for (Map.Entry<Property<?>, Object> entry : ordered) {
                Property rawProperty = entry.getKey();
                Object newValue = entry.getValue();
                boolean isServerConfig = rawProperty.scope() != ConfigScope.CLIENT;

                if (isServerConfig && isConnectedToServer) {
                    Tag encoded = encodePropertyValue(rawProperty, newValue);
                    String modId = rawProperty.parentGroup().manager().modId();
                    String configId = rawProperty.container().id();
                    serverBatches.computeIfAbsent(new ContainerKey(modId, configId), ignored -> new CompoundTag())
                            .put(rawProperty.getUniqueId(), encoded);
                    rawProperty.onSync(newValue);
                } else {
                    rawProperty.set(newValue);
                    dirtyLocalScopes.computeIfAbsent(rawProperty.container(), ignored -> EnumSet.noneOf(ConfigScope.class))
                            .add(rawProperty.scope());
                }
            }
            return null;
        });

        for (Map.Entry<Property<?>, Object> entry : ordered) {
            Property<?> property = entry.getKey();
            this.editSession.unstage(property);
            if (property.scope() == ConfigScope.LEVEL) {
                touchedLevelScope = true;
            }
        }

        // Persist each dirty local scope exactly once
        for (Map.Entry<ConfigContainer, Set<ConfigScope>> entry : dirtyLocalScopes.entrySet()) {
            ConfigContainer container = entry.getKey();
            for (ConfigScope scope : entry.getValue()) {
                container.saveScope(scope);
            }
        }

        // Transmit a single atomic batch request packet per container
        for (Map.Entry<ContainerKey, CompoundTag> entry : serverBatches.entrySet()) {
            ContainerKey key = entry.getKey();
            NetworkManager.sendToServer(new ConfigBatchUpdateRequestPacket(key.modId(), key.configId(), entry.getValue()));
        }

        if (touchedLevelScope) {
            this.markLevelConfigModified();
        }

        this.onSessionChanged();
        return true;
    }

    @Override
    public void discardEditSession() {
        if (!this.editSession.hasPendingChanges()) {
            return;
        }
        this.editSession.clear();
        this.onSessionChanged();
    }

    @Override
    public void discardEditSession(Collection<? extends Property<?>> properties) {
        if (properties == null || properties.isEmpty() || !this.editSession.hasPendingChanges()) {
            return;
        }
        boolean removedAny = false;
        for (Property<?> property : properties) {
            if (property != null && this.editSession.unstage(property)) {
                removedAny = true;
            }
        }
        if (removedAny) {
            this.onSessionChanged();
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> Tag encodePropertyValue(Property<T> property, Object value) {
        return property.codec().encodeStart(NbtOps.INSTANCE, (T) value)
                .getOrThrow(error -> new IllegalStateException("Failed to encode property '" + property.getUniqueId() + "': " + error));
    }

    private static boolean hasDynamicBounds(Property<?> property) {
        return property instanceof DefaultProperty.Bounded<?> bounded && bounded.hasDynamicBounds();
    }

    private record ContainerKey(String modId, String configId) {}

    /**
     * Hook invoked when staged edits are committed or discarded so subclasses can refresh
     * entries and footer button states.
     */
    protected void onSessionChanged() {
        this.updateMasterResetButton();
    }

    /**
     * Utility method for subclasses to easily create UI entries from properties.
     */
    @Override
    public <T> ConfigEntry createEntry(Property<T> property) {
        return this.editSession.callScoped(() ->
                this.widgetRegistry.createEntry(property, this, this.minecraft, this::updateMasterResetButton)
        );
    }

    @Override
    public <P extends Property<?>> void registerWidget(Class<P> propertyClass, WidgetFactory<? super P> factory) {
        this.widgetRegistry.register(propertyClass, factory);
    }

    @Override
    public <T> void registerWidget(PropertyType<T, ?> propertyType, WidgetFactory<Property<T>> factory) {
        this.widgetRegistry.register(propertyType, factory);
    }

    @Override
    public void setWidgetRegistry(WidgetRegistry registry) {
        if (registry == null) {
            throw new IllegalArgumentException("WidgetRegistry cannot be null.");
        }
        this.widgetRegistry = registry;
    }

    @Override
    public void openPopup(ConfigPopup popup) {
        if (this.activePopup != null) {
            this.activePopup.onClose();
        }
        this.activePopup = popup;
        if (popup != null) {
            if (this.lastInteractionWasKeyboard) {
                if (this.savedKeyboardFocusPath == null) {
                    this.savedKeyboardFocusPath = captureFocusPath(this);
                }
            } else {
                this.savedKeyboardFocusPath = null;
            }
            this.clearAllFocus();
            this.lastPopupWidth = this.width;
            this.lastPopupHeight = this.height;
            this.editSession.runScoped(() -> popup.init(this.width, this.height));
        }
        this.triggerImmediateNarration(false);
    }

    @Override
    public void closePopup() {
        if (this.activePopup != null) {
            ConfigPopup closing = this.activePopup;
            this.activePopup = null;
            closing.onClose();
            if (this.savedKeyboardFocusPath != null) {
                List<GuiEventListener> pathToRestore = this.savedKeyboardFocusPath;
                this.savedKeyboardFocusPath = null;
                restoreFocusPath(this, pathToRestore);
            } else {
                this.clearAllFocus();
            }
            this.triggerImmediateNarration(false);
        }
    }

    /**
     * Recursively clears focus across this screen and any nested {@link ContainerEventHandler} containers
     * (such as {@link net.minecraft.client.gui.components.AbstractSelectionList} and option entries).
     */
    protected void clearAllFocus() {
        clearFocusRecursive(this);
    }

    public static void clearFocusRecursive(@Nullable GuiEventListener listener) {
        if (listener == null) {
            return;
        }
        if (listener instanceof ContainerEventHandler container) {
            GuiEventListener child = container.getFocused();
            if (child != null) {
                clearFocusRecursive(child);
                container.setFocused(null);
            }
        }
        listener.setFocused(false);
    }

    private static List<GuiEventListener> captureFocusPath(ContainerEventHandler root) {
        List<GuiEventListener> path = new ArrayList<>();
        GuiEventListener current = root.getFocused();
        while (current != null) {
            path.add(current);
            if (current instanceof ContainerEventHandler container) {
                current = container.getFocused();
            } else {
                break;
            }
        }
        return path;
    }

    private static void restoreFocusPath(ContainerEventHandler root, List<GuiEventListener> path) {
        ContainerEventHandler parent = root;
        for (GuiEventListener child : path) {
            if (!parent.children().contains(child)) {
                break;
            }
            parent.setFocused(child);
            if (child instanceof ContainerEventHandler container) {
                parent = container;
            } else {
                child.setFocused(true);
                break;
            }
        }
    }

    @Override
    protected void updateNarrationState(NarrationElementOutput output) {
        this.editSession.runScoped(() -> {
            if (this.activePopup != null) {
                this.activePopup.updateNarration(output);
                return;
            }
            super.updateNarrationState(output);
        });
    }

    @Override
    public boolean hasActivePopup() {
        return this.activePopup != null;
    }

    /**
     * Callback triggered when a widget stages a change in the active {@link ConfigEditSession}.
     */
    protected void onValueChanged() {
        this.updateMasterResetButton();
    }

    @Override
    public void markLevelConfigModified() {
        this.levelConfigModified = true;
    }

    @Override
    public void setDeferredTooltip(List<FormattedCharSequence> tooltip) {
        this.deferredTooltip = tooltip;
    }

    @Override
    public void tick() {
        this.editSession.runScoped(() -> {
            super.tick();
            if (this.activePopup != null) {
                this.activePopup.tick();
            }
        });
    }

    protected void repositionActivePopup() {
        if (this.activePopup != null) {
            this.lastPopupWidth = this.width;
            this.lastPopupHeight = this.height;
            this.editSession.runScoped(() -> this.activePopup.init(this.width, this.height));
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return this.editSession.callScoped(() -> {
            if (this.activePopup != null) {
                this.activePopup.keyPressed(event);
                return true;
            }
            this.lastInteractionWasKeyboard = true;
            return super.keyPressed(event);
        });
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        return this.editSession.callScoped(() -> {
            if (this.activePopup != null) {
                this.activePopup.keyReleased(event);
                return true;
            }
            return super.keyReleased(event);
        });
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return this.editSession.callScoped(() -> {
            if (this.activePopup != null) {
                this.activePopup.charTyped(event);
                return true;
            }
            this.lastInteractionWasKeyboard = true;
            return super.charTyped(event);
        });
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return this.editSession.callScoped(() -> {
            if (this.activePopup != null) {
                this.activePopup.mouseClicked(event, doubleClick);
                return true;
            }
            this.lastInteractionWasKeyboard = false;
            boolean handled = super.mouseClicked(event, doubleClick);
            if (!handled) {
                this.savedKeyboardFocusPath = null;
                this.clearAllFocus();
            } else if (this.activePopup != null) {
                this.clearAllFocus();
            }
            return handled;
        });
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return this.editSession.callScoped(() -> {
            if (this.activePopup != null) {
                this.activePopup.mouseReleased(event);
                return true;
            }
            return super.mouseReleased(event);
        });
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return this.editSession.callScoped(() -> {
            if (this.activePopup != null) {
                this.activePopup.mouseDragged(event, dragX, dragY);
                return true;
            }
            return super.mouseDragged(event, dragX, dragY);
        });
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return this.editSession.callScoped(() -> {
            if (this.activePopup != null) {
                this.activePopup.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
                return true;
            }
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        });
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphicsExtractor) {
        this.editSession.runScoped(() -> {
            int mouseX = guiGraphicsExtractor.mouseX();
            int mouseY = guiGraphicsExtractor.mouseY();
            float partialTick = guiGraphicsExtractor.partialTicks();
            boolean popupOpen = this.activePopup != null;

            // Execute the standard render pipeline (draws background, lists, and widgets)
            if (popupOpen) {
                guiGraphicsExtractor.extractWithoutMouse(() -> super.extractRenderState(guiGraphicsExtractor));
            } else {
                super.extractRenderState(guiGraphicsExtractor);
            }

            if (popupOpen) {
                if (this.lastPopupWidth != this.width || this.lastPopupHeight != this.height) {
                    this.lastPopupWidth = this.width;
                    this.lastPopupHeight = this.height;
                    this.activePopup.init(this.width, this.height);
                }
                // Discard any background deferred tooltips before rendering the modal overlay
                this.deferredTooltip = null;
                this.activePopup.extractRenderState(guiGraphicsExtractor, mouseX, mouseY, partialTick);
            } else {
                FestiveSnowOverlay.extractSnow(guiGraphicsExtractor, this.width, this.height);
            }

            // Render the deferred tooltip at the highest Z-index
            if (this.deferredTooltip != null && !this.deferredTooltip.isEmpty()) {
                guiGraphicsExtractor.setTooltipForNextFrame(this.font, this.deferredTooltip, mouseX, mouseY);
                // Purge the state to prevent persistence on the subsequent frame
                this.deferredTooltip = null;
            }
        });
    }

    /**
     * Immediately closes this screen without prompting for unsaved changes.
     */
    protected void closeScreenNow() {
        this.closePopup();
        this.editSession.clear();
        if (this.levelConfigModified && this.hasReloadPermission() && Config.SHOW_RELOAD_ALERT.get()) {
            this.minecraft.gui.setScreen(new ReloadNotificationScreen(this.parentScreen));
        } else {
            this.minecraft.gui.setScreen(this.parentScreen);
        }
    }

    @Override
    public void onClose() {
        this.closeScreenNow();
    }

    protected boolean hasReloadPermission() {
        if (this.minecraft == null || this.minecraft.player == null) {
            return false;
        }
        return this.minecraft.player.permissions().hasPermission(Permissions.COMMANDS_ADMIN);
    }
}