package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;

/**
 * Bounded undo/redo history of serialized {@link EditorWorkspaceLayout} JSON snapshots so layout edits can be undone.
 */
public final class WorkspaceLayoutHistory {

    public static final int DEFAULT_MAX_STEPS = 30;

    private final int maxSteps;
    private final Deque<String> undoStack = new ArrayDeque<>();
    private final Deque<String> redoStack = new ArrayDeque<>();
    private String current;

    public WorkspaceLayoutHistory() {
        this(DEFAULT_MAX_STEPS);
    }

    public WorkspaceLayoutHistory(int maxSteps) {
        this.maxSteps = Math.max(1, maxSteps);
    }

    /** Seeds the baseline snapshot without adding an undo step. */
    public void reset(String initialJson) {
        undoStack.clear();
        redoStack.clear();
        current = initialJson;
    }

    /** Records a new snapshot when it differs from the current state, clearing any redo branch. */
    public boolean record(String nextJson) {
        if (nextJson == null) return false;
        if (current == null) {
            current = nextJson;
            return false;
        }
        if (Objects.equals(current, nextJson)) return false;
        undoStack.push(current);
        while (undoStack.size() > maxSteps) {
            undoStack.removeLast();
        }
        redoStack.clear();
        current = nextJson;
        return true;
    }

    /** Steps back to the previous snapshot, or returns null when there is nothing to undo. */
    public String undo() {
        if (undoStack.isEmpty()) return null;
        if (current != null) redoStack.push(current);
        current = undoStack.pop();
        return current;
    }

    /** Steps forward to the next snapshot, or returns null when there is nothing to redo. */
    public String redo() {
        if (redoStack.isEmpty()) return null;
        if (current != null) undoStack.push(current);
        current = redoStack.pop();
        return current;
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public boolean canRedo() {
        return !redoStack.isEmpty();
    }
}
