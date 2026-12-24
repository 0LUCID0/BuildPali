package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.pos.PackedPos;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.IntSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Manages the server-thread execution pump and tick budgeting for BatchQueueImpl.
 */
class BatchQueuePumpController {

    private static final int MICRO_BATCH_SIZE = 8192;
    private static final Object BUDGET_LOCK = new Object();
    private static int budgetTick = Integer.MIN_VALUE;
    private static long budgetUsedNanos;
    private static final Logger LOG = LoggerFactory.getLogger("buildpali-edit");

    private final Scheduler scheduler;
    private final WorldAccess worldAccess;
    private final Queue<QueuedBatch> ready;
    private final Map<String, QueuedBatch> activeBatches;
    private final Map<String, BatchStatsTracker.SourceStats> sourceStats;
    private final AtomicInteger activeCount;
    private final AtomicInteger msBudgetPerTick;
    private final AtomicBoolean pumpScheduled;
    private final AtomicLong blocksWritten;
    private final Object workerLock;
    private final IntSupplier rateLimitSupplier;
    private final Function<String, BulkBlockWriter.ChangeSink> changeSinkFunction;
    private final BooleanSupplier recordsBlockChanges;
    private final BlockChangeListener blockChangeListener;

    interface BlockChangeListener {
        void onBlockChange(String batchId, BlockPos3i pos, Block before, Block after);
    }

    BatchQueuePumpController(Scheduler scheduler,
                             WorldAccess worldAccess,
                             Queue<QueuedBatch> ready,
                             Map<String, QueuedBatch> activeBatches,
                             Map<String, BatchStatsTracker.SourceStats> sourceStats,
                             AtomicInteger activeCount,
                             AtomicInteger msBudgetPerTick,
                             AtomicBoolean pumpScheduled,
                             AtomicLong blocksWritten,
                             Object workerLock,
                             IntSupplier rateLimitSupplier,
                             Function<String, BulkBlockWriter.ChangeSink> changeSinkFunction,
                             BooleanSupplier recordsBlockChanges,
                             BlockChangeListener blockChangeListener) {
        this.scheduler = scheduler;
        this.worldAccess = worldAccess;
        this.ready = ready;
        this.activeBatches = activeBatches;
        this.sourceStats = sourceStats;
        this.activeCount = activeCount;
        this.msBudgetPerTick = msBudgetPerTick;
        this.pumpScheduled = pumpScheduled;
        this.blocksWritten = blocksWritten;
        this.workerLock = workerLock;
        this.rateLimitSupplier = rateLimitSupplier;
        this.changeSinkFunction = changeSinkFunction;
        this.recordsBlockChanges = recordsBlockChanges;
        this.blockChangeListener = blockChangeListener;
    }

    /**
     * The thread pumps run on (the server thread), seen at each pump; until then, or once it has ended (a closed
     * single-player world), every kick waits for a tick end.
     */
    private static volatile Thread pumpThread;

    /**
     * Pumps at this tick's end, or sooner when the batch came from another thread and the server is idle between ticks:
     * a server task runs in that gap at once, so a small edit is written when it is ready instead of up to a tick later.
     * Whichever of the two runs first pumps; the budget is the same per-tick one either way.
     */
    void kick() {
        if (pumpScheduled.compareAndSet(false, true)) {
            AtomicBoolean taken = new AtomicBoolean();
            Runnable once = () -> {
                if (taken.compareAndSet(false, true)) pump();
            };
            scheduler.runAtTickEnd(once);
            Thread server = pumpThread;
            if (server != null && server.isAlive() && Thread.currentThread() != server) {
                scheduler.runSync(once);
            }
        }
    }

    /** Re-arms a pump that stopped on its budget: at the tick end only, or it would run again at once and spin. */
    private void kickAtTickEnd() {
        if (pumpScheduled.compareAndSet(false, true)) {
            scheduler.runAtTickEnd(this::pump);
        }
    }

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

