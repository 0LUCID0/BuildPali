package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.SnowSmoother;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.SnowBlock;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * {@code /bp edit snowsmooth [iterations] [maxStack]} — WorldEdit's //snowsmooth over the
 * selection (see {@link SnowSmoother}), through the session. Snow is added only where vanilla
 * would let a snow layer stay.
 */
public final class SnowSmoothing {

    public static final int ERR_NO_SELECTION = -1;
    public static final int ERR_TOO_LARGE = -2;

    /** Blocks one run reads (it runs on the server thread). */
    public static final long MAX_VOLUME = 4_000_000L;

    private SnowSmoothing() {}

    /** @return 1 when queued, or a negative {@code ERR_*} code */
    public static int run(ServerPlayerEntity player, int iterations, int maxStack) {
        return run(player, iterations, maxStack, null);
    }

    /** @return 1 when queued over {@code boxOverride} (or selection when null), or a negative {@code ERR_*} code */
    public static int run(ServerPlayerEntity player, int iterations, int maxStack, BlockPos3i[] boxOverride) {
        BlockPos3i min, max;
        boolean[] inside;
        int depth;
        if (boxOverride != null && boxOverride.length == 2) {
            min = BlockPos3i.of(
                Math.min(boxOverride[0].getX(), boxOverride[1].getX()),
                Math.min(boxOverride[0].getY(), boxOverride[1].getY()),
                Math.min(boxOverride[0].getZ(), boxOverride[1].getZ()));
            max = BlockPos3i.of(
                Math.max(boxOverride[0].getX(), boxOverride[1].getX()),
                Math.max(boxOverride[0].getY(), boxOverride[1].getY()),
                Math.max(boxOverride[0].getZ(), boxOverride[1].getZ()));
            long volume = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
            if (volume > MAX_VOLUME) return ERR_TOO_LARGE;
            int width = max.getX() - min.getX() + 1;
            depth = max.getZ() - min.getZ() + 1;
            inside = new boolean[width * depth];
            java.util.Arrays.fill(inside, true);
        } else {
            SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
            if (sel == null || !sel.isComplete()) return ERR_NO_SELECTION;
            min = sel.getMin();
            max = sel.getMax();
            long volume = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
            if (volume > MAX_VOLUME) return ERR_TOO_LARGE;
            int midY = (min.getY() + max.getY()) / 2;
            // the selection as issued: the job may start after the player has moved it on
            int width = max.getX() - min.getX() + 1;
            depth = max.getZ() - min.getZ() + 1;
            inside = new boolean[width * depth];
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < depth; z++) {
                    inside[x * depth + z] = sel.containsPos(BlockPos3i.of(min.getX() + x, midY, min.getZ() + z));
                }
            }
        }
        ServerWorld world = player.getServerWorld();
        SessionEditRunner.apply(player, session -> {
            Map<BlockState, dev.buildpali.api.world.Block> blocks = new HashMap<>();
            Map<dev.buildpali.api.world.Block, BlockState> states = new IdentityHashMap<>();
            BlockPos.Mutable at = new BlockPos.Mutable();
            dev.buildpali.api.world.Block air = new FabricBlockImpl("minecraft:air");
            int changed = SnowSmoother.smooth(
                (x, y, z) -> {
                    BlockState st = world.getBlockState(at.set(x, y, z));
                    if (st.isAir()) return null;
                    return blocks.computeIfAbsent(st, s -> {
                        var b = new FabricBlockImpl(Registries.BLOCK.getId(s.getBlock()).toString(), FabricBlockStates.propertiesOf(s));
                        states.put(b, s);
                        return b;
                    });
                },
                BlockPos3i.of(min.getX(), Math.max(min.getY(), world.getBottomY()), min.getZ()),
                BlockPos3i.of(max.getX(), Math.min(max.getY(), world.getTopY() - 2), max.getZ()),
                (x, z) -> inside[(x - min.getX()) * depth + (z - min.getZ())],
                b -> holdsSnow(world, states.get(b)),
                iterations, maxStack,
                (p, b) -> session.setBlock(p, b == null ? air : b));
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.edit.snowsmooth.done", "count", String.valueOf(changed)), false);
        });
        return 1;
    }

    /** Vanilla's rule for a snow layer on top of {@code below} (SnowBlock#canPlaceAt). */
    static boolean holdsSnow(ServerWorld world, BlockState below) {
        if (below == null) return false;
        if (below.isIn(BlockTags.SNOW_LAYER_CANNOT_SURVIVE_ON)) return false;
        if (below.isIn(BlockTags.SNOW_LAYER_CAN_SURVIVE_ON)) return true;
        if (below.isOf(Blocks.SNOW)) return below.get(SnowBlock.LAYERS) == 8;
        return Block.isFaceFullSquare(below.getCollisionShape(world, BlockPos.ORIGIN), Direction.UP);
    }
}
