package dev.buildpali.core.logic.edit.operation;

/**
 * Result of an edit session commit.
 */
public class EditResult {
    private final int successCount;
    private final int failureCount;
    private final long totalTimeMs;

    public EditResult(int successCount, int failureCount, long totalTimeMs) {
        this.successCount = successCount;
        this.failureCount = failureCount;
        this.totalTimeMs = totalTimeMs;
    }

    public int getSuccessCount() {
        return successCount;
    }

    public int getFailureCount() {
        return failureCount;
    }

    public long getTotalTimeMs() {
        return totalTimeMs;
    }

    public int getTotalCount() {
        return successCount + failureCount;
    }

    public boolean isSuccess() {
        return failureCount == 0;
    }
}
