package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.palette.GlobalBlockPalette;
import dev.buildpali.core.logic.pos.PackedPos;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * High-performance asynchronous batch operation queue.
 * Handles concurrency scheduling, tick-time slicing, rate limiting, and block mutation.
 */
public class BatchQueueImpl implements BatchQueue {

    private static final int MICRO_BATCH_SIZE = 8192;
    private static final long PROGRESS_UPDATE_INTERVAL_MS = 200L;
    private static final double EMA_ALPHA = 0.25;
    private static final int WARMUP_TICKS = 3;

    private final Scheduler scheduler;
    private final WorldAccess worldAccess;
    private final BlockingQueue<QueuedBatch> queue = new LinkedBlockingQueue<>();
    private final Map<String, QueuedBatch> activeBatches = new ConcurrentHashMap<>();
    private final Map<String, BatchStatsTracker.SourceStats> sourceStats = new ConcurrentHashMap<>();
    private final AtomicInteger activeCount = new AtomicInteger(0);
    /** Blocks this queue has written, over its whole life (a job's queue: the job's). */
    private final java.util.concurrent.atomic.AtomicLong blocksWritten = new java.util.concurrent.atomic.AtomicLong();
    /** Blocks handed to this queue, over its whole life. */
    private final java.util.concurrent.atomic.AtomicLong blocksSubmitted = new java.util.concurrent.atomic.AtomicLong();
    /** The edit feeding this queue has handed it everything (AsyncEditSession.commit): blocksSubmitted is its size. */
    private volatile boolean submissionsDone;
    private final Object workerLock = new Object();
    /** Batches handed to the pump at once. It was 4, each its own server task: the pipeline moved 4 per few ticks. */
    private final AtomicInteger maxConcurrent = new AtomicInteger(256);
    /** Server-thread time per tick for the pump, shared by every queue (see {@link #pump}). */
    private final AtomicInteger msBudgetPerTick = new AtomicInteger(40);
    private final AtomicBoolean running = new AtomicBoolean(true);
    /**
     * Moves queued batches on to the server thread; started by a submit, gone after {@link #IDLE_EXIT_MS} with nothing
     * to move. Each job makes a queue, and each queue's thread used to poll on for the rest of the session (with a JVM
     * shutdown hook holding the queue): a thread and a queue more for every edit. Guarded by {@code lifecycle}.
     */
    private Thread workerThread;
    /** Stops the worker at JVM exit; registered only while a worker runs. */
    private Thread shutdownHook;
    private final Object lifecycle = new Object();
    private static final long IDLE_EXIT_MS = 10_000L;

    private volatile int rateLimitBps = Integer.MAX_VALUE;

    // ---- The pump: batches placed on the server thread, at each tick's end, within a budget ----
    // Each batch was its own server.execute() task, and a task queued in a busy tick waits up to 3 ticks
    // (MinecraftServer.canExecute): with 4 batches in flight, an edit moved at a few batches per 3 ticks while the
    // server thread sat mostly idle (a 1M set spent 3% of its 2.4 s writing). Now one task per tick runs every ready
    // batch, a range at a time, until the tick's budget is spent, and the rest goes on at the next tick's end.
    private final java.util.concurrent.ConcurrentLinkedQueue<QueuedBatch> ready = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private final AtomicBoolean pumpScheduled = new AtomicBoolean(false);
    // the budget is the server's, not one queue's: every queue's pump in a tick shares it (server thread; the lock is
    // for schedulers that run tasks on other threads, as tests do)
    private static final Object BUDGET_LOCK = new Object();
    private static int budgetTick = Integer.MIN_VALUE;
    private static long budgetUsedNanos;

    public BatchQueueImpl(Scheduler scheduler, WorldAccess worldAccess) {
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.worldAccess = Objects.requireNonNull(worldAccess, "worldAccess");
    }

    /** A worker to move what was just queued, unless one is running (or the queue was shut down). */
    private void ensureWorker() {
        synchronized (lifecycle) {
            if (!running.get() || workerThread != null) return;
            Thread worker = new Thread(this::processQueue, "BatchQueue-Worker");
            worker.setDaemon(true);
            workerThread = worker;
            Thread hook = new Thread(() -> {
                try { shutdown(); } catch (Throwable ignored) {}
            });
            try {
                Runtime.getRuntime().addShutdownHook(hook);
                shutdownHook = hook;
            } catch (Throwable ignored) {}   // the JVM is already stopping
            worker.start();
        }
    }

