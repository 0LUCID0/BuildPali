package dev.buildpali.core.platform.fabric.v1_21_1.service.selection;

import dev.buildpali.core.platform.fabric.v1_21_1.service.history.UnifiedHistoryService;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Manages selection history for undo/redo of selection changes.
 */
public final class SelectionHistoryService {
    private SelectionHistoryService() {}

    private static final int MAX_HISTORY_SIZE = 20;

    // Per-player selection history
    private static final Map<String, SelectionHistory> playerHistories = new ConcurrentHashMap<>();

    /**
     * Records the current selection state before a change.
     */
    public static void recordSelection(String playerId, BlockPos3i pos1, BlockPos3i pos2, String world) {
        SelectionHistory history = playerHistories.computeIfAbsent(playerId, k -> new SelectionHistory());
        history.push(new SelectionState(pos1, pos2, world));
        // Also record in unified history for smart undo/redo
        // (delayed initialization - UnifiedHistoryService will be created if needed)
    }

    /**
     * Checks if there are any selection changes to undo.
     */
    public static boolean hasSelectionUndo(String playerId) {
        SelectionHistory history = playerHistories.get(playerId);
        return history != null && !history.undoStack.isEmpty();
    }

    /**
     * Checks if there are any selection changes to redo.
     */
    public static boolean hasSelectionRedo(String playerId) {
        SelectionHistory history = playerHistories.get(playerId);
        return history != null && !history.redoStack.isEmpty();
    }

    /**
     * Undoes the last selection change.
     * @return The previous selection state, or null if no history
     */
    public static SelectionState undo(String playerId) {
        SelectionHistory history = playerHistories.get(playerId);
        if (history == null) return null;
        return history.undo();
    }

    /**
     * Redoes a previously undone selection change.
     * @return The next selection state, or null if no redo available
     */
    public static SelectionState redo(String playerId) {
        SelectionHistory history = playerHistories.get(playerId);
        if (history == null) return null;
        return history.redo();
    }

    /**
     * Clears all selection history for a player.
     */
    public static void clearHistory(String playerId) {
        playerHistories.remove(playerId);
    }

    /**
     * Gets the number of undo steps available.
     */
    public static int getUndoCount(String playerId) {
        SelectionHistory history = playerHistories.get(playerId);
        return history == null ? 0 : history.undoStack.size();
    }

    /**
     * Gets the number of redo steps available.
     */
    public static int getRedoCount(String playerId) {
        SelectionHistory history = playerHistories.get(playerId);
        return history == null ? 0 : history.redoStack.size();
    }

    /**
     * Represents a selection state (pos1 and pos2).
     */
    public static class SelectionState {
        private final BlockPos3i pos1;
        private final BlockPos3i pos2;
        private final String world;

        public SelectionState(BlockPos3i pos1, BlockPos3i pos2, String world) {
            this.world = world;
            this.pos1 = pos1 != null ? new BlockPos3i(pos1.getX(), pos1.getY(), pos1.getZ()) : null;
            this.pos2 = pos2 != null ? new BlockPos3i(pos2.getX(), pos2.getY(), pos2.getZ()) : null;
        }

        public BlockPos3i getPos1() { return pos1; }
        public BlockPos3i getPos2() { return pos2; }
        /** The dimension it was made in; null when not known. */
        public String getWorld() { return world; }

        public boolean isComplete() {
            return pos1 != null && pos2 != null;
        }
    }

    /**
     * Per-player history stacks.
     */
    private static class SelectionHistory {
        final Deque<SelectionState> undoStack = new ArrayDeque<>();
        final Deque<SelectionState> redoStack = new ArrayDeque<>();
        SelectionState currentState = null;

        void push(SelectionState state) {
            // Don't push if same as current
            if (currentState != null && isSameState(currentState, state)) {
                return;
            }

            // Push current to undo stack
            if (currentState != null) {
                undoStack.push(currentState);
                // Limit undo stack size
                while (undoStack.size() > MAX_HISTORY_SIZE) {
                    undoStack.removeLast();
                }
            }

            currentState = state;
            // Clear redo stack on new action
            redoStack.clear();
        }

        SelectionState undo() {
            if (undoStack.isEmpty()) return null;

            // Push current to redo stack
            if (currentState != null) {
                redoStack.push(currentState);
            }

            // Pop from undo stack
            currentState = undoStack.pop();
            return currentState;
        }

        SelectionState redo() {
            if (redoStack.isEmpty()) return null;

            // Push current to undo stack
            if (currentState != null) {
                undoStack.push(currentState);
            }

            // Pop from redo stack
            currentState = redoStack.pop();
            return currentState;
        }

        private boolean isSameState(SelectionState a, SelectionState b) {
            if (a == null && b == null) return true;
            if (a == null || b == null) return false;
            return isSamePos(a.pos1, b.pos1) && isSamePos(a.pos2, b.pos2)
                && java.util.Objects.equals(a.world, b.world);
        }

        private boolean isSamePos(BlockPos3i a, BlockPos3i b) {
            if (a == null && b == null) return true;
            if (a == null || b == null) return false;
            return a.getX() == b.getX() && a.getY() == b.getY() && a.getZ() == b.getZ();
        }
    }
}



