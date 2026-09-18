package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.history.HistoryServiceImpl;
import dev.buildpali.core.logic.palette.GlobalBlockPalette;
import dev.buildpali.core.logic.pos.PackedPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * A section's blocks reach a bulk writer in one run, so the writer can replace a section an edit fills whole: a set walks
 * its box a section at a time, a full buffer keeps its last section back for the rest of it, a chunk's batch keeps each
 * section's blocks together, and batches, the queue's ranges and an undo's runs are cut between sections.
 */
class SectionRunsTest {

    /** x -8..40, y 60..111, z 0..31: chunks -1 and 2 and section 3 cut by the box; 12 sections whole. */
    private static final int[] BOX = {-8, 60, 0, 40, 111, 31};

    private static List<Long> walk() {
        List<Long> out = new ArrayList<>();
        PackedPos.forEachBySection(BOX[0], BOX[1], BOX[2], BOX[3], BOX[4], BOX[5], (x, y, z) -> out.add(PackedPos.pack(x, y, z)));
        return out;
    }

    @Test
    void theWalkGoesASectionAtATimeEachColumnBottomUp() {
        List<Long> walk = walk();
        assertEquals(49 * 52 * 32, walk.size());
        assertEquals(walk.size(), new HashSet<>(walk).size(), "each place once");
        Set<Long> done = new HashSet<>();
        long section = Long.MIN_VALUE;
        Map<Long, Integer> lastY = new HashMap<>();
        for (long p : walk) {
            long s = p & PackedPos.SECTION_MASK;
            if (s != section) {
                assertTrue(done.add(s), "a section's places come together");
                section = s;
            }
            long column = PackedPos.pack(PackedPos.unpackX(p), 0, PackedPos.unpackZ(p));
            Integer before = lastY.put(column, PackedPos.unpackY(p));
            if (before != null) assertTrue(before < PackedPos.unpackY(p), "a column goes bottom up");
        }
        assertEquals(4 * 2 * 4, done.size());
    }

    @Test
    void runsEndBetweenSectionsBothWays() {
        long[] positions = walk().stream().mapToLong(Long::longValue).toArray();
        int runs = 0;
        for (int from = 0, to; from < positions.length; from = to, runs++) {
            to = PackedPos.runEnd(positions, from, positions.length, 8192);
            assertTrue(to > from && to - from <= 8192);
            if (to < positions.length) {
                assertNotEquals(positions[to - 1] & PackedPos.SECTION_MASK, positions[to] & PackedPos.SECTION_MASK, "cut at " + to);
            }
        }
        assertTrue(runs > positions.length / 8192);
        for (int to = positions.length, from; to > 0; to = from) {
            from = PackedPos.runStart(positions, 0, to, 8192);
            assertTrue(from < to && to - from <= 8192);
            if (from > 0) {
                assertNotEquals(positions[from - 1] & PackedPos.SECTION_MASK, positions[from] & PackedPos.SECTION_MASK, "cut at " + from);
            }
        }
        // a section longer than a run is cut, not skipped
        long[] one = new long[5000];
        for (int i = 0; i < one.length; i++) one[i] = PackedPos.pack(i & 15, (i >> 8) & 15, (i >> 4) & 15);
        assertEquals(4096, PackedPos.runEnd(one, 0, one.length, 4096));
        assertEquals(5000 - 4096, PackedPos.runStart(one, 0, one.length, 4096));
    }

    private static BatchOperation.BlockChange change(long p, Block b) {
        final BlockPos3i pos = new BlockPos3i(PackedPos.unpackX(p), PackedPos.unpackY(p), PackedPos.unpackZ(p));
        return new BatchOperation.BlockChange() {
            @Override public BlockPos3i getPosition() { return pos; }
            @Override public Block getBlock() { return b; }
        };
    }