    void pump() {
        long start = System.nanoTime();
        pumpThread = Thread.currentThread();
        long tracked = scheduler.availableEditBudgetNanos(msBudgetPerTick.get());
        boolean useTracked = tracked >= 0L;
        long allowed = useTracked ? tracked : budgetLeft();
        long deadlineNs = start + allowed;
        try {
            if (allowed <= 0L) {
                return;
            }
            QueuedBatch qb;
            while ((qb = ready.peek()) != null) {
                if (qb.batch.isCancelled()) {
                    ready.poll();
                    if (activeBatches.containsKey(qb.batch.getBatchId())) {
                        finishBatch(qb, qb.startTime, qb.stats, qb.success.get(), qb.failure.get(), true);
                    }
                    continue;
                }
                if (rateLimitSupplier.getAsInt() == 0 || System.nanoTime() - start >= allowed) {
                    break;
                }
                int total = qb.size();
                if (qb.next < total) {
                    if (qb.boxFill != null) {
                        if (worldAccess instanceof BulkBlockWriter
                                && !((BulkBlockWriter) worldAccess).chunksLoadedBox(
                                    qb.boxFill.minX, qb.boxFill.minZ, qb.boxFill.maxX, qb.boxFill.maxZ)) {
                            break;
                        }
                        if (worldAccess instanceof BulkBlockWriter && ((BulkBlockWriter) worldAccess).writesInBulk()
                                && qb.next == 0) {
                            coalesceAndRunBoxFill(qb, deadlineNs);
                            continue;
                        }
                        int nextIdx;
                            try {
                                nextIdx = processBoxFill(qb, qb.next, deadlineNs, qb.success, qb.failure, qb.stats);
                            } catch (Exception e) {
                                LOG.error("Error processing box batch", e);
                                qb.failure.addAndGet(total - qb.next);
                                nextIdx = total;
                            }
                            qb.next = nextIdx;
                            qb.ticksElapsed.incrementAndGet();
                            BatchProgressFeedbackHelper.updateProgressDisplay(worldAccess, qb, qb.success.get() + qb.failure.get());
                        } else {
                        int startIndex = qb.offset + qb.next;
                        int end = PackedPos.runEnd(qb.packedPositions, startIndex, qb.offset + total, MICRO_BATCH_SIZE);
                        if (worldAccess instanceof BulkBlockWriter
                                && !((BulkBlockWriter) worldAccess).chunksLoaded(qb.packedPositions, startIndex, end)) {
                            break;
                        }
                        int nextIdx;
                        try {
                            nextIdx = processBlockRange(qb, startIndex, end, deadlineNs, qb.success, qb.failure, qb.stats) - qb.offset;
                        } catch (Exception e) {
                            LOG.error("Error processing batch", e);
                            qb.failure.addAndGet(total - qb.next);
                            nextIdx = total;
                        }
                        qb.next = nextIdx;
                        qb.ticksElapsed.incrementAndGet();
                        BatchProgressFeedbackHelper.updateProgressDisplay(worldAccess, qb, qb.success.get() + qb.failure.get());
                    }
                }
                if (qb.next >= total) {
                    ready.poll();
                    finishBatch(qb, qb.startTime, qb.stats, qb.success.get(), qb.failure.get(), false);
                }
            }
        } finally {
            long elapsed = System.nanoTime() - start;
            if (useTracked) {
                scheduler.recordEditTimeSpent(elapsed);
            } else {
                spend(elapsed);
            }
            pumpScheduled.set(false);
            if (!ready.isEmpty()) {
                kickAtTickEnd();
            }
        }
    }

    private BatchBlockWriter.BlockChangeCallback callbackIfNeeded() {
        return blockChangeListener != null && (recordsBlockChanges == null || recordsBlockChanges.getAsBoolean())
            ? blockChangeListener::onBlockChange : null;
    }

    private static String parentBatchIdOf(QueuedBatch qb) {
        return qb.batch instanceof ChunkedBatchOperation
            ? ((ChunkedBatchOperation) qb.batch).parent.getBatchId() : qb.batch.getBatchId();
    }

