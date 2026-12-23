package johnsmith.configoverhauled.impl.client.mods;

import net.minecraft.client.gui.screens.Screen;

import org.jetbrains.annotations.Nullable;

@FunctionalInterface
public interface ModConfigOpener {
    @Nullable Screen create(@Nullable Screen parent);
}