    /** The worker is leaving: forget it and its hook, so a later submit starts another. Under {@code lifecycle}. */
    private void workerGone() {
        workerThread = null;
        Thread hook = shutdownHook;
        shutdownHook = null;
        if (hook != null && Thread.currentThread() != hook) {
            try {
                Runtime.getRuntime().removeShutdownHook(hook);
            } catch (Throwable ignored) {}   // the JVM is already stopping
        }
    }

    private static final Logger LOG = new Logger();

    @Override
    public CompletableFuture<BatchResult> submit(BatchOperation batch) {
        Objects.requireNonNull(batch, "batch");
        PackedBatchData packedData = packBatchData(batch);

        LOG.info("Submitting batch with ID: " + batch.getBatchId() + ", Total blocks: " + packedData.total);
        blocksSubmitted.addAndGet(packedData.total);

        CompletableFuture<BatchResult> result = packedData.total <= MICRO_BATCH_SIZE
            ? submitSingleBatch(batch, packedData) : submitSplitBatches(batch, packedData);
        ensureWorker();
        return result;
    }

    @Override
    public int cancelAllForSource(String sourceId) {
        Objects.requireNonNull(sourceId, "sourceId");
        int cancelled = cancelQueuedBatches(sourceId, true);
        cancelled += cancelActiveBatches(sourceId, true);
        sourceStats.remove(sourceId);
        return cancelled;
    }

    @Override
    public int stopAllForSource(String sourceId) {
        Objects.requireNonNull(sourceId, "sourceId");
        int stopped = cancelQueuedBatches(sourceId, false);
        stopped += cancelActiveBatches(sourceId, false);
        sourceStats.remove(sourceId);
        return stopped;
    }

    @Override
    public boolean cancelBatch(String batchId) {
        Objects.requireNonNull(batchId, "batchId");

        for (QueuedBatch qb : queue) {
            if (qb.batch.getBatchId().equals(batchId)) {
                qb.batch.cancel();
                qb.complete(true, 0, 0, 0);
                return queue.remove(qb);
            }
        }

        QueuedBatch active = activeBatches.get(batchId);
        if (active != null) {
            active.batch.cancel();
            activeBatches.remove(batchId);
            activeCount.decrementAndGet();
            active.complete(true, 0, 0, 0);
            return true;
        }
        return false;
    }

    @Override
    public int getQueueSize() { return queue.size(); }

    @Override
    public int getActiveCount() { return activeCount.get(); }

    /** Blocks written since this queue was made; a source's stats vanish when its last batch ends. */
    public long getBlocksWritten() {
        return blocksWritten.get();
    }

    /** Blocks handed to this queue so far. */
    public long getBlocksSubmitted() {
        return blocksSubmitted.get();
    }

    /** Whether the edit feeding this queue has handed it all its blocks (it may still hand more, in a later phase). */
    public boolean isSubmissionComplete() {
        return submissionsDone;
    }

    public void markSubmissionComplete() {
        submissionsDone = true;
    }

    @Override
    public BatchStats getStatsForSource(String sourceId) {
        BatchStatsTracker.SourceStats stats = sourceStats.get(sourceId);
        return stats != null ? stats : BatchStatsTracker.EmptyBatchStats.INSTANCE;
    }

    @Override
    public void setMaxConcurrent(int max) {
        if (max <= 0) throw new IllegalArgumentException("maxConcurrent must be greater than 0.");
        maxConcurrent.set(max);
    }

    @Override
    public void setRateLimit(int blocksPerSecond) {
        this.rateLimitBps = blocksPerSecond;
    }

    public void setMsBudgetPerTick(int budget) {
        if (budget < 1) {
            throw new IllegalArgumentException("Budget must be >= 1");
        }
        this.msBudgetPerTick.set(budget);
    }

    /** Stops the queue for good: its worker, if one runs, and no new one after. */
    public void shutdown() {
        running.set(false);
        synchronized (lifecycle) {
            Thread worker = workerThread;
            if (worker != null) worker.interrupt();
            workerGone();
        }
    }

