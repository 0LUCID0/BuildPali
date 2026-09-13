package dev.buildpali.core.platform.fabric.v1_21_1.service;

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

    /**
     * @param radius blocks from the caller, or negative for everywhere
     * @return the entries rolled back (0: nothing matched, and the caller was told)
     */
    public static int rollback(ServerPlayerEntity caller, String targetId, String targetName, int minutes, int radius) {
        var history = CommandServices.getHistoryService();
        if (history == null) return 0;
        long since = System.currentTimeMillis() - minutes * 60_000L;
        BlockPos3i at = BlockPos3i.of(caller.getBlockX(), caller.getBlockY(), caller.getBlockZ());
        Block air = new FabricBlockImpl("minecraft:air");

        Map<BlockPos3i, Block> restore = new LinkedHashMap<>();
        int entries = 0;
        List<ChangeSet> list = history.undoList(targetId, 100_000);   // newest first
        for (ChangeSet cs : list) {
            if (cs.getTimestampMillis() < since) break;
            boolean[] touched = {false};
            forEachChange(cs, (p, change) -> {
                if (!near(p, at, radius)) return;
                Block before = change.getBefore();
                restore.put(p, before != null ? before : air);   // an older entry's "before" wins
                touched[0] = true;
            });
            if (touched[0]) entries++;
        }
        if (restore.isEmpty()) {
            caller.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.rollback.none",
                "player", targetName, "minutes", String.valueOf(minutes)), false);
            return 0;
        }
        SessionEditRunner.apply(caller, session -> restore.forEach(session::setBlock));
        int blocks = restore.size(), count = entries;
        caller.sendMessage(BuildPaliCoreFabricMod.msg("msg.history.rollback.done",
            "player", targetName, "entries", String.valueOf(count), "blocks", String.valueOf(blocks)), false);
        return count;
    }
}
