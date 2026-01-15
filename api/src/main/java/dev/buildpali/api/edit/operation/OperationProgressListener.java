package dev.buildpali.api.edit.operation;

/**
 * Listener for receiving progress updates from an executing Operation.
 *
 * This interface is used by OperationExecutor implementations to forward
 * progress information to UI layers, logging systems, or other observers.
 *
 * All callbacks should be invoked in a thread-safe manner and must never
 * block the executor.
 */
public interface OperationProgressListener {

    /**
     * Called when an operation reports intermediate progress.
     *
     * @param operationId unique identifier of the operation
     * @param done        amount of work completed
     * @param total       total estimated work; may be -1 if unknown
     */
    void onProgress(String operationId, long done, long total);

    /**
     * Called when an operation successfully completes.
     *
     * @param operationId unique identifier of the completed operation
     */
    void onCompleted(String operationId);

    /**
     * Called when an operation fails with an error.
     *
     * @param operationId unique identifier of the failed operation
     * @param error       exception thrown during execution
     */
    void onFailed(String operationId, Throwable error);
}