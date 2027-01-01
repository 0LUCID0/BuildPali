package dev.buildpali.core.platform.fabric.v1_21_1.service.history;

import dev.buildpali.core.logic.history.HistoryServiceImpl;
import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.history.ChangeSetImpl;
import dev.buildpali.core.logic.history.CompoundChangeSet;
import dev.buildpali.core.logic.history.DiskBackedChangeSet;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/**
 * FastAsyncWorldEdit's //history rollback: another player's recent edits, taken back. Each of
 * their history entries from the last {@code minutes} — with a radius, only its blocks that
 * near you — has its blocks put back as they were before it, newest first, so a block several
 * of them changed ends as it was before the oldest. The rollback is yours: it goes through your
 * session, so you can undo it, and their own history is left as it was.
 */
public final class HistoryRollback {

    private HistoryRollback() {}

    /** Every block change {@code cs} made in {@code world}, a compound's children included. */
    public static void forEachChange(ServerWorld world, ChangeSet cs, BiConsumer<BlockPos3i, ChangeSetImpl.BlockChange> out) {
        ArrayDeque<ChangeSet> todo = new ArrayDeque<>();
        todo.add(cs);
        while (!todo.isEmpty()) {
            ChangeSet c = todo.poll();
            if (c instanceof DiskBackedChangeSet disk) c = disk.materialize();
            if (c instanceof CompoundChangeSet compound) todo.addAll(compound.getChildren());
            if (!(c instanceof ChangeSetImpl impl) || !impl.isIn(world.getRegistryKey().getValue().toString())) continue;
            impl.getBlockChangesInternal().forEach(out);
        }
    }

    /** Whether {@code p} is within {@code radius} of {@code at}; a negative radius is everywhere. */
    public static boolean near(BlockPos3i p, BlockPos3i at, int radius) {
        if (radius < 0) return true;
        long dx = p.getX() - at.getX(), dy = p.getY() - at.getY(), dz = p.getZ() - at.getZ();
        return dx * dx + dy * dy + dz * dz <= BlockSampling.reachSquared(radius);
    }

    /** When each caller last rolled back each player ("caller:target" -> ms): a rerun stops there. */
    private static final Map<String, Long> LAST_ROLLBACK = new ConcurrentHashMap<>();

    /**
     * @param radius blocks from the caller, or negative for everywhere
     * @return the entries rolled back (0: nothing matched, and the caller was told)
     */
    public static int rollback(ServerPlayerEntity caller, String targetId, String targetName, int minutes, int radius) {
        BlockPos3i at = BlockPos3i.of(caller.getBlockX(), caller.getBlockY(), caller.getBlockZ());
        return apply(caller, targetId, targetName, minutes, p -> near(p, at, radius), false, at, radius);
    }

    /**
     * Rollback ({@code rerun} false): {@code targetId}'s entries of the last {@code minutes}, their
     * blocks that {@code where} takes put back as they were before them (the oldest entry's
     * "before" wins). Rerun (FastAsyncWorldEdit's //history rerun): the same blocks as those edits
     * left them (the newest "after" wins) - the undoing of a rollback, place by place.
     */
    public static int apply(ServerPlayerEntity caller, String targetId, String targetName, int minutes,
                            Predicate<BlockPos3i> where, boolean rerun) {
        return apply(caller, targetId, targetName, minutes, where, rerun, null, -1);
    }

