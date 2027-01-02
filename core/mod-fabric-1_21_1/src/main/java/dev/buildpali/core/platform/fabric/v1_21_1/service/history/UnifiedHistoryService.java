package dev.buildpali.core.platform.fabric.v1_21_1.service.history;

import dev.buildpali.api.region.Region;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.object.VoxelObjectSessionManager;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Each player's block edits and selection changes in one order, so that undo and redo go one step at a time through
 * both, and the selection each of them goes back to. The blocks themselves are in the history service.
 */
public final class UnifiedHistoryService {
    private UnifiedHistoryService() {}

    /** What an undo or redo takes next. */
    public enum Type { BLOCK_EDIT, SELECTION_CHANGE }

    private static final Map<String, HistorySteps<SelSnapshot>> PLAYERS = new ConcurrentHashMap<>();

    private static HistorySteps<SelSnapshot> steps(String playerId) {
        return PLAYERS.computeIfAbsent(playerId, k -> new HistorySteps<>());
    }

    /** The player's selection is about to change: undoing that goes back to the selection as it is now. */
    public static void recordSelectionChange(String playerId) {
        steps(playerId).add(HistorySteps.Kind.SELECTION, snapshot(playerId));
    }

    /** An edit of the player's is in the history. */
    public static void recordBlockEdit(String playerId) {
        steps(playerId).add(HistorySteps.Kind.EDIT, jobSelection.remove(playerId));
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
            ? VoxelObjectSessionManager.getInstance().snapshot(playerId)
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
            VoxelObjectSessionManager.getInstance().snapshot(playerId), before.world()));
    }

    /** {@code s} as the player's selection again. */
    public static void restore(String playerId, SelSnapshot s) {
        if (s == null) return;
        if (s.objects() != null) {
            VoxelObjectSessionManager.getInstance().restore(playerId, s.objects());
        }
        if (s.pos1() == null && s.pos2() == null && s.region() == null && s.objects() != null) return;
        SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
        if (sel == null) return;
        BuildPaliCoreFabricMod.setPlayerPos1(playerId, s.pos1());
        BuildPaliCoreFabricMod.setPlayerPos2(playerId, s.pos2());
        sel.setActiveRegion(s.region() instanceof Region r ? r : null);
        sel.setWorld(s.world());
    }

    /** What the next undo ({@code redo}: redo) takes back, or null when that isn't known (the history of before a restart). */
    public static Type next(String playerId, boolean redo) {
        HistorySteps.Kind kind = steps(playerId).next(redo, snapshot(playerId));
        return kind == null ? null : kind == HistorySteps.Kind.EDIT ? Type.BLOCK_EDIT : Type.SELECTION_CHANGE;
    }

    /** How many edits in a row the next undos (redos) take before they come to a selection change. */
    public static int editsInARow(String playerId, boolean redo) {
        return steps(playerId).editsInARow(redo);
    }

    /** Puts back the selection of before the newest change of it ({@code redo}: of after the one undone last); false: none. */
    public static boolean moveSelection(String playerId, boolean redo) {
        SelSnapshot now = snapshot(playerId);
        HistorySteps.Step<SelSnapshot> step = steps(playerId).move(HistorySteps.Kind.SELECTION, redo, now);
        if (step == null) return false;
        if (!redo) step.after = now;
        restore(playerId, redo ? step.after : step.before);
        return true;
    }

    /**
     * The player's newest {@code times} edits are undone ({@code redo}: redone), and with them the selection they were
     * issued on comes back - unless the selection was changed since and that change stands.
     */
    public static void moveBlockEdits(String playerId, int times, boolean redo) {
        HistorySteps<SelSnapshot> steps = steps(playerId);
        for (int i = 0; i < times; i++) {
            boolean newest = steps.editsInARow(redo) > 0;
            HistorySteps.Step<SelSnapshot> step = steps.move(HistorySteps.Kind.EDIT, redo, null);
            if (step == null) return;
            if (!newest || step.before == null) continue;
            if (!redo) {
                step.after = snapshot(playerId, step.before.objects() != null);
                restore(playerId, step.before);
            } else if (step.after != null) {
                restore(playerId, step.after);
            }
        }
    }

    /**
     * Takes the newest block edit out of the list, also from under selection changes made after it: an edit run again in
     * its place adds its own entry. The answer puts it back where it was.
     */
    public static Runnable takeLastBlockEdit(String playerId) {
        return steps(playerId).takeNewestEdit();
    }

    /** Selection changes that can be undone ({@code redo}: redone). */
    public static int selectionChanges(String playerId, boolean redo) {
        return steps(playerId).count(HistorySteps.Kind.SELECTION, redo);
    }

    /** Forgets the player's steps of {@code type}. */
    public static void clear(String playerId, Type type) {
        steps(playerId).clear(type == Type.BLOCK_EDIT ? HistorySteps.Kind.EDIT : HistorySteps.Kind.SELECTION);
    }
}
