package johnsmith.configoverhauled.impl.client.gui.screen;

import johnsmith.configoverhauled.impl.client.gui.entry.registry.RenderableIcon;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;

public class RegistryListSelectionScreen<T> extends AbstractRegistrySelectionScreen<T> {
    private static final int PREFERRED_LIST_WIDTH = 200;
    private static final int MIN_LIST_WIDTH = 130;
    private static final int LIST_GAP = 8;
    private static final int LIST_HEADER_HEIGHT = 18;

    private final List<T> selectedItems;
    private EditBox availableSearchBox;
    private EditBox selectedSearchBox;
    private ElementList availableList;
    private ElementList selectedList;
    private String availableQuery = "";
    private String selectedQuery = "";
    private final Consumer<List<T>> onSelect;

    public RegistryListSelectionScreen(
            Screen parent,
            Component title,
            Registry<T> registry,
            List<T> initialSelection,
            Consumer<List<T>> onSelect,
            Function<T, RenderableIcon> iconProvider,
            Function<T, Component> nameProvider
    ) {
        this(parent, title, null, registry, initialSelection, onSelect, iconProvider, nameProvider);
    }

    public RegistryListSelectionScreen(
            Screen parent,
            Component title,
            @Nullable Component description,
            Registry<T> registry,
            List<T> initialSelection,
            Consumer<List<T>> onSelect,
            Function<T, RenderableIcon> iconProvider,
            Function<T, Component> nameProvider
    ) {
        super(parent, title, description, registry, iconProvider, nameProvider);
        this.selectedItems = new ArrayList<>(initialSelection);
        this.onSelect = onSelect;
    }

    @Override
    protected void init() {
        int panelTop = this.layoutHeader(Math.min(this.width - 32, PREFERRED_LIST_WIDTH * 2 + LIST_GAP), 2);
        int panelBottom = this.height - 58;
        int listTop = panelTop + LIST_HEADER_HEIGHT;
        int listHeight = Math.max(40, panelBottom - listTop);

        int listWidth = Math.min(PREFERRED_LIST_WIDTH, Math.max(MIN_LIST_WIDTH, (this.width - LIST_GAP - 24) / 2));
        int leftListX = this.width / 2 - listWidth - LIST_GAP / 2;
        int rightListX = this.width / 2 + LIST_GAP / 2;

        this.availableList = new ElementList(this.minecraft, listWidth, listHeight, listTop, ENTRY_ITEM_HEIGHT, leftListX);
        this.addRenderableWidget(this.availableList);

        this.selectedList = new ElementList(this.minecraft, listWidth, listHeight, listTop, ENTRY_ITEM_HEIGHT, rightListX);
        this.addRenderableWidget(this.selectedList);

        this.availableSearchBox = this.addSearchBarWithClear(leftListX, this.height - 52, listWidth, query -> {
            this.availableQuery = query;
            this.updateAvailable(query);
            this.availableList.setScrollAmount(0);
        });
        this.selectedSearchBox = this.addSearchBarWithClear(rightListX, this.height - 52, listWidth, query -> {
            this.selectedQuery = query;
            this.updateSelected(query);
            this.selectedList.setScrollAmount(0);
        });

        if (!this.availableQuery.isEmpty()) {
            this.availableSearchBox.setValue(this.availableQuery);
        }
        if (!this.selectedQuery.isEmpty()) {
            this.selectedSearchBox.setValue(this.selectedQuery);
        }

        this.refreshLists();

        this.addFooterButtons(() -> this.onSelect.accept(new ArrayList<>(this.selectedItems)));
    }

    private void refreshLists() {
        this.updateAvailable(this.availableSearchBox.getValue());
        this.updateSelected(this.selectedSearchBox.getValue());
    }

    private void updateAvailable(String query) {
        double scroll = this.availableList.scrollAmount();
        this.availableList.clearEntries();
        String lowerQuery = query.toLowerCase(Locale.ROOT);

        for (T element : this.registry) {
            if (this.selectedItems.contains(element)) continue;

            Component name = this.nameProvider.apply(element);
            Identifier key = this.registry.getKey(element);

            if (lowerQuery.isEmpty() || name.getString().toLowerCase(Locale.ROOT).contains(lowerQuery) || (key != null && key.toString().contains(lowerQuery))) {
                this.availableList.addEntry(this.createEntry(this.availableList, element, SELECT_SPRITE, SELECT_HIGHLIGHTED_SPRITE, () -> {
                    this.selectedItems.add(element);
                    this.refreshLists();
                }));
            }
        }
        this.availableList.setScrollAmount(scroll);
    }

