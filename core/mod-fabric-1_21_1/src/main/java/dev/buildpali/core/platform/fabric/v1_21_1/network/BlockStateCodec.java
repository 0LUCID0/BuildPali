package dev.buildpali.core.platform.fabric.v1_21_1.network;
import net.minecraft.block.Blocks;


import net.minecraft.block.BlockState;
import net.minecraft.block.Block;
import net.minecraft.registry.Registries;

/**
 * Utility to encode/decode BlockState to an integer id suitable for network transport.
 * Current strategy: encode the block's registry raw id and decode to the block's default state.
 * This intentionally keeps the wire format compact. If per-state properties are needed,
 * extend this codec to include property encoding.
 */
public final class BlockStateCodec {
    private BlockStateCodec() {}

    public static int encode(BlockState state) {
        if (state == null) return 0;
        Block block = state.getBlock();
        return Registries.BLOCK.getRawId(block);
    }

    public static BlockState decode(int id) {
        Block block = Registries.BLOCK.get(id);
        if (block == null) return Blocks.AIR.getDefaultState();
        return block.getDefaultState();
    }
}

