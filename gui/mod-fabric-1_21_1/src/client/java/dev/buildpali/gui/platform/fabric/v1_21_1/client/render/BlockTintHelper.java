package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.tag.FluidTags;

/**
 * Shared client block/fluid tint resolution for 2D thumbnails, 3D previews, and face color sampling.
 *
 * <p>Resolves neutral default colors first via {@code BlockColors} (consistent across dimensions),
 * then falls back to world biome color or vanilla defaults when a provider requires a world
 * context (such as water, water cauldrons, bubble columns, and sugar cane).</p>
 */
public final class BlockTintHelper {

    public static final int DEFAULT_WATER_TINT = 0x3F76E4;
    private static final int DEFAULT_GRASS_TINT = 0x7CBD6B;

    private BlockTintHelper() {}

    /**
     * Resolves an RGB {@code 0xRRGGBB} tint for {@code state} and {@code tintIndex},
     * or {@code -1} if the quad/face should remain untinted.
     */
    public static int resolveTint(MinecraftClient mc, BlockState state, int tintIndex) {
        if (mc == null || state == null || tintIndex < 0) {
            return -1;
        }
        // Lava sprite is already colored orange-red; never tint it with water/biome tint
        if (state.getFluidState().isIn(FluidTags.LAVA)) {
            return -1;
        }

        int tint = mc.getBlockColors().getColor(state, null, null, tintIndex);
        if (tint != -1) {
            return tint;
        }

        if (mc.world != null && mc.player != null) {
            tint = mc.getBlockColors().getColor(state, mc.world, mc.player.getBlockPos(), tintIndex);
            if (tint != -1) {
                return tint;
            }
        }

        if (isWaterLike(state)) {
            return DEFAULT_WATER_TINT;
        }

        if (state.isOf(Blocks.SUGAR_CANE)) {
            int defaultGrass = mc.getBlockColors().getColor(Blocks.SHORT_GRASS.getDefaultState(), null, null, 0);
            return defaultGrass != -1 ? defaultGrass : DEFAULT_GRASS_TINT;
        }

        return -1;
    }

    /** Resolves water tint specifically for fluid overlays (waterlogged slabs/stairs/fences and water blocks). */
    public static int resolveWaterTint(MinecraftClient mc, BlockState waterState) {
        if (mc != null && waterState != null) {
            int tint = mc.getBlockColors().getColor(waterState, null, null, 0);
            if (tint != -1) return tint;
            if (mc.world != null && mc.player != null) {
                tint = mc.getBlockColors().getColor(waterState, mc.world, mc.player.getBlockPos(), 0);
                if (tint != -1) return tint;
            }
        }
        return DEFAULT_WATER_TINT;
    }

    private static boolean isWaterLike(BlockState state) {
        return state.getFluidState().isIn(FluidTags.WATER)
            || state.isOf(Blocks.WATER_CAULDRON)
            || state.isOf(Blocks.BUBBLE_COLUMN);
    }
}
