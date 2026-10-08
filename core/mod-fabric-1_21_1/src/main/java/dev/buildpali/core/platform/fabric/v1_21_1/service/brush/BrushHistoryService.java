package dev.buildpali.core.platform.fabric.v1_21_1.service.brush;

import dev.buildpali.core.logic.brush.BrushTool;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages brush binding history for undo/redo of brush changes.
 */
public final class BrushHistoryService {
    private BrushHistoryService() {}

    private static final int MAX_HISTORY_SIZE = 20;

    // Per-player brush history (key: playerId)
    private static final Map<String, BrushHistory> playerHistories = new ConcurrentHashMap<>();

    /**
     * Records the current brush binding before a change.
     * @param playerId Player ID
     * @param itemId Item ID that had the brush bound
     * @param previousBrush The brush that was bound (null if none)
     */
    public static void recordBrushChange(String playerId, String itemId, BrushTool previousBrush) {
        BrushHistory history = playerHistories.computeIfAbsent(playerId, k -> new BrushHistory());
        history.push(new BrushState(itemId, previousBrush));
    }

    /**
     * Undoes the last brush binding change.
     * @return The previous brush state, or null if no history
     */
    public static BrushState undo(String playerId) {
        BrushHistory history = playerHistories.get(playerId);
        if (history == null) return null;
        return history.undo();
    }

    /**
     * Redoes a previously undone brush change.
     * @return The next brush state, or null if no redo available
     */
    public static BrushState redo(String playerId) {
        BrushHistory history = playerHistories.get(playerId);
        if (history == null) return null;
        return history.redo();
    }

    /**
     * Clears all brush history for a player.
     */
    public static void clearHistory(String playerId) {
        playerHistories.remove(playerId);
    }

    /**
     * Gets the number of undo steps available.
     */
    public static int getUndoCount(String playerId) {
        BrushHistory history = playerHistories.get(playerId);
        return history == null ? 0 : history.undoStack.size();
    }

    /**
     * Gets the number of redo steps available.
     */
    public static int getRedoCount(String playerId) {
        BrushHistory history = playerHistories.get(playerId);
        return history == null ? 0 : history.redoStack.size();
    }

    /**
     * Represents a brush binding state.
     */
    public static class BrushState {
        private final String itemId;
        private final BrushTool brush;

        public BrushState(String itemId, BrushTool brush) {
            this.itemId = itemId;
            this.brush = brush;
        }

        public String getItemId() { return itemId; }
        public BrushTool getBrush() { return brush; }

        public boolean hasBrush() {
            return brush != null;
        }

        @Override
        public String toString() {
            return "BrushState{item=" + itemId + ", brush=" + (brush != null ? brush.getBrushId() : "none") + "}";
        }
    }

    /**
     * Per-player history stacks.
     */
    private static class BrushHistory {
        final Deque<BrushState> undoStack = new ArrayDeque<>();
        final Deque<BrushState> redoStack = new ArrayDeque<>();
        BrushState currentState = null;

        void push(BrushState state) {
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

        BrushState undo() {
            if (undoStack.isEmpty()) return null;

            // Push current to redo stack
            if (currentState != null) {
                redoStack.push(currentState);
            }

            // Pop from undo stack
            currentState = undoStack.pop();
            return currentState;
        }

        BrushState redo() {
            if (redoStack.isEmpty()) return null;

            // Push current to undo stack
            if (currentState != null) {
                undoStack.push(currentState);
            }

            // Pop from redo stack
            currentState = redoStack.pop();
            return currentState;
        }
    }
}

