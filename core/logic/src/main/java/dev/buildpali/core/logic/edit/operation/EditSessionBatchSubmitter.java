package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.edit.operation.BatchQueue;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Packs pending changes into batches and submits them to the BatchQueue.
 */
class EditSessionBatchSubmitter {

    private EditSessionBatchSubmitter() {}

    /**
     * Packs changes into chunk-aligned or size-aligned batches and submits them to the queue.
     */
    static void submitBatches(List<EditSessionPendingChanges.PendingChange> toFlush,
                              String sourceId,
                              int basePriority,
                              int bufferSize,
                              boolean chunkBatching,
                              BatchQueue batchQueue,
                              List<CompletableFuture<BatchQueue.BatchResult>> pendingBatches,
                              AtomicInteger totalQueued) {
        List<BatchOperation> batches;
        if (chunkBatching) {
            // packed per chunk as the queue runs them: no object per change on the way
            batches = ChunkBatcher.packByChunk(toFlush, sourceId, basePriority);
        } else {
            batches = ChunkBatcher.batchBySize(toFlush, sourceId, basePriority, bufferSize);
        }

        for (BatchOperation batch : batches) {
            CompletableFuture<BatchQueue.BatchResult> future = batchQueue.submit(batch);
            pendingBatches.add(future);
            totalQueued.addAndGet(batch.getBlockCount());
        }
    }
}
