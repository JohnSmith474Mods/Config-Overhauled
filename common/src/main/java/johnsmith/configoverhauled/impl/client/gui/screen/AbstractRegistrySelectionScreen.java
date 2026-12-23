package johnsmith.configoverhauled.impl.client.gui.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import johnsmith.configoverhauled.impl.client.gui.FestiveSnowOverlay;
import johnsmith.configoverhauled.impl.client.gui.entry.MarqueeTextRenderer;
import johnsmith.configoverhauled.impl.client.gui.entry.registry.RenderableIcon;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

import org.jetbrains.annotations.Nullable;

public abstract class AbstractRegistrySelectionScreen<T> extends Screen {
    public static final Identifier SELECT_HIGHLIGHTED_SPRITE = Identifier.withDefaultNamespace("transferable_list/select_highlighted");
    public static final Identifier SELECT_SPRITE = Identifier.withDefaultNamespace("transferable_list/select");
    public static final Identifier UNSELECT_HIGHLIGHTED_SPRITE = Identifier.withDefaultNamespace("transferable_list/unselect_highlighted");
    public static final Identifier UNSELECT_SPRITE = Identifier.withDefaultNamespace("transferable_list/unselect");
    public static final Identifier MOVE_UP_SPRITE = Identifier.withDefaultNamespace("transferable_list/move_up");
    public static final Identifier MOVE_UP_HIGHLIGHTED_SPRITE = Identifier.withDefaultNamespace("transferable_list/move_up_highlighted");
    public static final Identifier MOVE_DOWN_SPRITE = Identifier.withDefaultNamespace("transferable_list/move_down");
    public static final Identifier MOVE_DOWN_HIGHLIGHTED_SPRITE = Identifier.withDefaultNamespace("transferable_list/move_down_highlighted");

    protected static final Identifier MENU_LIST_BACKGROUND = Identifier.withDefaultNamespace("textures/gui/menu_list_background.png");
    protected static final Identifier INWORLD_MENU_LIST_BACKGROUND = Identifier.withDefaultNamespace("textures/gui/inworld_menu_list_background.png");

    protected static final int ROW_SELECTED_BG = 0xFF000000;
    protected static final int ROW_SELECTED_FOCUSED_OUTLINE = 0xFFFFFFFF;
    protected static final int ROW_GREY_OUTLINE = 0xFF808080;
    protected static final int ICON_HOVER_SCRIM = -1601138544;
    protected static final int SUBTITLE_COLOR = 0xFF8C8C8C;
    protected static final int ENTRY_BOX_HEIGHT = 36;
    protected static final int ENTRY_ITEM_HEIGHT = 37;

    protected final Screen parent;
    protected final @Nullable Component description;
    protected final Registry<T> registry;
    protected final Function<T, RenderableIcon> iconProvider;
    protected final Function<T, Component> nameProvider;

    private List<FormattedCharSequence> visibleDescriptionLines = List.of();
    protected int headerBottomY = 24;
    private @Nullable List<FormattedCharSequence> deferredTooltip;

    protected AbstractRegistrySelectionScreen(
            Screen parent,
            Component title,
            Registry<T> registry,
            Function<T, RenderableIcon> iconProvider,
            Function<T, Component> nameProvider
    ) {
        this(parent, title, null, registry, iconProvider, nameProvider);
    }

    protected AbstractRegistrySelectionScreen(
            Screen parent,
            Component title,
            @Nullable Component description,
            Registry<T> registry,
            Function<T, RenderableIcon> iconProvider,
            Function<T, Component> nameProvider
    ) {
        super(title);
        this.parent = parent;
        this.description = description;
        this.registry = registry;
        this.iconProvider = iconProvider;
        this.nameProvider = nameProvider;
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        boolean handled = super.mouseClicked(event, doubleClick);
        if (!handled) {
            AbstractConfigScreen.clearFocusRecursive(this);
        }
        return handled;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphicsExtractor, int mouseX, int mouseY, float partialTick) {
        this.deferredTooltip = null;
        super.extractRenderState(guiGraphicsExtractor, mouseX, mouseY, partialTick);
        FestiveSnowOverlay.extractSnow(guiGraphicsExtractor, this.width, this.height);
    }

