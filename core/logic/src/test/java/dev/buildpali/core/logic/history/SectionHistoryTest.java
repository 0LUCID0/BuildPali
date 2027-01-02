package dev.buildpali.core.logic.history;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.EntityData;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.logic.edit.operation.BulkBlockWriter;
import dev.buildpali.core.logic.edit.operation.HistoryAwareBatchQueue;
import dev.buildpali.core.logic.pos.PackedPos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins compressed section snapshots, hybrid per-cell/section history tracking, and optimistic whole-section undo/redo
 * with automatic per-cell fallback when a section changes externally.
 */
class SectionHistoryTest {

    private static final Block AIR = SimpleBlock.of("minecraft:air");
    private static final Block STONE = SimpleBlock.of("minecraft:stone");
    private static final Block DIRT = SimpleBlock.of("minecraft:dirt");
    private static final Block GRANITE = SimpleBlock.of("minecraft:granite");
    private static final Block DIAMOND = SimpleBlock.of("minecraft:diamond_block");

    @Test
    void compressedSectionChoosesCompactEncodingAcrossModesAndHashesDeterministically() {
        CompressedSection uniform = CompressedSection.uniform(STONE);
        assertTrue(uniform.isUniform());
        assertNull(uniform.unpackIndicesOrNull());
        assertSame(STONE, uniform.blockAt(15, 15, 15));
        assertTrue(uniform.estimatedBytes() < 128);

        // Layered terrain compresses cleanly with RLE.
        Block[] layerPal = new Block[]{ DIRT, STONE, GRANITE, AIR };
        short[] layerIdx = new short[4096];
        for (int ly = 0; ly < 16; ly++) {
            short id = (short) (ly / 4);
            for (int lz = 0; lz < 16; lz++) {
                for (int lx = 0; lx < 16; lx++) {
                    layerIdx[(ly << 8) | (lz << 4) | lx] = id;
                }
            }
        }
        CompressedSection layered = CompressedSection.encode(layerPal, layerIdx);
        assertFalse(layered.isUniform());
        assertTrue(layered.estimatedBytes() < 256, "RLE layered section should stay tiny: " + layered.estimatedBytes());
        for (int ly = 0; ly < 16; ly++) {
            assertSame(layerPal[ly / 4], layered.blockAt(7, ly, 9));
        }

        // Identical multi-block index array collapses automatically to uniform.
        short[] allStone = new short[4096];
        Arrays.fill(allStone, (short) 1);
        CompressedSection collapsed = CompressedSection.encode(layerPal, allStone);
        assertTrue(collapsed.isUniform());
        assertSame(STONE, collapsed.blockAt(3, 4, 5));
        assertEquals(uniform.contentHash(), collapsed.contentHash());

        // High-entropy <= 256 palette uses byte storage; > 256 palette uses short storage.
        Block[] smallNoisePal = new Block[200];
        for (int i = 0; i < smallNoisePal.length; i++) {
            smallNoisePal[i] = SimpleBlock.of("minecraft:block_" + i);
        }
        short[] smallNoiseIdx = new short[4096];
        for (int i = 0; i < 4096; i++) {
            smallNoiseIdx[i] = (short) ((i * 37) % smallNoisePal.length);
        }
        CompressedSection byteSection = CompressedSection.encode(smallNoisePal, smallNoiseIdx);
        assertArrayEquals(smallNoiseIdx, byteSection.unpackIndicesOrNull());
        assertNotEquals(layered.contentHash(), byteSection.contentHash());

        Block[] largeNoisePal = new Block[300];
        for (int i = 0; i < largeNoisePal.length; i++) {
            largeNoisePal[i] = SimpleBlock.of("minecraft:block_" + i);
        }
        short[] largeNoiseIdx = new short[4096];
        for (int i = 0; i < 4096; i++) {
            largeNoiseIdx[i] = (short) ((i * 53) % largeNoisePal.length);
        }
        CompressedSection shortSection = CompressedSection.encode(largeNoisePal, largeNoiseIdx);
        assertArrayEquals(largeNoiseIdx, shortSection.unpackIndicesOrNull());
        assertSame(largeNoisePal[largeNoiseIdx[(9 << 8) | (4 << 4) | 11]], shortSection.blockAt(11, 9, 4));
    }

