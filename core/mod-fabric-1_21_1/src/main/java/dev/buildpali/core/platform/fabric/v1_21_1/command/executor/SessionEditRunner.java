package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.logic.edit.operation.BatchQueueImpl;
import dev.buildpali.core.logic.edit.operation.HistoryAwareBatchQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.concurrency.FabricScheduler;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.List;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Runs an arbitrary batch of block writes for a player through an
 * {@link AsyncEditSession} — i.e. batched and recorded to history
 * (undoable / non-destructive) — instead of writing to the world directly.
 *
 * <p>Use for any code path that previously called {@code world.setBlockState}
 * from a {@code /bp} command. Wrap several such calls between
 * {@code /bp history stroke begin|end} to collapse them into one undo step.</p>
 */
public final class SessionEditRunner {

    private static final Logger LOGGER = Logger.getLogger(SessionEditRunner.class.getName());

    private SessionEditRunner() {}

    /** One block write: position + block id ("minecraft:stone", "air", …). */
    public record Change(BlockPos3i pos, String blockId) {}

    /** Creates a fresh history-aware session for the player. Callers buffer then {@code commit()}. */
    public static AsyncEditSession newSession(ServerPlayerEntity player) {
        String playerId = player.getUuidAsString();
        ServerWorld world = (ServerWorld) player.getWorld();
        Scheduler scheduler = new FabricScheduler(player.getServer());
        WorldAccess worldAccess = new FabricWorldAccess(world,
            dev.buildpali.core.platform.fabric.v1_21_1.util.PlacementPhysics.isEnabled(playerId));
        HistoryService history = CommandServices.getHistoryService();
        BatchQueue batchQueue = history != null
            ? new HistoryAwareBatchQueue(scheduler, worldAccess, history, true)
            : new BatchQueueImpl(scheduler, worldAccess);
        return new AsyncEditSession(playerId, batchQueue);
    }

    /**
     * Applies {@code changes} through a session.
     *
     * @return number of writes queued, or -1 on failure.
     */
    public static int apply(ServerPlayerEntity player, List<Change> changes) {
        if (player == null || changes == null || changes.isEmpty()) return 0;
        try {
            AsyncEditSession session = newSession(player);
            for (Change c : changes) {
                if (c == null || c.pos() == null) continue;
                String id = c.blockId() == null || c.blockId().isBlank() ? "minecraft:air" : c.blockId();
                if (!id.contains(":")) id = "minecraft:" + id;
                session.setBlock(c.pos(), new FabricBlockImpl(id));
            }
            session.commit();
            return changes.size();
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "session edit failed", e);
            return -1;
        }
    }

    /** Variant that lets the caller drive a session (e.g. iterate a shape) then auto-commits. */
    public static int apply(ServerPlayerEntity player, Consumer<AsyncEditSession> filler) {
        if (player == null || filler == null) return -1;
        try {
            AsyncEditSession session = newSession(player);
            filler.accept(session);
            session.commit();
            return 0;
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "session edit failed", e);
            return -1;
        }
    }
}
