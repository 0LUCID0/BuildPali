package dev.buildpali.api.edit.operation;

import dev.buildpali.api.concurrency.CancellationToken;
import dev.buildpali.api.annotations.SPI;

/**
 * Represents a multistep world-editing operation.
 *
 * An Operation is a stateful, iterative task that performs block or biome
 * modifications in small steps. This design allows long-running operations
 * to be executed incrementally on async executors without blocking the main
 * thread.
 *
 * Implementations should:
 *   - Maintain internal progress state.
 *   - Perform a small, bounded amount of work per step().
 *   - Respect cancellation requests via the CancellationToken.
 *   - Report when they are complete.
 *
 * Operations are created and executed within the Core module.
 */
@SPI
public interface Operation {

    /**
     * Returns the unique identifier of this operation.
     * Example: "set-blocks", "smooth", "maze-generate".
     *
     * @return unique operation id
     */
    String getId();

    /**
     * Executes a single incremental step of the operation.
     * The implementation must:
     *   - Check token.isCancellationRequested() and abort if true.
     *   - Perform only a bounded amount of work.
     *   - Update its internal progress state.
     *
     * @param ctx   contextual information such as world, session, scheduler
     * @param token cancellation token used to propagate stop requests
     * @throws Exception if any error occurs during execution
     */
    void step(OperationContext ctx, CancellationToken token) throws Exception;

    /**
     * Indicates whether the operation has finished execution.
     * After this returns true, no further step() calls should be made.
     *
     * @return true if the operation has completed
     */
    boolean isComplete();

    /**
     * Returns an estimated amount of total work for this operation.
     * This value is used by async schedulers to divide a load.
     *
     * A return value of -1 indicates that the total work is unknown.
     *
     * @return estimated number of work units, or -1 if unknown
     */
    long getEstimatedWork();
}