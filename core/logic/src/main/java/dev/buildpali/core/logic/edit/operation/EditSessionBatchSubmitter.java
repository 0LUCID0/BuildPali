package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.operation.BatchOperation;

import java.util.List;
import java.util.function.Consumer;

/**
 * Packs pending changes into batches and hands them on.
 */
class EditSessionBatchSubmitter {

    private EditSessionBatchSubmitter() {}

    /**
     * Packs changes into chunk-aligned or size-aligned batches and hands them to {@code submit} in order.
     */
    static void submitBatches(List<EditSessionPendingChanges.PendingChange> toFlush,
                              String sourceId,
                              int basePriority,
                              int bufferSize,
                              boolean chunkBatching,
                              Consumer<BatchOperation> submit) {
        List<BatchOperation> batches;
        if (chunkBatching) {
            // packed per chunk as the queue runs them: no object per change on the way
            batches = ChunkBatcher.packByChunk(toFlush, sourceId, basePriority);
        } else {
            batches = ChunkBatcher.batchBySize(toFlush, sourceId, basePriority, bufferSize);
        }

        batches.forEach(submit);
    }
}
