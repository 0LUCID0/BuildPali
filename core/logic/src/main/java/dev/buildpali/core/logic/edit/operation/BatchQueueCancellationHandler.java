package dev.buildpali.core.logic.edit.operation;

import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Handles batch cancellation and emergency stopping for BatchQueueImpl.
 */
class BatchQueueCancellationHandler {

    private BatchQueueCancellationHandler() {}

    static int cancelAllForSource(String sourceId,
                                  BlockingQueue<QueuedBatch> queue,
                                  Map<String, QueuedBatch> activeBatches,
                                  Queue<QueuedBatch> ready,
                                  Map<String, BatchStatsTracker.SourceStats> sourceStats,
                                  AtomicInteger activeCount) {
        Objects.requireNonNull(sourceId, "sourceId");
        int cancelled = cancelQueuedBatches(sourceId, true, queue);
        cancelled += cancelActiveBatches(sourceId, true, activeBatches, ready, activeCount);
        sourceStats.remove(sourceId);
        return cancelled;
    }

    static int stopAllForSource(String sourceId,
                                BlockingQueue<QueuedBatch> queue,
                                Map<String, QueuedBatch> activeBatches,
                                Queue<QueuedBatch> ready,
                                Map<String, BatchStatsTracker.SourceStats> sourceStats,
                                AtomicInteger activeCount) {
        Objects.requireNonNull(sourceId, "sourceId");
        int stopped = cancelQueuedBatches(sourceId, false, queue);
        stopped += cancelActiveBatches(sourceId, false, activeBatches, ready, activeCount);
        sourceStats.remove(sourceId);
        return stopped;
    }

    static boolean cancelBatch(String batchId,
                               BlockingQueue<QueuedBatch> queue,
                               Map<String, QueuedBatch> activeBatches,
                               AtomicInteger activeCount) {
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

    static int cancelQueuedBatches(String sourceId, boolean markCancelled, BlockingQueue<QueuedBatch> queue) {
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

    static int cancelActiveBatches(String sourceId, boolean markCancelled,
                                   Map<String, QueuedBatch> activeBatches,
                                   Queue<QueuedBatch> ready,
                                   AtomicInteger activeCount) {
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
}
