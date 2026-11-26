package johnsmith.configoverhauled.api.client.gui;

import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Public utility for constructing crash-safe {@link RenderableIcon} instances for custom
 * configuration entries and selection screens.
 * <p>
 * Handles null/air guards, stratum isolation, scaling (default {@code 2.0F} for 32x32 selection
 * rows or {@code 1.0F} for 16x16 icons), cycling tag previews, and 2D texture fallbacks.
 */
public final class SafeIconRenderer {
    /** Default icon scale matching Config Overhauled's 32x32 selection-list rows. */
    public static final float DEFAULT_SELECTION_SCALE = 2.0F;
    /** Default interval in milliseconds when cycling through multi-item/tag preview icons. */
    public static final long DEFAULT_CYCLE_INTERVAL_MS = 1000L;

    private SafeIconRenderer() {}

    /**
     * Creates a 32x32 (scale {@code 2.0F}) safe icon for the given {@link Item}.
     */
    public static RenderableIcon ofItem(@Nullable Item item) {
        return ofItem(item, DEFAULT_SELECTION_SCALE);
    }

    /**
     * Creates a safe icon for the given {@link Item} rendered at the specified scale.
     */
    public static RenderableIcon ofItem(@Nullable Item item, float scale) {
        if (item == null || item == Items.AIR) {
            return RenderableIcon.EMPTY;
        }
        try {
            return ofStack(item.getDefaultInstance(), scale);
        } catch (RuntimeException e) {
            return RenderableIcon.EMPTY;
        }
    }

    /**
     * Creates a 32x32 (scale {@code 2.0F}) safe icon for the given {@link Block}'s item form.
     */
    public static RenderableIcon ofBlock(@Nullable Block block) {
        return ofBlock(block, DEFAULT_SELECTION_SCALE);
    }

    /**
     * Creates a safe icon for the given {@link Block}'s item form rendered at the specified scale.
     */
    public static RenderableIcon ofBlock(@Nullable Block block, float scale) {
        if (block == null) {
            return RenderableIcon.EMPTY;
        }
        return ofItem(block.asItem(), scale);
    }

    /**
     * Creates a 32x32 (scale {@code 2.0F}) safe icon for the given {@link ItemStack}.
     */
    public static RenderableIcon ofStack(@Nullable ItemStack stack) {
        return ofStack(stack, DEFAULT_SELECTION_SCALE);
    }

    /**
     * Creates a safe icon for the given {@link ItemStack} rendered at the specified scale.
     */
    public static RenderableIcon ofStack(@Nullable ItemStack stack, float scale) {
        if (stack == null || stack.isEmpty() || scale <= 0.0F) {
            return RenderableIcon.EMPTY;
        }
        ItemStack snapshot = stack.copy();
        return (graphics, x, y) -> {
            graphics.nextStratum();
            graphics.pose().pushMatrix();
            graphics.pose().translate(x, y);
            if (scale != 1.0F) {
                graphics.pose().scale(scale, scale);
            }
            graphics.item(snapshot, 0, 0);
            graphics.pose().popMatrix();
            graphics.nextStratum();
        };
    }

    /**
     * Creates a 32x32 (scale {@code 2.0F}) cycling icon previewing all items currently bound to {@code tag}.
     * Resolves tag membership lazily on render so tags populated after world join are reflected automatically.
     */
    public static RenderableIcon ofItemTag(@Nullable TagKey<Item> tag) {
        return ofItemTag(tag, DEFAULT_SELECTION_SCALE, DEFAULT_CYCLE_INTERVAL_MS);
    }

    /**
     * Creates a cycling icon previewing all items currently bound to {@code tag} at the specified scale and interval.
     */
    public static RenderableIcon ofItemTag(@Nullable TagKey<Item> tag, float scale, long intervalMs) {
        if (tag == null || scale <= 0.0F) {
            return RenderableIcon.EMPTY;
        }
        long stepMs = Math.max(100L, intervalMs);
        return (graphics, x, y) -> {
            List<Item> resolved = new ArrayList<>();
            for (Holder<Item> holder : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) {
                Item candidate = holder.value();
                if (candidate != null && candidate != Items.AIR) {
                    resolved.add(candidate);
                }
            }
            if (resolved.isEmpty()) {
                return;
            }
            int idx = (int) (Math.floorMod(System.currentTimeMillis() / stepMs, resolved.size()));
            ofItem(resolved.get(idx), scale).render(graphics, x, y);
        };
    }

    /**
     * Creates an icon that cycles through the supplied icons at {@link #DEFAULT_CYCLE_INTERVAL_MS}.
     */
    public static RenderableIcon cycling(@Nullable List<RenderableIcon> icons) {
        return cycling(icons, DEFAULT_CYCLE_INTERVAL_MS);
    }

    /**
     * Creates an icon that cycles through the supplied icons at the specified interval in milliseconds.
     */
    public static RenderableIcon cycling(@Nullable List<RenderableIcon> icons, long intervalMs) {
        if (icons == null || icons.isEmpty()) {
            return RenderableIcon.EMPTY;
        }
        List<RenderableIcon> snapshot = List.copyOf(icons);
        if (snapshot.size() == 1) {
            return snapshot.get(0);
        }
        long stepMs = Math.max(100L, intervalMs);
        return (graphics, x, y) -> {
            int idx = (int) (Math.floorMod(System.currentTimeMillis() / stepMs, snapshot.size()));
            snapshot.get(idx).render(graphics, x, y);
        };
    }

    /**
     * Creates a safe 2D GUI texture icon drawn at {@code width x height}.
     */
    public static RenderableIcon ofTexture(@Nullable Identifier texture, int width, int height) {
        if (texture == null || width <= 0 || height <= 0) {
            return RenderableIcon.EMPTY;
        }
        return (graphics, x, y) -> graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                texture,
                x,
                y,
                0.0F,
                0.0F,
                width,
                height,
                width,
                height
        );
    }
}
