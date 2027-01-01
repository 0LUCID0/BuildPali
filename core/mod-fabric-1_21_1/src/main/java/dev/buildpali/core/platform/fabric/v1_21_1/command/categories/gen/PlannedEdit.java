package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.logic.edit.terrain.TerrainSlope;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditLimits;
import dev.buildpali.core.platform.fabric.v1_21_1.service.UtilEditEngine;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.List;
import java.util.function.IntConsumer;

/**
 * Runs an edit whose changes are worked out from the ground first (the slope, the path): reads the world after the
 * edits issued before it, keeps to the player's masks and block limit, and reports.
 */
final class PlannedEdit {

    /** Changes in one such edit, when the player's own limit allows more: they are worked out in one go. */
    private static final int MAX_CHANGES = 2_000_000;

    /** Works out the changes; null when there are more than {@code limit}. */
    interface Plan {
        List<TerrainSlope.Write> writes(AsyncEditSession session, WorldAccess world, int limit);
    }

    /** What the player reads after {@code count} changed blocks. */
    interface Done {
        net.minecraft.text.Text text(int count);
    }

    private PlannedEdit() {}

    /**
     * Queues or runs the edit.
     *
     * @param at       where the mask's relative parts are bound
     * @param maskText this edit's own {@code mask=}, or null
     * @param pattern  the block of the writes that are surface; null when the plan has none
     * @param tooLarge message key for more changes than allowed, with {@code {max}}
     * @return 1 when blocks change or the edit is queued
     */
    static int run(ServerCommandSource source, ServerPlayerEntity player, BlockPos3i at, String maskText, Pattern pattern,
                   Plan plan, Done done, String tooLarge) {
        ServerWorld world = player.getServerWorld();
        String playerId = player.getUuidAsString();
        long seed = SessionEditRunner.seedFor(playerId);
        try {
            UtilEditEngine.resolvePlayerMask(player, new FabricWorldAccess(world), at, maskText, seed);
        } catch (RuntimeException e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message",
                BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_mask", "detail", e)));
            return 0;
        }
        int limit = Math.min(MAX_CHANGES, EditLimits.of(player).maxBlocksPerEdit());
        IntConsumer report = count -> player.sendMessage(
            count < 0 ? BuildPaliCoreFabricMod.msg(tooLarge, "max", limit) : done.text(count), false);
        // the ground is read as the player's next job, after the edits issued before this one
        int changed = SessionEditRunner.reporting(report, () -> SessionEditRunner.applyReading(player, session -> {
            WorldAccess reads = session.preEditView(FabricWorldAccess.forPlayer(world, playerId));
            Mask mask = UtilEditEngine.resolvePlayerMask(player, reads, at, maskText, seed);
            List<TerrainSlope.Write> writes = plan.writes(session, reads, limit);
            return writes == null ? -1 : write(session, writes, pattern, mask, reads);
        }));
        if (changed == SessionEditRunner.QUEUED) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.edit.queued"), false);
            return 1;
        }
        report.accept(changed);
        return changed > 0 ? 1 : 0;
    }

    private static int write(AsyncEditSession session, List<TerrainSlope.Write> writes, Pattern pattern, Mask mask,
                             WorldAccess reads) {
        Block air = ShapeBlockResolver.resolveBlock("minecraft:air");
        int count = 0;
        for (TerrainSlope.Write w : writes) {
            if (mask != null) {
                Block now = reads.getBlock(w.pos);
                if (!mask.test(w.pos, now == null || now.getId() == null ? "minecraft:air" : now.getId())) continue;
            }
            if (w.surface) session.setBlockWithPattern(w.pos, pattern);
            else session.setBlock(w.pos, w.block == null ? air : w.block);
            count++;
        }
        return count;
    }
}
