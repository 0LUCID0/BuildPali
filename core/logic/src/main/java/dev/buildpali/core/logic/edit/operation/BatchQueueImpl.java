package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.pos.PackedPos;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * High-performance asynchronous batch operation queue.
 * Handles concurrency scheduling, tick-time slicing, rate limiting, and block mutation.
 */
public class BatchQueueImpl implements BatchQueue {

    private static final int MICRO_BATCH_SIZE = 8192;
    private static final int BULK_COLUMN_BATCH_SIZE = 65_536;

    private final Scheduler scheduler;
    private final WorldAccess worldAccess;
    private final BlockingQueue<QueuedBatch> queue = new LinkedBlockingQueue<>();
    private final Map<String, QueuedBatch> activeBatches = new ConcurrentHashMap<>();
    private final Map<String, BatchStatsTracker.SourceStats> sourceStats = new ConcurrentHashMap<>();
    private final AtomicInteger activeCount = new AtomicInteger(0);
    /** Blocks this queue has written, over its whole life (a job's queue: the job's). */
    private final AtomicLong blocksWritten = new AtomicLong();
    /** Blocks handed to this queue, over its whole life. */
    private final AtomicLong blocksSubmitted = new AtomicLong();
    /** The edit feeding this queue has handed it everything (AsyncEditSession.commit): blocksSubmitted is its size. */
    private volatile boolean submissionsDone;
    private final Object workerLock = new Object();
    /** Batches handed to the pump at once so full 4M+ column fills coalesce in one tick pass instead of stalling at 256. */
    private final AtomicInteger maxConcurrent = new AtomicInteger(1024);
    /** Server-thread time per tick for the pump, shared by every queue (see {@link #pump}). */
    private final AtomicInteger msBudgetPerTick = new AtomicInteger(EditTickBudget.DEFAULT_MS);

    private volatile int rateLimitBps = Integer.MAX_VALUE;

    /** How the edit this queue serves was ended early; null while it was not. */
    private volatile Ended ended;

    private enum Ended { CANCELLED, STOPPED }

    // ---- The pump: batches placed on the server thread, at each tick's end, within a budget ----
    private final ConcurrentLinkedQueue<QueuedBatch> ready = new ConcurrentLinkedQueue<>();
    private final AtomicBoolean pumpScheduled = new AtomicBoolean(false);

    private final BatchQueueWorkerLifecycle workerLifecycle;
    private final BatchQueuePumpController pumpController;

    public BatchQueueImpl(Scheduler scheduler, WorldAccess worldAccess) {
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.worldAccess = Objects.requireNonNull(worldAccess, "worldAccess");
        this.workerLifecycle = new BatchQueueWorkerLifecycle(
            this.queue,
            this.activeCount,
            this.maxConcurrent,
            this.workerLock,
            this::startBatchProcessing,
            null
        );
        this.pumpController = new BatchQueuePumpController(
            scheduler,
            worldAccess,
            this.ready,
            this.activeBatches,
            this.sourceStats,
            this.activeCount,
            this.msBudgetPerTick,
            this.pumpScheduled,
            this.blocksWritten,
            this.workerLock,
            () -> rateLimitBps,
            this::changeSink,
            this::recordsBlockChanges,
            this::onBlockChange
        );
    }

    /** A worker to move what was just queued, unless one is running (or the queue was shut down). */
    private void ensureWorker() {
        workerLifecycle.ensureWorker();
    }

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-edit");

    @Override
    public CompletableFuture<BatchResult> submit(BatchOperation batch) {
        Objects.requireNonNull(batch, "batch");
        if (ended != null) {
            return CompletableFuture.completedFuture(new BatchResultImpl(batch.getBatchId(), 0, 0, 0, ended == Ended.CANCELLED));
        }
        CompletableFuture<BatchResult> result = accept(batch);
        if (ended != null) dropAll();   // ended while it was being handed over
        return result;
    }

    private CompletableFuture<BatchResult> accept(BatchOperation batch) {
        if (batch instanceof BoxFillBatchOperation) {
            return submitBoxFill((BoxFillBatchOperation) batch);
        }
        BatchDataPacker.PackedBatchData packedData = BatchDataPacker.pack(batch);

        LOG.trace("Submitting batch {}, {} blocks", batch.getBatchId(), packedData.total);
        blocksSubmitted.addAndGet(packedData.total);

        CompletableFuture<BatchResult> result = packedData.total <= MICRO_BATCH_SIZE
            ? submitSingleBatch(batch, packedData) : submitSplitBatches(batch, packedData);
        ensureWorker();
        return result;
    }

