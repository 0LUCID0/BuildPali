package dev.buildpali.core.logic.history;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.operation.BulkBlockWriter;
import dev.buildpali.core.logic.pos.PackedPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.EntityData;

/** An edit's history packed into arrays, read as the map its users know, undone in runs. */
class BlockChangeTableTest {

    private static final Block AIR = SimpleBlock.of("minecraft:air");
    private static final Block STONE = SimpleBlock.of("minecraft:stone");
    private static final Block DIRT = SimpleBlock.of("minecraft:dirt");

    @Test
    void aPositionKeepsItsFirstBeforeAndTakesTheLastAfter() {
        ChangeSetImpl cs = new ChangeSetImpl("t", "src");
        BlockPos3i p = new BlockPos3i(5, -60, -7);
        cs.recordBlockChange(p, AIR, STONE);
        cs.recordBlockChange(p, STONE, DIRT);
        assertEquals(1, cs.size());
        ChangeSetImpl.BlockChange c = cs.getBlockChangesInternal().get(p);
        assertSame(AIR, c.getBefore());
        assertSame(DIRT, c.getAfter());
    }

    @Test
    void aMillionCellsRoundTripThroughTheMapView() {
        ChangeSetImpl cs = new ChangeSetImpl("t", "src");
        Map<BlockPos3i, Block> expect = new HashMap<>();
        for (int x = 0; x < 100; x++) {
            for (int y = 211; y < 311; y++) {
                for (int z = 0; z < 100; z++) {
                    BlockPos3i p = new BlockPos3i(10_960 + x, y, 60_240 + z);
                    Block after = (x + y + z) % 3 == 0 ? DIRT : STONE;
                    cs.recordBlockChange(p, AIR, after);
                    if (x % 37 == 0 && z % 41 == 0) expect.put(p, after);
                }
            }
        }
        assertEquals(1_000_000, cs.size());
        Map<BlockPos3i, ChangeSetImpl.BlockChange> view = cs.getBlockChangesInternal();
        for (Map.Entry<BlockPos3i, Block> e : expect.entrySet()) {
            assertSame(e.getValue(), view.get(e.getKey()).getAfter(), "at " + e.getKey());
            assertSame(AIR, view.get(e.getKey()).getBefore());
        }
        assertNull(view.get(new BlockPos3i(0, 0, 0)));
        int seen = 0;
        BlockPos3i first = null;
        for (Map.Entry<BlockPos3i, ChangeSetImpl.BlockChange> e : view.entrySet()) {
            if (first == null) first = e.getKey();
            seen++;
        }
        assertEquals(1_000_000, seen);
        assertEquals(new BlockPos3i(10_960, 211, 60_240), first, "first recorded, first read");
        assertEquals(new BlockPos3i(10_960, 211, 60_240), cs.getAffectedRegion().getMinimumPoint());
        assertEquals(new BlockPos3i(11_059, 310, 60_339), cs.getAffectedRegion().getMaximumPoint());
    }

    @Test
    void blocksCarryingDataStayApartEvenWhenTheyLookAlike() {
        ChangeSetImpl cs = new ChangeSetImpl("t", "src");
        Block chestA = withData("minecraft:chest", "{Items:[a]}");
        Block chestB = withData("minecraft:chest", "{Items:[b]}");
        cs.recordBlockChange(new BlockPos3i(0, 64, 0), chestA, AIR);
        cs.recordBlockChange(new BlockPos3i(1, 64, 0), chestB, AIR);
        assertSame(chestA, cs.getBlockChangesInternal().get(new BlockPos3i(0, 64, 0)).getBefore());
        assertSame(chestB, cs.getBlockChangesInternal().get(new BlockPos3i(1, 64, 0)).getBefore());
    }

    @Test
    void aPositionWrittenTwiceUndoesToItsFirstBeforeAndRedoesToItsLastAfter() {
        ChangeSetImpl cs = new ChangeSetImpl("t", "src");
        BlockPos3i p = new BlockPos3i(-17, 70, 33);
        cs.recordBlockChange(p, AIR, STONE);
        cs.recordBlockChange(new BlockPos3i(-16, 70, 33), AIR, STONE);
        cs.recordBlockChange(p, STONE, DIRT);   // a second shape over the same cell
        assertEquals(2, cs.size());
        RecordingBulk world = new RecordingBulk();
        cs.revert(world);
        assertEquals(2, world.written.size(), "one write per position");
        assertEquals(p, world.written.get(1).pos, "an undo goes newest first");
        assertSame(AIR, world.written.get(1).block);
        world.written.clear();
        cs.apply(world);
        assertSame(DIRT, world.written.get(0).block);
        // negative coordinates share a section's bits correctly: 16 cells of one section, 16 of the next
        ChangeSetImpl run = new ChangeSetImpl("t", "src");
        for (int x = -16; x < 16; x++) run.recordBlockChange(new BlockPos3i(x, -1, -1), AIR, STONE);
        for (int x = -16; x < 16; x++) run.recordBlockChange(new BlockPos3i(x, -1, -1), STONE, DIRT);
        assertEquals(32, run.size());
    }

