package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.operation.BatchQueue;

/**
 * Immutable implementation of {@link BatchQueue.BatchResult}.
 */
class BatchResultImpl implements BatchQueue.BatchResult {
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

    @Override
    public String getBatchId() {
        return batchId;
    }

    @Override
    public int getSuccessCount() {
        return successCount;
    }

    @Override
    public int getFailureCount() {
        return failureCount;
    }

    @Override
    public long getProcessingTimeMs() {
        return processingTimeMs;
    }

    @Override
    public boolean wasCancelled() {
        return cancelled;
    }
}