    @Test
    void aChunksBatchHasItsSectionsBottomUpEachInTheOrderItCame() {
        Block stone = SimpleBlock.of("minecraft:stone");
        Block dirt = SimpleBlock.of("minecraft:dirt");
        List<Long> order = new ArrayList<>();
        for (int x = 0; x < 16; x++) {
            for (int y = 40; y >= 0; y--) {   // top down: the sections come in the wrong order
                for (int z = 0; z < 16; z++) order.add(PackedPos.pack(x, y, z));
            }
        }
        List<BatchOperation.BlockChange> changes = new ArrayList<>();
        for (long p : order) changes.add(change(p, stone));
        changes.add(change(PackedPos.pack(3, 20, 3), dirt));   // a place again: after the first, still

        List<BatchOperation> batches = ChunkBatcher.packByChunk(changes, "src", 0);
        assertEquals(1, batches.size());
        PackedBatchOperation b = (PackedBatchOperation) batches.get(0);
        assertEquals(changes.size(), b.positions.length);
        int lastSection = Integer.MIN_VALUE;
        Map<Integer, List<Long>> bySection = new HashMap<>();
        for (int i = 0; i < b.positions.length; i++) {
            int s = PackedPos.unpackY(b.positions[i]) >> 4;
            assertTrue(s >= lastSection, "sections bottom up");
            lastSection = s;
            bySection.computeIfAbsent(s, k -> new ArrayList<>()).add(b.positions[i]);
        }
        List<Long> expected = new ArrayList<>(order);
        expected.add(PackedPos.pack(3, 20, 3));
        for (Map.Entry<Integer, List<Long>> e : bySection.entrySet()) {
            List<Long> came = new ArrayList<>();
            for (long p : expected) if (PackedPos.unpackY(p) >> 4 == e.getKey()) came.add(p);
            assertEquals(came, e.getValue(), "section " + e.getKey() + " in the order it came");
        }
        int lastAt = -1;
        for (int i = 0; i < b.positions.length; i++) if (b.positions[i] == PackedPos.pack(3, 20, 3)) lastAt = i;
        assertEquals("minecraft:dirt", GlobalBlockPalette.getBlock(b.ids[lastAt]).getId(), "the later write is still later");
    }

    /** Everything on the calling thread, at once. */
    private static final class NowScheduler implements Scheduler {
        @Override public CompletableFuture<Void> runAsync(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public CompletableFuture<Void> runSync(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public CompletableFuture<Void> runLater(Runnable task, int delayTicks) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public void runRepeating(Runnable task, int intervalTicks) { }
        @Override public CompletableFuture<Void> runAsyncCpu(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
    }

    /** Takes blocks in runs, and notes which run each section's blocks came in. */
    private static final class RunWorld implements WorldAccess, BulkBlockWriter {
        final Map<Long, Set<Integer>> runsOfSection = new HashMap<>();
        final Map<Long, Integer> blocksOfSection = new HashMap<>();
        int runs, blocks;

        @Override public boolean writesInBulk() { return true; }

        @Override
        public synchronized int writeBulk(long[] positions, int[] ids, Block[] palette, int from, int to, ChangeSink changes) {
            int run = runs++;
            for (int i = from; i < to; i++) {
                long s = positions[i] & PackedPos.SECTION_MASK;
                runsOfSection.computeIfAbsent(s, k -> new HashSet<>()).add(run);
                blocksOfSection.merge(s, 1, Integer::sum);
                if (changes != null) changes.changed(positions[i], SimpleBlock.of("minecraft:air"), palette[ids[i]]);
            }
            blocks += to - from;
            return to - from;
        }

        @Override public String getWorldName() { return "test"; }
        @Override public Block getBlock(BlockPos3i pos) { return SimpleBlock.of("minecraft:air"); }
        @Override public void setBlock(BlockPos3i pos, Block block) { throw new AssertionError("goes in runs"); }
        @Override public void flush() { }
    }

    @Test
    void anEditsSectionsReachTheWriterEachInOneRun() throws Exception {
        RunWorld world = new RunWorld();
        HistoryServiceImpl history = new HistoryServiceImpl(10);
        HistoryAwareBatchQueue queue = new HistoryAwareBatchQueue(new NowScheduler(), world, history, true);
        // a buffer of 5000: every flush of a full buffer ends inside a section
        AsyncEditSession session = new AsyncEditSession("player", queue).setBufferSize(5000);
        Block stone = SimpleBlock.of("minecraft:stone");
        PackedPos.forEachBySection(BOX[0], BOX[1], BOX[2], BOX[3], BOX[4], BOX[5],
            (x, y, z) -> session.setBlock(BlockPos3i.of(x, y, z), stone));
        session.commit().get(60, TimeUnit.SECONDS);

        assertEquals(49 * 52 * 32, world.blocks);
        int whole = 0;
        for (Map.Entry<Long, Set<Integer>> e : world.runsOfSection.entrySet()) {
            assertEquals(1, e.getValue().size(), "section " + e.getKey() + " came in runs " + e.getValue());
            if (world.blocksOfSection.get(e.getKey()) == 4096) whole++;
        }
        assertEquals(12, whole);
        assertEquals(49 * 52 * 32, history.undoList("player", 1).get(0).size(), "history heard them all");
    }
}
