package dev.buildpali.api.edit.operation;

import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.region.Region;
import dev.buildpali.api.edit.mask.Mask;
import dev.buildpali.api.identity.Player;
import dev.buildpali.api.history.ChangeSet;

/**
 * Provides contextual information required for executing an Operation.
 *
 * An OperationContext is created per execution and is immutable except for
 * progress reporting and change recording. Implementations may supply
 * additional internal state, but operations should only use the methods
 * exposed here.
 *
 * Responsibilities:
 *   - Expose the world being modified.
 *   - Provide access to a region, mask, and invoking player.
 *   - Allow operations to record atomic changes for history/undo.
 *   - Report progress to async schedulers or UI systems.
 */
public interface OperationContext {

    /**
     * Returns the world to be modified by the operation.
     *
     * @return world access interface
     */
    WorldAccess getWorld();

    /**
     * Returns the scheduler used for async or main-thread work.
     *
     * @return scheduler instance
     */
    Scheduler getScheduler();

    /**
     * Returns the target region that bounds this operation.
     *
     * @return associated region
     */
    Region getRegion();

    /**
     * Returns the active mask applied to operation sampling.
     * Operations should honor the mask when modifying blocks.
     *
     * @return mask instance
     */
    Mask getMask();

    /**
     * Returns the player who initiated this operation.
     * Some operations may need this for messages, permissions, or context.
     *
     * @return invoking player
     */
    Player getInvoker();

    /**
     * Records a ChangeSet produced by this operation.
     * Recorded changes contribute to the undo/redo system.
     *
     * @param changeSet a set of reversible changes
     */
    void recordChange(ChangeSet changeSet);

    /**
     * Reports progress to the executor or UI.
     * Implementations can use this to display progress bars or dynamic feedback.
     *
     * @param done  amount of work completed
     * @param total total estimated work (maybe -1 for unknown)
     */
    void reportProgress(long done, long total);
}