    @Test
    void hybridChangeSetTracksConsistentSizeLookupIterationAndBounds() {
        ChangeSetImpl cs = new ChangeSetImpl("hybrid", "src");

        // Section (1, 2, 0) [x: 16..31, y: 32..47, z: 0..15]: bottom half already STONE, top half AIR -> fill STONE (2048 changed).
        Block[] beforePal = new Block[]{ AIR, STONE };
        short[] beforeIdx = new short[4096];
        for (int ly = 0; ly < 16; ly++) {
            for (int lz = 0; lz < 16; lz++) {
                for (int lx = 0; lx < 16; lx++) {
                    beforeIdx[(ly << 8) | (lz << 4) | lx] = (short) (ly < 8 ? 1 : 0);
                }
            }
        }
        cs.recordSectionUniform(1, 2, 0, beforePal, beforeIdx, STONE);
        // Boundary cell outside that section.
        cs.recordBlockChange(new BlockPos3i(15, 47, 15), AIR, DIRT);

        assertEquals(2049, cs.size());
        assertEquals(1, cs.recordedSectionCount());

        Map<BlockPos3i, ChangeSetImpl.BlockChange> view = cs.getBlockChangesInternal();
        assertEquals(2049, view.size());
        assertNull(view.get(new BlockPos3i(20, 34, 5)), "unchanged cells in the section must not appear");
        ChangeSetImpl.BlockChange insideChange = view.get(new BlockPos3i(20, 44, 5));
        assertNotNull(insideChange);
        assertSame(AIR, insideChange.getBefore());
        assertSame(STONE, insideChange.getAfter());
        assertSame(DIRT, view.get(new BlockPos3i(15, 47, 15)).getAfter());

        int[] seenCount = new int[]{ 0 };
        view.forEach((pos, ch) -> seenCount[0]++);
        assertEquals(2049, seenCount[0]);

        int iterCount = 0;
        for (Map.Entry<BlockPos3i, ChangeSetImpl.BlockChange> entry : view.entrySet()) {
            assertNotNull(entry.getKey());
            assertNotNull(entry.getValue());
            iterCount++;
        }
        assertEquals(2049, iterCount);

        assertEquals(new BlockPos3i(15, 40, 0), cs.getAffectedRegion().getMinimumPoint());
        assertEquals(new BlockPos3i(31, 47, 15), cs.getAffectedRegion().getMaximumPoint());
    }

    @Test
    void optimisticUndoUsesWholeSectionAndFallsBackWhenExternallyModified() {
        SectionBulkWorld world = new SectionBulkWorld();
        // Original terrain in section (0, 0, 0): DIRT in bottom half, AIR in top half.
        Block[] beforePal = new Block[]{ AIR, DIRT };
        short[] beforeIdx = new short[4096];
        for (int ly = 0; ly < 16; ly++) {
            for (int lz = 0; lz < 16; lz++) {
                for (int lx = 0; lx < 16; lx++) {
                    Block b = ly < 8 ? DIRT : AIR;
                    world.setBlock(new BlockPos3i(lx, ly, lz), b);
                    beforeIdx[(ly << 8) | (lz << 4) | lx] = (short) (ly < 8 ? 1 : 0);
                }
            }
        }
        world.fillSectionDirect(0, 0, 0, STONE);

        ChangeSetImpl cs = new ChangeSetImpl("fill stone", "src");
        cs.recordSectionUniform(0, 0, 0, beforePal, beforeIdx, STONE);

        // Case A: Section matches edit output -> optimistic whole-section undo + redo.
        cs.revert(world);
        assertEquals(1, world.wholeSectionReverts);
        assertEquals(0, world.cellFallbackReverts);
        assertEquals(DIRT, world.getBlock(new BlockPos3i(5, 3, 7)));
        assertEquals(AIR, world.getBlock(new BlockPos3i(5, 12, 7)));

        cs.apply(world);
        assertEquals(1, world.wholeSectionApplies);
        assertEquals(STONE, world.getBlock(new BlockPos3i(5, 3, 7)));

        // Case B: One cell edited externally -> cell fallback restores the other 4095 cells and keeps external block.
        BlockPos3i external = new BlockPos3i(8, 10, 8);
        world.setBlock(external, DIAMOND);
        cs.revert(world);
        assertEquals(1, world.wholeSectionReverts);
        assertEquals(1, world.cellFallbackReverts);
        assertEquals(DIAMOND, world.getBlock(external), "external edit must survive undo");
        assertEquals(DIRT, world.getBlock(new BlockPos3i(0, 0, 0)));
        assertEquals(AIR, world.getBlock(new BlockPos3i(0, 15, 0)));
    }