    private CompletableFuture<BatchResult> submitBoxFill(BoxFillBatchOperation box) {
        int total = box.getBlockCount();
        blocksSubmitted.addAndGet(total);
        boolean bulkWrites = worldAccess instanceof BulkBlockWriter && ((BulkBlockWriter) worldAccess).writesInBulk();
        int singleCap = bulkWrites ? BULK_COLUMN_BATCH_SIZE : MICRO_BATCH_SIZE;
        boolean oneChunk = (box.minX >> 4) == (box.maxX >> 4) && (box.minZ >> 4) == (box.maxZ >> 4);
        List<QueuedBatch> batches;
        CompletableFuture<BatchResult> result;
        if (oneChunk && total <= singleCap) {
            QueuedBatch qb = new QueuedBatch(box, box);
            batches = Collections.singletonList(qb);
            result = qb.future;
        } else {
            List<BoxFillBatchOperation> slices = bulkWrites
                ? BoxFillBatchOperation.sliceByChunkColumns(
                    box.getSourceId(), box.getPriority(),
                    box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, box.block, box.fromBlockId)
                : BoxFillBatchOperation.sliceByChunkAndSections(
                    box.getSourceId(), box.getPriority(),
                    box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, box.block, box.fromBlockId);
            batches = new ArrayList<>(slices.size());
            List<CompletableFuture<BatchResult>> partFutures = new ArrayList<>(slices.size());
            int offset = 0;
            for (BoxFillBatchOperation slice : slices) {
                int len = slice.getBlockCount();
                BatchOperation partOp = new ChunkedBatchOperation(box, offset, offset + len);
                QueuedBatch qb = new QueuedBatch(partOp, slice);
                batches.add(qb);
                partFutures.add(qb.future);
                offset += len;
            }
            result = BatchDataPacker.aggregateFutures(box.getBatchId(), partFutures);
        }

        if (bulkWrites && tryDirectEnqueueBox(box, batches)) {
            return result;
        }

        for (QueuedBatch qb : batches) {
            if (!queue.offer(qb)) {
                throw new IllegalStateException("Failed to enqueue box batch");
            }
            updateSourceStats(qb.batch.getSourceId(), qb.batch.getBlockCount());
        }
        ensureWorker();
        return result;
    }

    private boolean tryDirectEnqueueBox(BoxFillBatchOperation box, List<QueuedBatch> batches) {
        synchronized (workerLock) {
            if (!queue.isEmpty() || activeCount.get() + batches.size() > maxConcurrent.get()) {
                return false;
            }
            activeCount.addAndGet(batches.size());
        }

        ((BulkBlockWriter) worldAccess).chunksLoadedBox(box.minX, box.minZ, box.maxX, box.maxZ);
        BatchStatsTracker.SourceStats stats = sourceStats.computeIfAbsent(
            box.getSourceId(), k -> new BatchStatsTracker.SourceStats());
        long now = System.currentTimeMillis();
        for (QueuedBatch qb : batches) {
            qb.warmupTicks.set(0);
            qb.startTime = now;
            qb.stats = stats;
            qb.next = 0;
            stats.incrementDirectActive(qb.batch.getBlockCount());
            activeBatches.put(qb.batch.getBatchId(), qb);
        }
        for (QueuedBatch qb : batches) {
            ready.add(qb);
        }
        pumpController.kick();
        return true;
    }

    @Override
    public boolean cancel() {
        return end(Ended.CANCELLED);
    }

    @Override
    public int stop() {
        return end(Ended.STOPPED) ? (int) Math.min(Integer.MAX_VALUE, blocksWritten.get()) : -1;
    }

    private boolean end(Ended how) {
        if (ended != null) return false;
        ended = how;
        dropAll();
        return true;
    }

    private void dropAll() {
        BatchQueueCancellationHandler.dropAll(ended == Ended.CANCELLED, queue, activeBatches, ready, activeCount, workerLock);
    }

    @Override
    public boolean isStopped() {
        return ended == Ended.STOPPED;
    }

