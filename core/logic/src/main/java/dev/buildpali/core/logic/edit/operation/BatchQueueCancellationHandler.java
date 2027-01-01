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
                                  AtomicInteger activeCount,
                                  Object workerLock) {
        Objects.requireNonNull(sourceId, "sourceId");
        int cancelled = cancelQueuedBatches(sourceId, true, queue);
        cancelled += cancelActiveBatches(sourceId, true, activeBatches, ready, activeCount, workerLock);
        sourceStats.remove(sourceId);
        return cancelled;
    }

    static int stopAllForSource(String sourceId,
                                BlockingQueue<QueuedBatch> queue,
                                Map<String, QueuedBatch> activeBatches,
                                Queue<QueuedBatch> ready,
                                Map<String, BatchStatsTracker.SourceStats> sourceStats,
                                AtomicInteger activeCount,
                                Object workerLock) {
        Objects.requireNonNull(sourceId, "sourceId");
        int stopped = cancelQueuedBatches(sourceId, false, queue);
        stopped += cancelActiveBatches(sourceId, false, activeBatches, ready, activeCount, workerLock);
        sourceStats.remove(sourceId);
        return stopped;
    }

    static boolean cancelBatch(String batchId,
                               BlockingQueue<QueuedBatch> queue,
                               Map<String, QueuedBatch> activeBatches,
                               AtomicInteger activeCount,
                               Object workerLock) {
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
            if (activeBatches.remove(batchId) != null) {
                activeCount.decrementAndGet();
                synchronized (workerLock) {
                    workerLock.notifyAll();
                }
            }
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
                                   AtomicInteger activeCount,
                                   Object workerLock) {
        Queue<QueuedBatch> toRemove = new ArrayDeque<>();
        for (QueuedBatch qb : activeBatches.values()) {
            if (qb.batch.getSourceId().equals(sourceId)) {
                qb.batch.cancel();
                toRemove.add(qb);
            }
        }
        if (toRemove.isEmpty()) {
            return 0;
        }
        int decremented = 0;
        for (QueuedBatch qb : toRemove) {
            if (activeBatches.remove(qb.batch.getBatchId()) != null) {
                activeCount.decrementAndGet();
                decremented++;
            }
            qb.complete(markCancelled, 0, 0, 0);
        }
        // Single O(n) pass instead of O(n^2) per-batch ConcurrentLinkedQueue.remove
        ready.removeIf(q -> q.batch.isCancelled());
        if (decremented > 0) {
            synchronized (workerLock) {
                workerLock.notifyAll();
            }
        }
        return toRemove.size();
    }
}
