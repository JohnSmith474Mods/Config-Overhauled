package johnsmith.configoverhauled.impl.client.gui;

import johnsmith.configoverhauled.Config;
import johnsmith.configoverhauled.Constants;
import johnsmith.configoverhauled.impl.client.gui.widget.SquareIconButton;
import johnsmith.configoverhauled.impl.client.mods.FestiveSeason;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import org.jetbrains.annotations.Nullable;

import java.util.Random;

/**
 * Lightweight, frame-rate-independent pixel snowfall overlay rendered on Config Overhauled screens
 * during the Christmas festive season, paired with a compact bottom-right toggle button.
 */
public final class FestiveSnowOverlay {
    private static final Identifier SNOW_FLAKE_ICON = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/icon/snow_flake.png");
    private static final int FLAKE_COUNT = 56;
    private static final float MAX_DT_SECONDS = 0.05F;
    private static final int BUTTON_MARGIN = 6;
    private static final int BUTTON_GAP = 4;

    private static final class Snowflake {
        float x;
        float y;
        float speedY;
        float driftPhase;
        float driftSpeed;
        float driftAmp;
        int size;
        int color;
    }

    private static final Snowflake[] FLAKES = new Snowflake[FLAKE_COUNT];
    private static boolean initialized = false;
    private static int lastWidth = 0;
    private static int lastHeight = 0;
    private static long lastFrameNanos = 0L;

    private FestiveSnowOverlay() {}

    public static boolean isSeasonActive() {
        return FestiveSeason.active() == FestiveSeason.CHRISTMAS;
    }

    public static boolean isSnowEnabled() {
        return isSeasonActive() && Boolean.TRUE.equals(Config.ENABLE_FESTIVE_SNOW.get());
    }

    public static void toggleSnow() {
        boolean next = !Boolean.TRUE.equals(Config.ENABLE_FESTIVE_SNOW.get());
        Config.ENABLE_FESTIVE_SNOW.set(next);
        Config.MANAGER.save();
    }

    /**
     * Constructs the 20x20 bottom-right snow toggle button during Christmas season, or returns
     * {@code null} outside Christmas season. When {@code offsetLeftForSwapButton} is {@code true},
     * shifts left by one button slot so it sits immediately to the left of the ModMenu++ switcher.
     */
    public static @Nullable Button createToggleButton(int screenWidth, int screenHeight, boolean offsetLeftForSwapButton) {
        if (!isSeasonActive()) {
            return null;
        }
        int size = SquareIconButton.DEFAULT_SIZE;
        int rightOffset = offsetLeftForSwapButton ? (size + BUTTON_GAP) : 0;
        int x = Math.max(BUTTON_MARGIN, screenWidth - size - BUTTON_MARGIN - rightOffset);
        int y = Math.max(BUTTON_MARGIN, screenHeight - size - BUTTON_MARGIN);

        SquareIconButton button = SquareIconButton.silhouette(
                x,
                y,
                size,
                getButtonNarrationLabel(),
                SNOW_FLAKE_ICON,
                b -> {
                    toggleSnow();
                    syncButtonState((SquareIconButton) b);
                }
        );
        syncButtonState(button);
        return button;
    }

    private static void syncButtonState(SquareIconButton button) {
        boolean on = Boolean.TRUE.equals(Config.ENABLE_FESTIVE_SNOW.get());
        Component label = getButtonNarrationLabel();
        button.setMessage(label);
        button.setTooltip(Tooltip.create(label));
        button.setNormalTintOverride(on ? Constants.Gui.COLOR_CO_ACCENT : Constants.Gui.COLOR_ICON_MUTED);
    }

    private static Component getButtonNarrationLabel() {
        boolean on = Boolean.TRUE.equals(Config.ENABLE_FESTIVE_SNOW.get());
        return Component.translatable(on
                ? "config_overhauled.festive.snow.on"
                : "config_overhauled.festive.snow.off");
    }

    public static void extractSnow(GuiGraphicsExtractor guiGraphics, int screenWidth, int screenHeight) {
        if (!isSnowEnabled() || screenWidth <= 0 || screenHeight <= 0) {
            return;
        }
        long now = System.nanoTime();
        if (!initialized) {
            initFlakes(screenWidth, screenHeight);
            lastWidth = screenWidth;
            lastHeight = screenHeight;
            lastFrameNanos = now;
            initialized = true;
        } else if (screenWidth != lastWidth || screenHeight != lastHeight) {
            float scaleX = lastWidth > 0 ? (float) screenWidth / lastWidth : 1.0F;
            float scaleY = lastHeight > 0 ? (float) screenHeight / lastHeight : 1.0F;
            for (Snowflake flake : FLAKES) {
                flake.x *= scaleX;
                flake.y *= scaleY;
            }
            lastWidth = screenWidth;
            lastHeight = screenHeight;
        }

        float dt = Math.min(MAX_DT_SECONDS, Math.max(0.0F, (now - lastFrameNanos) / 1_000_000_000.0F));
        lastFrameNanos = now;

        for (Snowflake flake : FLAKES) {
            flake.y += flake.speedY * dt;
            flake.driftPhase += flake.driftSpeed * dt;
            flake.x += (float) Math.sin(flake.driftPhase) * flake.driftAmp * dt;

            if (flake.y > screenHeight + 4) {
                flake.y = -flake.size;
                flake.x = (flake.x % screenWidth + screenWidth) % screenWidth;
            }
            if (flake.x < -flake.size) {
                flake.x = screenWidth;
            } else if (flake.x > screenWidth + flake.size) {
                flake.x = 0;
            }

            int px = Math.round(flake.x);
            int py = Math.round(flake.y);
            guiGraphics.fill(px, py, px + flake.size, py + flake.size, flake.color);
        }
    }

    private static void initFlakes(int width, int height) {
        Random rng = new Random(20261225L);
        for (int i = 0; i < FLAKE_COUNT; i++) {
            Snowflake f = new Snowflake();
            f.x = rng.nextFloat() * width;
            f.y = rng.nextFloat() * height;
            f.size = (i % 5 == 0) ? 2 : 1;
            f.speedY = 14.0F + rng.nextFloat() * 24.0F + (f.size * 5.0F);
            f.driftPhase = rng.nextFloat() * (float) (Math.PI * 2.0);
            f.driftSpeed = 0.8F + rng.nextFloat() * 1.4F;
            f.driftAmp = 6.0F + rng.nextFloat() * 12.0F;
            int alpha = (f.size == 2 ? 0xB8 : 0x88) + rng.nextInt(0x28);
            f.color = (alpha << 24) | 0xFFFFFF;
            FLAKES[i] = f;
        }
    }
}
