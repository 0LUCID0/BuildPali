package dev.buildpali.core.platform.fabric.v1_21_1.service.history;

import dev.buildpali.core.logic.brush.BrushManager;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.logic.brush.BrushTransform;
import dev.buildpali.core.logic.brush.SmoothBrush;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.BrushCommandExecutor;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.event.ToolEventHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SymmetryState;
import dev.buildpali.core.platform.fabric.v1_21_1.service.ToolTrace;
import dev.buildpali.core.platform.fabric.v1_21_1.service.brush.BrushExtras;
import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.ScrollActions;
import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies {@link ToolHistoryService} stack semantics (first-change undo, redo, overflow, suppression) and
 * snapshot/restore round-trips for brush, tool binding, trace, symmetry, scroll action, and seed state.
 */
class ToolHistoryServiceTest {

    private static final String PLAYER = UUID.randomUUID().toString();
    private static final UUID PLAYER_UUID = UUID.fromString(PLAYER);
    private static final String ITEM = "minecraft:wooden_axe";

    @BeforeEach
    void resetPlayerState() {
        ToolHistoryService.clearHistory(PLAYER);
        ToolEventHandler.restore(PLAYER, ITEM, null);
        ToolTrace.restore(PLAYER, null);
        SymmetryState.restore(PLAYER_UUID, null);
        SessionEditRunner.pinSeed(PLAYER, null);
        ScrollActions.set(PLAYER, ITEM, ScrollActions.Action.NONE);
    }

    @Test
    void firstChangeUndoesAndRedoesAndNewChangeClearsRedo() {
        ToolEventHandler.BindingSnapshot before = ToolEventHandler.snapshot(PLAYER, ITEM);
        ToolEventHandler.bindTool(PLAYER, ITEM, ToolEventHandler.ToolType.REPL, ToolEventHandler.ClickType.BOTH, "stone");
        ToolEventHandler.BindingSnapshot afterRepl = ToolEventHandler.snapshot(PLAYER, ITEM);
        ToolHistoryService.record(PLAYER, "bind replace stone",
            () -> ToolEventHandler.restore(PLAYER, ITEM, before),
            () -> ToolEventHandler.restore(PLAYER, ITEM, afterRepl));

        assertEquals(1, ToolHistoryService.getUndoCount(PLAYER));
        assertNotNull(ToolHistoryService.undo(PLAYER));
        assertNull(ToolEventHandler.getToolBinding(PLAYER, ITEM), "first bind undo should unbind");
        assertEquals(1, ToolHistoryService.getRedoCount(PLAYER));

        assertNotNull(ToolHistoryService.redo(PLAYER));
        assertEquals(ToolEventHandler.ToolType.REPL, ToolEventHandler.getToolBinding(PLAYER, ITEM).rightClick);
        assertEquals("stone", ToolEventHandler.getToolBinding(PLAYER, ITEM).rightArg);

        // Recording a new change after undo clears redo stack
        assertNotNull(ToolHistoryService.undo(PLAYER));
        ToolTrace.Settings traceBefore = ToolTrace.snapshot(PLAYER);
        ToolTrace.Settings traceAfter = new ToolTrace.Settings(64, "stone", ToolTrace.Target.FACE, 2);
        ToolTrace.restore(PLAYER, traceAfter);
        ToolHistoryService.record(PLAYER, "trace",
            () -> ToolTrace.restore(PLAYER, traceBefore),
            () -> ToolTrace.restore(PLAYER, traceAfter));

        assertEquals(0, ToolHistoryService.getRedoCount(PLAYER));
        assertNotNull(ToolHistoryService.undo(PLAYER));
        assertEquals(traceBefore, ToolTrace.snapshot(PLAYER));
    }

    @Test
    void honorsMaxHistoryLimitAndSuppressionGuard() {
        for (int i = 1; i <= ToolHistoryService.MAX_HISTORY_SIZE + 5; i++) {
            final long prev = i - 1;
            final long next = i;
            ToolHistoryService.record(PLAYER, "seed " + i,
                () -> SessionEditRunner.pinSeed(PLAYER, prev),
                () -> SessionEditRunner.pinSeed(PLAYER, next));
        }
        assertEquals(ToolHistoryService.MAX_HISTORY_SIZE, ToolHistoryService.getUndoCount(PLAYER));

        ToolHistoryService.beginSuppress(PLAYER);
        try {
            ToolHistoryService.record(PLAYER, "ignored", () -> {}, () -> {});
        } finally {
            ToolHistoryService.endSuppress(PLAYER);
        }
        assertEquals(ToolHistoryService.MAX_HISTORY_SIZE, ToolHistoryService.getUndoCount(PLAYER));
    }

    @Test
    void restoresBrushesExtrasSymmetrySeedAndScrollActions() {
        BrushManager manager = new BrushManager();
        BrushTool smooth = new SmoothBrush(4);
        BrushExtras.setSourceMask(smooth, "!air");
        BrushExtras.setTransform(smooth, BrushTransform.parse("offset 0 1 0"));
        BrushCommandExecutor.restoreBrush(manager, PLAYER, ITEM, smooth);

        BrushCommandExecutor.restoreBrush(manager, PLAYER, ITEM, null);
        assertNull(manager.getPlayerBrush(PLAYER, ITEM));

        BrushCommandExecutor.restoreBrush(manager, PLAYER, ITEM, smooth);
        assertEquals(4, manager.getPlayerBrush(PLAYER, ITEM).getSize());
        assertEquals("!air", BrushExtras.ownSourceMask(smooth));
        assertNotNull(BrushExtras.ownTransform(smooth));

        SymmetryState.Mirror mirror = new SymmetryState.Mirror(true, false, true, 4, BlockPos3i.of(10, 64, 20));
        SymmetryState.restore(PLAYER_UUID, mirror);
        assertEquals(mirror, SymmetryState.get(PLAYER_UUID));
        SymmetryState.restore(PLAYER_UUID, null);
        assertNull(SymmetryState.get(PLAYER_UUID));

        ScrollActions.set(PLAYER, ITEM, ScrollActions.Action.SIZE);
        assertEquals(ScrollActions.Action.SIZE, ScrollActions.get(PLAYER, ITEM));
        ScrollActions.set(PLAYER, ITEM, null);
        assertNull(ScrollActions.get(PLAYER, ITEM));
    }
}
