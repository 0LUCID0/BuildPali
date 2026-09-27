package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.operation.BatchQueue;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Collects execution metrics and aggregates batch results for AsyncEditSession.
 */
class EditSessionBatchCollector {

    private EditSessionBatchCollector() {}

    /**
     * Aggregates completed batch futures into an EditResult.
     *
     * @param batches list of batch futures
     * @return aggregated EditResult with success/failure counts and elapsed time
     */
    static AsyncEditSession.EditResult collectResults(List<CompletableFuture<BatchQueue.BatchResult>> batches) {
        int totalSuccess = 0;
        int totalFailure = 0;
        long totalTime = 0;

        for (CompletableFuture<BatchQueue.BatchResult> future : batches) {
            try {
                BatchQueue.BatchResult result = future.getNow(null);
                if (result != null) {
                    totalSuccess += result.getSuccessCount();
                    totalFailure += result.getFailureCount();
                    totalTime += result.getProcessingTimeMs();
                }
            } catch (Exception e) {
                // Batch failed or not completed
            }
        }

        return new AsyncEditSession.EditResult(totalSuccess, totalFailure, totalTime);
    }
}