    @Test
    void nonBulkWorldFallbackAlsoPreservesExternallyModifiedCells() {
        PlainWorld world = new PlainWorld();
        for (int ly = 0; ly < 16; ly++) {
            for (int lz = 0; lz < 16; lz++) {
                for (int lx = 0; lx < 16; lx++) {
                    world.setBlock(new BlockPos3i(lx, ly, lz), STONE);
                }
            }
        }
        ChangeSetImpl cs = new ChangeSetImpl("plain", "src");
        cs.recordSectionUniform(0, 0, 0, new Block[]{ DIRT }, null, STONE);

        BlockPos3i external = new BlockPos3i(3, 4, 5);
        world.setBlock(external, DIAMOND);

        cs.revert(world);
        assertEquals(DIAMOND, world.getBlock(external));
        assertEquals(DIRT, world.getBlock(new BlockPos3i(0, 0, 0)));
        assertEquals(DIRT, world.getBlock(new BlockPos3i(15, 15, 15)));

        cs.apply(world);
        assertEquals(STONE, world.getBlock(new BlockPos3i(0, 0, 0)));
    }

    /** In the game a read from a worker waits for the writes before it: one for each cell made an undo of 3 million take minutes. */
    @Test
    void undoCellByCellReadsASectionAtOnce() {
        AtomicInteger waits = new AtomicInteger();
        PlainWorld world = new PlainWorld() {
            @Override public Block getBlock(BlockPos3i pos) { waits.incrementAndGet(); return super.getBlock(pos); }
            @Override public Block getBlockSnapshot(int x, int y, int z) { return super.getBlock(new BlockPos3i(x, y, z)); }
            @Override public void flush() { waits.incrementAndGet(); }
        };
        Block[] mixed = { DIRT, STONE };
        short[] at = new short[4096];
        for (int i = 0; i < at.length; i++) at[i] = (short) (i % 7 == 0 ? 1 : 0);
        ChangeSetImpl cs = new ChangeSetImpl("read-once", "src");
        cs.recordSectionUniform(-1, 4, 2, mixed, at, GRANITE);
        for (int i = 0; i < 4096; i++) world.setBlock(cell(-1, 4, 2, i), GRANITE);
        world.setBlock(cell(-1, 4, 2, 1234), DIAMOND);

        cs.revert(world);

        assertTrue(waits.get() <= 1, "waits for the writes before it: " + waits.get());
        for (int i = 0; i < 4096; i++) {
            Block want = i == 1234 ? DIAMOND : mixed[at[i]];
            assertSame(want, world.getBlock(cell(-1, 4, 2, i)), "cell " + i);
        }
    }

    /** Cell {@code i} (y, z, x) of a section. */
    private static BlockPos3i cell(int sx, int sy, int sz, int i) {
        return new BlockPos3i((sx << 4) + (i & 15), (sy << 4) + (i >> 8), (sz << 4) + ((i >> 4) & 15));
    }

