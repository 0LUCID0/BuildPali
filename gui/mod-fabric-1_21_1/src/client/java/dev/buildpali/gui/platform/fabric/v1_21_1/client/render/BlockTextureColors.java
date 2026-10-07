package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.core.logic.edit.Oklab;
import dev.buildpali.core.logic.texture.FaceFeatures;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ExperienceDroppingBlock;
import net.minecraft.block.FallingBlock;
import net.minecraft.block.InfestedBlock;
import net.minecraft.block.RedstoneOreBlock;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.EmptyBlockView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * What a block looks like, as one colour: its top face's representative colour from {@link BlockFaceTable}
 * (tinted as grass and leaves are, averaged in linear light), so it follows the loaded resource pack. {@link #buildingBlocks()} are the plain building blocks a gradient may step through:
 * opaque full cubes that don't fall, hold no block entity and aren't ores.
 */
public final class BlockTextureColors {

    private static final Set<String> NOT_FOR_BUILDING = Set.of(
        "minecraft:bedrock", "minecraft:barrier", "minecraft:command_block", "minecraft:chain_command_block",
        "minecraft:repeating_command_block", "minecraft:structure_block", "minecraft:jigsaw",
        "minecraft:reinforced_deepslate", "minecraft:budding_amethyst", "minecraft:spawner",
        "minecraft:trial_spawner", "minecraft:vault");

    private static volatile List<Block> building;

    private BlockTextureColors() {}

    /** The block's colour as 0xRRGGBB, or -1 when its texture can't be read. */
    public static int color(Block block) {
        if (block == null) return -1;
        BlockState state = block.getDefaultState();
        FaceFeatures f = BlockFaceTable.face(state, Direction.UP);
        if (f == null || f.rgb < 0) {
            for (Direction d : Direction.values()) {
                f = BlockFaceTable.face(state, d);
                if (f != null && f.rgb >= 0) break;
            }
        }
        return f == null ? -1 : f.rgb;
    }

    /** The plain building blocks (see the class note), in registry order. */
    public static List<Block> buildingBlocks() {
        List<Block> known = building;
        if (known != null) return known;
        List<Block> out = new ArrayList<>();
        for (Block b : Registries.BLOCK) {
            String id = Registries.BLOCK.getId(b).toString();
            BlockState st = b.getDefaultState();
            if (NOT_FOR_BUILDING.contains(id) || st.hasBlockEntity() || b instanceof FallingBlock
                    || b instanceof ExperienceDroppingBlock || b instanceof RedstoneOreBlock || b instanceof InfestedBlock) {
                continue;
            }
            try {
                if (!st.isOpaqueFullCube(EmptyBlockView.INSTANCE, BlockPos.ORIGIN)) continue;
            } catch (RuntimeException e) {
                continue;
            }
            out.add(b);
        }
        building = Collections.unmodifiableList(out);
        return building;
    }

    /** The building block {@code ok} accepts whose colour is nearest {@code rgb}, or null. */
    public static Block nearest(int rgb, Predicate<Block> ok) {
        double[] want = Oklab.fromRgb(rgb);
        Block best = null;
        double bestD = Double.MAX_VALUE;
        for (Block b : buildingBlocks()) {
            if (ok != null && !ok.test(b)) continue;
            int c = color(b);
            if (c < 0) continue;
            double d = Oklab.pickDistanceSq(want, Oklab.fromRgbCached(c));
            if (d < bestD) {
                bestD = d;
                best = b;
            }
        }
        return best;
    }

    /** How far apart two colours look, as the server's colour patterns measure it ({@link Oklab}). */
    public static double distance(int a, int c) {
        return Oklab.distance(a, c);
    }
}
