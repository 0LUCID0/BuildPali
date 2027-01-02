package dev.buildpali.core.logic.history;
import java.util.Map;


import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.core.logic.command.worldedit.handler.HistoryCommandHandler;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Pins per-player undo/redo stacks, compound groups undone as one step, and the data a selective job rollback reads.
 */
class HistoryServiceImplTest {

    private HistoryServiceImpl historyService;
    private TestWorld world;

    @BeforeEach
    void setUp() {
        historyService = new HistoryServiceImpl(5);
        world = new TestWorld();
    }

    @Test
    void onlyStepsActuallyMovedReachUnifiedHistory() {
        HistoryCommandHandler commands = new HistoryCommandHandler(
            null, null, world, "player", BlockPos3i.ORIGIN, historyService);
        historyService.record("player", changeSet("one"));
        assertEquals(-1, commands.handle(null, "undo 3").join().historySteps());
        assertEquals(0, commands.handle(null, "undo").join().historySteps());
        assertEquals(1, commands.handle(null, "redo 2").join().historySteps());
        assertEquals(0, commands.handle(null, "redo").join().historySteps());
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

    /** The server thread writes the blocks an undo waits for, and may be reading the history first. */
    @Test
    void theHistoryCanBeReadWhileAnUndoWaitsForItsBlocks() {
        List<Integer> read = new ArrayList<>();
        TestWorld waiting = new TestWorld() {
            @Override
            public void flush() {
                try {
                    read.add(CompletableFuture.supplyAsync(() -> historyService.undoList("player", 9).size()).get(2, TimeUnit.SECONDS));
                } catch (Exception blocked) {
                    read.add(-1);
                }
            }
        };
        historyService.record("player", changeSet("one"));
        historyService.undo("player", 1, waiting);
        historyService.redo("player", 1, waiting);
        assertEquals(Arrays.asList(0, 1), read);
    }

    /** An edit undone to be run again with values that change nothing: the next redo must find that edit, not the empty run. */
    @Test
    void anEditAfterWhichEveryCellIsAsItWasIsForgottenAndTheOneUndoneBeforeItComesBack() {
        BlockPos3i at = BlockPos3i.of(0, 0, 0), beside = at.add(1, 0, 0);
        Block air = new SimpleBlock("minecraft:air"), stone = new SimpleBlock("minecraft:stone");
        Block stairs = new SimpleBlock("minecraft:oak_stairs").withProperty("facing", "north");
        HistoryServiceImpl history = new HistoryServiceImpl(5);
        Map<BlockPos3i, Block> blocks = new HashMap<>();
        TestWorld there = new TestWorld() {
            @Override public Block getBlock(BlockPos3i pos) { return blocks.getOrDefault(pos, air); }
            @Override public void setBlock(BlockPos3i pos, Block block) { blocks.put(pos, block); }
        };
        there.setBlock(beside, stairs);
        ChangeSetImpl first = new ChangeSetImpl("first", "player");
        first.recordBlockChange(at, air, stone);
        there.setBlock(at, stone);
        history.record("player", first);
        assertFalse(history.dropUnchanged("player", there), "it changed a block");
        history.undo("player", 1, there);

        ChangeSetImpl same = new ChangeSetImpl("same", "player");
        same.recordBlockChange(at, air, stone);   // there and back in one edit
        same.recordBlockChange(at, stone, air);
        same.recordBlockChange(beside, stairs, new SimpleBlock("minecraft:oak_stairs"));   // as written, without its states
        history.record("player", same);
        assertTrue(history.dropUnchanged("player", there));
        assertEquals(0, history.undoList("player", 9).size());
        assertEquals(1, history.redo("player", 1, there));
        assertEquals(first.getId(), history.undoList("player", 9).get(0).getId());
        assertEquals(0, history.redoList("player", 9).size());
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
        Set<String> seen = historyService.sources();
        assertEquals(new HashSet<>(Arrays.asList("alex", "steve")), seen);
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

    @Test
    void testSelectiveJobRollbackWithInterleavedEdits() {
        // 1. AI job executes 2 commands under a compound session
        historyService.startCompound("player", "AI Build: ai_job_123");
        ChangeSetImpl aiCs1 = new ChangeSetImpl("cmd1", "player");
        aiCs1.recordBlockChange(new BlockPos3i(10, 64, 10), block("minecraft:air"), block("minecraft:stone"));
        historyService.record("player", aiCs1);

        ChangeSetImpl aiCs2 = new ChangeSetImpl("cmd2", "player");
        aiCs2.recordBlockChange(new BlockPos3i(11, 64, 10), block("minecraft:air"), block("minecraft:stone"));
        historyService.record("player", aiCs2);
        historyService.endCompound("player");

        // 2. Later, a human manually places a block overlapping one AI block, and an unrelated block
        ChangeSetImpl humanCs = new ChangeSetImpl("Human edit", "player");
        humanCs.recordBlockChange(new BlockPos3i(11, 64, 10), block("minecraft:stone"), block("minecraft:oak_planks"));
        humanCs.recordBlockChange(new BlockPos3i(20, 64, 20), block("minecraft:air"), block("minecraft:torch"));
        historyService.record("player", humanCs);

        // 3. Inspect history stack: human edit is at top (index 0), AI compound is behind it (index 1)
        List<ChangeSet> undoList = historyService.undoList("player", 10);
        assertEquals(2, undoList.size());
        assertEquals("Human edit", undoList.get(0).getDescription());
        assertTrue(undoList.get(1).getDescription().contains("ai_job_123"));

        // 4. Simulate selective rollback algorithm:
        // Collect positions touched by edits newer than the target AI job
        Set<BlockPos3i> newerPositions = new HashSet<>();
        ChangeSet targetCs = null;
        for (ChangeSet cs : undoList) {
            if (cs.getDescription() != null && cs.getDescription().contains("ai_job_123")) {
                targetCs = cs;
                break;
            } else {
                if (cs instanceof ChangeSetImpl) {
                    ChangeSetImpl impl = (ChangeSetImpl) cs;
                    impl.getBlockChangesInternal().forEach((pos, ch) -> newerPositions.add(pos));
                }
            }
        }

        assertNotNull(targetCs);
        assertEquals(2, newerPositions.size());
        assertTrue(newerPositions.contains(new BlockPos3i(11, 64, 10)));
        assertTrue(newerPositions.contains(new BlockPos3i(20, 64, 20)));

        // 5. Calculate restoration map: restore AI blocks ONLY if newer edits haven't touched them
        Map<BlockPos3i, Block> toRestore = new HashMap<>();
        int[] preserved = {0};

        List<ChangeSet> toProcess = new ArrayList<>();
        if (targetCs instanceof CompoundChangeSet) {
            toProcess.addAll(((CompoundChangeSet) targetCs).getChildren());
        } else {
            toProcess.add(targetCs);
        }

        for (ChangeSet cs : toProcess) {
            if (cs instanceof ChangeSetImpl) {
                ChangeSetImpl impl = (ChangeSetImpl) cs;
                impl.getBlockChangesInternal().forEach((pos, ch) -> {
                    if (newerPositions.contains(pos)) {
                        preserved[0]++;
                    } else {
                        toRestore.put(pos, ch.getBefore());
                    }
                });
            }
        }

        // Verify: (11, 64, 10) was modified by the human -> preserved!
        // Only (10, 64, 10) is restored to air!
        assertEquals(1, preserved[0], "Human edit at (11, 64, 10) must be preserved");
        assertEquals(1, toRestore.size(), "Only uncorrupted AI block at (10, 64, 10) should be restored");
        assertTrue(toRestore.containsKey(new BlockPos3i(10, 64, 10)));
        assertEquals("minecraft:air", toRestore.get(new BlockPos3i(10, 64, 10)).getId());
        assertFalse(toRestore.containsKey(new BlockPos3i(20, 64, 20)), "Human torch at (20, 64, 20) must never be touched");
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

    private static class TestWorld implements WorldAccess {
        @Override public String getWorldName() { return "test"; }
        @Override public Block getBlock(BlockPos3i pos) { return block("air"); }
        @Override public void setBlock(BlockPos3i pos, Block block) { }
        @Override public void flush() { }
    }
}