    @Test
    void overlappingPerCellAndSectionRecordsStayDisjointAndKeepFirstBeforeLastAfter() {
        // 1. Section then per-cell on the same section demotes cleanly.
        ChangeSetImpl demoted = new ChangeSetImpl("demote", "src");
        demoted.recordSectionUniform(0, 0, 0, new Block[]{ AIR }, null, STONE);
        BlockPos3i p = new BlockPos3i(4, 5, 6);
        demoted.recordBlockChange(p, STONE, GRANITE);
        assertEquals(0, demoted.recordedSectionCount());
        assertEquals(4096, demoted.size());
        assertSame(AIR, demoted.getBlockChangesInternal().get(p).getBefore());
        assertSame(GRANITE, demoted.getBlockChangesInternal().get(p).getAfter());

        // 2. Per-cell then section on the same section expands into cell log without double counting.
        ChangeSetImpl cellFirst = new ChangeSetImpl("cell-first", "src");
        cellFirst.recordBlockChange(p, DIRT, STONE);
        cellFirst.recordSectionUniform(0, 0, 0, new Block[]{ STONE }, null, GRANITE);
        assertEquals(0, cellFirst.recordedSectionCount());
        assertEquals(4096, cellFirst.size());
        assertSame(DIRT, cellFirst.getBlockChangesInternal().get(p).getBefore());
        assertSame(GRANITE, cellFirst.getBlockChangesInternal().get(p).getAfter());

        // 3. Two whole-section writes on the same section keep the first before and latest after.
        ChangeSetImpl merged = new ChangeSetImpl("merge-sections", "src");
        merged.recordSectionUniform(0, 0, 0, new Block[]{ AIR }, null, STONE);
        merged.recordSectionUniform(0, 0, 0, new Block[]{ STONE }, null, DIRT);
        assertEquals(1, merged.recordedSectionCount());
        assertEquals(4096, merged.size());
        assertSame(AIR, merged.getBlockChangesInternal().get(p).getBefore());
        assertSame(DIRT, merged.getBlockChangesInternal().get(p).getAfter());
    }

    @Test
    void lenientEqualsBlocksKeepDistinctPropertiesInSectionHistory() {
        Block top = idOnly("minecraft:oak_stairs", "half", "top");
        Block bottom = idOnly("minecraft:oak_stairs", "half", "bottom");
        assertEquals(top, bottom);

        Block[] beforePal = new Block[]{ top, bottom };
        short[] beforeIdx = new short[4096];
        beforeIdx[1] = 1;
        CompressedSection sec = CompressedSection.encode(beforePal, beforeIdx);
        assertSame(top, sec.blockAt(0, 0, 0));
        assertSame(bottom, sec.blockAt(1, 0, 0));

        ChangeSetImpl cs = new ChangeSetImpl("lenient", "src");
        cs.recordSectionUniform(0, 0, 0, beforePal, beforeIdx, top);
        // Only cell (1, 0, 0) actually differed from `top`, despite idOnly equals returning true.
        assertEquals(1, cs.size());
        assertNotNull(cs.getBlockChangesInternal().get(new BlockPos3i(1, 0, 0)));
    }