    /** Whether a worker thread is running for this queue (tests). */
    boolean hasWorker() {
        synchronized (lifecycle) {
            return workerThread != null;
        }
    }

    protected void onBlockChange(String batchId, BlockPos3i pos, Block before, Block after) {
        if (LOG.debugEnabled) LOG.debug("Block changed in batch: " + batchId + ", Position: " + pos + ", From: " + before + ", To: " + after);
    }

    /**
     * The palette a bulk write indexes, with every id in {@code ids[start, end)} filled: the shared snapshot, unless it
     * was taken between an id being handed out and its block being stored (then a copy with those slots looked up).
     */
    private static Block[] paletteFor(int[] ids, int start, int end) {
        Block[] palette = GlobalBlockPalette.blocks();
        Block[] filled = palette;
        for (int i = start; i < end; i++) {
            int id = ids[i];
            if (id >= 0 && id < filled.length && filled[id] != null) continue;
            if (filled == palette) filled = java.util.Arrays.copyOf(palette, Math.max(palette.length, id + 1));
            if (id >= filled.length) filled = java.util.Arrays.copyOf(filled, id + 1);
            if (id >= 0) filled[id] = GlobalBlockPalette.getBlock(id);
        }
        return filled;
    }

    /** Where a bulk write of {@code batchId}'s blocks says what it changed: null, no one keeps them here. */
    protected BulkBlockWriter.ChangeSink changeSink(String batchId) {
        return null;
    }

    private PackedBatchData packBatchData(BatchOperation batch) {
        if (batch instanceof PackedBatchOperation) {   // already packed (an edit's chunk batches): take its arrays
            PackedBatchOperation p = (PackedBatchOperation) batch;
            return new PackedBatchData(p.positions, p.ids, p.positions.length);
        }
        List<BatchOperation.BlockChange> changes = new ArrayList<>(Math.max(16, batch.getBlockCount()));
        batch.getBlockChanges().forEach(changes::add);

        int total = changes.size();
        long[] packedPositions = new long[total];
        int[] blockIds = new int[total];

        Block last = null;
        int lastId = 0;
        for (int i = 0; i < total; i++) {
            BatchOperation.BlockChange ch = changes.get(i);
            BlockPos3i pos = ch.getPosition();
            packedPositions[i] = PackedPos.pack(pos.getX(), pos.getY(), pos.getZ());
            Block b = ch.getBlock();
            if (b != last || last == null) {   // a palette key string per change was most of packing
                last = b;
                lastId = GlobalBlockPalette.getOrCreateId(b);
            }
            blockIds[i] = lastId;
            if (LOG.debugEnabled) LOG.debug("Packed block at position: " + pos + ", Block ID: " + blockIds[i]);
        }
        return new PackedBatchData(packedPositions, blockIds, total);
    }

    private CompletableFuture<BatchResult> submitSingleBatch(BatchOperation batch, PackedBatchData data) {
        QueuedBatch qb = new QueuedBatch(batch, data.positions, data.blockIds);
        if (!queue.offer(qb)) throw new IllegalStateException("Failed to enqueue batch");
        updateSourceStats(batch.getSourceId(), batch.getBlockCount());
        return qb.future;
    }

    private CompletableFuture<BatchResult> submitSplitBatches(BatchOperation batch, PackedBatchData data) {
        List<CompletableFuture<BatchResult>> partFutures = new ArrayList<>();

        // parts cut between sections, not in one: a section's blocks reach the writer together (see PackedPos.runEnd)
        for (int start = 0, end; start < data.total; start = end) {
            end = PackedPos.runEnd(data.positions, start, data.total, MICRO_BATCH_SIZE);
            int len = end - start;

            long[] partPos = new long[len];
            int[] partIds = new int[len];
            System.arraycopy(data.positions, start, partPos, 0, len);
            System.arraycopy(data.blockIds, start, partIds, 0, len);

            BatchOperation partOp = new ChunkedBatchOperation(batch, start, end);
            QueuedBatch qb = new QueuedBatch(partOp, partPos, partIds);
            if (!queue.offer(qb)) throw new IllegalStateException("Failed to enqueue split batch");
            updateSourceStats(batch.getSourceId(), len);
            partFutures.add(qb.future);
        }

        return aggregateFutures(batch.getBatchId(), partFutures);
    }

