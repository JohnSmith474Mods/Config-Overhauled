package johnsmith.configoverhauled.impl.client.gui.screen.component;

import johnsmith.configoverhauled.api.core.Category;
import johnsmith.configoverhauled.api.core.ConfigManager;
import johnsmith.configoverhauled.api.core.Group;
import johnsmith.configoverhauled.api.core.property.Property;
import johnsmith.configoverhauled.api.client.gui.screen.ConfigScreen;
import johnsmith.configoverhauled.api.data.ConfigScope;
import johnsmith.configoverhauled.impl.client.gui.ConfigTranslationHelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.tabs.Tab;
import net.minecraft.client.gui.layouts.FrameLayout;
import net.minecraft.client.gui.layouts.Layout;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;

import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

public class ConfigTab implements Tab {
    private final Component title;
    private final ConfigList list;
    private final FrameLayout layout;

    public ConfigTab(ConfigScreen screen, Category category, ConfigManager manager) {
        this(screen, category, manager, ConfigTranslationHelper.translateCategory(category));
    }

    public ConfigTab(ConfigScreen screen, Category category, ConfigManager manager, Component title) {
        this.title = title;
        this.list = new ConfigList(screen, Minecraft.getInstance(), category, manager);
        this.layout = new FrameLayout();
    }

    public ConfigList getList() {
        return this.list;
    }

    @Override
    public @NotNull Component getTabTitle() {
        return this.title;
    }

    @Override
    public Component getTabExtraNarration() {
        return Component.empty();
    }

    @Override
    public void visitChildren(Consumer<AbstractWidget> consumer) {
        consumer.accept(this.list);
    }

    @Override
    public void doLayout(ScreenRectangle rectangle) {
        this.list.setX(rectangle.left());
        this.list.updateSizeAndPosition(rectangle.width(), rectangle.height(), rectangle.top());
    }

    @Override
    public Layout getLayout() {
        return this.layout;
    }

    public boolean isAvailable() {
        return isAvailable(this.list.category);
    }

    public static boolean isAvailable(Category category) {
        boolean isIngame = Minecraft.getInstance().player != null;
        for (Group group : category.groups()) {
            if (hasAvailableProperty(group, isIngame)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasAvailableProperty(Group group, boolean isIngame) {
        for (Property<?> property : group.properties()) {
            if (property.scope() != ConfigScope.LEVEL || isIngame) {
                return true;
            }
        }
        for (Group subGroup : group.subGroups()) {
            if (hasAvailableProperty(subGroup, isIngame)) {
                return true;
            }
        }
        return false;
    }
}