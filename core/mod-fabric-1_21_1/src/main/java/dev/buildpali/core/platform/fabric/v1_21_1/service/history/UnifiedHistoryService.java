package dev.buildpali.core.platform.fabric.v1_21_1.service.history;

import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;

import dev.buildpali.api.world.BlockPos3i;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.region.Region;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;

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
        /** A block edit's selection as it was when the edit was issued (put back by its undo), and as undo found it. */
        SelSnapshot before, after;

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
        HistoryEntry entry = HistoryEntry.createBlockEdit();
        entry.before = jobSelection.remove(playerId);
        history.push(entry);
    }

    /**
     * A selection - its corners and its shape (a painted or lassoed block set, a polygon...) - to put back. An edit
     * that moves, turns or extrudes the selection changes it with the blocks: its undo puts the blocks back and, with
     * this, the selection (it stayed moved / grown). An object edit also keeps the player's objects ({@code objects},
     * null for other edits), so its undo puts back the object's transform with the blocks it baked. {@code world}: the
     * dimension the selection was made in.
     */
    public record SelSnapshot(BlockPos3i pos1, BlockPos3i pos2, Object region, Object objects, String world) {}

    /** The selection the player's running edit was issued on (each player's edits run one at a time). */
    private static final Map<String, SelSnapshot> jobSelection = new ConcurrentHashMap<>();

    /** The player's selection now. */
    public static SelSnapshot snapshot(String playerId) {
        return snapshot(playerId, false);
    }

    /** The player's selection now and, with {@code withObjects}, their objects (for an object edit). */
    public static SelSnapshot snapshot(String playerId, boolean withObjects) {
        SelectionService s = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        Object objects = withObjects
            ? dev.buildpali.core.platform.fabric.v1_21_1.object.VoxelObjectSessionManager.getInstance().snapshot(playerId)
            : null;
        if (s == null) return objects == null ? null : new SelSnapshot(null, null, null, objects, null);
        return new SelSnapshot(s.getPos1(), s.getPos2(), s.getActiveRegion(), objects, s.getWorld());
    }

    /** An edit issued on {@code before} starts: the history it writes is undone back to that selection. */
    public static void jobStarting(String playerId, SelSnapshot before) {
        if (before == null) {
            jobSelection.remove(playerId);
            return;
        }
        // the objects as they are now: a scan or an object edit ahead of this one has changed them since it was issued
        jobSelection.put(playerId, before.objects() == null ? before : new SelSnapshot(before.pos1(), before.pos2(), before.region(),
            dev.buildpali.core.platform.fabric.v1_21_1.object.VoxelObjectSessionManager.getInstance().snapshot(playerId), before.world()));
    }

    /** {@code s} as the player's selection again. */
    public static void restore(String playerId, SelSnapshot s) {
        if (s == null) return;
        if (s.objects() != null) {
            dev.buildpali.core.platform.fabric.v1_21_1.object.VoxelObjectSessionManager.getInstance().restore(playerId, s.objects());
        }
        if (s.pos1() == null && s.pos2() == null && s.region() == null && s.objects() != null) return;
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null) return;
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, s.pos1());
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, s.pos2());
        sel.setActiveRegion(s.region() instanceof Region r ? r : null);
        sel.setWorld(s.world());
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
            HistoryEntry e = history.undoStack.pop();
            // the selection back to what the edit was issued on, kept as undo found it for the redo
            if (e.before != null) {
                e.after = snapshot(playerId, e.before.objects() != null);
                restore(playerId, e.before);
            }
            history.redoStack.push(e);
        }
    }

    /**
     * Takes the newest block edit out of the list, also from under selection changes made after it: an edit run again in
     * its place adds its own entry. The answer puts it back where it was.
     */
    public static Runnable takeLastBlockEdit(String playerId) {
        UnifiedHistory history = playerHistories.get(playerId);
        if (history == null) return () -> { };
        List<HistoryEntry> undo = new ArrayList<>(history.undoStack), redo = new ArrayList<>(history.redoStack);
        for (HistoryEntry e : undo) {
            if (e.type != HistoryEntry.Type.BLOCK_EDIT) continue;
            history.undoStack.removeFirstOccurrence(e);
            break;
        }
        return () -> {
            history.undoStack.clear();
            history.undoStack.addAll(undo);
            history.redoStack.clear();
            history.redoStack.addAll(redo);
        };
    }

    /** Mirror of {@link #undoBlockEdits} for a block redo. */
    public static void redoBlockEdits(String playerId, int times) {
        UnifiedHistory history = playerHistories.get(playerId);
        if (history == null) return;
        for (int i = 0; i < times && !history.redoStack.isEmpty()
                && history.redoStack.peek().type == HistoryEntry.Type.BLOCK_EDIT; i++) {
            HistoryEntry e = history.redoStack.pop();
            if (e.after != null) restore(playerId, e.after);
            history.undoStack.push(e);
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