    private void updateSourceStats(String sourceId, int blockCount) {
        sourceStats.computeIfAbsent(sourceId, k -> new BatchStatsTracker.SourceStats())
                   .incrementQueued(blockCount);
    }

    private CompletableFuture<BatchResult> aggregateFutures(String batchId,
            List<CompletableFuture<BatchResult>> futures) {
        CompletableFuture<BatchResult> result = new CompletableFuture<>();
        CompletableFuture.allOf(futures.toArray(new CompletableFuture<?>[0]))
            .whenComplete((v, ex) -> {
                int success = 0, failure = 0;
                long time = 0;
                boolean cancelled = false;
                for (CompletableFuture<BatchResult> f : futures) {
                    try {
                        BatchResult r = f.get();
                        success += r.getSuccessCount();
                        failure += r.getFailureCount();
                        time += r.getProcessingTimeMs();
                        cancelled = cancelled || r.wasCancelled();
                    } catch (Exception e) {
                        cancelled = true;
                    }
                }
                result.complete(new BatchResultImpl(batchId, success, failure, time, cancelled));
            });
        return result;
    }

    private int cancelQueuedBatches(String sourceId, boolean markCancelled) {
        int count = 0;
        Iterator<QueuedBatch> it = queue.iterator();
        while (it.hasNext()) {
            QueuedBatch qb = it.next();
            if (qb.batch.getSourceId().equals(sourceId)) {
                qb.batch.cancel();
                qb.complete(markCancelled, 0, 0, 0);
                it.remove();
                count++;
            }
        }
        return count;
    }

    private int cancelActiveBatches(String sourceId, boolean markCancelled) {
        Queue<QueuedBatch> toRemove = new ArrayDeque<>();
        for (QueuedBatch qb : activeBatches.values()) {
            if (qb.batch.getSourceId().equals(sourceId)) {
                qb.batch.cancel();
                toRemove.add(qb);
            }
        }
        for (QueuedBatch qb : toRemove) {
            activeBatches.remove(qb.batch.getBatchId());
            ready.remove(qb);
            activeCount.decrementAndGet();
            qb.complete(markCancelled, 0, 0, 0);
        }
        return toRemove.size();
    }

