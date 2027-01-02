package dev.buildpali.core.platform.fabric.v1_21_1.command.executor;

import dev.buildpali.api.msg.InputException;
import java.util.function.ToIntFunction;
import java.util.function.IntSupplier;
import java.util.function.IntConsumer;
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
import java.util.concurrent.atomic.AtomicLong;
import dev.buildpali.core.platform.fabric.v1_21_1.service.PatternBiomes;
import net.minecraft.server.MinecraftServer;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.buildpali.core.logic.edit.pattern.PositionRandom;
import dev.buildpali.core.logic.edit.pattern.SessionPatternContext;
import dev.buildpali.core.platform.fabric.v1_21_1.command.PlayerWorkQueue;
import dev.buildpali.core.platform.fabric.v1_21_1.service.PatternBindings;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.UnifiedHistoryService;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditLimits;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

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
    private static BatchQueue newBatchQueue(ServerPlayerEntity player, WorldAccess worldAccess) {
        HistoryService history = CommandServices.getHistoryService();
        Scheduler scheduler = new FabricScheduler(player.getServer());
        BatchQueue queue = ShapeCommandExecutor.withTickBudget(history != null
            ? new HistoryAwareBatchQueue(scheduler, worldAccess, history, true)
            : new BatchQueueImpl(scheduler, worldAccess));
        Job job = JOB.get();
        if (job != null) job.writesThrough(queue);
        return queue;
    }

    /** The job whose edit this thread makes: the queues made meanwhile are its own, and a cancel reaches it through them. */
    private static final ThreadLocal<Job> JOB = new ThreadLocal<>();

    private static final AtomicLong JOBS = new AtomicLong();

    /** One edit in the player's queue, from its start until its slot is free. */
    private static final class Job {
        final PlayerWorkQueue jobs;
        final PlayerWorkQueue.Slot slot;
        final String playerId;
        final UnifiedHistoryService.SelSnapshot before;
        final Map<String, BatchQueue> queues = new ConcurrentHashMap<>();
        /** Set when the player cancels or stops it; an edit can also give up by itself and have its blocks taken back. */
        final AtomicBoolean ended = new AtomicBoolean();

        Job(PlayerWorkQueue jobs, PlayerWorkQueue.Slot slot, String playerId, UnifiedHistoryService.SelSnapshot before) {
            this.jobs = jobs;
            this.slot = slot;
            this.playerId = playerId;
            this.before = before;
        }

        void writesThrough(BatchQueue queue) {
            String id = "edit-" + JOBS.incrementAndGet();
            queues.put(id, queue);
            jobs.register(id, slot, ended, null, queue);
        }

        /** The edit's work is over. A cancelled one ends when its blocks, and the selection it moved with them, are as before. */
        void end(MinecraftServer server) {
            queues.keySet().forEach(jobs::unregister);
            List<CompletableFuture<Integer>> back = new ArrayList<>();
            for (BatchQueue queue : queues.values()) if (queue.takenBack() != null) back.add(queue.takenBack());
            if (back.isEmpty()) {
                slot.release();
                return;
            }
            CompletableFuture.allOf(back.toArray(new CompletableFuture[0])).whenComplete((r, e) -> {
                Runnable over = () -> {
                    PatternBiomes.jobStarted(playerId);   // the biomes it noted are not painted
                    if (ended.get()) UnifiedHistoryService.restore(playerId, before);
                    slot.release();
                };
                int blocks = 0;
                if (e == null) for (CompletableFuture<Integer> b : back) blocks += b.join();
                if (e != null || ended.get()) jobs.tell(e != null ? BuildPaliCoreFabricMod.msg("job.cancel_failed")
                    : BuildPaliCoreFabricMod.msg("job.canceled", "job", slot.label(), "blocks", String.valueOf(blocks)));
                if (server == null || server.isOnThread()) over.run();
                else server.execute(over);
            });
        }
    }

    // /bp tool seed: the seed a player pinned for brush dabs and tool clicks (absent: each session draws its own)
    private static final Map<String, Long> PINNED_SEEDS = new ConcurrentHashMap<>();

    /** Pins {@code seed} for {@code playerId}'s brush and tool sessions; null unpins (each draws a fresh seed). */
    public static void pinSeed(String playerId, Long seed) {
        if (seed == null) PINNED_SEEDS.remove(playerId);
        else PINNED_SEEDS.put(playerId, seed);
    }

    /** The seed {@code playerId} pinned, or null. */
    public static Long pinnedSeed(String playerId) {
        return PINNED_SEEDS.get(playerId);
    }

    /** The seed the player's next session uses: the pinned one, else a fresh one. */
    public static long seedFor(String playerId) {
        Long pinned = PINNED_SEEDS.get(playerId);
        return pinned != null ? pinned : PositionRandom.freshSeed();
    }

    /** A session that refuses to change more blocks than the player's group may at once. */
    private static AsyncEditSession limited(ServerPlayerEntity player, BatchQueue batchQueue) {
        return new AsyncEditSession(player.getUuidAsString(), batchQueue).setBlockLimit(EditLimits.of(player).maxBlocksPerEdit());
    }

    /** What this thread issues now belongs to an edit already let in, or is one click of a tool: no further job to count. */
    private static final ThreadLocal<Boolean> LET_IN = new ThreadLocal<>();

    private static void with(ThreadLocal<Boolean> mark, Runnable work) {
        Boolean outer = mark.get();
        mark.set(true);
        try {
            work.run();
        } finally {
            if (outer == null) mark.remove();
        }
    }

    /**
     * Runs {@code work} (it issues edits) as one click of a tool or dab of a brush: not held to the number of edits the
     * player's group may have at once, or a stroke would have holes. The blocks each may change are limited as ever.
     */
    public static void click(Runnable work) {
        with(LET_IN, work);
    }

    private static void tellRefused(ServerPlayerEntity player, InputException e) {
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message",
            BuildPaliCoreFabricMod.getLocalizedString(e.getKey(), e.getArgs())), false);
    }

    /** Creates a fresh history-aware session for the player. Callers buffer then {@code commit()}. */
    public static AsyncEditSession newSession(ServerPlayerEntity player) {
        return newSession(player, seedFor(player.getUuidAsString()));
    }

    /**
     * The same, with {@code seed} for its random patterns: a brush that binds its masks first draws the seed with
     * {@link #seedFor} and gives the same one here, so a %50 mask and a 50%stone,50%dirt pattern share it.
     */
    /**
     * Points the session's patterns at its pre-edit view of {@code world}: a neighbour-reading edit then reads the world
     * as it was even past the session's hold limit, where it writes on instead of being refused.
     */
    private static AsyncEditSession withPreEditReads(AsyncEditSession session, WorldAccess world, String playerId, long seed) {
        WorldAccess reads = session.preEditView(world);
        return session.setPatternEnvironment(reads::getBlock, SessionPatternContext.of(reads, playerId, seed));
    }

    /** A session for a job that has its own {@code queue} and {@code world}; the caller binds the player's patterns. */
    public static AsyncEditSession session(String playerId, BatchQueue queue, WorldAccess world, long seed) {
        return withPreEditReads(new AsyncEditSession(playerId, queue), world, playerId, seed);
    }

    public static AsyncEditSession newSession(ServerPlayerEntity player, long seed) {
        String playerId = player.getUuidAsString();
        ServerWorld world = (ServerWorld) player.getWorld();
        WorldAccess worldAccess = FabricWorldAccess.forPlayer(world, playerId);
        BatchQueue batchQueue = newBatchQueue(player, worldAccess);
        // patterns see the block they replace and the player (hand, #clipboard, ^type)
        PatternBindings.bindFor(player);
        return withPreEditReads(limited(player, batchQueue), worldAccess, playerId, seed);
    }

    /**
     * Submits pre-packed {@link PackedBatchOperation} instances directly to the player's
     * {@link BatchQueue} in queue order (undoable, zero intermediate HashMap/PendingChange boxing).
     *
     * @return total blocks queued across {@code batches}, or -1 when the player's group forbids it (they are told)
     */
    public static int applyPackedBatches(ServerPlayerEntity player, List<PackedBatchOperation> batches) {
        if (player == null || batches == null || batches.isEmpty()) return 0;
        int totalBlocks = 0;
        for (PackedBatchOperation batch : batches) {
            if (batch != null) totalBlocks += batch.getBlockCount();
        }
        if (totalBlocks == 0) return 0;
        if (!allows(player, totalBlocks)) return -1;

        start(player, false, () -> {
            FabricWorldAccess worldAccess = FabricWorldAccess.forPlayer((ServerWorld) player.getWorld(), player.getUuidAsString());
            BatchQueue queue = newBatchQueue(player, worldAccess);
            List<CompletableFuture<?>> futures = new ArrayList<>(batches.size());
            for (PackedBatchOperation batch : batches) {
                if (batch != null && batch.getBlockCount() > 0) {
                    futures.add(queue.submit(batch));
                }
            }
            if (queue instanceof HistoryAwareBatchQueue kept) kept.markRegistrationComplete(player.getUuidAsString());
            return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                .whenComplete((r, e) -> notifySkipped(player, worldAccess.getProtectionSkippedCount()));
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
        BlockPos3i pos1 = PatternBindings.firstCorner(player);   // the selection may move before the job starts
        inOrder(player, () -> {
            String playerId = player.getUuidAsString();
            FabricWorldAccess worldAccess = FabricWorldAccess.forPlayer((ServerWorld) player.getWorld(), playerId);
            BatchQueue batchQueue = newBatchQueue(player, worldAccess);
            PatternBindings.bindFor(player, pos1);
            AsyncEditSession session = withPreEditReads(limited(player, batchQueue), worldAccess, playerId,
                seedFor(playerId));
            for (Change c : changes) {
                if (c == null || c.pos() == null) continue;
                String id = c.blockId() == null || c.blockId().isBlank() ? "minecraft:air" : c.blockId();
                if (!id.contains(":")) id = "minecraft:" + id;
                session.setBlock(c.pos(), new FabricBlockImpl(id));
            }
            return session.commit().whenComplete((r, e) -> notifySkipped(player, worldAccess.getProtectionSkippedCount()));
        });
        return changes.size();
    }

    /** {@link #applyReading}'s answer when earlier jobs were ahead: the count comes later, through {@link #reporting}. */
    public static final int QUEUED = Integer.MIN_VALUE + 7;

    private static final ThreadLocal<IntConsumer> LATE_REPORT = new ThreadLocal<>();

    /**
     * Runs {@code work} (a command's edit) with {@code report} as the way an edit queued behind earlier ones sends its
     * count once it has run; {@code work}'s answer is {@link #QUEUED} then.
     */
    public static int reporting(IntConsumer report, IntSupplier work) {
        IntConsumer previous = LATE_REPORT.get();
        LATE_REPORT.set(report);
        try {
            return work.getAsInt();
        } finally {
            if (previous == null) LATE_REPORT.remove();
            else LATE_REPORT.set(previous);
        }
    }

    /**
     * Runs {@code plan} as the player's next job: it reads the world and fills the session, and its answer is the
     * command's count. Reading inside the job means it reads after the edits issued before it have written (read when
     * the command arrived, an edit right after a set saw the blocks from before the set). Returns the count when
     * nothing was ahead and the plan ran now; otherwise {@link #QUEUED}, and the count goes to the report given by
     * {@link #reporting} (if any) once the job has run.
     */
    public static int applyReading(ServerPlayerEntity player, ToIntFunction<AsyncEditSession> plan) {
        if (player == null || plan == null) return -1;
        IntConsumer late = LATE_REPORT.get();
        int[] now = {QUEUED};
        boolean[] issuing = {true};
        BlockPos3i pos1 = PatternBindings.firstCorner(player);   // the selection may move before the job starts
        if (overJobs(player)) return 0;
        start(player, false, () -> {
            String playerId = player.getUuidAsString();
            FabricWorldAccess worldAccess = FabricWorldAccess.forPlayer((ServerWorld) player.getWorld(), playerId);
            BatchQueue batchQueue = newBatchQueue(player, worldAccess);
            PatternBindings.bindFor(player, pos1);
            AsyncEditSession session = withPreEditReads(limited(player, batchQueue), worldAccess, playerId,
                seedFor(playerId));
            int count;
            try {
                count = plan.applyAsInt(session);
            } catch (InputException e) {
                tellRefused(player, e);
                if (issuing[0]) now[0] = 0;
                return null;
            }
            // still inside the issuing call: nothing was ahead, the command reports it itself
            if (issuing[0]) now[0] = count;
            else if (late != null) late.accept(count);
            return session.commit().whenComplete((r, e) -> notifySkipped(player, worldAccess.getProtectionSkippedCount()));
        });
        issuing[0] = false;
        return now[0];
    }

    /**
     * As {@link #applyReading} for a job that only reads the world (a copy): it opens no edit, and no group limit on the
     * number of edits at once holds it back.
     */
    public static int reading(ServerPlayerEntity player, IntSupplier read) {
        if (player == null || read == null) return -1;
        IntConsumer late = LATE_REPORT.get();
        int[] now = {QUEUED};
        boolean[] issuing = {true};
        uncounted(player, () -> {
            int count = read.getAsInt();
            if (issuing[0]) now[0] = count;
            else if (late != null) late.accept(count);
            return null;
        });
        issuing[0] = false;
        return now[0];
    }

    /**
     * For an edit that works its writes out off the server thread: {@code decide} runs as the player's next job on the
     * server thread (it reads the world after the edits issued before it), and its future gives the writes, which run
     * on the server thread into a session of the same job. The player's queue waits until they are committed, so edits
     * issued meanwhile land after them. {@code committed} (when not null) runs after the commit, on the server
     * thread, unless the edit was cancelled.
     */
    public static void applyDecided(ServerPlayerEntity player,
                                    Supplier<CompletableFuture<Consumer<AsyncEditSession>>> decide, Runnable committed) {
        if (player == null || decide == null) return;
        var server = player.getServer();
        BlockPos3i pos1 = PatternBindings.firstCorner(player);   // the selection may move before the job starts
        inOrder(player, () -> {
            CompletableFuture<Object> done = new CompletableFuture<>();
            String playerId = player.getUuidAsString();
            FabricWorldAccess worldAccess = FabricWorldAccess.forPlayer((ServerWorld) player.getWorld(), playerId);
            BatchQueue batchQueue = newBatchQueue(player, worldAccess);   // now: a cancel may come while it decides
            decide.get().whenComplete((writes, err) -> {
                Runnable write = () -> {
                    try {
                        if (err != null || writes == null || batchQueue.takenBack() != null) {
                            if (err != null) LOGGER.error("decided edit failed", err);
                            done.complete(null);
                            return;
                        }
                        PatternBindings.bindFor(player, pos1);
                        AsyncEditSession session = withPreEditReads(limited(player, batchQueue), worldAccess,
                            playerId, seedFor(playerId));
                        writes.accept(session);
                        session.commit().whenComplete((r, e) -> {
                            notifySkipped(player, worldAccess.getProtectionSkippedCount());
                            if (committed != null && e == null) {
                                Runnable after = () -> with(LET_IN, committed);
                                if (server != null && !server.isOnThread()) server.execute(after);
                                else after.run();
                            }
                            done.complete(null);
                        });
                    } catch (InputException e) {
                        tellRefused(player, e);
                        done.complete(null);
                    } catch (Throwable t) {
                        LOGGER.error("decided edit failed", t);
                        done.complete(null);
                    }
                };
                if (server != null && !server.isOnThread()) server.execute(write);
                else write.run();
            });
            return done;
        });
    }

    /** Variant that lets the caller drive a session (e.g. iterate a shape) then auto-commits. */
    public static int apply(ServerPlayerEntity player, Consumer<AsyncEditSession> filler) {
        return apply(player, filler, null);
    }

    /** As {@link #apply(ServerPlayerEntity, Consumer)}, running {@code committed} (when not null) once the commit is done, unless the edit was cancelled. */
    public static int apply(ServerPlayerEntity player, Consumer<AsyncEditSession> filler, Runnable committed) {
        if (player == null || filler == null) return -1;
        BlockPos3i pos1 = PatternBindings.firstCorner(player);   // the selection may move before the job starts
        ServerWorld world = player.getServerWorld();   // and the player to another dimension
        inOrder(player, () -> {
            String playerId = player.getUuidAsString();
            FabricWorldAccess worldAccess = FabricWorldAccess.forPlayer(world, playerId);
            BatchQueue batchQueue = newBatchQueue(player, worldAccess);
            PatternBindings.bindFor(player, pos1);
            AsyncEditSession session = withPreEditReads(limited(player, batchQueue), worldAccess, playerId, seedFor(playerId));
            filler.accept(session);
            return session.commit().whenComplete((r, e) -> {
                notifySkipped(player, worldAccess.getProtectionSkippedCount());
                if (committed == null || e != null) return;   // not after an edit that was cancelled
                var srv = player.getServer();
                Runnable after = () -> with(LET_IN, committed);
                if (srv != null && !srv.isOnThread()) srv.execute(after);
                else after.run();
            });
        });
        return 0;
    }

    private static void notifySkipped(ServerPlayerEntity player, long skipped) {
        if (player == null || skipped <= 0) return;
        var srv = player.getServer();
        Runnable send = () -> player.sendMessage(
            dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.msg(
                "msg.protection.skipped_blocks", "count", String.valueOf(skipped)),
            false);
        if (srv != null && !srv.isOnThread()) srv.execute(send);
        else send.run();
    }

    /**
     * Runs {@code edit} — it fills a session and returns the session's commit — as the
     * player's next job, on the server thread (it reads the world). The job's slot is
     * released when the commit completes, however it completes.
     *
     * <p>An edit the player's group may not have at once with those running or waiting is refused here, and one that
     * changes too many blocks when it writes (see {@link AsyncEditSession#setBlockLimit}): the player is told, nothing
     * is written. Work that is no edit of theirs goes through {@link #uncounted}.</p>
     *
     * @return whether {@code edit} already ran (nothing was ahead of it in the queue)
     */
    public static boolean inOrder(ServerPlayerEntity player, Supplier<CompletableFuture<?>> edit) {
        return inOrder(player, false, edit);
    }

    /** {@link #inOrder(ServerPlayerEntity, Supplier)}; with {@code objectEdit} its undo also puts back the player's objects. */
    public static boolean inOrder(ServerPlayerEntity player, boolean objectEdit, Supplier<CompletableFuture<?>> edit) {
        if (player == null || edit == null || overJobs(player)) return false;
        return start(player, objectEdit, edit);
    }

    /**
     * Runs {@code job} as the player's next one, after the edits issued before it, whatever number of edits their group
     * may have at once: it changes nothing, or it takes an edit back.
     */
    public static void uncounted(ServerPlayerEntity player, Supplier<CompletableFuture<?>> job) {
        if (player != null && job != null) start(player, false, job);
    }

    /** For an edit whose size is known before it starts: false when the player's group forbids it (they are told). */
    public static boolean allows(ServerPlayerEntity player, int blocks) {
        return !EditLimits.refuses(player.getCommandSource(), blocks, 0) && !overJobs(player);
    }

    /** Whether the player's group may have no further edit running or waiting; they are told. */
    private static boolean overJobs(ServerPlayerEntity player) {
        return LET_IN.get() == null && EditLimits.refuses(player.getCommandSource(), 0,
            PlayerWorkQueue.getOrCreate(player.getUuidAsString()).jobsAhead());
    }

    private static boolean start(ServerPlayerEntity player, boolean objectEdit, Supplier<CompletableFuture<?>> edit) {
        var server = player.getServer();
        AtomicBoolean ran = new AtomicBoolean(false);
        // the selection as the edit is issued: the caller may move it right after (a turn, an extrude), and the
        // edit's undo puts it back
        String pid = player.getUuidAsString();
        var before = UnifiedHistoryService.snapshot(pid, objectEdit);
        PlayerWorkQueue jobs = PlayerWorkQueue.getOrCreate(pid);
        jobs.startJob(slot -> {
                Job job = new Job(jobs, slot, pid, before);
                Runnable run = () -> {
                    ran.set(true);
                    UnifiedHistoryService.jobStarting(pid, before);
                    try {
                        CompletableFuture<?>[] done = new CompletableFuture<?>[1];
                        Job outer = JOB.get();
                        JOB.set(job);
                        try {
                            with(LET_IN, () -> done[0] = edit.get());
                        } finally {
                            if (outer == null) JOB.remove();
                            else JOB.set(outer);
                        }
                        if (done[0] == null) job.end(server);
                        else done[0].whenComplete((r, e) -> job.end(server));
                    } catch (InputException e) {
                        tellRefused(player, e);
                        job.end(server);
                    } catch (Throwable t) {
                        LOGGER.error("session edit failed", t);
                        job.end(server);
                    }
                };
                // started from the queue when an earlier job ends, maybe on its worker thread
                if (server == null || server.isOnThread()) run.run();
                else server.execute(run);
            });
        return ran.get();
    }
}