    protected void setDeferredTooltip(@Nullable List<FormattedCharSequence> tooltip) {
        this.deferredTooltip = tooltip;
    }

    protected void flushDeferredTooltip(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        if (this.deferredTooltip != null && !this.deferredTooltip.isEmpty()) {
            guiGraphics.setTooltipForNextFrame(this.font, this.deferredTooltip, mouseX, mouseY);
            this.deferredTooltip = null;
        }
    }

    protected @Nullable List<FormattedCharSequence> buildMarqueeOverflowTooltip(T element, Component name, int availableTextWidth) {
        if (availableTextWidth <= 0) {
            return null;
        }
        boolean nameOverflows = this.font.width(name) > availableTextWidth;
        Identifier key = this.registry.getKey(element);
        boolean keyOverflows = key != null && this.font.width(key.toString()) > availableTextWidth;
        if (!nameOverflows && !keyOverflows) {
            return null;
        }
        List<FormattedCharSequence> lines = new ArrayList<>(2);
        if (nameOverflows) {
            lines.add(name.copy().withStyle(ChatFormatting.WHITE).getVisualOrderText());
        }
        if (keyOverflows) {
            lines.add(Component.literal(key.toString()).withStyle(ChatFormatting.GRAY).getVisualOrderText());
        }
        return lines;
    }

    /**
     * Computes wrapped description lines for the header and updates {@link #headerBottomY}.
     */
    protected int layoutHeader(int maxWidth, int maxDescriptionLines) {
        int y = 8 + this.font.lineHeight;
        if (this.description != null && !this.description.getString().isBlank() && maxDescriptionLines > 0) {
            List<FormattedCharSequence> fullLines = this.font.split(this.description, Math.max(80, maxWidth));
            if (fullLines.size() <= maxDescriptionLines) {
                this.visibleDescriptionLines = fullLines;
            } else {
                List<FormattedCharSequence> trimmed = new ArrayList<>(maxDescriptionLines);
                for (int i = 0; i < maxDescriptionLines - 1; i++) {
                    trimmed.add(fullLines.get(i));
                }
                String rawDesc = this.description.getString().replace('\n', ' ').trim();
                String lastText = this.trimString(rawDesc, Math.max(80, maxWidth));
                trimmed.add(Component.literal(lastText).withStyle(ChatFormatting.GRAY).getVisualOrderText());
                if (maxDescriptionLines > 1) {
                    trimmed.set(maxDescriptionLines - 1, FormattedCharSequence.composite(
                            fullLines.get(maxDescriptionLines - 1),
                            Component.literal("...").getVisualOrderText()
                    ));
                }
                this.visibleDescriptionLines = trimmed;
            }
            y += 3 + this.visibleDescriptionLines.size() * (this.font.lineHeight + 1);
        } else {
            this.visibleDescriptionLines = List.of();
        }
        this.headerBottomY = y + 6;
        return this.headerBottomY;
    }

    /**
     * Renders the centered property title and optional gray description lines in the screen header.
     */
    protected void extractHeader(GuiGraphicsExtractor guiGraphics) {
        guiGraphics.centeredText(this.font, this.title, this.width / 2, 8, 0xFFFFFFFF);
        if (!this.visibleDescriptionLines.isEmpty()) {
            int y = 8 + this.font.lineHeight + 3;
            for (FormattedCharSequence line : this.visibleDescriptionLines) {
                guiGraphics.centeredText(this.font, line, this.width / 2, y, 0xFFAAAAAA);
                y += this.font.lineHeight + 1;
            }
        }
    }