    private static int apply(ServerPlayerEntity caller, String targetId, String targetName, int minutes,
                             Predicate<BlockPos3i> where, boolean rerun, BlockPos3i center, int radius) {
        var history = CommandServices.getHistoryService();
        if (history == null) return 0;
        long now = System.currentTimeMillis();
        long since = now - minutes * 60_000L;
        String key = caller.getUuidAsString() + ":" + targetId;
        long until = rerun ? LAST_ROLLBACK.getOrDefault(key, Long.MAX_VALUE) : Long.MAX_VALUE;
        Block air = new FabricBlockImpl("minecraft:air");

        Map<BlockPos3i, Block> put = new LinkedHashMap<>();
        Map<BlockPos3i, Block> left = new HashMap<>();   // what edits from before a restart left where they are taken back
        int entries = 0, kept = 0;
        if (!rerun && history instanceof HistoryServiceImpl) {
            // taken back as if never made: cells other players changed after them stay theirs
            HistoryServiceImpl.RollbackPlan plan = ((HistoryServiceImpl) history).rollbackPlan(
                caller.getServerWorld().getRegistryKey().getValue().toString(), targetId, since, until, where,
                center == null ? null : cs -> !(cs instanceof DiskBackedChangeSet)
                    || ((DiskBackedChangeSet) cs).intersectsSphere(center.getX(), center.getY(), center.getZ(), radius));
            put.putAll(plan.writes);
            left.putAll(plan.left);
            entries = plan.entries;
            kept = plan.kept;
        } else {
            List<ChangeSet> list = history.undoList(targetId, 100_000);   // newest first
            for (ChangeSet cs : list) {
                long t = cs.getTimestampMillis();
                if (t < since) break;
                if (t >= until) continue;
                if (center != null && cs instanceof DiskBackedChangeSet disk
                        && !disk.intersectsSphere(center.getX(), center.getY(), center.getZ(), radius)) {
                    continue;
                }
                boolean[] touched = {false};
                forEachChange(caller.getServerWorld(), cs, (p, change) -> {
                    if (!where.test(p)) return;
                    if (rerun) {
                        Block after = change.getAfter();
                        put.putIfAbsent(p, after != null ? after : air);   // the newest "after" wins
                        if (isFromBefore(cs)) left.put(p, change.getBefore());
                        else left.remove(p);
                    } else {
                        Block before = change.getBefore();
                        put.put(p, before != null ? before : air);   // an older entry's "before" wins
                    }
                    touched[0] = true;
                });
                if (touched[0]) entries++;
            }
        }
        String kind = rerun ? "rerun" : "rollback";
        if (kept > 0) {
            caller.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.rollback.kept_others",
                "player", targetName, "count", String.valueOf(kept)), false);
        }
        int changed = dropChangedSince(caller, put, left);
        if (put.isEmpty() && kept + changed > 0) return 0;
        if (put.isEmpty()) {
            caller.sendMessage(BuildPaliCoreFabricMod.msg("msg.history." + kind + ".none",
                "player", targetName, "minutes", String.valueOf(minutes)), false);
            return 0;
        }
        if (!rerun) LAST_ROLLBACK.put(key, now);
        SessionEditRunner.putBack(caller, session -> put.forEach(session::setBlock));
        int blocks = put.size(), count = entries;
        caller.sendMessage(BuildPaliCoreFabricMod.msg("msg.history." + kind + ".done",
            "player", targetName, "entries", String.valueOf(count), "blocks", String.valueOf(blocks)), false);
        return count;
    }

    private static boolean isFromBefore(ChangeSet cs) {
        return cs instanceof DiskBackedChangeSet disk && disk.isFromBefore();
    }

    /** Leaves the cells that changed since an edit from before a restart, and tells the caller how many. */
    private static int dropChangedSince(ServerPlayerEntity caller, Map<BlockPos3i, Block> put, Map<BlockPos3i, Block> left) {
        if (left.isEmpty()) return 0;
        FabricWorldAccess world = new FabricWorldAccess(caller.getServerWorld());
        int changed = HistoryServiceImpl.dropChangedSince(put, left, world::getBlock);
        if (changed > 0) caller.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.changed_since", "count", changed), false);
        return changed;
    }

    /**
     * Selectively rolls back a specific Job/CompoundChangeSet (such as an AI build job)
     * for the caller without rolling back any newer human edits that occurred afterwards.
     * Interleaved human edits at the same coordinates are preserved.
     *
     * @param caller the player performing the rollback
     * @param targetJobTag specific tag/jobId in description, or null/"latest" for latest AI job
     * @return number of blocks restored (or 0 if not found / empty)
     */
    public static int rollbackJob(ServerPlayerEntity caller, String targetJobTag) {
        var history = CommandServices.getHistoryService();
        if (history == null || caller == null) return 0;
        String playerId = caller.getUuidAsString();
        List<ChangeSet> list = history.undoList(playerId, 100_000);   // newest first
        if (list.isEmpty()) {
            caller.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.rollback.job.none"), false);
            return 0;
        }

        ChangeSet targetCs = null;
        Set<BlockPos3i> newerPositions = new HashSet<>();

        for (ChangeSet cs : list) {
            String desc = cs.getDescription();
            boolean matches = false;
            if (targetJobTag == null || targetJobTag.isBlank() || "latest".equalsIgnoreCase(targetJobTag)) {
                if (desc != null && (desc.startsWith("AI") || desc.contains("ai_job:") || desc.contains("AI Build") || desc.contains("AI Plan") || desc.contains("job_"))) {
                    matches = true;
                }
            } else {
                if (desc != null && desc.contains(targetJobTag)) {
                    matches = true;
                }
            }

            if (matches) {
                targetCs = cs;
                break;
            } else {
                // cs is newer than the target job -> human edit done after the AI job!
                forEachChange(caller.getServerWorld(), cs, (p, change) -> newerPositions.add(p));
            }
        }

        if (targetCs == null) {
            caller.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.rollback.job.not_found",
                "tag", targetJobTag != null ? targetJobTag : "AI"), false);
            return 0;
        }

        Block air = new FabricBlockImpl("minecraft:air");
        Map<BlockPos3i, Block> put = new LinkedHashMap<>();
        int[] preserved = {0};
        Map<BlockPos3i, Block> left = new HashMap<>();
        boolean fromBefore = isFromBefore(targetCs);

        forEachChange(caller.getServerWorld(), targetCs, (p, change) -> {
            if (newerPositions.contains(p)) {
                // Human edit touched this coordinate after the AI job: preserve human work!
                preserved[0]++;
            } else {
                Block before = change.getBefore();
                put.put(p, before != null ? before : air);
                if (fromBefore) left.put(p, change.getAfter());
            }
        });
        if (dropChangedSince(caller, put, left) > 0 && put.isEmpty()) return 0;

        if (put.isEmpty()) {
            caller.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.rollback.job.overwritten",
                "preserved", String.valueOf(preserved[0])), false);
            return 0;
        }

        SessionEditRunner.putBack(caller, session -> put.forEach(session::setBlock));
        int blocks = put.size();
        caller.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.rollback.job.done",
            "blocks", String.valueOf(blocks), "preserved", String.valueOf(preserved[0])), false);
        return blocks;
    }
}
