package dev.buildpali.api.history;
import java.util.Collections;
import java.util.List;


import dev.buildpali.api.io.WorldAccess;
import java.util.Set;

/**
 * HistoryService defines the undo/redo storage and application mechanism.
 *
 * This is an SPI such platform or core may provide different persistence
 * strategies (in-memory, disk-backed, per-player, global, etc.).
 *
 * Responsibilities:
 *  - Store committed ChangeSet objects per source (usually per-player)
 *  - Apply undo/redo operations to a WorldAccess
 *  - Clear history
 *
 * A "sourceId" typically corresponds to a player UUID or system operation ID.
 */
public interface HistoryService {

    /**
     * Record a committed ChangeSet into the persistent history for this source.
     *
     * @param sourceId identifier for the history owner (player UUID, etc.)
     * @param changeSet committed change set from EditSession.commit()
     */
    void record(String sourceId, ChangeSet changeSet);

    /**
     * Undo the most recent `times` ChangeSets for the given source,
     * and apply the revert() to the provided WorldAccess.
     *
     * @param sourceId owner of the history stack
     * @param times number of steps to undo (1 = most recent)
     * @param world world accessor to apply the revert operations
     * @return number of ChangeSets actually undone
     */
    int undo(String sourceId, int times, WorldAccess world);

    /**
     * Undoes like {@link #undo} and returns the change sets it reverted, most recent first, so a caller can
     * name the edits it undid by {@link ChangeSet#getId()}.
     */
    default List<ChangeSet> undoChangeSets(String sourceId, int times, WorldAccess world) {
        List<ChangeSet> targets = undoList(sourceId, times);
        int undone = undo(sourceId, times, world);
        return Collections.unmodifiableList(new java.util.ArrayList<>(targets.subList(0, Math.min(undone, targets.size()))));
    }

    /**
     * Redo the next `times` ChangeSets (those previously undone)
     * and apply apply() to the provided WorldAccess.
     *
     * @param sourceId owner of the redo stack
     * @param times number of steps to redo
     * @param world world accessor to apply changes
     * @return number of ChangeSets actually redone
     */
    int redo(String sourceId, int times, WorldAccess world);

    /**
     * Clear all undo/redo history for this source.
     *
     * @param sourceId owner of the history
     */
    void clearHistory(String sourceId);

    /**
     * Pops the most recent ChangeSet(s) for undo without applying them.
     * This allows async processing of the changes.
     *
     * @param sourceId owner of the history stack
     * @param times number of steps to pop (1 = most recent)
     * @return list of ChangeSets popped (may be empty)
     */
    default List<ChangeSet> popForUndo(String sourceId, int times) {
        return Collections.emptyList();
    }

    /**
     * Pops the next ChangeSet(s) from redo stack without applying them.
     * This allows async processing of the changes.
     *
     * @param sourceId owner of the redo stack
     * @param times number of steps to pop
     * @return list of ChangeSets popped (may be empty)
     */
    default List<ChangeSet> popForRedo(String sourceId, int times) {
        return Collections.emptyList();
    }

    /**
     * Pushes a ChangeSet back to the undo stack (after async undo completes).
     * Used to maintain proper redo capability.
     *
     * @param sourceId owner of the history
     * @param changeSet the change set that was undone
     */
    default void pushToRedo(String sourceId, ChangeSet changeSet) {
        // Default implementation does nothing
    }

    /**
     * Pushes a ChangeSet back to the undo stack (after async redo completes).
     *
     * @param sourceId owner of the history
     * @param changeSet the change set that was redone
     */
    default void pushToUndo(String sourceId, ChangeSet changeSet) {
        // Default implementation does nothing
    }

    /**
     * Starts a compound transaction for the given source.
     * Subsequent record() calls for this source will be grouped into a single atomic transaction
     * until endCompound() is called.
     *
     * @param sourceId owner of the history stack
     * @param description human-readable label for this compound operation
     */
    default void startCompound(String sourceId, String description) {}

    /**
     * Ends the current compound transaction for the given source and commits
     * all recorded changes as a single compound undo entry.
     *
     * @param sourceId owner of the history stack
     */
    default void endCompound(String sourceId) {}

    /**
     * Cancels the active compound transaction and discards any recorded changes in this compound block.
     *
     * @param sourceId owner of the history stack
     */
    default void cancelCompound(String sourceId) {}

    /**
     * Returns true if a compound transaction is currently active for the given source.
     *
     * @param sourceId owner of the history stack
     * @return true if inside an active compound transaction
     */
    default boolean isCompoundActive(String sourceId) {
        return false;
    }

    /**
     * The change sets undo would revert, most recent first, at most {@code max}. For a history
     * view; nothing moves.
     */
    default List<ChangeSet> undoList(String sourceId, int max) {
        return Collections.emptyList();
    }

    /** The change sets redo would replay, next first, at most {@code max}. Nothing moves. */
    default List<ChangeSet> redoList(String sourceId, int max) {
        return Collections.emptyList();
    }

    /** Every source that has a history (a copy): who to look through for edits near a place. */
    default Set<String> sources() {
        return Collections.emptySet();
    }
}