package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.PlayerEditState;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.logic.edit.terrain.GroundColumn;
import dev.buildpali.core.logic.edit.terrain.TerrainSlope;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.HeldResult;
import dev.buildpali.core.platform.fabric.v1_21_1.command.JobFootprint;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.EditJob;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditLimits;
import dev.buildpali.core.platform.fabric.v1_21_1.service.PatternBindings;
import dev.buildpali.core.platform.fabric.v1_21_1.service.UtilEditEngine;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.UnifiedHistoryService;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;

import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;

/**
 * Runs an edit whose changes are worked out first (the slope, the path, a surface) as the player's next job, off the
 * server thread: it reads the world after the edits issued before it, and keeps to the player's masks and block limit.
 */
final class PlannedEdit {

    /** Changes in one such edit, when the player's own limit allows more: they are all held until the last is known. */
    private static final int MAX_CHANGES = 2_000_000;

    /** What a plan works with: {@code ground} reads the world as it was before the edit, {@code world} loads ahead. */
    record Work(AsyncEditSession session, GroundColumn.Blocks ground, FabricWorldAccess world, int limit) {}

    /** Works out the changes; null when there are more than the limit. */
    interface Plan {
        List<TerrainSlope.Write> writes(Work work);
    }

    /** What the player reads after {@code count} changed blocks. */
    interface Done {
        Text text(int count);
    }

    /**
     * One such edit, as it was asked for.
     *
     * @param name     what the job list calls it
     * @param area     where it may write
     * @param at       where the mask's relative parts are bound
     * @param maskText the edit's own {@code mask=}, or null
     * @param pattern  the block of the writes that are surface; null when the plan has none
     * @param tooLarge message key for more changes than allowed, with {@code {max}}
     */
    record Request(String name, JobFootprint area, BlockPos3i at, String maskText, Pattern pattern, Plan plan, Done done,
                   String tooLarge) {}

    private PlannedEdit() {}

    /** The most blocks one such edit of {@code player} may change. */
    static int limit(ServerPlayerEntity player) {
        return Math.min(MAX_CHANGES, EditLimits.of(player).maxBlocksPerEdit());
    }

    /** The columns at most {@code margin} from the box of {@code points}, at every height. */
    static JobFootprint around(ServerWorld world, List<BlockPos3i> points, int margin) {
        int x1 = Integer.MAX_VALUE, z1 = Integer.MAX_VALUE, x2 = Integer.MIN_VALUE, z2 = Integer.MIN_VALUE;
        for (BlockPos3i p : points) {
            x1 = Math.min(x1, p.getX());
            z1 = Math.min(z1, p.getZ());
            x2 = Math.max(x2, p.getX());
            z2 = Math.max(z2, p.getZ());
        }
        return JobFootprint.box(world.getRegistryKey().getValue().toString(), x1, world.getBottomY(), z1, x2, world.getTopY(), z2,
            margin);
    }

    /** Starts or queues the edit; 0 when it is refused at once, which the player has been told. */
    static int run(ServerCommandSource source, ServerPlayerEntity player, Request edit) {
        if (!SessionEditRunner.allows(player, 0)) return 0;   // as many jobs as the player's group may have
        ServerWorld world = player.getServerWorld();
        String playerId = player.getUuidAsString();
        long seed = SessionEditRunner.seedFor(playerId);
        try {
            UtilEditEngine.resolvePlayerMask(player, new FabricWorldAccess(world), edit.at, edit.maskText, seed);
        } catch (RuntimeException e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message",
                BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_mask", "detail", e)));
            return 0;
        }
        int limit = limit(player);
        var selected = BuildPaliCoreFabricMod.getPlayerSelection(playerId);   // it may change before the job starts
        BlockPos3i pos1 = selected == null ? null : selected.getPos1(), pos2 = selected == null ? null : selected.getPos2();
        var selectionBefore = UnifiedHistoryService.snapshot(playerId);
        HeldResult held = HeldResult.startOf(source);
        PlayerWorkQueue jobs = PlayerWorkQueue.getOrCreate(playerId);
        jobs.startJob(edit.area, edit.name, -1, slot -> {
            UnifiedHistoryService.jobStarting(playerId, selectionBefore);
            CompletableFuture.runAsync(() -> {
                EditJob job;
                try {
                    job = EditJob.start(source, player, world, jobs, slot::release, EditJob.newId(player), held, edit.name);
                } catch (Throwable e) {   // an Error too: a job that never frees its place stops the player's queue
                    slot.release();
                    throw e;
                }
                try {
                    PatternBindings.bindFor(player, pos1);
                    if (pos1 != null && pos2 != null) PlayerEditState.bindSelection(playerId, pos1, pos2);
                    write(job, SessionEditRunner.session(playerId, job.queue, job.world, seed), player, edit, limit, seed);
                } catch (CancellationException e) {
                    job.done(0, null);
                } catch (Throwable e) {
                    job.failed(e);
                }
            });
        });
        return 1;
    }

    private static void write(EditJob job, AsyncEditSession session, ServerPlayerEntity player, Request edit, int limit, long seed) {
        WorldAccess reads = session.preEditView(job.world);
        Mask mask = UtilEditEngine.resolvePlayerMask(player, reads, edit.at, edit.maskText, seed);
        List<TerrainSlope.Write> writes = edit.plan.writes(new Work(session, (x, y, z) -> {
            job.stopIfCancelled();
            return reads.getBlockSnapshot(x, y, z);
        }, job.world, limit));
        job.stopIfCancelled();
        if (writes == null) {
            job.refused(BuildPaliCoreFabricMod.msg(edit.tooLarge, "max", limit));
            return;
        }
        job.expect(writes.size());
        Block air = ShapeBlockResolver.resolveBlock("minecraft:air");
        int count = 0;
        for (TerrainSlope.Write w : writes) {
            if (job.cancelled()) break;   // what the session holds already is committed below, so that it can be undone
            if (mask != null) {
                Block now = reads.getBlock(w.pos);
                if (!mask.test(w.pos, now == null || now.getId() == null ? "minecraft:air" : now.getId())) continue;
            }
            if (w.surface) session.setBlockWithPattern(w.pos, edit.pattern);
            else session.setBlock(w.pos, w.block == null ? air : w.block);
            count++;
        }
        int changed = count;
        session.commit().whenComplete((r, e) -> {
            if (e != null) job.failed(e);
            else job.done(changed, edit.done.text(changed));
        });
    }
}