    @Test
    void historyAwareBatchQueueRoutesBoxSectionChangesToCompressedHistory() throws Exception {
        HistoryServiceImpl history = new HistoryServiceImpl(16);
        SectionBulkWorld world = new SectionBulkWorld();
        Scheduler inline = new Scheduler() {
            @Override public CompletableFuture<Void> runAsync(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
            @Override public CompletableFuture<Void> runSync(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
            @Override public CompletableFuture<Void> runLater(Runnable task, int delayTicks) { task.run(); return CompletableFuture.completedFuture(null); }
            @Override public void runRepeating(Runnable task, int intervalTicks) { }
            @Override public CompletableFuture<Void> runAsyncCpu(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
        };
        HistoryAwareBatchQueue queue = new HistoryAwareBatchQueue(inline, world, history, true);
        AsyncEditSession session = new AsyncEditSession("player-1", queue);
        session.fillBox(new BlockPos3i(0, 0, 0), new BlockPos3i(15, 15, 15), STONE);
        session.commit().get(10, TimeUnit.SECONDS);

        List<ChangeSet> list = history.undoList("player-1", 1);
        assertEquals(1, list.size());
        ChangeSetImpl recorded = (ChangeSetImpl) list.get(0);
        assertEquals(4096, recorded.size());
        assertEquals(1, recorded.recordedSectionCount());
        assertSame(STONE, world.getBlock(new BlockPos3i(7, 8, 9)));

        recorded.revert(world);
        assertEquals(1, world.wholeSectionReverts);
        assertSame(AIR, world.getBlock(new BlockPos3i(7, 8, 9)));
    }

    @Test
    void binaryCodecRoundTripsHybridChangeSet(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("history.bph");

        ChangeSetImpl cs = new ChangeSetImpl("serialize-hybrid", "src");
        Block[] beforePal = new Block[]{ AIR, DIRT };
        short[] beforeIdx = new short[4096];
        beforeIdx[0] = 1;
        cs.recordSectionUniform(0, 0, 0, beforePal, beforeIdx, STONE);

        BinaryChangeSetCodec.write(file, cs);
        ChangeSet loaded = BinaryChangeSetCodec.read(file);
        assertNotNull(loaded);
        assertEquals(4096, loaded.size());
        ChangeSetImpl loadedImpl = (ChangeSetImpl) loaded;
        assertEquals(1, loadedImpl.recordedSectionCount());
        assertEquals(DIRT.getId(), loadedImpl.getBlockChangesInternal().get(new BlockPos3i(0, 0, 0)).getBefore().getId());
        assertEquals(AIR.getId(), loadedImpl.getBlockChangesInternal().get(new BlockPos3i(5, 5, 5)).getBefore().getId());
    }

    private static Block idOnly(final String id, String prop, String value) {
        final Map<String, String> props = new HashMap<String, String>();
        props.put(prop, value);
        return new Block() {
            @Override public String getId() { return id; }
            @Override public Map<String, String> getProperties() { return props; }
            @Override public Block withProperty(String name, String v) { return this; }
            @Override public boolean equals(Object o) { return o instanceof Block && id.equals(((Block) o).getId()); }
            @Override public int hashCode() { return id.hashCode(); }
        };
    }

    private static class PlainWorld implements WorldAccess {
        final Map<Long, Block[]> sections = new HashMap<Long, Block[]>();

        Block[] ensureSection(int sx, int sy, int sz) {
            long key = PackedPos.pack(sx << 4, sy << 4, sz << 4);
            Block[] arr = sections.get(key);
            if (arr == null) {
                arr = new Block[4096];
                Arrays.fill(arr, AIR);
                sections.put(key, arr);
            }
            return arr;
        }

        @Override
        public Block getBlock(BlockPos3i pos) {
            Block[] arr = sections.get(PackedPos.pack(pos.getX() & ~15, pos.getY() & ~15, pos.getZ() & ~15));
            if (arr == null) return AIR;
            return arr[((pos.getY() & 15) << 8) | ((pos.getZ() & 15) << 4) | (pos.getX() & 15)];
        }

        @Override
        public void setBlock(BlockPos3i pos, Block block) {
            Block[] arr = ensureSection(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4);
            arr[((pos.getY() & 15) << 8) | ((pos.getZ() & 15) << 4) | (pos.getX() & 15)] = block;
        }

        @Override public String getWorldName() { return "test"; }
        @Override public void flush() { }
        @Override public void spawnEntity(EntityData entity) { }
        @Override public void removeEntity(EntityData entity) { }
        @Override public void modifyEntity(EntityData before, EntityData after) { }
    }

    private static final class SectionBulkWorld extends PlainWorld implements BulkBlockWriter {
        int wholeSectionReverts;
        int cellFallbackReverts;
        int wholeSectionApplies;
        int cellFallbackApplies;

        void fillSectionDirect(int sx, int sy, int sz, Block block) {
            Arrays.fill(ensureSection(sx, sy, sz), block);
        }

        @Override
        public boolean writesInBulk() {
            return true;
        }

        @Override
        public int fillBoxBulk(int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                               Block block, ChangeSink changes) {
            for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
                for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
                    for (int sy = minY >> 4; sy <= maxY >> 4; sy++) {
                        int bx = cx << 4, by = sy << 4, bz = cz << 4;
                        boolean full = minX <= bx && maxX >= bx + 15 && minY <= by && maxY >= by + 15 && minZ <= bz && maxZ >= bz + 15;
                        Block[] sec = ensureSection(cx, sy, cz);
                        if (full) {
                            Block[] beforePal = new Block[4096];
                            short[] beforeIdx = new short[4096];
                            int palSize = 0;
                            for (int i = 0; i < 4096; i++) {
                                Block was = sec[i];
                                int pid = -1;
                                for (int k = 0; k < palSize; k++) {
                                    if (BlockChangeTable.sameBlock(beforePal[k], was)) {
                                        pid = k;
                                        break;
                                    }
                                }
                                if (pid < 0) {
                                    pid = palSize++;
                                    beforePal[pid] = was;
                                }
                                beforeIdx[i] = (short) pid;
                                sec[i] = block;
                            }
                            if (changes != null) {
                                changes.sectionChanged(cx, sy, cz, Arrays.copyOf(beforePal, palSize), beforeIdx, block, 4096);
                            }
                        }
                    }
                }
            }
            return (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        }

        @Override
        public int writeBulk(long[] positions, int[] ids, Block[] palette, int from, int to, ChangeSink changes) {
            for (int i = from; i < to; i++) {
                long p = positions[i];
                BlockPos3i pos = new BlockPos3i(PackedPos.unpackX(p), PackedPos.unpackY(p), PackedPos.unpackZ(p));
                Block was = getBlock(pos);
                Block now = palette[ids[i]];
                setBlock(pos, now);
                if (changes != null && !BlockChangeTable.sameBlock(was, now)) {
                    changes.changed(p, was, now);
                }
            }
            return to - from;
        }

        @Override
        public boolean revertSection(int sectionX, int sectionY, int sectionZ,
                                     Block[] beforePalette, short[] beforeIndicesOrNull,
                                     Block[] afterPalette, short[] afterIndicesOrNull) {
            Block[] sec = ensureSection(sectionX, sectionY, sectionZ);
            if (matches(sec, afterPalette, afterIndicesOrNull)) {
                wholeSectionReverts++;
                writeAll(sec, beforePalette, beforeIndicesOrNull);
                return true;
            }
            cellFallbackReverts++;
            for (int i = 0; i < 4096; i++) {
                Block expectedAfter = afterIndicesOrNull == null ? afterPalette[0] : afterPalette[afterIndicesOrNull[i] & 0xFFFF];
                Block before = beforeIndicesOrNull == null ? beforePalette[0] : beforePalette[beforeIndicesOrNull[i] & 0xFFFF];
                if (!BlockChangeTable.sameBlock(before, expectedAfter) && BlockChangeTable.sameBlock(sec[i], expectedAfter)) {
                    sec[i] = before;
                }
            }
            return true;
        }

        @Override
        public boolean applySection(int sectionX, int sectionY, int sectionZ,
                                    Block[] beforePalette, short[] beforeIndicesOrNull,
                                    Block[] afterPalette, short[] afterIndicesOrNull) {
            Block[] sec = ensureSection(sectionX, sectionY, sectionZ);
            if (matches(sec, beforePalette, beforeIndicesOrNull)) {
                wholeSectionApplies++;
                writeAll(sec, afterPalette, afterIndicesOrNull);
                return true;
            }
            cellFallbackApplies++;
            for (int i = 0; i < 4096; i++) {
                Block before = beforeIndicesOrNull == null ? beforePalette[0] : beforePalette[beforeIndicesOrNull[i] & 0xFFFF];
                Block after = afterIndicesOrNull == null ? afterPalette[0] : afterPalette[afterIndicesOrNull[i] & 0xFFFF];
                if (!BlockChangeTable.sameBlock(before, after)) {
                    sec[i] = after;
                }
            }
            return true;
        }

        private static boolean matches(Block[] sec, Block[] palette, short[] indicesOrNull) {
            for (int i = 0; i < 4096; i++) {
                Block expected = indicesOrNull == null ? palette[0] : palette[indicesOrNull[i] & 0xFFFF];
                if (!BlockChangeTable.sameBlock(sec[i], expected)) {
                    return false;
                }
            }
            return true;
        }

        private static void writeAll(Block[] sec, Block[] palette, short[] indicesOrNull) {
            if (indicesOrNull == null) {
                Arrays.fill(sec, palette[0]);
                return;
            }
            for (int i = 0; i < 4096; i++) {
                sec[i] = palette[indicesOrNull[i] & 0xFFFF];
            }
        }
    }
}
