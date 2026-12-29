package dev.buildpali.core.platform.fabric.v1_21_1.object;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.Map;

/** Grass over the dirt a tree stood on, once the tree has gone: a trunk turns the grass under it to dirt. */
final class TreeFooting {

    private static final Block GRASS = dev.buildpali.api.world.impl.SimpleBlock.of("minecraft:grass_block");

    private TreeFooting() {}

    /**
     * The dirt blocks to turn to grass when {@code writes} take a tree out of {@code world}: those right under a log
     * that goes, with grass beside them. Read before the writes land.
     */
    static Map<BlockPos3i, Block> regrown(ServerWorld world, Map<BlockPos3i, Block> writes) {
        Map<BlockPos3i, Block> grass = new HashMap<>();
        for (Map.Entry<BlockPos3i, Block> w : writes.entrySet()) {
            if (!Block.isAirId(w.getValue().getId())) continue;
            BlockPos at = new BlockPos(w.getKey().getX(), w.getKey().getY(), w.getKey().getZ()), under = at.down();
            BlockPos3i below = new BlockPos3i(under.getX(), under.getY(), under.getZ());
            if (writes.containsKey(below) || !world.getBlockState(at).isIn(BlockTags.LOGS)
                || !world.getBlockState(under).isOf(Blocks.DIRT) || !grassBeside(world, under)) continue;
            grass.put(below, GRASS);
        }
        return grass;
    }

    private static boolean grassBeside(ServerWorld world, BlockPos dirt) {
        for (BlockPos p : BlockPos.iterate(dirt.add(-1, -1, -1), dirt.add(1, 1, 1))) {
            if (world.getBlockState(p).isOf(Blocks.GRASS_BLOCK)) return true;
        }
        return false;
    }
}
