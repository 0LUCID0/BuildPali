package dev.buildpali.core.logic.history;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** An undo goes to the world the edit was made in, and an edit whose saved history is broken is refused, not skipped. */
class HistoryDimensionTest {

    private static final String AIR = "minecraft:air", STONE = "minecraft:stone", GOLD = "minecraft:gold_block";
    private static final BlockPos3i P = BlockPos3i.of(3, 64, 3);

    private final Map<String, World> worlds = new HashMap<>();
    private String missing;
    private final HistoryServiceImpl history = new HistoryServiceImpl(10);

    /** One dimension; {@code in} finds the others, as the server's access does. */
    private final class World implements WorldAccess {
        final String name;
        final Map<BlockPos3i, String> cells = new HashMap<>();

        World(String name) {
            this.name = name;
        }

        @Override public String getWorldName() { return name; }
        @Override public WorldAccess in(String other) {
            if (other.equals(missing)) throw new InputException("msg.world.missing", "No such dimension: " + other);
            return world(other);
        }
        @Override public Block getBlock(BlockPos3i pos) { return SimpleBlock.of(cells.getOrDefault(pos, AIR)); }
        @Override public void setBlock(BlockPos3i pos, Block block) { cells.put(pos, block.getId()); }
        @Override public void flush() { }
    }

    private World world(String name) {
        return worlds.computeIfAbsent(name, World::new);
    }

    private String at(String world) {
        return world(world).cells.getOrDefault(P, AIR);
    }

    private ChangeSetImpl change(String who, String world, String id) {
        ChangeSetImpl cs = new ChangeSetImpl(who, who).madeIn(world);
        cs.recordBlockChange(P, world(world).getBlock(P), SimpleBlock.of(id));
        cs.apply(world(world));
        return cs;
    }

    @Test
    void anUndoFromAnotherDimensionGoesBackToTheEdit() {
        world("nether").setBlock(P, SimpleBlock.of(GOLD));
        history.record("A", change("A", "overworld", STONE));
        assertEquals(1, history.undo("A", 1, world("nether")));
        assertEquals(AIR, at("overworld"));
        assertEquals(GOLD, at("nether"));
        history.redo("A", 1, world("nether"));
        assertEquals(STONE, at("overworld"));
        assertEquals(GOLD, at("nether"));
    }

    /** An edit of a dimension that is gone (its data pack was removed) stays; those undone before it are undone. */
    @Test
    void anEditOfAMissingDimensionStopsTheUndoThere() {
        history.record("A", change("A", "gone", STONE));
        history.record("A", change("A", "overworld", GOLD));
        missing = "gone";
        assertEquals(1, history.undo("A", 5, world("overworld")));
        assertEquals(AIR, at("overworld"));
        assertThrows(InputException.class, () -> history.undo("A", 1, world("overworld")));
        assertEquals(1, history.undoList("A", 5).size());
        assertTrue(history.lastSkipped("A").isEmpty());
    }

    @Test
    void anEditOverTwoDimensionsGoesBackInBoth() {
        history.startCompound("A", "macro");
        history.record("A", change("A", "overworld", STONE));
        history.record("A", change("A", "nether", GOLD));
        history.endCompound("A");
        history.undo("A", 1, world("nether"));
        assertEquals(AIR, at("overworld"));
        assertEquals(AIR, at("nether"));
    }

    @Test
    void anotherPlayersEditAtTheSamePlaceElsewhereIsNotInTheWay() {
        history.record("A", change("A", "overworld", STONE));
        history.record("B", change("B", "nether", GOLD));
        history.undo("A", 1, world("overworld"));
        assertEquals(0, history.lastAcrossOthers("A"));
        assertEquals(AIR, at("overworld"));
        assertEquals(GOLD, at("nether"));
    }

    @Test
    void aRollbackTakesBackOnlyThisDimension() {
        history.record("A", change("A", "overworld", STONE));
        history.record("A", change("A", "nether", GOLD));
        HistoryServiceImpl.RollbackPlan plan = history.rollbackPlan("nether", "A", 0L, Long.MAX_VALUE, p -> true, null);
        assertEquals(1, plan.entries);
        assertEquals(AIR, plan.writes.get(P).getId());
        assertEquals(0, history.rollbackPlan("end", "A", 0L, Long.MAX_VALUE, p -> true, null).entries);
    }

    @Test
    void theDimensionIsSavedWithTheHistory(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("a.bin");
        BinaryChangeSetCodec.write(file, change("A", "nether", STONE));
        assertEquals("nether", ((ChangeSetImpl) BinaryChangeSetCodec.read(file)).getWorldName());
    }

    /** It counted as undone and changed nothing; then it was refused each time, and nothing before it could be undone. */
    @Test
    void anEditWhoseSavedHistoryIsBrokenIsSkippedAndSaid(@TempDir Path dir) throws Exception {
        HistoryServiceImpl spilling = new HistoryServiceImpl(10, HistoryStorageMode.DISK, dir, 4, 1L);
        try {
            spilling.record("A", change("A", "overworld", STONE));
            List<ChangeSet> saved = spilling.undoList("A", 1);
            assertTrue(saved.get(0) instanceof DiskBackedChangeSet, "the edit was not saved to disk");
            ((DiskBackedChangeSet) saved.get(0)).awaitWrite();
            List<Path> files;
            try (Stream<Path> all = Files.walk(dir)) {
                files = all.filter(f -> f.toString().endsWith(".bph")).collect(Collectors.toList());
            }
            assertEquals(1, files.size());
            Files.write(files.get(0), Collections.singletonList("not a history file"));
            assertThrows(InputException.class, () -> spilling.undo("A", 1, world("overworld")));
            assertEquals(STONE, at("overworld"));
            assertEquals(1, spilling.lastSkipped("A").size());
            assertEquals(0, spilling.undo("A", 1, world("overworld")), "nothing before it");
        } finally {
            spilling.shutdown();
        }
    }
}
