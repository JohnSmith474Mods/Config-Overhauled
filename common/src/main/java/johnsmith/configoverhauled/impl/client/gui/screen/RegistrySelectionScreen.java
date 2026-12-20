package johnsmith.configoverhauled.impl.client.gui.screen;

import johnsmith.configoverhauled.impl.client.gui.entry.MarqueeTextRenderer;
import johnsmith.configoverhauled.impl.client.gui.entry.registry.RenderableIcon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;

public class RegistrySelectionScreen<T> extends AbstractRegistrySelectionScreen<T> {
    private T currentSelection;
    private EditBox searchBox;
    private ElementList list;
    private String searchQuery = "";
    private int previewCardTop = 24;
    private final Consumer<T> onSelect;

    public RegistrySelectionScreen(
            Screen parent,
            Component title,
            Registry<T> registry,
            T initialSelection,
            Consumer<T> onSelect,
            Function<T, RenderableIcon> iconProvider,
            Function<T, Component> nameProvider
    ) {
        this(parent, title, null, registry, initialSelection, onSelect, iconProvider, nameProvider);
    }

    public RegistrySelectionScreen(
            Screen parent,
            Component title,
            @Nullable Component description,
            Registry<T> registry,
            T initialSelection,
            Consumer<T> onSelect,
            Function<T, RenderableIcon> iconProvider,
            Function<T, Component> nameProvider
    ) {
        super(parent, title, description, registry, iconProvider, nameProvider);
        this.currentSelection = initialSelection;
        this.onSelect = onSelect;
    }

    @Override
    protected void init() {
        int headerBottom = this.layoutHeader(Math.min(this.width - 32, 360), 2);
        this.previewCardTop = headerBottom + 2;
        int listTop = this.previewCardTop + 40;
        int listHeight = Math.max(40, this.height - 58 - listTop);

        this.list = new ElementList(this.minecraft, this.width, listHeight, listTop, ENTRY_ITEM_HEIGHT);
        this.addRenderableWidget(this.list);

        this.searchBox = this.addSearchBarWithClear(this.width / 2 - 154, this.height - 52, 308, query -> {
            this.searchQuery = query;
            this.updateSearch(query);
            this.list.setScrollAmount(0);
        });
        if (!this.searchQuery.isEmpty()) {
            this.searchBox.setValue(this.searchQuery);
        }
        this.updateSearch(this.searchBox.getValue());

        this.addFooterButtons(() -> {
            if (this.currentSelection != null) {
                this.onSelect.accept(this.currentSelection);
            }
        });
    }

    private void updateSearch(String query) {
        double scroll = this.list.scrollAmount();
        this.list.clearEntries();
        String lowerQuery = query.toLowerCase(Locale.ROOT);

        for (T element : this.registry) {
            if (this.currentSelection != null && this.currentSelection.equals(element)) continue;

            Component name = this.nameProvider.apply(element);
            Identifier key = this.registry.getKey(element);

            if (lowerQuery.isEmpty() || name.getString().toLowerCase(Locale.ROOT).contains(lowerQuery) || (key != null && key.toString().contains(lowerQuery))) {
                this.list.addEntry(this.createEntry(this.list, element, SELECT_SPRITE, SELECT_HIGHLIGHTED_SPRITE, () -> {
                    this.currentSelection = element;
                    this.updateSearch(this.searchBox.getValue());
                }));
            }
        }
        this.list.setScrollAmount(scroll);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphicsExtractor) {
        int mouseX = guiGraphicsExtractor.mouseX();
        int mouseY = guiGraphicsExtractor.mouseY();
        super.extractRenderState(guiGraphicsExtractor);
        this.extractHeader(guiGraphicsExtractor);

        if (this.currentSelection != null) {
            int left = this.width / 2 - 118;
            int top = this.previewCardTop;
            int cardRight = left + 238;

            guiGraphicsExtractor.fill(left - 2, top - 2, cardRight, top + 34, 0xFFFFFFFF);
            guiGraphicsExtractor.fill(left - 1, top - 1, cardRight - 1, top + 33, 0xFF000000);

            guiGraphicsExtractor.nextStratum();
            this.iconProvider.apply(this.currentSelection).render(guiGraphicsExtractor, left, top);
            guiGraphicsExtractor.nextStratum();

            int textLeft = left + 36;
            int textRight = cardRight - 4;
            Component name = this.nameProvider.apply(this.currentSelection);
            Identifier key = this.registry.getKey(this.currentSelection);

            if (key != null) {
                int titleY = top + 8;
                int subtitleY = titleY + 9;
                MarqueeTextRenderer.extractScrollingText(
                        guiGraphicsExtractor, this.font, name, textLeft, titleY, textRight, titleY + this.font.lineHeight, 0xFFFFFFFF, false, true
                );
                MarqueeTextRenderer.extractScrollingText(
                        guiGraphicsExtractor, this.font, Component.literal(key.toString()), textLeft, subtitleY, textRight, subtitleY + this.font.lineHeight, SUBTITLE_COLOR, false, true
                );
            } else {
                int titleY = top + (32 - 7) / 2;
                MarqueeTextRenderer.extractScrollingText(
                        guiGraphicsExtractor, this.font, name, textLeft, titleY, textRight, titleY + this.font.lineHeight, 0xFFFFFFFF, false, true
                );
            }

            if (mouseX >= left - 2 && mouseX < cardRight && mouseY >= top - 2 && mouseY < top + 34) {
                var overflowTip = this.buildMarqueeOverflowTooltip(this.currentSelection, name, textRight - textLeft);
                if (overflowTip != null) {
                    this.setDeferredTooltip(overflowTip);
                }
            }
        }

        this.flushDeferredTooltip(guiGraphicsExtractor, mouseX, mouseY);
    }

    private class ElementList extends AbstractElementList {
        public ElementList(Minecraft minecraft, int width, int height, int y, int itemHeight) {
            super(minecraft, width, height, y, itemHeight);
        }

        @Override
        public int getRowWidth() {
            return 240;
        }

        @Override
        protected int scrollBarX() {
            return this.width / 2 + 124;
        }
    }
}