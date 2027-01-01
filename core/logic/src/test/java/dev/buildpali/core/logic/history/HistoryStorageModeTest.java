package dev.buildpali.core.logic.history;

import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.EntityData;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.operation.BulkBlockWriter;
import dev.buildpali.core.logic.pos.PackedPos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies MEMORY, HYBRID, and DISK history modes, async spillover, sphere culling, and file cleanup.
 */
class HistoryStorageModeTest {

    private static final Block AIR = SimpleBlock.of("minecraft:air");
    private static final Block STONE = SimpleBlock.of("minecraft:stone");

    @Test
    void diskModeWritesInBackgroundRestoresSectionsAndDeletesFilesOnClear(@TempDir Path diskDir) throws Exception {
        HistoryServiceImpl history = new HistoryServiceImpl(10, HistoryStorageMode.DISK, diskDir, 2, 1024L * 1024L);
        try {
            FakeWorld world = new FakeWorld();
            ChangeSetImpl cs = new ChangeSetImpl("disk-box", "p1");
            cs.recordSectionUniform(0, 0, 0, new Block[]{ AIR }, null, STONE);
            history.record("p1", cs);

            List<ChangeSet> listed = history.undoList("p1", 5);
            assertEquals(1, listed.size());
            assertTrue(listed.get(0) instanceof DiskBackedChangeSet);
            DiskBackedChangeSet handle = (DiskBackedChangeSet) listed.get(0);
            // the file is written on the history thread, so recording doesn't hold up the edit
            handle.awaitWrite();
            assertTrue(Files.exists(handle.diskFile()));
            assertFalse(handle.hasInflightRef(), "DISK mode drops the in-memory table once the file is written");

            // Sphere culling checks bounding box without loading from disk.
            assertTrue(handle.intersectsSphere(8, 8, 8, 2));
            assertFalse(handle.intersectsSphere(500, 8, 500, 10));

            world.fill(0, 0, 0, STONE);
            assertEquals(1, history.undo("p1", 1, world));
            assertEquals(1, world.wholeSectionReverts);
            assertEquals(AIR, world.getBlock(new BlockPos3i(5, 5, 5)));

            assertEquals(1, history.redo("p1", 1, world));
            assertEquals(STONE, world.getBlock(new BlockPos3i(5, 5, 5)));

            history.clearHistory("p1");
            assertFalse(Files.exists(handle.diskFile()));
        } finally {
            history.shutdown();
        }
    }

    /** Past the limit only the oldest edit is forgotten: the files of all the others were deleted with it, so an undo stopped after a few. */
    @Test
    void pastTheLimitOnlyTheOldestEditIsForgotten(@TempDir Path diskDir) {
        for (HistoryStorageMode mode : HistoryStorageMode.values()) {
            HistoryServiceImpl history = new HistoryServiceImpl(5, mode, diskDir.resolve(mode.name()), 2, 1024L * 1024L);
            try {
                FakeWorld world = new FakeWorld();
                for (int i = 0; i < 12; i++) {
                    ChangeSetImpl cs = new ChangeSetImpl("edit-" + i, "p1");
                    cs.recordBlockChange(new BlockPos3i(i, 64, 0), AIR, STONE);
                    world.setBlock(new BlockPos3i(i, 64, 0), STONE);
                    history.record("p1", cs);
                }
                assertEquals(5, history.undo("p1", 100, world), mode + ": as many undos as the limit");
                for (int i = 0; i < 12; i++) {
                    assertEquals(i < 7 ? STONE : AIR, world.getBlock(new BlockPos3i(i, 64, 0)), mode + ": edit " + i);
                }
                assertEquals(5, history.redo("p1", 100, world), mode + ": and all of them redone");
                assertEquals(STONE, world.getBlock(new BlockPos3i(7, 64, 0)));

                history.setMaxDepth(3);
                assertEquals(3, history.undo("p1", 100, world), mode + ": a lower limit applies to the edits already there");
                assertEquals(STONE, world.getBlock(new BlockPos3i(8, 64, 0)));
                assertEquals(AIR, world.getBlock(new BlockPos3i(9, 64, 0)));
            } finally {
                history.shutdown();
            }
        }
    }

    @Test
    void eachPlayerKeepsAsManyEditsAsTheirOwnLimit() {
        HistoryServiceImpl history = new HistoryServiceImpl(5) {
            @Override
            protected int maxDepth(String sourceId) {
                return "few".equals(sourceId) ? 2 : super.maxDepth(sourceId);
            }
        };
        try {
            FakeWorld world = new FakeWorld();
            for (String player : new String[] {"few", "p1"}) {
                for (int i = 0; i < 8; i++) {
                    ChangeSetImpl cs = new ChangeSetImpl("edit-" + i, player);
                    cs.recordBlockChange(new BlockPos3i(i, 64, player.length()), AIR, STONE);
                    world.setBlock(new BlockPos3i(i, 64, player.length()), STONE);
                    history.record(player, cs);
                }
            }
            assertEquals(2, history.undo("few", 100, world));
            assertEquals(5, history.undo("p1", 100, world));
        } finally {
            history.shutdown();
        }
    }