    @Test
    void blocksWhoseEqualsIsTheIdAloneKeepTheirOwnState() {
        // FabricBlockImpl's equals: the id only. Two stairs apart only in half must still undo to their own state.
        ChangeSetImpl cs = new ChangeSetImpl("t", "src");
        Block top = idOnly("minecraft:oak_stairs", "half", "top");
        Block bottom = idOnly("minecraft:oak_stairs", "half", "bottom");
        assertEquals(top, bottom, "the lenient equals this guards against");
        cs.recordBlockChange(new BlockPos3i(0, 64, 0), top, AIR);
        cs.recordBlockChange(new BlockPos3i(1, 64, 0), bottom, AIR);
        RecordingBulk world = new RecordingBulk();
        cs.revert(world);
        assertSame(bottom, world.written.get(0).block);
        assertSame(top, world.written.get(1).block);
    }

    @Test
    void anUndoGoesToABulkWriterInRunsAndARedoWritesTheAfters() {
        ChangeSetImpl cs = new ChangeSetImpl("t", "src");
        for (int i = 0; i < 10_000; i++) cs.recordBlockChange(new BlockPos3i(i, 70, -i), i % 2 == 0 ? AIR : DIRT, STONE);
        RecordingBulk world = new RecordingBulk();
        cs.revert(world);
        assertEquals(10_000, world.written.size());
        assertTrue(world.runs >= 2, "runs of at most 8192: " + world.runs);
        // newest first: a column goes back top down, each heightmap search stopping one block lower
        assertEquals(new BlockPos3i(9_999, 70, -9_999), world.written.get(0).pos);
        assertSame(DIRT, world.written.get(0).block);
        assertSame(AIR, world.written.get(1).block);
        assertEquals(new BlockPos3i(0, 70, 0), world.written.get(9_999).pos);
        world.written.clear();
        cs.apply(world);
        assertEquals(10_000, world.written.size());
        for (Write w : world.written) assertSame(STONE, w.block);
    }

    @Test
    void aWorldWithoutBulkWritesGetsEveryBlockOnItsOwn() {
        ChangeSetImpl cs = new ChangeSetImpl("t", "src");
        cs.recordBlockChange(new BlockPos3i(1, 2, 3), AIR, STONE);
        cs.recordBlockChange(new BlockPos3i(4, 5, 6), DIRT, STONE);
        RecordingBulk world = new RecordingBulk();
        world.bulk = false;
        cs.revert(world);
        assertEquals(0, world.runs);
        assertEquals(2, world.written.size());
        assertSame(DIRT, world.written.get(0).block, "newest first here too");
    }

    @Test
    void aSerializedSetComesBackTheSame() {
        ChangeSetImpl cs = new ChangeSetImpl("t", "src");
        cs.recordBlockChange(new BlockPos3i(-3, 10, 9), STONE, AIR);
        ChangeSetImpl copy = ChangeSetImpl.fromSerialized(cs.getId(), "t", "src", 1L, cs.getBlockChangesInternal(), new ArrayList<>());
        assertEquals(1, copy.size());
        assertEquals(cs.getId(), copy.getId());
        assertSame(STONE, copy.getBlockChangesInternal().get(new BlockPos3i(-3, 10, 9)).getBefore());
    }

    /** A block that, like FabricBlockImpl, is equal to any block with its id. */
    private static Block idOnly(String id, String prop, String value) {
        final Map<String, String> props = new HashMap<>();
        props.put(prop, value);
        return new Block() {
            @Override public String getId() { return id; }
            @Override public Map<String, String> getProperties() { return props; }
            @Override public Block withProperty(String name, String v) { return this; }
            @Override public boolean equals(Object o) { return o instanceof Block && id.equals(((Block) o).getId()); }
            @Override public int hashCode() { return id.hashCode(); }
        };
    }

    private static Block withData(String id, String data) {
        return new Block() {
            @Override public String getId() { return id; }
            @Override public Map<String, String> getProperties() { return new HashMap<>(); }
            @Override public Block withProperty(String name, String value) { return this; }
            @Override public String getDataKey() { return data; }
        };
    }

    private static final class Write {
        final BlockPos3i pos;
        final Block block;

        Write(BlockPos3i pos, Block block) {
            this.pos = pos;
            this.block = block;
        }
    }

    /** A world that notes what it's given, by the run or block by block. */
    private static final class RecordingBulk implements WorldAccess, BulkBlockWriter {
        final List<Write> written = new ArrayList<>();
        int runs;
        boolean bulk = true;

        @Override public boolean writesInBulk() { return bulk; }

        @Override
        public int writeBulk(long[] positions, int[] ids, Block[] palette, int from, int to, ChangeSink changes) {
            runs++;
            assertTrue(to - from <= 8192);
            for (int i = from; i < to; i++) {
                long p = positions[i];
                written.add(new Write(new BlockPos3i(PackedPos.unpackX(p), PackedPos.unpackY(p), PackedPos.unpackZ(p)), palette[ids[i]]));
            }
            return to - from;
        }

        @Override public Block getBlock(BlockPos3i pos) { return AIR; }
        @Override public void setBlock(BlockPos3i pos, Block block) { written.add(new Write(pos, block)); }
        @Override public void setBlockPacked(long packedPos, int blockId) { }
        @Override public String getWorldName() { return "test"; }
        @Override public void flush() { }
        @Override public void spawnEntity(EntityData entity) { }
        @Override public void removeEntity(EntityData entity) { }
        @Override public void modifyEntity(EntityData before, EntityData after) { }
    }
}
