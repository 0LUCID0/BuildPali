package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.world.BlockPos3i;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Unified history service that tracks both block edits and selection changes.
 * Provides smart undo/redo that prioritizes the most recent operation type.
 */
public final class UnifiedHistoryService {
    private UnifiedHistoryService() {}

    private static final int MAX_HISTORY_SIZE = 50;

    // Per-player unified history
    private static final Map<String, UnifiedHistory> playerHistories = new ConcurrentHashMap<>();

    /**
     * History entry that can be either a block edit or selection change.
     */
    public static class HistoryEntry {
        public enum Type {
            BLOCK_EDIT,
            SELECTION_CHANGE
        }

        private final Type type;
        private final SelectionState selectionState;  // null for block edits

        private HistoryEntry(Type type, SelectionState selectionState) {
            this.type = type;
            this.selectionState = selectionState;
        }

        public Type getType() { return type; }

        public static HistoryEntry createBlockEdit() {
            return new HistoryEntry(Type.BLOCK_EDIT, null);
        }

        public static HistoryEntry createSelectionChange(SelectionState state) {
            return new HistoryEntry(Type.SELECTION_CHANGE, state);
        }
    }

    /**
     * Records a selection change in the unified history.
     */
    public static void recordSelectionChange(String playerId, BlockPos3i pos1, BlockPos3i pos2) {
        UnifiedHistory history = playerHistories.computeIfAbsent(playerId, k -> new UnifiedHistory());
        SelectionState state = new SelectionState(pos1, pos2);
        history.push(HistoryEntry.createSelectionChange(state));
    }

    /**
     * Records a block edit operation in the unified history.
     */
    public static void recordBlockEdit(String playerId) {
        UnifiedHistory history = playerHistories.computeIfAbsent(playerId, k -> new UnifiedHistory());
        history.push(HistoryEntry.createBlockEdit());
    }

    /**
     * Gets the most recent undo entry.
     */
    public static HistoryEntry peekUndo(String playerId) {
        UnifiedHistory history = playerHistories.get(playerId);
        if (history == null || history.undoStack.isEmpty()) return null;
        return history.undoStack.peek();
    }

    /**
     * Gets the type of the most recent undo entry.
     */
    public static HistoryEntry.Type getUndoType(String playerId) {
        HistoryEntry entry = peekUndo(playerId);
        return entry != null ? entry.type : null;
    }

    /**
     * Performs undo and returns the type of operation that was undone.
     */
    public static HistoryEntry.Type getRedoType(String playerId) {
        UnifiedHistory history = playerHistories.get(playerId);
        if (history == null || history.redoStack.isEmpty()) return null;
        return history.redoStack.peek().type;
    }

    public static HistoryEntry.Type undo(String playerId) {
        UnifiedHistory history = playerHistories.get(playerId);
        if (history == null || history.undoStack.isEmpty()) return null;

        HistoryEntry entry = history.undoStack.pop();
        history.redoStack.push(entry);
        return entry.type;
    }

    /**
     * Performs redo and returns the type of operation that was redone.
     */
    /**
     * A block undo of {@code times} edits: moves up to that many BLOCK_EDIT entries
     * from the undo stack to the redo stack (stopping at a selection change), so the
     * next auto undo sees what actually came before.
     */
    public static void undoBlockEdits(String playerId, int times) {
        UnifiedHistory history = playerHistories.get(playerId);
        if (history == null) return;
        for (int i = 0; i < times && !history.undoStack.isEmpty()
                && history.undoStack.peek().type == HistoryEntry.Type.BLOCK_EDIT; i++) {
            history.redoStack.push(history.undoStack.pop());
        }
    }

    /** Mirror of {@link #undoBlockEdits} for a block redo. */
    public static void redoBlockEdits(String playerId, int times) {
        UnifiedHistory history = playerHistories.get(playerId);
        if (history == null) return;
        for (int i = 0; i < times && !history.redoStack.isEmpty()
                && history.redoStack.peek().type == HistoryEntry.Type.BLOCK_EDIT; i++) {
            history.undoStack.push(history.redoStack.pop());
        }
    }

    public static HistoryEntry.Type redo(String playerId) {
        UnifiedHistory history = playerHistories.get(playerId);
        if (history == null || history.redoStack.isEmpty()) return null;

        HistoryEntry entry = history.redoStack.pop();
        history.undoStack.push(entry);
        return entry.type;
    }


    /**
     * Per-player unified history stacks.
     */
    private static class UnifiedHistory {
        final Deque<HistoryEntry> undoStack = new ArrayDeque<>();
        final Deque<HistoryEntry> redoStack = new ArrayDeque<>();

        void push(HistoryEntry entry) {
            undoStack.push(entry);
            // Limit undo stack size
            while (undoStack.size() > MAX_HISTORY_SIZE) {
                undoStack.removeLast();
            }
            // Clear redo stack on new action
            redoStack.clear();
        }
    }

    /**
     * Selection state snapshot.
     */
    public static class SelectionState {
        private final BlockPos3i pos1;
        private final BlockPos3i pos2;

        public SelectionState(BlockPos3i pos1, BlockPos3i pos2) {
            this.pos1 = pos1 != null ? new BlockPos3i(pos1.getX(), pos1.getY(), pos1.getZ()) : null;
            this.pos2 = pos2 != null ? new BlockPos3i(pos2.getX(), pos2.getY(), pos2.getZ()) : null;
        }

        public BlockPos3i getPos1() { return pos1; }
        public BlockPos3i getPos2() { return pos2; }

        public boolean isComplete() {
            return pos1 != null && pos2 != null;
        }
    }
}