    @Override
    public boolean cancelBatch(String batchId) {
        return BatchQueueCancellationHandler.cancelBatch(batchId, queue, activeBatches, activeCount, workerLock);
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

    /** Server-thread time per tick this queue's pump may use, in milliseconds. */
    public int getMsBudgetPerTick() {
        return msBudgetPerTick.get();
    }

    public void setMsBudgetPerTick(int budget) {
        if (budget < 1) {
            throw new IllegalArgumentException("Budget must be >= 1");
        }
        this.msBudgetPerTick.set(budget);
    }

    /** Stops the queue for good: its worker, if one runs, and no new one after. */
    public void shutdown() {
        workerLifecycle.shutdown();
    }

    /** Whether a worker thread is running for this queue (tests). */
    boolean hasWorker() {
        return workerLifecycle.hasWorker();
    }

    /** Whether non-bulk writes need per-block before/after callbacks (history or trace logging). */
    protected boolean recordsBlockChanges() {
        return LOG.isTraceEnabled();
    }

    protected void onBlockChange(String batchId, BlockPos3i pos, Block before, Block after) {
        if (LOG.isTraceEnabled()) LOG.trace("Block changed in batch {} at {}: {} -> {}", batchId, pos, before, after);
    }

    /** Where a bulk write of {@code batchId}'s blocks says what it changed: null, no one keeps them here. */
    protected BulkBlockWriter.ChangeSink changeSink(String batchId) {
        return null;
    }

    private CompletableFuture<BatchResult> submitSingleBatch(BatchOperation batch, BatchDataPacker.PackedBatchData data) {
        QueuedBatch qb = new QueuedBatch(batch, data.positions, data.blockIds, 0, data.total);
        if (!queue.offer(qb)) throw new IllegalStateException("Failed to enqueue batch");
        updateSourceStats(batch.getSourceId(), batch.getBlockCount());
        return qb.future;
    }

    private CompletableFuture<BatchResult> submitSplitBatches(BatchOperation batch, BatchDataPacker.PackedBatchData data) {
        List<CompletableFuture<BatchResult>> partFutures = new ArrayList<>();

        // parts cut between sections, not in one: a section's blocks reach the writer together (see PackedPos.runEnd)
        for (int start = 0, end; start < data.total; start = end) {
            end = PackedPos.runEnd(data.positions, start, data.total, MICRO_BATCH_SIZE);
            int len = end - start;

            BatchOperation partOp = new ChunkedBatchOperation(batch, start, end);
            QueuedBatch qb = new QueuedBatch(partOp, data.positions, data.blockIds, start, len);
            if (!queue.offer(qb)) throw new IllegalStateException("Failed to enqueue split batch");
            updateSourceStats(batch.getSourceId(), len);
            partFutures.add(qb.future);
        }

        return BatchDataPacker.aggregateFutures(batch.getBatchId(), partFutures);
    }

    private void updateSourceStats(String sourceId, int blockCount) {
        sourceStats.computeIfAbsent(sourceId, k -> new BatchStatsTracker.SourceStats())
                   .incrementQueued(blockCount);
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
        qb.warmupTicks.set(0);

        qb.startTime = startTime;
        qb.stats = stats;
        qb.next = 0;
        // chunks of the batch not loaded are asked for now, to load in the background in the edit's order; the pump
        // waits for them
        if (worldAccess instanceof BulkBlockWriter) {
            BulkBlockWriter bulk = (BulkBlockWriter) worldAccess;
            if (qb.boxFill != null) {
                bulk.chunksLoadedBox(
                    qb.boxFill.minX, qb.boxFill.minZ, qb.boxFill.maxX, qb.boxFill.maxZ);
            } else if (qb.packedPositions != null) {
                int end = qb.offset + qb.size();
                bulk.chunksLoaded(qb.packedPositions, qb.offset, end);
                if (bulk.writesInBulk()) {
                    Block[] pal = BatchBlockWriter.paletteFor(qb.blockIds, qb.offset, end);
                    qb.preparedPalette = pal;
                    try {
                        qb.preparedBulk = bulk.prepareBulk(qb.packedPositions, qb.blockIds, pal, qb.offset, end);
                    } catch (RuntimeException e) {
                        // preparing is only a shortcut: the batch is written cell by cell rather than lost
                        LOG.warn("Preparing a batch of {} blocks failed; writing it without", end - qb.offset, e);
                        qb.preparedBulk = null;
                    }
                }
            }
        }
        ready.add(qb);
        pumpController.kick();
    }
}