    private void processQueue() {
        long idleSince = System.currentTimeMillis();
        while (running.get()) {
            try {
                if (activeCount.get() >= maxConcurrent.get()) {
                    synchronized (workerLock) {
                        try { workerLock.wait(20); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); break; }
                    }
                    idleSince = System.currentTimeMillis();
                    continue;
                }

                QueuedBatch qb = queue.poll(50, TimeUnit.MILLISECONDS);
                if (qb == null) {
                    if (activeCount.get() > 0) {
                        idleSince = System.currentTimeMillis();
                    } else if (System.currentTimeMillis() - idleSince > IDLE_EXIT_MS) {
                        synchronized (lifecycle) {   // a submit offers first, then asks for a worker under this lock
                            if (queue.isEmpty()) {
                                if (workerThread == Thread.currentThread()) workerGone();
                                return;
                            }
                        }
                    }
                    continue;
                }
                idleSince = System.currentTimeMillis();
                if (qb.batch.isCancelled()) {
                    qb.complete(true, 0, 0, 0);
                    continue;
                }
                startBatchProcessing(qb);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                LOG.error("Error processing batch", e);
            }
        }
        synchronized (lifecycle) {
            if (workerThread == Thread.currentThread()) workerGone();
        }
    }

    private void startBatchProcessing(QueuedBatch qb) {
        activeCount.incrementAndGet();
        activeBatches.put(qb.batch.getBatchId(), qb);

        BatchStatsTracker.SourceStats stats = sourceStats.get(qb.batch.getSourceId());
        if (stats != null) {
            stats.decrementQueued(qb.batch.getBlockCount());
            stats.incrementActive();
        }

        long startTime = System.currentTimeMillis();
        qb.progressStartMillis = System.currentTimeMillis();
        qb.lastDisplayMillis = 0L;
        qb.warmupTicks.set(0);
        qb.warmupDone = false;
        qb.ticksElapsed.set(0);
        qb.emaBps.set(0.0);

        qb.startTime = startTime;
        qb.stats = stats;
        qb.next = 0;
        // chunks of the batch not loaded are asked for now, to load in the background in the edit's order; the pump
        // waits for them
        if (worldAccess instanceof BulkBlockWriter && qb.packedPositions != null) {
            ((BulkBlockWriter) worldAccess).chunksLoaded(qb.packedPositions, 0, qb.size());
        }
        ready.add(qb);
        kick();
    }

    /** The pump at this tick's end, unless it's already due. */
    private void kick() {
        if (pumpScheduled.compareAndSet(false, true)) scheduler.runAtTickEnd(this::pump);
    }

    /** This tick's budget left, in nanoseconds. A scheduler with no ticks (getCurrentTick 0) gives each run a full one. */
    private long budgetLeft() {
        long budget = msBudgetPerTick.get() * 1_000_000L;
        int tick = scheduler.getCurrentTick();
        synchronized (BUDGET_LOCK) {
            if (tick == 0 || tick != budgetTick) {
                budgetTick = tick;
                budgetUsedNanos = 0;
            }
            return budget - budgetUsedNanos;
        }
    }

    private static void spend(long nanos) {
        synchronized (BUDGET_LOCK) {
            budgetUsedNanos += nanos;
        }
    }

    /** Ready batches, a range at a time, oldest first, while this tick's budget lasts. On the server thread. */
    private void pump() {
        long start = System.nanoTime();
        try {
            long allowed = budgetLeft();
            QueuedBatch qb;
            while ((qb = ready.peek()) != null) {
                if (qb.batch.isCancelled()) {
                    ready.poll();
                    if (activeBatches.containsKey(qb.batch.getBatchId())) {   // cancelActiveBatches may have ended it
                        finishBatch(qb, qb.startTime, qb.stats, qb.success.get(), qb.failure.get(), true);
                    }
                    continue;
                }
                if (rateLimitBps == 0 || System.nanoTime() - start >= allowed) break;   // paused, or the tick is spent
                int total = qb.size();
                if (qb.next < total) {
                    int end = PackedPos.runEnd(qb.packedPositions, qb.next, total, MICRO_BATCH_SIZE);
                    if (worldAccess instanceof BulkBlockWriter
                            && !((BulkBlockWriter) worldAccess).chunksLoaded(qb.packedPositions, qb.next, end)) {
                        break;   // a chunk it writes is still loading: at a later tick's end, in the same order
                    }
                    try {
                        processBlockRange(qb, qb.next, end, qb.success, qb.failure, qb.stats);
                    } catch (Exception e) {
                        LOG.error("Error processing batch", e);
                        qb.failure.addAndGet(total - qb.next);
                        end = total;
                    }
                    qb.next = end;
                    qb.ticksElapsed.incrementAndGet();
                    updateProgressDisplay(qb, qb.success.get() + qb.failure.get());
                }
                if (qb.next >= total) {
                    ready.poll();
                    finishBatch(qb, qb.startTime, qb.stats, qb.success.get(), qb.failure.get(), false);
                }
            }
        } finally {
            spend(System.nanoTime() - start);
            pumpScheduled.set(false);
            if (!ready.isEmpty()) kick();   // the rest at the next tick's end
        }
    }

    private void processBlockRange(QueuedBatch qb, int start, int end,
                                   AtomicInteger success, AtomicInteger failure, BatchStatsTracker.SourceStats stats) {
        long[] positions = qb.packedPositions;
        int[] blockIds = qb.blockIds;

        if (positions == null || blockIds == null) return;

        // a part of a split batch reports its blocks as the batch's: history registered the batch, not its parts,
        // and dropped every block of a part (an edit with more than 8192 blocks in one chunk lost its undo)
        String batchId = qb.batch instanceof ChunkedBatchOperation
            ? ((ChunkedBatchOperation) qb.batch).parent.getBatchId() : qb.batch.getBatchId();
        int successCount = 0;
        int failureCount = 0;

        if (worldAccess instanceof BulkBlockWriter && ((BulkBlockWriter) worldAccess).writesInBulk()) {
            try {
                successCount = ((BulkBlockWriter) worldAccess).writeBulk(positions, blockIds, paletteFor(blockIds, start, end),
                    start, end, changeSink(batchId));
            } catch (Exception e) {
                LOG.error("Bulk write failed", e);
            }
            failureCount = (end - start) - successCount;
            success.addAndGet(successCount);
            blocksWritten.addAndGet(successCount);
            failure.addAndGet(failureCount);
            if (stats != null && successCount > 0) stats.addCompletedBatch(successCount);
            return;
        }

        for (int i = start; i < end; i++) {
            long packedPos = positions[i];
            int blockId = blockIds[i];

            try {
                int x = PackedPos.unpackX(packedPos);
                int y = PackedPos.unpackY(packedPos);
                int z = PackedPos.unpackZ(packedPos);
                BlockPos3i pos = new BlockPos3i(x, y, z);

                Block before = worldAccess.getBlock(pos);
                Block blockToPlace = GlobalBlockPalette.getBlock(blockId);
                if (blockToPlace != null) {
                    worldAccess.setBlock(pos, blockToPlace);
                } else {
                    worldAccess.setBlockPacked(packedPos, blockId);
                }
                Block after = GlobalBlockPalette.getBlock(blockId);

                onBlockChange(batchId, pos, before, after);
                successCount++;
            } catch (Exception e) {
                failureCount++;
            }
        }

        success.addAndGet(successCount);
        blocksWritten.addAndGet(successCount);
        failure.addAndGet(failureCount);
        if (stats != null && successCount > 0) {
            stats.addCompletedBatch(successCount);
        }
    }

    private void updateProgressDisplay(QueuedBatch qb, int processed) {
        long now = System.currentTimeMillis();
        if (now - qb.lastDisplayMillis < PROGRESS_UPDATE_INTERVAL_MS) return;

        qb.lastDisplayMillis = now;
        if (!qb.warmupDone && qb.ticksElapsed.get() >= WARMUP_TICKS) {
            qb.warmupDone = true;
        }

        int percent = qb.totalBlocks > 0 ? (int)((processed * 100L) / qb.totalBlocks) : 0;
        String msg = buildProgressMessage(qb, processed, percent);
        BatchProgressFeedbackHelper.sendActionBar(worldAccess, msg);

        try {
            int speedBps = qb.warmupDone ? (int) Math.round(qb.emaBps.get()) : 0;
            BatchProgressFeedbackHelper.updateScoreboardProgress(
                    qb.batch.getSourceId(), qb.batch.getBatchId(), percent, processed, qb.totalBlocks,
                    speedBps, BatchStatsTracker.getGlobalAverageBps());
        } catch (Throwable ignored) {}
    }

    private String buildProgressMessage(QueuedBatch qb, int processed, int percent) {
        if (!qb.warmupDone) {
            return String.format("BuildPali: Initializing... (%d%%)", percent);
        }

        long elapsedMs = Math.max(1L, System.currentTimeMillis() - qb.progressStartMillis);
        double instantBps = processed * 1000.0 / (double) elapsedMs;
        double prev = qb.emaBps.get();
        double next = prev <= 0 ? instantBps : prev * (1.0 - EMA_ALPHA) + instantBps * EMA_ALPHA;
        qb.emaBps.set(next);

        double remaining = Math.max(0, qb.totalBlocks - processed);
        double eta = next > 0 ? remaining / next : -1.0;

        return BatchProgressFeedbackHelper.formatProgressMessage(percent, eta);
    }

    private void finishBatch(QueuedBatch qb, long startTime, BatchStatsTracker.SourceStats stats,
                             int success, int failure, boolean cancelled) {
        if (stats != null) {
            stats.decrementActive();
            if (stats.getQueuedCount() == 0 && stats.getActiveCount() == 0) {
                sourceStats.remove(qb.batch.getSourceId());
            }
        }

        activeCount.decrementAndGet();
        activeBatches.remove(qb.batch.getBatchId());

        long processingTime = System.currentTimeMillis() - startTime;
        BatchStatsTracker.updateGlobalBps(success + failure, processingTime);
        qb.complete(cancelled, success, failure, processingTime);

        try {
            BatchProgressFeedbackHelper.removeScoreboardJob(qb.batch.getSourceId(), qb.batch.getBatchId());
        } catch (Throwable ignored) {}

        synchronized (workerLock) {
            workerLock.notifyAll();
        }
    }

    private static class PackedBatchData {
        final long[] positions;
        final int[] blockIds;
        final int total;

        PackedBatchData(long[] positions, int[] blockIds, int total) {
            this.positions = positions;
            this.blockIds = blockIds;
            this.total = total;
        }
    }

    private static class QueuedBatch {
        final BatchOperation batch;
        final CompletableFuture<BatchResult> future;
        final long[] packedPositions;
        final int[] blockIds;
        final int totalBlocks;
        final AtomicInteger warmupTicks = new AtomicInteger(0);
        final AtomicInteger ticksElapsed = new AtomicInteger(0);
        volatile long progressStartMillis = 0L;
        volatile long lastDisplayMillis = 0L;
        volatile boolean warmupDone = false;
        final AtomicReference<Double> emaBps = new AtomicReference<>(0.0);
        // the pump's place in it
        volatile int next;
        volatile long startTime;
        volatile BatchStatsTracker.SourceStats stats;
        final AtomicInteger success = new AtomicInteger();
        final AtomicInteger failure = new AtomicInteger();

        QueuedBatch(BatchOperation batch, long[] positions, int[] blockIds) {
            this.batch = batch;
            this.future = new CompletableFuture<>();
            this.packedPositions = positions;
            this.blockIds = blockIds;
            this.totalBlocks = positions != null ? positions.length : 0;
        }

        int size() { return packedPositions != null ? packedPositions.length : 0; }

        void complete(boolean cancelled, int success, int failure, long time) {
            future.complete(new BatchResultImpl(batch.getBatchId(), success, failure, time, cancelled));
        }
    }

    private static class BatchResultImpl implements BatchResult {
        private final String batchId;
        private final int successCount;
        private final int failureCount;
        private final long processingTimeMs;
        private final boolean cancelled;

        BatchResultImpl(String batchId, int success, int failure, long time, boolean cancelled) {
            this.batchId = batchId;
            this.successCount = success;
            this.failureCount = failure;
            this.processingTimeMs = time;
            this.cancelled = cancelled;
        }

        @Override public String getBatchId() { return batchId; }
        @Override public int getSuccessCount() { return successCount; }
        @Override public int getFailureCount() { return failureCount; }
        @Override public long getProcessingTimeMs() { return processingTimeMs; }
        @Override public boolean wasCancelled() { return cancelled; }
    }

    private static class Logger {
        /** Checked before building a debug line: the line was built per block with debug off (a position's toString each). */
        final boolean debugEnabled = Boolean.parseBoolean(System.getProperty("buildpali.debug", "false"));

        private void log(String level, String message) {
            System.out.println(level + ": " + message);
        }

        void debug(String message) {
            if (debugEnabled) log("DEBUG", message);
        }

        void info(String message) {
            log("INFO", message);
        }

        void error(String message, Throwable throwable) {
            System.err.println("ERROR: " + message);
            if (throwable != null) throwable.printStackTrace(System.err);
        }
    }

    private static class ChunkedBatchOperation implements BatchOperation {
        private final BatchOperation parent;
        private final int startIndex;
        private final int endIndex;

        ChunkedBatchOperation(BatchOperation parent, int start, int end) {
            this.parent = parent;
            this.startIndex = start;
            this.endIndex = end;
        }

        @Override public String getBatchId() { return parent.getBatchId() + "-" + startIndex; }
        @Override public String getSourceId() { return parent.getSourceId(); }
        @Override public int getPriority() { return parent.getPriority(); }
        @Override public int getBlockCount() { return Math.max(0, endIndex - startIndex); }
        @Override public Iterable<BlockChange> getBlockChanges() { return Collections.emptyList(); }
        @Override public void addBlockChange(BlockPos3i pos, Block block) {
            throw new UnsupportedOperationException();
        }
        @Override public void cancel() { parent.cancel(); }
        @Override public boolean isCancelled() { return parent.isCancelled(); }
    }
}