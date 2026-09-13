package dev.buildpali.core.logic.history;
import java.util.Map;


import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

class HistoryServiceImplTest {

    private HistoryServiceImpl historyService;
    private TestWorld world;

    @BeforeEach
    void setUp() {
        historyService = new HistoryServiceImpl(5);
        world = new TestWorld();
    }

    @Test
    void recordPushesUndoAndClearsRedo() {
        ChangeSet cs1 = changeSet("cs1");
        ChangeSet cs2 = changeSet("cs2");
        historyService.record("player", cs1);
        historyService.record("player", cs2);
        assertEquals(1, historyService.undo("player", 1, world));
        assertEquals(1, historyService.redo("player", 1, world));
    }

    @Test
    void undoReturnsZeroWhenNoHistory() {
        assertEquals(0, historyService.undo("unknown", 1, world));
    }

    @Test
    void clearHistoryRemovesStacks() {
        historyService.record("player", changeSet("one"));
        historyService.clearHistory("player");
        assertEquals(0, historyService.undo("player", 1, world));
    }

    @Test
    void sourcesAreEveryoneWithAHistoryAsACopy() {
        historyService.record("alex", changeSet("a"));
        historyService.record("steve", changeSet("s"));
        java.util.Set<String> seen = historyService.sources();
        assertEquals(new java.util.HashSet<>(java.util.Arrays.asList("alex", "steve")), seen);
        historyService.clearHistory("steve");
        assertEquals(Collections.singleton("alex"), historyService.sources());
        seen.clear();   // a copy: the history keeps its sources
        assertEquals(Collections.singleton("alex"), historyService.sources());
    }

    @Test
    void testCompoundUndoRedo() {
        historyService.startCompound("player", "MacroTest");
        assertTrue(historyService.isCompoundActive("player"));

        historyService.record("player", changeSet("step1"));
        historyService.record("player", changeSet("step2"));
        historyService.record("player", changeSet("step3"));

        // While compound is active, undo should have 0 items on main stack
        assertEquals(0, historyService.undo("player", 1, world));

        historyService.endCompound("player");
        assertFalse(historyService.isCompoundActive("player"));

        // All 3 operations were collapsed into 1 atomic compound node!
        // 1 undo will undo all 3 steps
        assertEquals(1, historyService.undo("player", 1, world));
        // And now stack has 0 left to undo
        assertEquals(0, historyService.undo("player", 1, world));

        // 1 redo will redo all 3 steps atomically
        assertEquals(1, historyService.redo("player", 1, world));
        assertEquals(0, historyService.redo("player", 1, world));
    }

    private static ChangeSet changeSet(String description) {
        ChangeSetImpl cs = new ChangeSetImpl(description, "src");
        cs.recordBlockChange(new BlockPos3i(0,0,0), block("before"), block("after"));
        return cs;
    }

    private static Block block(String id) {
        return new Block() {
            @Override public String getId() { return id; }
            @Override public Map<String, String> getProperties() { return Collections.<String, String>emptyMap(); }
            @Override public Block withProperty(String name, String value) { return this; }
        };
    }

    private static final class TestWorld implements WorldAccess {
        @Override public String getWorldName() { return "test"; }
        @Override public Block getBlock(BlockPos3i pos) { return block("air"); }
        @Override public void setBlock(BlockPos3i pos, Block block) { }
        @Override public void flush() { }
    }
}
