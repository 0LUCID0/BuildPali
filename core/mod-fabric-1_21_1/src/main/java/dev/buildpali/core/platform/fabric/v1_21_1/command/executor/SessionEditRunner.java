package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.logic.edit.operation.BatchQueueImpl;
import dev.buildpali.core.logic.edit.operation.HistoryAwareBatchQueue;
import dev.buildpali.core.logic.edit.operation.PackedBatchOperation;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import dev.buildpali.core.platform.fabric.v1_21_1.concurrency.FabricScheduler;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.List;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.buildpali.core.logic.edit.pattern.SessionPatternContext;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.service.PatternBindings;

/**
 * Runs an arbitrary batch of block writes for a player through an
 * {@link AsyncEditSession} — i.e. batched and recorded to history
 * (undoable / non-destructive) — instead of writing to the world directly.
 *
 * <p>Use for any code path that previously called {@code world.setBlockState}
 * from a {@code /bp} command. Wrap several such calls between
 * {@code /bp history stroke begin|end} to collapse them into one undo step.</p>
 *
 * <p>Edits run as the player's next job in their {@link PlayerWorkQueue}, the same queue
 * as {@code /bp edit} commands and undo: a paste, brush dab or tool click issued after a
 * big set lands after it, not in the middle of it. When nothing is running they run at
 * once, on the calling thread.</p>
 */
public final class SessionEditRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-command");

    private SessionEditRunner() {}

    /** One block write: position + block id ("minecraft:stone", "air", …). */
    public record Change(BlockPos3i pos, String blockId) {}

    /** Creates a fresh history-aware BatchQueue bound to the player's world and tick budget. */
    private static BatchQueue newBatchQueue(ServerPlayerEntity player) {
        String playerId = player.getUuidAsString();
        ServerWorld world = (ServerWorld) player.getWorld();
        Scheduler scheduler = new FabricScheduler(player.getServer());
        WorldAccess worldAccess = FabricWorldAccess.forPlayer(world, playerId);
        HistoryService history = CommandServices.getHistoryService();
        return ShapeCommandExecutor.withTickBudget(history != null
            ? new HistoryAwareBatchQueue(scheduler, worldAccess, history, true)
            : new BatchQueueImpl(scheduler, worldAccess));
    }

    /** Creates a fresh history-aware session for the player. Callers buffer then {@code commit()}. */
    public static AsyncEditSession newSession(ServerPlayerEntity player) {
        String playerId = player.getUuidAsString();
        ServerWorld world = (ServerWorld) player.getWorld();
        WorldAccess worldAccess = FabricWorldAccess.forPlayer(world, playerId);
        BatchQueue batchQueue = newBatchQueue(player);
        // patterns see the block they replace and the player (hand, #clipboard, ^type)
        PatternBindings.bindFor(player);
        return new AsyncEditSession(playerId, batchQueue).setPatternEnvironment(worldAccess::getBlock,
            SessionPatternContext.of(worldAccess, playerId));
    }

    /**
     * Submits pre-packed {@link PackedBatchOperation} instances directly to the player's
     * {@link BatchQueue} in queue order (undoable, zero intermediate HashMap/PendingChange boxing).
     *
     * @return total blocks queued across {@code batches}
     */
    public static int applyPackedBatches(ServerPlayerEntity player, List<PackedBatchOperation> batches) {
        if (player == null || batches == null || batches.isEmpty()) return 0;
        int totalBlocks = 0;
        for (PackedBatchOperation batch : batches) {
            if (batch != null) totalBlocks += batch.getBlockCount();
        }
        if (totalBlocks == 0) return 0;

        inOrder(player, () -> {
            BatchQueue queue = newBatchQueue(player);
            java.util.List<java.util.concurrent.CompletableFuture<?>> futures = new java.util.ArrayList<>(batches.size());
            for (PackedBatchOperation batch : batches) {
                if (batch != null && batch.getBlockCount() > 0) {
                    futures.add(queue.submit(batch));
                }
            }
            return java.util.concurrent.CompletableFuture.allOf(
                futures.toArray(new java.util.concurrent.CompletableFuture[0]));
        });
        return totalBlocks;
    }

    /**
     * Applies {@code changes} through a session.
     *
     * @return number of writes queued, or -1 on failure.
     */
    public static int apply(ServerPlayerEntity player, List<Change> changes) {
        if (player == null || changes == null || changes.isEmpty()) return 0;
        inOrder(player, () -> {
            AsyncEditSession session = newSession(player);
            for (Change c : changes) {
                if (c == null || c.pos() == null) continue;
                String id = c.blockId() == null || c.blockId().isBlank() ? "minecraft:air" : c.blockId();
                if (!id.contains(":")) id = "minecraft:" + id;
                session.setBlock(c.pos(), new FabricBlockImpl(id));
            }
            return session.commit();
        });
        return changes.size();
    }

    /** Variant that lets the caller drive a session (e.g. iterate a shape) then auto-commits. */
    public static int apply(ServerPlayerEntity player, Consumer<AsyncEditSession> filler) {
        if (player == null || filler == null) return -1;
        inOrder(player, () -> {
            AsyncEditSession session = newSession(player);
            filler.accept(session);
            return session.commit();
        });
        return 0;
    }

    /**
     * Runs {@code edit} — it fills a session and returns the session's commit — as the
     * player's next job, on the server thread (it reads the world). The job's slot is
     * released when the commit completes, however it completes.
     *
     * @return whether {@code edit} already ran (nothing was ahead of it in the queue)
     */
    public static boolean inOrder(ServerPlayerEntity player, java.util.function.Supplier<java.util.concurrent.CompletableFuture<?>> edit) {
        if (player == null || edit == null) return false;
        var server = player.getServer();
        java.util.concurrent.atomic.AtomicBoolean ran = new java.util.concurrent.atomic.AtomicBoolean(false);
        // the selection as the edit is issued: the caller may move it right after (a turn, an extrude), and the
        // edit's undo puts it back
        String pid = player.getUuidAsString();
        var before = dev.buildpali.core.platform.fabric.v1_21_1.service.history.UnifiedHistoryService.snapshot(pid);
        PlayerWorkQueue.getOrCreate(pid)
            .startJob(slot -> {
                Runnable run = () -> {
                    ran.set(true);
                    dev.buildpali.core.platform.fabric.v1_21_1.service.history.UnifiedHistoryService.jobStarting(pid, before);
                    try {
                        java.util.concurrent.CompletableFuture<?> done = edit.get();
                        if (done == null) slot.release();
                        else done.whenComplete((r, e) -> slot.release());
                    } catch (Throwable t) {
                        LOGGER.error("session edit failed", t);
                        slot.release();
                    }
                };
                // started from the queue when an earlier job ends, maybe on its worker thread
                if (server == null || server.isOnThread()) run.run();
                else server.execute(run);
            });
        return ran.get();
    }
}
