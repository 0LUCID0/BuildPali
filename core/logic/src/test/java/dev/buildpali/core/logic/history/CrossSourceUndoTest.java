package dev.buildpali.core.logic.history;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Pins undo and redo across players editing the same cells: an undo takes back only its own edit, a redo is a new edit.
 */
class CrossSourceUndoTest {

    private static final String AIR = "minecraft:air", STONE = "minecraft:stone", GOLD = "minecraft:gold_block";
    private static final BlockPos3i SHARED = BlockPos3i.of(0, 0, 0), A_ONLY = BlockPos3i.of(1, 0, 0);

    private final Map<BlockPos3i, String> cells = new HashMap<>();
    private final WorldAccess world = new WorldAccess() {
        @Override public String getWorldName() { return "cross"; }
        @Override public Block getBlock(BlockPos3i pos) { return SimpleBlock.of(cells.getOrDefault(pos, AIR)); }
        @Override public void setBlock(BlockPos3i pos, Block block) { cells.put(pos, block.getId()); }
        @Override public void flush() { }
    };
    private HistoryServiceImpl history;

    @BeforeEach
    void setUp() {
        history = new HistoryServiceImpl(10);
        // A puts stone on both cells, then B turns the shared cell to gold
        edit("A", SHARED, STONE);
        edit("A", A_ONLY, STONE);
        edit("B", SHARED, GOLD);
    }

    /** One edit of one cell, recorded as each player's next history step. */
    private void edit(String who, BlockPos3i p, String id) {
        ChangeSetImpl cs = new ChangeSetImpl(who, who);
        cs.recordBlockChange(p, world.getBlock(p), SimpleBlock.of(id));
        cs.apply(world);
        history.record(who, cs);
    }

    private String at(BlockPos3i p) { return cells.getOrDefault(p, AIR); }

    @Test
    void anEarlierUndoKeepsALaterPlayersCell() {
        history.undo("A", 2, world);
        assertEquals(1, history.lastAcrossOthers("A"));
        assertEquals(GOLD, at(SHARED));
        assertEquals(AIR, at(A_ONLY));
    }

    @Test
    void theLaterPlayersUndoThenRestoresWhatWasThereBeforeTheUndoneEdit() {
        history.undo("A", 2, world);
        history.undo("B", 1, world);
        assertEquals(AIR, at(SHARED));
    }

    @Test
    void undosInReverseOrderClearEverything() {
        history.undo("B", 1, world);
        assertEquals(0, history.lastAcrossOthers("B"));
        assertEquals(STONE, at(SHARED));
        history.undo("A", 2, world);
        assertEquals(0, history.lastAcrossOthers("A"));
        assertEquals(AIR, at(SHARED));
        assertEquals(AIR, at(A_ONLY));
    }

    @Test
    void aRedoIsANewEditAndItsUndoGivesTheCellBack() {
        history.undo("A", 2, world);
        history.redo("A", 2, world);
        assertEquals(1, history.lastAcrossOthers("A"));
        assertEquals(STONE, at(SHARED));
        history.undo("A", 2, world);
        assertEquals(GOLD, at(SHARED));
        assertEquals(AIR, at(A_ONLY));
    }

    @Test
    void anUndoUnderARedoneEditKeepsTheRedo() {
        history.undo("A", 2, world);
        history.redo("A", 2, world);
        history.undo("B", 1, world);
        assertEquals(STONE, at(SHARED));
        history.undo("A", 2, world);
        assertEquals(AIR, at(SHARED));
        assertEquals(AIR, at(A_ONLY));
    }

    /** A's edits in the plan of a rollback of A, over everywhere and all time. */
    private RollbackPlan rollbackA() {
        return RollbackPlanTest.rollback(history, null, "A");
    }

    @Test
    void aRollbackKeepsCellsAnotherPlayerChangedAfter() {
        RollbackPlan plan = rollbackA();
        assertEquals(2, plan.entries());
        assertEquals(1, plan.kept());
        assertEquals(1, RollbackPlanTest.writes(plan).size());
        assertEquals(AIR, RollbackPlanTest.writes(plan).get(A_ONLY).getId());
    }

    @Test
    void aRollbackGivesBackAnotherPlayersChangeBetweenItsEdits() {
        edit("A", SHARED, "minecraft:dirt");   // A, then B's gold, then A again
        RollbackPlan plan = rollbackA();
        assertEquals(0, plan.kept());
        assertEquals(GOLD, RollbackPlanTest.writes(plan).get(SHARED).getId());
        assertEquals(AIR, RollbackPlanTest.writes(plan).get(A_ONLY).getId());
    }

    @Test
    void aRollbackWithNobodyElseTakesEveryCellBack() {
        history.undo("B", 1, world);
        RollbackPlan plan = rollbackA();
        assertEquals(0, plan.kept());
        assertEquals(AIR, RollbackPlanTest.writes(plan).get(SHARED).getId());
        assertEquals(AIR, RollbackPlanTest.writes(plan).get(A_ONLY).getId());
    }
}
