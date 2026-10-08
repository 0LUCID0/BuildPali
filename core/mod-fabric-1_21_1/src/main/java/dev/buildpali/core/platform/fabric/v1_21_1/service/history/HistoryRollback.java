package dev.buildpali.core.platform.fabric.v1_21_1.service.history;

import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.history.ChangeSetImpl;
import dev.buildpali.core.logic.history.CompoundChangeSet;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * FastAsyncWorldEdit's //history rollback: another player's recent edits, taken back. Each of
 * their history entries from the last {@code minutes} — with a radius, only its blocks that
 * near you — has its blocks put back as they were before it, newest first, so a block several
 * of them changed ends as it was before the oldest. The rollback is yours: it goes through your
 * session, so you can undo it, and their own history is left as it was.
 */
public final class HistoryRollback {

    private HistoryRollback() {}

    /** Every block change in {@code cs}, a compound's children included. */
    public static void forEachChange(ChangeSet cs, java.util.function.BiConsumer<BlockPos3i, ChangeSetImpl.BlockChange> out) {
        ArrayDeque<ChangeSet> todo = new ArrayDeque<>();
        todo.add(cs);
        while (!todo.isEmpty()) {
            ChangeSet c = todo.poll();
            if (c instanceof CompoundChangeSet compound) todo.addAll(compound.getChildren());
            if (!(c instanceof ChangeSetImpl impl)) continue;
            impl.getBlockChangesInternal().forEach(out);
        }
    }

    /** Whether {@code p} is within {@code radius} of {@code at}; a negative radius is everywhere. */
    public static boolean near(BlockPos3i p, BlockPos3i at, int radius) {
        if (radius < 0) return true;
        long dx = p.getX() - at.getX(), dy = p.getY() - at.getY(), dz = p.getZ() - at.getZ();
        return dx * dx + dy * dy + dz * dz <= (long) radius * radius;
    }

    /** When each caller last rolled back each player ("caller:target" -> ms): a rerun stops there. */
    private static final Map<String, Long> LAST_ROLLBACK = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * @param radius blocks from the caller, or negative for everywhere
     * @return the entries rolled back (0: nothing matched, and the caller was told)
     */
    public static int rollback(ServerPlayerEntity caller, String targetId, String targetName, int minutes, int radius) {
        BlockPos3i at = BlockPos3i.of(caller.getBlockX(), caller.getBlockY(), caller.getBlockZ());
        return apply(caller, targetId, targetName, minutes, p -> near(p, at, radius), false);
    }

    /**
     * Rollback ({@code rerun} false): {@code targetId}'s entries of the last {@code minutes}, their
     * blocks that {@code where} takes put back as they were before them (the oldest entry's
     * "before" wins). Rerun (FastAsyncWorldEdit's //history rerun): the same blocks as those edits
     * left them (the newest "after" wins) - the undoing of a rollback, place by place. A rerun only
     * reads entries from before the caller's last rollback of that player, so the rollback itself
     * (in the caller's own history when it was their own edits) isn't what gets re-run.
     * Either goes through the caller's session: undoable, the target's history untouched.
     *
     * @return the entries used (0: nothing matched, and the caller was told)
     */
    public static int apply(ServerPlayerEntity caller, String targetId, String targetName, int minutes,
                            java.util.function.Predicate<BlockPos3i> where, boolean rerun) {
        var history = CommandServices.getHistoryService();
        if (history == null) return 0;
        long now = System.currentTimeMillis();
        long since = now - minutes * 60_000L;
        String key = caller.getUuidAsString() + ":" + targetId;
        long until = rerun ? LAST_ROLLBACK.getOrDefault(key, Long.MAX_VALUE) : Long.MAX_VALUE;
        Block air = new FabricBlockImpl("minecraft:air");

        Map<BlockPos3i, Block> put = new LinkedHashMap<>();
        int entries = 0;
        List<ChangeSet> list = history.undoList(targetId, 100_000);   // newest first
        for (ChangeSet cs : list) {
            long t = cs.getTimestampMillis();
            if (t < since) break;
            if (t >= until) continue;
            boolean[] touched = {false};
            forEachChange(cs, (p, change) -> {
                if (!where.test(p)) return;
                if (rerun) {
                    Block after = change.getAfter();
                    put.putIfAbsent(p, after != null ? after : air);   // the newest "after" wins
                } else {
                    Block before = change.getBefore();
                    put.put(p, before != null ? before : air);   // an older entry's "before" wins
                }
                touched[0] = true;
            });
            if (touched[0]) entries++;
        }
        String kind = rerun ? "rerun" : "rollback";
        if (put.isEmpty()) {
            caller.sendMessage(BuildPaliCoreFabricMod.msg("msg.history." + kind + ".none",
                "player", targetName, "minutes", String.valueOf(minutes)), false);
            return 0;
        }
        if (!rerun) LAST_ROLLBACK.put(key, now);
        SessionEditRunner.apply(caller, session -> put.forEach(session::setBlock));
        int blocks = put.size(), count = entries;
        caller.sendMessage(BuildPaliCoreFabricMod.msg("msg.history." + kind + ".done",
            "player", targetName, "entries", String.valueOf(count), "blocks", String.valueOf(blocks)), false);
        return count;
    }
}
