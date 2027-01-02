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

    /** Every batch not written yet ends now; {@code markCancelled}: as a cancelled one. */
    static void dropAll(boolean markCancelled,
                        BlockingQueue<QueuedBatch> queue,
                        Map<String, QueuedBatch> activeBatches,
                        Queue<QueuedBatch> ready,
                        AtomicInteger activeCount,
                        Object workerLock) {
        for (QueuedBatch qb; (qb = queue.poll()) != null; ) {
            qb.batch.cancel();
            qb.complete(markCancelled, 0, 0, 0);
        }
        dropActive(markCancelled, activeBatches, ready, activeCount, workerLock);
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

    private static void dropActive(boolean markCancelled,
                                   Map<String, QueuedBatch> activeBatches,
                                   Queue<QueuedBatch> ready,
                                   AtomicInteger activeCount,
                                   Object workerLock) {
        Queue<QueuedBatch> toRemove = new ArrayDeque<>();
        for (QueuedBatch qb : activeBatches.values()) {
            qb.batch.cancel();
            toRemove.add(qb);
        }
        if (toRemove.isEmpty()) {
            return;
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
    }
}
