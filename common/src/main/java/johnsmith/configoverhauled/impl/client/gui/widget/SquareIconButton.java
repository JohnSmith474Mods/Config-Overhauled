package johnsmith.configoverhauled.impl.client.gui.widget;

import johnsmith.configoverhauled.Constants;
import johnsmith.configoverhauled.impl.client.gui.manifest.ModIconCache;
import johnsmith.configoverhauled.impl.client.mods.ModIconSource;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import org.jetbrains.annotations.Nullable;

/**
 * Standard 20x20 square button rendering a crisp 16x16 square icon (either an explicit texture or
 * a lazy {@link ModIconSource} resolved through {@link ModIconCache}), falling back uniformly to
 * {@code minecraft:textures/item/name_tag.png}.
 * <p>
 * Supports both full-color icons (wizard hat, Mod Menu) and monochrome white silhouettes
 * (Configure, Homepage, Issues, Sources, Wiki) with drop-shadow, hover highlight tint, and muted
 * disabled styling matching {@code AbstractOptionEntry}.
 */
public final class SquareIconButton extends Button.Plain {
    public static final int DEFAULT_SIZE = 20;
    public static final int ICON_DRAW_SIZE = 16;
    public static final Identifier NAME_TAG_FALLBACK = Identifier.withDefaultNamespace("textures/item/name_tag.png");

    private @Nullable Identifier directTexture;
    private final @Nullable String dynamicCacheKey;
    private final @Nullable ModIconSource dynamicSource;
    private boolean monochromeSilhouette;
    private @Nullable Integer normalTintOverride;

    public SquareIconButton(
            int x,
            int y,
            int size,
            Component label,
            @Nullable Identifier directTexture,
            OnPress onPress
    ) {
        this(x, y, size, label, directTexture, null, null, false, onPress);
    }

    public SquareIconButton(
            int x,
            int y,
            int size,
            Component label,
            @Nullable String dynamicCacheKey,
            @Nullable ModIconSource dynamicSource,
            OnPress onPress
    ) {
        this(x, y, size, label, null, dynamicCacheKey, dynamicSource, false, onPress);
    }

    public static SquareIconButton silhouette(
            int x,
            int y,
            int size,
            Component label,
            Identifier silhouetteTexture,
            OnPress onPress
    ) {
        return new SquareIconButton(x, y, size, label, silhouetteTexture, null, null, true, onPress);
    }

    private SquareIconButton(
            int x,
            int y,
            int size,
            Component label,
            @Nullable Identifier directTexture,
            @Nullable String dynamicCacheKey,
            @Nullable ModIconSource dynamicSource,
            boolean monochromeSilhouette,
            OnPress onPress
    ) {
        super(x, y, size, size, label, onPress, DEFAULT_NARRATION);
        this.directTexture = directTexture;
        this.dynamicCacheKey = dynamicCacheKey;
        this.dynamicSource = dynamicSource;
        this.monochromeSilhouette = monochromeSilhouette;
        this.setTooltip(Tooltip.create(label));
    }

    public void setDirectIcon(Identifier texture, boolean monochromeSilhouette) {
        this.directTexture = texture;
        this.monochromeSilhouette = monochromeSilhouette;
    }

    public void setNormalTintOverride(@Nullable Integer argb) {
        this.normalTintOverride = argb;
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.extractDefaultSprite(guiGraphics);

        Identifier iconTexture = resolveIconTexture();
        int drawSize = Math.min(ICON_DRAW_SIZE, Math.max(8, this.width - 4));
        int iconX = this.getX() + (this.width - drawSize) / 2;
        int iconY = this.getY() + (this.height - drawSize) / 2;

        if (this.monochromeSilhouette && this.directTexture != null) {
            if (this.active) {
                guiGraphics.blit(
                        RenderPipelines.GUI_TEXTURED,
                        iconTexture,
                        iconX + 1,
                        iconY + 1,
                        0.0F,
                        0.0F,
                        drawSize,
                        drawSize,
                        drawSize,
                        drawSize,
                        0x66000000
                );
                int normalTint = this.normalTintOverride != null ? this.normalTintOverride : Constants.Gui.COLOR_ICON_NORMAL;
                int tint = this.isHoveredOrFocused() ? Constants.Gui.COLOR_ICON_HOVER : normalTint;
                guiGraphics.blit(
                        RenderPipelines.GUI_TEXTURED,
                        iconTexture,
                        iconX,
                        iconY,
                        0.0F,
                        0.0F,
                        drawSize,
                        drawSize,
                        drawSize,
                        drawSize,
                        tint
                );
            } else {
                guiGraphics.blit(
                        RenderPipelines.GUI_TEXTURED,
                        iconTexture,
                        iconX,
                        iconY,
                        0.0F,
                        0.0F,
                        drawSize,
                        drawSize,
                        drawSize,
                        drawSize,
                        Constants.Gui.COLOR_ICON_DISABLED
                );
            }
            return;
        }

        if (this.directTexture != null && iconTexture.equals(this.directTexture)) {
            guiGraphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    iconTexture,
                    iconX,
                    iconY,
                    0.0F,
                    0.0F,
                    drawSize,
                    drawSize,
                    drawSize,
                    drawSize,
                    drawSize,
                    drawSize
            );
        } else {
            guiGraphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    iconTexture,
                    iconX,
                    iconY,
                    0.0F,
                    0.0F,
                    drawSize,
                    drawSize,
                    16,
                    16,
                    16,
                    16
            );
        }
    }

    private Identifier resolveIconTexture() {
        if (this.directTexture != null) {
            return this.directTexture;
        }
        if (this.dynamicCacheKey != null && this.dynamicSource != null) {
            ModIconCache.ModIcon icon = ModIconCache.getModListIcon(this.dynamicCacheKey, this.dynamicSource);
            if (icon != null) {
                return icon.texture();
            }
        }
        return NAME_TAG_FALLBACK;
    }
}