    private void updateSelected(String query) {
        double scroll = this.selectedList.scrollAmount();
        this.selectedList.clearEntries();
        String lowerQuery = query.toLowerCase(Locale.ROOT);

        for (int i = 0; i < this.selectedItems.size(); i++) {
            T element = this.selectedItems.get(i);
            Component name = this.nameProvider.apply(element);
            Identifier key = this.registry.getKey(element);

            if (lowerQuery.isEmpty() || name.getString().toLowerCase(Locale.ROOT).contains(lowerQuery) || (key != null && key.toString().contains(lowerQuery))) {
                AbstractRegistrySelectionScreen<T>.ElementEntry entry = this.createEntry(this.selectedList, element, UNSELECT_SPRITE, UNSELECT_HIGHLIGHTED_SPRITE, () -> {
                    this.selectedItems.remove(element);
                    this.refreshLists();
                });

                int index = i;
                Runnable onMoveUp = index > 0 ? () -> {
                    this.selectedItems.remove(index);
                    this.selectedItems.add(index - 1, element);
                    this.refreshLists();
                } : null;

                Runnable onMoveDown = index < this.selectedItems.size() - 1 ? () -> {
                    this.selectedItems.remove(index);
                    this.selectedItems.add(index + 1, element);
                    this.refreshLists();
                } : null;

                entry.setSortable(onMoveUp, onMoveDown);
                this.selectedList.addEntry(entry);
            }
        }
        this.selectedList.setScrollAmount(scroll);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphicsExtractor) {
        super.extractRenderState(guiGraphicsExtractor);

        this.extractHeader(guiGraphicsExtractor);

        drawListHeader(guiGraphicsExtractor, this.availableList, Component.translatable("pack.available.title"));
        drawListHeader(guiGraphicsExtractor, this.selectedList, Component.translatable("pack.selected.title"));

        this.flushDeferredTooltip(guiGraphicsExtractor, guiGraphicsExtractor.mouseX(), guiGraphicsExtractor.mouseY());
    }

    private void drawListHeader(GuiGraphicsExtractor guiGraphicsExtractor, ElementList list, MutableComponent title) {
        int headerX = list.getX();
        int headerY = list.getY() - LIST_HEADER_HEIGHT;
        int headerWidth = list.getWidth();

        Identifier listBackground = this.minecraft.level == null
                ? MENU_LIST_BACKGROUND
                : INWORLD_MENU_LIST_BACKGROUND;
        guiGraphicsExtractor.blit(
                GuiPipeline.TEXTURED,
                listBackground,
                headerX,
                headerY,
                (float) (headerX + headerWidth),
                (float) (headerY + LIST_HEADER_HEIGHT),
                headerWidth,
                LIST_HEADER_HEIGHT,
                32,
                32
        );

        Component formattedTitle = title
                .withStyle(ChatFormatting.BOLD)
                .withStyle(ChatFormatting.UNDERLINE);
        int textY = headerY + (LIST_HEADER_HEIGHT - this.font.lineHeight) / 2;
        guiGraphicsExtractor.centeredText(this.font, formattedTitle, headerX + headerWidth / 2, textY, 0xFFFFFFFF);
    }

    private class ElementList extends AbstractElementList {
        public ElementList(Minecraft minecraft, int width, int height, int y, int itemHeight, int x) {
            super(minecraft, width, height, y, itemHeight, LIST_HEADER_HEIGHT);
            this.setX(x);
        }

        @Override
        protected void extractListSeparators(GuiGraphicsExtractor guiGraphicsExtractor) {
            Identifier headerSeparator = this.minecraft.level == null
                    ? Screen.HEADER_SEPARATOR
                    : Identifier.withDefaultNamespace("textures/gui/inworld_header_separator.png");
            Identifier footerSeparator = this.minecraft.level == null
                    ? Screen.FOOTER_SEPARATOR
                    : Identifier.withDefaultNamespace("textures/gui/inworld_footer_separator.png");
            int panelTop = this.getY() - LIST_HEADER_HEIGHT;
            guiGraphicsExtractor.blit(
                    GuiPipeline.TEXTURED,
                    headerSeparator,
                    this.getX(),
                    panelTop - 2,
                    0.0F,
                    0.0F,
                    this.getWidth(),
                    2,
                    32,
                    2
            );
            guiGraphicsExtractor.blit(
                    GuiPipeline.TEXTURED,
                    footerSeparator,
                    this.getX(),
                    this.getBottom(),
                    0.0F,
                    0.0F,
                    this.getWidth(),
                    2,
                    32,
                    2
            );
        }

        @Override
        public int getRowWidth() {
            return this.width - 14;
        }

        @Override
        protected int scrollBarX() {
            return this.getX() + this.width - 6;
        }
    }
}