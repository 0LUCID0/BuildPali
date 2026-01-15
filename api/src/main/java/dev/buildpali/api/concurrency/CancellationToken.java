package dev.buildpali.api.concurrency;

/**
 * Token for cancelling an ongoing operation.
 */
public interface CancellationToken {
    /**
     * Check if cancellation has been requested.
     */
    boolean isCancelled();

    /**
     * Check if cancellation has been requested (alias).
     */
    default boolean isCancellationRequested() {
        return isCancelled();
    }

    /**
     * Request cancellation.
     */
    void cancel();

    /**
     * Request cancellation with a reason.
     */
    default void cancel(String reason) {
        cancel();
    }

    /**
     * Get the cancellation reason.
     */
    default String getReason() {
        return "Cancelled";
    }
}