    private void coalesceAndRunBoxFill(QueuedBatch first, long deadlineNs) {
        ready.poll();
        BoxFillBatchOperation firstBox = first.boxFill;
        String sourceId = firstBox.getSourceId();
        String sinkKey = parentBatchIdOf(first);
        int minY = firstBox.minY;
        int mergedMaxY = firstBox.maxY;
        int mergedCount = firstBox.getBlockCount();
        List<QueuedBatch> merged = new ArrayList<>();
        merged.add(first);

        while (true) {
            QueuedBatch next = ready.peek();
            if (next == null || next.boxFill == null || next.next != 0 || next.batch.isCancelled()) {
                break;
            }
            BoxFillBatchOperation nb = next.boxFill;
            if (!java.util.Objects.equals(sourceId, nb.getSourceId()) || first.stats != next.stats) {
                break;
            }
            if (nb.minX != firstBox.minX || nb.maxX != firstBox.maxX
                    || nb.minZ != firstBox.minZ || nb.maxZ != firstBox.maxZ
                    || !firstBox.block.equals(nb.block)
                    || !java.util.Objects.equals(firstBox.fromBlockId, nb.fromBlockId)
                    || mergedMaxY + 1 != nb.minY) {
                break;
            }
            if ((long) (nb.maxY - minY + 1) > 256L || (long) mergedCount + nb.getBlockCount() > 65_536L) {
                break;
            }
            ready.poll();
            merged.add(next);
            mergedMaxY = nb.maxY;
            mergedCount += nb.getBlockCount();
        }

        BulkBlockWriter bulk = (BulkBlockWriter) worldAccess;
        BulkBlockWriter.ChangeSink sink = changeSinkFunction != null ? changeSinkFunction.apply(sinkKey) : null;
        int written = -1;
        try {
            written = firstBox.fromBlockId != null
                ? bulk.replaceBoxBulk(firstBox.minX, minY, firstBox.minZ,
                    firstBox.maxX, mergedMaxY, firstBox.maxZ, firstBox.fromBlockId, firstBox.block, sink)
                : bulk.fillBoxBulk(firstBox.minX, minY, firstBox.minZ,
                    firstBox.maxX, mergedMaxY, firstBox.maxZ, firstBox.block, sink);
        } catch (Exception e) {
            LOG.error("Coalesced box fill of {} blocks failed", mergedCount, e);
        }

        if (written >= 0) {
            int remaining = written;
            for (QueuedBatch qb : merged) {
                int boxTotal = qb.boxFill.getBlockCount();
                int ok = Math.min(boxTotal, remaining);
                int fail = boxTotal - ok;
                remaining -= ok;
                qb.success.addAndGet(ok);
                qb.failure.addAndGet(fail);
                blocksWritten.addAndGet(ok);
                if (qb.stats != null && ok > 0) {
                    qb.stats.addCompletedBatch(ok);
                }
                qb.next = boxTotal;
                qb.ticksElapsed.incrementAndGet();
                BatchProgressFeedbackHelper.updateProgressDisplay(worldAccess, qb, ok + fail);
                finishBatch(qb, qb.startTime, qb.stats, qb.success.get(), qb.failure.get(), false);
            }
            return;
        }

        for (QueuedBatch qb : merged) {
            int boxTotal = qb.boxFill.getBlockCount();
            int nextIdx;
            try {
                nextIdx = processBoxFill(qb, qb.next, deadlineNs, qb.success, qb.failure, qb.stats);
            } catch (Exception e) {
                LOG.error("Fallback box fill failed", e);
                qb.failure.addAndGet(boxTotal - qb.next);
                nextIdx = boxTotal;
            }
            qb.next = nextIdx;
            qb.ticksElapsed.incrementAndGet();
            BatchProgressFeedbackHelper.updateProgressDisplay(worldAccess, qb, qb.success.get() + qb.failure.get());
            if (qb.next >= boxTotal) {
                finishBatch(qb, qb.startTime, qb.stats, qb.success.get(), qb.failure.get(), false);
            } else {
                ready.offer(qb);
            }
        }
    }

    private int processBlockRange(QueuedBatch qb, int start, int end, long deadlineNs,
                                  AtomicInteger success, AtomicInteger failure, BatchStatsTracker.SourceStats stats) {
        String batchId = qb.batch instanceof ChunkedBatchOperation
            ? ((ChunkedBatchOperation) qb.batch).parent.getBatchId() : qb.batch.getBatchId();
        BulkBlockWriter.ChangeSink sink = changeSinkFunction != null ? changeSinkFunction.apply(batchId) : null;
        return BatchBlockWriter.processBlockRange(worldAccess, qb, start, end, deadlineNs, success, failure, blocksWritten,
                stats, sink, callbackIfNeeded());
    }

    private int processBoxFill(QueuedBatch qb, int startIndex, long deadlineNs,
                               AtomicInteger success, AtomicInteger failure, BatchStatsTracker.SourceStats stats) {
        String batchId = qb.batch instanceof ChunkedBatchOperation
            ? ((ChunkedBatchOperation) qb.batch).parent.getBatchId() : qb.batch.getBatchId();
        BulkBlockWriter.ChangeSink sink = changeSinkFunction != null ? changeSinkFunction.apply(batchId) : null;
        return BatchBlockWriter.processBoxFill(worldAccess, qb, startIndex, deadlineNs, success, failure, blocksWritten,
                stats, sink, callbackIfNeeded());
    }

    void finishBatch(QueuedBatch qb, long startTime, BatchStatsTracker.SourceStats stats,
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
        qb.clearPrepared();
        qb.complete(cancelled, success, failure, processingTime);

        try {
            BatchProgressFeedbackHelper.removeScoreboardJob(qb.batch.getSourceId(), qb.batch.getBatchId());
        } catch (Throwable ignored) {}

        synchronized (workerLock) {
            workerLock.notifyAll();
        }
    }
}