    protected EditBox addSearchBarWithClear(int x, int y, int totalWidth, Consumer<String> responder) {
        int clearWidth = 20;
        int boxWidth = Math.max(40, totalWidth - clearWidth - 4);

        EditBox searchBox = new EditBox(this.font, x, y, boxWidth, 20, Component.translatable("config_overhauled.config.search_by_name_or_namespace"));
        searchBox.setHint(Component.translatable("config_overhauled.config.search_by_name_or_namespace").withStyle(ChatFormatting.ITALIC, ChatFormatting.DARK_GRAY));
        searchBox.setResponder(responder);
        this.addRenderableWidget(searchBox);

        this.addRenderableWidget(Button.builder(Component.literal("X"), b -> {
            searchBox.setValue("");
            searchBox.setFocused(true);
        }).bounds(x + boxWidth + 4, y, clearWidth, 20)
                .createNarration(supplier -> Component.translatable("gui.narrate.button", Component.translatable("config_overhauled.narration.clear_search")))
                .build());

        return searchBox;
    }

    protected void addFooterButtons(Runnable onDone) {
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> this.minecraft.gui.setScreen(this.parent))
                .bounds(this.width / 2 - 154, this.height - 26, 150, 20).build());

        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> {
            onDone.run();
            this.minecraft.gui.setScreen(this.parent);
        }).bounds(this.width / 2 + 4, this.height - 26, 150, 20).build());

        Button snowToggle = FestiveSnowOverlay.createToggleButton(this.width, this.height, false);
        if (snowToggle != null) {
            this.addRenderableWidget(snowToggle);
        }
    }

    protected ElementEntry createEntry(AbstractElementList list, T element, Identifier sprite, Identifier highlightedSprite, Runnable onTransfer) {
        return new ElementEntry(
                list,
                element,
                this.nameProvider.apply(element),
                this.iconProvider.apply(element),
                sprite,
                highlightedSprite,
                onTransfer
        );
    }

    public abstract class AbstractElementList extends ObjectSelectionList<ElementEntry> {
        private @Nullable ElementEntry selectedEntry;

        public AbstractElementList(Minecraft minecraft, int width, int height, int y, int itemHeight) {
            super(minecraft, width, height, y, itemHeight);
        }

        public AbstractElementList(Minecraft minecraft, int width, int height, int y, int itemHeight, int headerHeight) {
            super(minecraft, width, height, y, itemHeight);
        }

        public @Nullable ElementEntry getCustomSelected() {
            return this.selectedEntry;
        }

        public void setCustomSelected(@Nullable ElementEntry entry) {
            this.selectedEntry = entry;
        }

        @Override
        public void setFocused(@Nullable net.minecraft.client.gui.components.events.GuiEventListener focused) {
            super.setFocused(focused);
            if (focused instanceof AbstractRegistrySelectionScreen<?>.ElementEntry entry && this.children().contains(entry)) {
                @SuppressWarnings("unchecked")
                ElementEntry typed = (ElementEntry) entry;
                this.selectedEntry = typed;
            }
        }

        public void clearEntries() {
            this.selectedEntry = null;
            super.clearEntries();
        }

        public int addEntry(ElementEntry entry) {
            return super.addEntry(entry);
        }

        @Override
        public int getRowTop(int index) {
            return super.getRowTop(index);
        }
    }

    protected Component trimComponent(Component component, int maxWidth) {
        if (this.font.width(component) <= maxWidth) {
            return component;
        }
        int ellipsisWidth = this.font.width("...");
        if (maxWidth <= ellipsisWidth) return Component.literal("...").withStyle(component.getStyle());
        String truncated = this.font.plainSubstrByWidth(component.getString(), maxWidth - ellipsisWidth);
        return Component.literal(truncated + "...").withStyle(component.getStyle());
    }

    protected String trimString(String text, int maxWidth) {
        if (this.font.width(text) <= maxWidth) {
            return text;
        }
        int ellipsisWidth = this.font.width("...");
        if (maxWidth <= ellipsisWidth) return "...";
        return this.font.plainSubstrByWidth(text, maxWidth - ellipsisWidth) + "...";
    }

    public class ElementEntry extends ObjectSelectionList.Entry<ElementEntry> {
        public final AbstractElementList list;
        public final T element;
        public final Component name;
        public final RenderableIcon icon;
        private final Identifier sprite;
        private final Identifier highlightedSprite;
        private final Runnable onTransfer;
        private Runnable onMoveUp;
        private Runnable onMoveDown;

        public ElementEntry(
                AbstractElementList list,
                T element,
                Component name,
                RenderableIcon icon,
                Identifier sprite,
                Identifier highlightedSprite,
                Runnable onTransfer
        ) {
            this.list = list;
            this.element = element;
            this.name = name;
            this.icon = icon;
            this.sprite = sprite;
            this.highlightedSprite = highlightedSprite;
            this.onTransfer = onTransfer;
        }

        public ElementEntry setSortable(Runnable onMoveUp, Runnable onMoveDown) {
            this.onMoveUp = onMoveUp;
            this.onMoveDown = onMoveDown;
            return this;
        }

        @Override
        public void extractContent(GuiGraphicsExtractor guiGraphicExtractor, int mouseX, int mouseY, boolean isHovering, float partialTick) {
            int boxX = this.getX();
            int boxY = this.getY();
            int boxW = this.getWidth();
            int boxH = ENTRY_BOX_HEIGHT;
            int left = boxX + 2;
            int top = boxY + 2;

            boolean isSelected = this.list.getCustomSelected() == this;
            if (isSelected) {
                guiGraphicExtractor.fill(boxX, boxY, boxX + boxW, boxY + boxH, ROW_SELECTED_BG);
                int outlineColor = this.list.isFocused() ? ROW_SELECTED_FOCUSED_OUTLINE : ROW_GREY_OUTLINE;
                guiGraphicExtractor.outline(boxX, boxY, boxW, boxH, outlineColor);
            } else if (isHovering) {
                guiGraphicExtractor.outline(boxX, boxY, boxW, boxH, ROW_GREY_OUTLINE);
            }

            if (isHovering) {
                guiGraphicExtractor.fill(left, top, left + 32, top + 32, ICON_HOVER_SCRIM);
            }

            guiGraphicExtractor.nextStratum();
            this.icon.render(guiGraphicExtractor, left, top);
            guiGraphicExtractor.nextStratum();

            int relX = mouseX - left;
            int relY = mouseY - top;
            boolean overIcon = relX >= 0 && relX < 32 && relY >= 0 && relY < 32;
            boolean sortable = this.onMoveUp != null || this.onMoveDown != null;

            if (isHovering && this.sprite != null && this.highlightedSprite != null) {
                guiGraphicExtractor.pose().pushMatrix();
                guiGraphicExtractor.pose().translate(0, 0);

                if (!sortable) {
                    if (overIcon) {
                        guiGraphicExtractor.blitSprite(RenderPipelines.GUI_TEXTURED, this.highlightedSprite, left, top, 32, 32);
                    } else {
                        guiGraphicExtractor.blitSprite(RenderPipelines.GUI_TEXTURED, this.sprite, left, top, 32, 32);
                    }
                } else {
                    if (overIcon && relX < 16) {
                        guiGraphicExtractor.blitSprite(RenderPipelines.GUI_TEXTURED, this.highlightedSprite, left, top, 32, 32);
                    } else {
                        guiGraphicExtractor.blitSprite(RenderPipelines.GUI_TEXTURED, this.sprite, left, top, 32, 32);
                    }

                    if (this.onMoveUp != null) {
                        if (overIcon && relX >= 16 && relY < 16) {
                            guiGraphicExtractor.blitSprite(RenderPipelines.GUI_TEXTURED, MOVE_UP_HIGHLIGHTED_SPRITE, left, top, 32, 32);
                        } else {
                            guiGraphicExtractor.blitSprite(RenderPipelines.GUI_TEXTURED, MOVE_UP_SPRITE, left, top, 32, 32);
                        }
                    }

                    if (this.onMoveDown != null) {
                        if (overIcon && relX >= 16 && relY >= 16) {
                            guiGraphicExtractor.blitSprite(RenderPipelines.GUI_TEXTURED, MOVE_DOWN_HIGHLIGHTED_SPRITE, left, top, 32, 32);
                        } else {
                            guiGraphicExtractor.blitSprite(RenderPipelines.GUI_TEXTURED, MOVE_DOWN_SPRITE, left, top, 32, 32);
                        }
                    }
                }

                guiGraphicExtractor.pose().popMatrix();
            }

            // Vertically centered title + subtitle with 2px gap inside the 32px inner height:
            // 8px top + 7px title + 2px gap + 7px subtitle + 8px bottom = 32px
            int textLeft = left + 36;
            int textRight = boxX + boxW - 4;
            Identifier key = AbstractRegistrySelectionScreen.this.registry.getKey(this.element);

            if (textRight > textLeft) {
                int lineH = AbstractRegistrySelectionScreen.this.font.lineHeight;
                if (key != null) {
                    int titleY = top + 8;
                    int subtitleY = titleY + 9;
                    MarqueeTextRenderer.extractScrollingText(
                            guiGraphicExtractor,
                            AbstractRegistrySelectionScreen.this.font,
                            this.name,
                            textLeft,
                            titleY,
                            textRight,
                            titleY + lineH,
                            0xFFFFFFFF,
                            false,
                            true
                    );
                    MarqueeTextRenderer.extractScrollingText(
                            guiGraphicExtractor,
                            AbstractRegistrySelectionScreen.this.font,
                            Component.literal(key.toString()),
                            textLeft,
                            subtitleY,
                            textRight,
                            subtitleY + lineH,
                            SUBTITLE_COLOR,
                            false,
                            true
                    );
                } else {
                    int titleY = top + (32 - 7) / 2;
                    MarqueeTextRenderer.extractScrollingText(
                            guiGraphicExtractor,
                            AbstractRegistrySelectionScreen.this.font,
                            this.name,
                            textLeft,
                            titleY,
                            textRight,
                            titleY + lineH,
                            0xFFFFFFFF,
                            false,
                            true
                    );
                }

                if (isHovering && !overIcon) {
                    List<FormattedCharSequence> overflowTip = AbstractRegistrySelectionScreen.this.buildMarqueeOverflowTooltip(
                            this.element,
                            this.name,
                            textRight - textLeft
                    );
                    if (overflowTip != null) {
                        AbstractRegistrySelectionScreen.this.setDeferredTooltip(overflowTip);
                    }
                }
            }
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean pressed) {
            int rowIndex = this.list.children().indexOf(this);
            double left = this.list.getRowLeft() + 2;
            double top = this.list.getRowTop(rowIndex) + 2;
            double relX = event.x() - left;
            double relY = event.y() - top;

            if (relX >= 0.0D && relX < 32.0D && relY >= 0.0D && relY < 32.0D) {
                if (this.onMoveUp == null && this.onMoveDown == null) {
                    if (this.onTransfer != null) this.onTransfer.run();
                    return true;
                }

                if (relX < 16.0D && this.onTransfer != null) {
                    this.onTransfer.run();
                    return true;
                }

                if (relX >= 16.0D && relY < 16.0D && this.onMoveUp != null) {
                    this.onMoveUp.run();
                    return true;
                }

                if (relX >= 16.0D && relY >= 16.0D && this.onMoveDown != null) {
                    this.onMoveDown.run();
                    return true;
                }
            }

            this.list.setCustomSelected(this);
            return true;
        }

        @Override
        public Component getNarration() {
            return this.name;
        }
    }
}