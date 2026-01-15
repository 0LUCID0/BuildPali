// java
package dev.buildpali.api.concurrency;

/**
 * API-level contract for cancelling asynchronous edit operations.
 * Core implementation should implement this and provide cancellation by source id.
 */
public interface AsyncEditExecutor {
    /**
     * Cancels all outstanding asynchronous edits started by the given source id.
     *
     * @param sourceId the id (e.g., player id) that started the edits
     */
    void cancelAllForSource(String sourceId);
}
