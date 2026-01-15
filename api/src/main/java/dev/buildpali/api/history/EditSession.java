// dev/buildpali/api/history/EditSession.java
package dev.buildpali.api.history;

import dev.buildpali.api.annotations.SPI;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.EntityData;

/**
 * Represents a mutable editing context tied to a specific world.
 *
 * Responsibilities:
 *  - Collect block/entity edits
 *  - Allow atomic commit/rollback
 *  - Produce a ChangeSet for undo/redo systems
 *
 * An EditSession MUST NOT apply changes immediately unless the
 * implementation chooses to buffer changes in the underlying WorldAccess.
 */
@SPI
public interface EditSession {

    /** Returns the target world being edited. */
    WorldAccess getWorld();

    /**
     * Begins the editing session.
     *
     * Implementations typically allocate internal buffers or
     * snapshot some world state if needed.
     */
    void begin();

    /**
     * Commits all pending changes into the world.
     *
     * This usually:
     *  - pushes block/entity changes to WorldAccess
     *  - flushes async buffers
     */
    void commit();

    /**
     * Rolls back the session without applying pending changes.
     *
     * After rollback(), no ChangeSet should be produced.
     */
    void rollback();

    /**
     * Records a block change for undo/redo.
     *
     * @param pos   block position
     * @param before previous block state
     * @param after  new block state
     */
    void recordChange(BlockPos3i pos, Block before, Block after);

    /**
     * Records an entity spawn event.
     *
     * @param spawned the new entity
     */
    void recordEntitySpawn(EntityData spawned);

    /**
     * Records an entity removal event.
     *
     * @param removed the removed entity’s previous state
     */
    void recordEntityRemove(EntityData removed);

    /**
     * Records an entity modification (position or NBT changed).
     *
     * @param before previous entity state
     * @param after  new entity state
     */
    void recordEntityModify(EntityData before, EntityData after);

    /**
     * Flushes internal buffers for block/entity application.
     *
     * If WorldAccess supports async batching, this ensures everything
     * is fully applied before commit().
     */
    void flush();

    /**
     * Produces a ChangeSet from all recorded changes.
     *
     * After this call, the EditSession may be considered completed.
     *
     * @param description human-readable explanation for undo history
     */
    ChangeSet toChangeSet(String description);
}