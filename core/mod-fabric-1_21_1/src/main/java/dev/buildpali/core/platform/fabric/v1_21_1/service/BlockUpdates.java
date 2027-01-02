package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.io.PlatformBlock;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.FallingBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code /bp edit update [shapes|physics]} — WorldEdit's //update. Edits are written quietly
 * (nothing reacts to its neighbours), which leaves a set line of fences or panes unconnected,
 * stairs straight and walls without their sides. <b>shapes</b> gives every selected block the
 * shape its neighbours call for — the same block, connected — through the session, so it is
 * undone like an edit; a block that couldn't stay where it is (a torch on air) is left alone.
 * <b>physics</b> also wakes the blocks the way placing them would: sand and gravel fall, water
 * and lava flow, redstone recomputes. What physics does then happens over the next ticks and
 * is not in the history.
 */
public final class BlockUpdates {

    public static final int ERR_NO_SELECTION = -1;
    public static final int ERR_TOO_LARGE = -2;

    /** Blocks one update looks at (it runs on the server thread). */
    public static final long MAX_VOLUME = 2_000_000L;

    private BlockUpdates() {}

    /** @return 1 when queued, or a negative {@code ERR_*} code */
    public static int update(ServerPlayerEntity player, boolean physics) {
        return update(player, physics, null);
    }

    /** @return 1 when queued over {@code boxOverride} (or selection when null), or a negative {@code ERR_*} code */
    public static int update(ServerPlayerEntity player, boolean physics, BlockPos3i[] boxOverride) {
        return update(player, physics, boxOverride, false);
    }

    /** The same; {@code quiet} sends no message (a step of another edit, such as re-baking an object). */
    public static int update(ServerPlayerEntity player, boolean physics, BlockPos3i[] boxOverride, boolean quiet) {
        BlockPos3i min, max;
        SelectionService sel = null;
        boolean hasBox = boxOverride != null && boxOverride.length == 2;
        if (hasBox) {
            min = BlockPos3i.of(
                Math.min(boxOverride[0].getX(), boxOverride[1].getX()),
                Math.min(boxOverride[0].getY(), boxOverride[1].getY()),
                Math.min(boxOverride[0].getZ(), boxOverride[1].getZ()));
            max = BlockPos3i.of(
                Math.max(boxOverride[0].getX(), boxOverride[1].getX()),
                Math.max(boxOverride[0].getY(), boxOverride[1].getY()),
                Math.max(boxOverride[0].getZ(), boxOverride[1].getZ()));
        } else {
            sel = BuildPaliCoreFabricMod.getPlayerSelection(player.getUuidAsString());
            if (sel == null || !sel.isComplete()) return ERR_NO_SELECTION;
            min = sel.getMin();
            max = sel.getMax();
        }
        final SelectionService activeSel = hasBox ? null : sel;
        long volume = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
        if (volume > MAX_VOLUME) return ERR_TOO_LARGE;
        ServerWorld world = player.getServerWorld();
        SessionEditRunner.inOrder(player, () -> {
            AsyncEditSession session = SessionEditRunner.newSession(player);
            List<BlockPos> awake = new ArrayList<>();
            int reshaped = 0;
            BlockPos.Mutable at = new BlockPos.Mutable();
            for (int x = min.getX(); x <= max.getX(); x++) {
                for (int y = Math.max(min.getY(), world.getBottomY()); y <= Math.min(max.getY(), world.getTopY() - 1); y++) {
                    for (int z = min.getZ(); z <= max.getZ(); z++) {
                        BlockPos3i p = BlockPos3i.of(x, y, z);
                        if (activeSel != null && !activeSel.containsPos(p)) continue;
                        BlockState state = world.getBlockState(at.set(x, y, z));
                        if (state.isAir()) continue;
                        if (physics) awake.add(at.toImmutable());
                        BlockState shaped = Block.postProcessState(state, world, at);
                        if (shaped == state || !shaped.isOf(state.getBlock())) continue;
                        BlockEntity be = state.hasBlockEntity() ? world.getBlockEntity(at) : null;
                        NbtCompound nbt = be != null ? be.createNbtWithId(world.getRegistryManager()) : null;
                        session.setBlock(p, new PlatformBlock(Registries.BLOCK.getId(shaped.getBlock()).toString(),
                            FabricBlockStates.propertiesOf(shaped), nbt));
                        reshaped++;
                    }
                }
            }
            final int count = reshaped;
            return session.commit().whenComplete((r, e) -> world.getServer().execute(() -> {
                if (e != null) return;   // cancelled
                awake.forEach(pos -> wake(world, pos));
                if (!quiet) player.sendMessage(BuildPaliCoreFabricMod.msg(physics ? "msg.edit.update.physics" : "msg.edit.update.shapes",
                    "count", String.valueOf(count), "woken", String.valueOf(awake.size())), false);
            }));
        });
        return 1;
    }

    /** What placing the block would have set off, without placing it again. */
    private static void wake(ServerWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        if (state.isAir()) return;
        world.updateNeighbor(pos, state.getBlock(), pos);
        if (state.getBlock() instanceof FallingBlock) world.scheduleBlockTick(pos, state.getBlock(), 2);
        FluidState fluid = state.getFluidState();
        if (!fluid.isEmpty()) world.scheduleFluidTick(pos, fluid.getFluid(), fluid.getFluid().getTickRate(world));
    }
}