    @Test
    void hybridModeSpillsOldEntriesAsynchronouslyByCountAndBytes(@TempDir Path diskDir) throws Exception {
        HistoryServiceImpl history = new HistoryServiceImpl(
                4, HistoryStorageMode.HYBRID, diskDir, 2, 16L * 1024L);
        try {
            FakeWorld world = new FakeWorld();
            for (int i = 0; i < 4; i++) {
                ChangeSetImpl cs = new ChangeSetImpl("edit-" + i, "p1");
                cs.recordBlockChange(new BlockPos3i(i, 64, 0), AIR, STONE);
                world.setBlock(new BlockPos3i(i, 64, 0), STONE);
                history.record("p1", cs);
            }

            List<ChangeSet> list = history.undoList("p1", 10);
            assertEquals(4, list.size());
            // Newest entry (cursor) remains in RAM; older entries beyond maxInMemory=2 became DiskBackedChangeSet.
            assertTrue(list.get(0) instanceof ChangeSetImpl, "Cursor step should stay in memory");
            assertTrue(list.get(2) instanceof DiskBackedChangeSet);
            assertTrue(list.get(3) instanceof DiskBackedChangeSet);

            // Undo all 4 steps immediately (works whether async spill is still running or already completed).
            assertEquals(4, history.undo("p1", 4, world));
            for (int i = 0; i < 4; i++) {
                assertEquals(AIR, world.getBlock(new BlockPos3i(i, 64, 0)));
            }

            // Record one more than maxDepth=4 to trigger pruneOldBranches and verify old disk files are deleted.
            for (int i = 0; i < 5; i++) {
                ChangeSetImpl cs = new ChangeSetImpl("prune-" + i, "p1");
                cs.recordBlockChange(new BlockPos3i(i, 70, 0), AIR, STONE);
                history.record("p1", cs);
            }

            history.clearHistory("p1");
            history.shutdown();   // the files go in the background
            if (Files.exists(diskDir)) {
                try (Stream<Path> walk = Files.walk(diskDir)) {
                    long bphCount = walk.filter(p -> p.toString().endsWith(".bph")).count();
                    assertEquals(0L, bphCount);
                }
            }
        } finally {
            history.shutdown();
        }
    }

    @Test
    void hybridModeSpillsLargeCursorWhenByteBudgetExceeded(@TempDir Path diskDir) throws Exception {
        // Tiny byte budget forces even a single multi-section edit to spill to disk.
        HistoryServiceImpl history = new HistoryServiceImpl(10, HistoryStorageMode.HYBRID, diskDir, 4, 1024L);
        try {
            ChangeSetImpl big = new ChangeSetImpl("big", "p1");
            for (int s = 0; s < 16; s++) {
                short[] idx = new short[4096];
                for (int k = 0; k < 4096; k++) {
                    idx[k] = (short) (k & 1);
                }
                big.recordSection(s, 0, 0, new Block[]{ AIR, STONE }, idx, new Block[]{ STONE }, null);
            }
            history.record("p1", big);

            List<ChangeSet> listed = history.undoList("p1", 1);
            assertEquals(1, listed.size());
            assertTrue(listed.get(0) instanceof DiskBackedChangeSet);
            ChangeSet materialized = ((DiskBackedChangeSet) listed.get(0)).materialize();
            assertEquals(big.size(), materialized.size());
        } finally {
            history.shutdown();
        }
    }

    private static final class FakeWorld implements WorldAccess, BulkBlockWriter {
        final Map<BlockPos3i, Block> blocks = new HashMap<BlockPos3i, Block>();
        int wholeSectionReverts;

        void fill(int sx, int sy, int sz, Block b) {
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        blocks.put(new BlockPos3i((sx << 4) + x, (sy << 4) + y, (sz << 4) + z), b);
                    }
                }
            }
        }

        @Override public Block getBlock(BlockPos3i pos) { Block b = blocks.get(pos); return b != null ? b : AIR; }
        @Override public void setBlock(BlockPos3i pos, Block block) { blocks.put(pos, block); }
        @Override public String getWorldName() { return "test"; }
        @Override public void flush() {}
        @Override public void spawnEntity(EntityData entityData) {}
        @Override public void removeEntity(EntityData entityData) {}
        @Override public void modifyEntity(EntityData before, EntityData after) {}
        @Override public boolean writesInBulk() { return true; }
        @Override
        public int writeBulk(long[] packedPositions, int[] ids, Block[] palette, int from, int to, ChangeSink changes) {
            for (int i = from; i < to; i++) {
                long p = packedPositions[i];
                blocks.put(new BlockPos3i(PackedPos.unpackX(p), PackedPos.unpackY(p), PackedPos.unpackZ(p)), palette[ids[i]]);
            }
            return to - from;
        }

        @Override
        public boolean revertSection(int sx, int sy, int sz, Block[] fromPal, short[] fromIdx,
                                     Block[] toPal, short[] toIdx) {
            wholeSectionReverts++;
            fill(sx, sy, sz, fromPal[0]);
            return true;
        }

        @Override
        public boolean applySection(int sx, int sy, int sz, Block[] fromPal, short[] fromIdx,
                                    Block[] toPal, short[] toIdx) {
            fill(sx, sy, sz, toPal[0]);
            return true;
        }
    }
}
