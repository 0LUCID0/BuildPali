// dev/buildpali/api/history/ChangeSet.java
package dev.buildpali.api.history;

import dev.buildpali.api.annotations.SPI;
import dev.buildpali.api.io.WorldAccess;

/**
 * Represents a single atomic edit consisting of:
 *  - Block changes (before → after)
 *  - Entity changes (spawn/remove/modify)
 *
 * A ChangeSet is immutable, created typically by EditSession.
 *
 * Platform implementations must guarantee:
 *  - apply() replays the recorded changes
 *  - revert() applies the inverse changes (undo)
 */
@SPI
public interface ChangeSet {

    /**
     * Number of recorded changes.
     *
     * Includes:
     *  - block state changes
     *  - entity spawns
     *  - entity removals
     *  - entity NBT/position modifications
     */
    int size();

    /**
     * Applies (replays) all changes to the target world.
     *
     * Implementations must ensure the order is consistent with the
     * EditSession's recording order, including entity ops.
     */
    void apply(WorldAccess world);

    /**
     * Reverts the ChangeSet.
     *
     * For each record:
     *   - block(after → before)
     *   - entity(spawn → remove, remove → spawn, modify → restore previous)
     */
    void revert(WorldAccess world);

    /** Timestamp of when this changeset was created. */
    long getTimestampMillis();

    /** Human-friendly description (e.g. "Set blocks", "Paste region"). */
    String getDescription();

    /** Describes the source that produced this change set (player UUID, system, etc.). */
    String getSourceId();

    /**
     * The edit ID, fixed when the change set is created (for a queued job: when the job starts writing) and kept
     * in history, so a command result and the undo that reverts it name the same edit. See {@link EditIds}.
     */
    String getId();
}