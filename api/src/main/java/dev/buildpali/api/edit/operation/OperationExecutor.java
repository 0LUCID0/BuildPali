package dev.buildpali.api.edit.operation;

import java.util.concurrent.CompletableFuture;

import dev.buildpali.api.annotations.SPI;

/**
 * Executes an Operation asynchronously or synchronously depending on
 * platform capabilities.  
 *
 * This SPI abstraction allows Core to schedule multistep operations
 * without depending on any specific thread model provided by a platform
 * (Fabric, Forge, Velocity, etc.).
 *
 * The executor is responsible for:
 *   - Repeatedly calling step() until the operation completes.
 *   - Respecting cancellation tokens supplied inside the OperationContext.
 *   - Notifying an optional progress listener.
 *   - Ensuring thread-safety and proper main-thread handover if required.
 *
 * Implementations must guarantee that:
 *   - Operations are run incrementally.
 *   - WorldAccess rules are honored (async/non-async edits).
 *   - Listener callbacks are invoked safely.
 */
@SPI
public interface OperationExecutor {

    /**
     * Executes an operation until completion.
     *
     * Implementations should:
     *   - Create or reuse a worker thread or scheduler.
     *   - Perform incremental step() calls.
     *   - Stop execution when the cancellation token requests it.
     *   - Invoke the listener for progress updates (if provided).
     *   - Return a CompletableFuture that completes when finished
     *     or completes exceptionally on failure.
     *
     * @param op        the operation to execute
     * @param ctx       contextual environment for the operation
     * @param listener  optional progress listener may be null
     * @return a future completed when the operation finishes or fails
     */
    CompletableFuture<Void> execute(
            Operation op,
            OperationContext ctx,
            OperationProgressListener listener
    );
}