package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.command.worldedit.BlockProvider;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext;
import dev.buildpali.core.logic.command.worldedit.selection.SetSelectionCommand;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.history.HistoryServiceImpl;
import dev.buildpali.core.logic.pos.PackedPos;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies the box-by-single-block fast path: chunk-and-section slicing, direct dispatch through
 * {@link BulkBlockWriter#fillBoxBulk}, full undo history recording, fallbacks, and cancellation.
 */
class BoxFillFastPathTest {

    private static final Block AIR = SimpleBlock.of("minecraft:air");
    private static final Block STONE = SimpleBlock.of("minecraft:stone");
    private static final Block DIRT = SimpleBlock.of("minecraft:dirt");

    private static final class NowScheduler implements Scheduler {
        @Override public CompletableFuture<Void> runAsync(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public CompletableFuture<Void> runSync(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public CompletableFuture<Void> runLater(Runnable task, int delayTicks) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public void runRepeating(Runnable task, int intervalTicks) { }
        @Override public CompletableFuture<Void> runAsyncCpu(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
    }

    private static final class RecordingBulkWorld implements WorldAccess, BulkBlockWriter {
        final Map<Long, Block> blocks = new HashMap<>();
        int fillBoxBulkCalls;
        int replaceBoxBulkCalls;
        int writeBulkCalls;
        int setBlockCalls;
        int getBlockCalls;

        @Override public boolean writesInBulk() { return true; }

        @Override
        public int fillBoxBulk(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, Block block, ChangeSink changes) {
            fillBoxBulkCalls++;
            int count = 0;
            for (int x = minX; x <= maxX; x++) {
                for (int y = minY; y <= maxY; y++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        long p = PackedPos.pack(x, y, z);
                        Block prev = blocks.getOrDefault(p, AIR);
                        if (!prev.equals(block)) {
                            blocks.put(p, block);
                            if (changes != null) changes.changed(p, prev, block);
                        }
                        count++;
                    }
                }
            }
            return count;
        }

        @Override
        public int replaceBoxBulk(int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
                                  String fromBlockId, Block toBlock, ChangeSink changes) {
            replaceBoxBulkCalls++;
            int count = 0;
            for (int x = minX; x <= maxX; x++) {
                for (int y = minY; y <= maxY; y++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        long p = PackedPos.pack(x, y, z);
                        Block prev = blocks.getOrDefault(p, AIR);
                        if (fromBlockId.equals(prev.getId())) {
                            blocks.put(p, toBlock);
                            if (changes != null) changes.changed(p, prev, toBlock);
                        }
                        count++;
                    }
                }
            }
            return count;
        }

        @Override
        public int writeBulk(long[] positions, int[] ids, Block[] palette, int from, int to, ChangeSink changes) {
            writeBulkCalls++;
            for (int i = from; i < to; i++) {
                long p = positions[i];
                Block after = palette[ids[i]];
                Block prev = blocks.getOrDefault(p, AIR);
                if (!prev.equals(after)) {
                    blocks.put(p, after);
                    if (changes != null) changes.changed(p, prev, after);
                }
            }
            return to - from;
        }

        @Override public Block getBlock(BlockPos3i pos) { getBlockCalls++; return blocks.getOrDefault(PackedPos.pack(pos.getX(), pos.getY(), pos.getZ()), AIR); }
        @Override public void setBlock(BlockPos3i pos, Block block) { setBlockCalls++; blocks.put(PackedPos.pack(pos.getX(), pos.getY(), pos.getZ()), block); }
        @Override public String getWorldName() { return "test"; }
        @Override public void flush() { }
    }

    private static final class LegacyBulkWorld implements WorldAccess, BulkBlockWriter {
        int writeBulkCalls;
        int blocksWritten;

        @Override public boolean writesInBulk() { return true; }

        @Override
        public int writeBulk(long[] positions, int[] ids, Block[] palette, int from, int to, ChangeSink changes) {
            writeBulkCalls++;
            blocksWritten += (to - from);
            return to - from;
        }

        @Override public Block getBlock(BlockPos3i pos) { return AIR; }
        @Override public void setBlock(BlockPos3i pos, Block block) { throw new AssertionError("legacy bulk uses writeBulk"); }
        @Override public String getWorldName() { return "test"; }
        @Override public void flush() { }
    }

    private static final class DirectFillWorld implements WorldAccess {
        int fillBoxCalls;
        int setBlockCalls;

        @Override
        public int fillBox(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, Block block) {
            fillBoxCalls++;
            return (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        }

        @Override public Block getBlock(BlockPos3i pos) { return AIR; }
        @Override public void setBlock(BlockPos3i pos, Block block) { setBlockCalls++; }
        @Override public String getWorldName() { return "test"; }
        @Override public void flush() { }
    }

    private static Matcher matchSet(String patternArg) {
        SetSelectionCommand cmd = new SetSelectionCommand();
        Matcher m = Pattern.compile(cmd.getPatternString()).matcher("set " + patternArg);
        assertTrue(m.matches(), "pattern did not match: " + patternArg);
        return m;
    }

    @Test
    void slicesCoverBoxWithoutOverlapKeepMax8192AndKeepInteriorSectionsWhole() {
        List<BoxFillBatchOperation> slices = BoxFillBatchOperation.sliceByChunkAndSections(
            "p1", 0, -8, 60, 0, 40, 111, 31, STONE);
        int expectedVolume = 49 * 52 * 32;
        int totalVolume = 0;
        Set<Long> seen = new HashSet<>();
        Map<Long, Integer> wholeSectionCoverage = new HashMap<>();

        for (BoxFillBatchOperation s : slices) {
            assertTrue(s.getBlockCount() <= 8192, "slice exceeds micro batch size: " + s.getBlockCount());
            assertEquals(s.minX >> 4, s.maxX >> 4);
            assertEquals(s.minZ >> 4, s.maxZ >> 4);
            totalVolume += s.getBlockCount();
            for (int x = s.minX; x <= s.maxX; x++) {
                for (int y = s.minY; y <= s.maxY; y++) {
                    for (int z = s.minZ; z <= s.maxZ; z++) {
                        long pk = PackedPos.pack(x, y, z);
                        assertTrue(seen.add(pk), "duplicate coordinate in slices");
                    }
                }
            }
            if ((s.minX & 15) == 0 && (s.maxX & 15) == 15 && (s.minZ & 15) == 0 && (s.maxZ & 15) == 15) {
                for (int sy = s.minY >> 4; sy <= s.maxY >> 4; sy++) {
                    int y0 = Math.max(s.minY, sy << 4), y1 = Math.min(s.maxY, (sy << 4) + 15);
                    if (y1 - y0 == 15) {
                        wholeSectionCoverage.merge(PackedPos.pack(s.minX, sy << 4, s.minZ), 1, Integer::sum);
                    }
                }
            }
        }
        assertEquals(expectedVolume, totalVolume);
        assertEquals(expectedVolume, seen.size());
        // interior chunk columns (0..15, 16..31) in z=(0..15, 16..31) and y=(64..79, 80..95, 96..111) => 2 * 2 * 3 = 12
        assertEquals(12, wholeSectionCoverage.size());
        for (Integer c : wholeSectionCoverage.values()) assertEquals(1, c.intValue());
    }

    @Test
    void setSelectionSingleBlockCuboidUsesBoxFastPathAndRecordsCompleteUndo() throws Exception {
        RecordingBulkWorld world = new RecordingBulkWorld();
        HistoryServiceImpl history = new HistoryServiceImpl(10);
        HistoryAwareBatchQueue queue = new HistoryAwareBatchQueue(new NowScheduler(), world, history, true);
        AsyncEditSession session = new AsyncEditSession("player", queue);
        BlockProvider blocks = id -> SimpleBlock.of(id.contains(":") ? id : "minecraft:" + id);
        SelectionCommandContext ctx = new SelectionCommandContext(
            matchSet("stone"), session, blocks, world,
            BlockPos3i.of(-4, 60, 0), BlockPos3i.of(20, 99, 18), null, null);

        new SetSelectionCommand().execute(ctx).get(30, TimeUnit.SECONDS);

        int expected = 25 * 40 * 19;
        assertTrue(world.fillBoxBulkCalls > 0);
        assertEquals(0, world.writeBulkCalls, "fast path must bypass array packing");
        assertEquals(0, world.setBlockCalls);
        assertEquals(0, world.getBlockCalls);
        assertEquals(expected, world.blocks.size());

        List<ChangeSet> undos = history.undoList("player", 1);
        assertEquals(1, undos.size());
        assertEquals(expected, undos.get(0).size());

        undos.get(0).revert(world);
        for (Block b : world.blocks.values()) assertEquals(AIR, b);
    }

    @Test
    void maskedNonCuboidAndMixedPatternsFallBackWithoutSkippingFilters() throws Exception {
        RecordingBulkWorld world = new RecordingBulkWorld();
        BatchQueueImpl queue = new BatchQueueImpl(new NowScheduler(), world);
        BlockProvider blocks = id -> SimpleBlock.of(id.contains(":") ? id : "minecraft:" + id);

        // 1. Mixed pattern falls back to per-cell path
        AsyncEditSession mixedSession = new AsyncEditSession("p1", queue);
        SelectionCommandContext mixedCtx = new SelectionCommandContext(
            matchSet("stone,dirt"), mixedSession, blocks, world,
            BlockPos3i.of(0, 64, 0), BlockPos3i.of(3, 67, 3), null, null);
        new SetSelectionCommand().execute(mixedCtx).get(30, TimeUnit.SECONDS);
        assertEquals(0, world.fillBoxBulkCalls);
        assertEquals(1, world.writeBulkCalls);

        // 2. Active mask falls back to per-cell path
        Mask dirtOnly = (pos, id) -> DIRT.getId().equals(id);
        AsyncEditSession maskSession = new AsyncEditSession("p1", queue);
        maskSession.setWriteFilter(pos -> dirtOnly.test(pos, world.getBlock(pos).getId()));
        SelectionCommandContext maskCtx = new SelectionCommandContext(
            matchSet("stone"), maskSession, blocks, world,
            BlockPos3i.of(0, 64, 0), BlockPos3i.of(3, 67, 3), dirtOnly, null);
        new SetSelectionCommand().execute(maskCtx).get(30, TimeUnit.SECONDS);
        assertEquals(0, world.fillBoxBulkCalls);

        // 3. Non-cuboid selection region falls back and filters positions
        Predicate<BlockPos3i> cornerOnly = pos -> pos.getX() == 0 && pos.getY() == 64 && pos.getZ() == 0;
        RecordingBulkWorld world2 = new RecordingBulkWorld();
        BatchQueueImpl queue2 = new BatchQueueImpl(new NowScheduler(), world2);
        AsyncEditSession regSession = new AsyncEditSession("p2", queue2);
        regSession.setWriteFilter(cornerOnly);
        SelectionCommandContext regCtx = new SelectionCommandContext(
            matchSet("stone"), regSession, blocks, world2,
            BlockPos3i.of(0, 64, 0), BlockPos3i.of(3, 67, 3), null, null).withRegion(cornerOnly);
        new SetSelectionCommand().execute(regCtx).get(30, TimeUnit.SECONDS);
        assertEquals(0, world2.fillBoxBulkCalls);
        assertEquals(1, world2.blocks.size());
    }

    @Test
    void fallsBackToWriteBulkAndWorldAccessFillBoxWhenAppropriate() throws Exception {
        LegacyBulkWorld legacy = new LegacyBulkWorld();
        BatchQueueImpl legacyQueue = new BatchQueueImpl(new NowScheduler(), legacy);
        AsyncEditSession s1 = new AsyncEditSession("p1", legacyQueue);
        assertTrue(s1.fillBox(BlockPos3i.of(0, 64, 0), BlockPos3i.of(3, 67, 3), STONE));
        s1.commit().get(30, TimeUnit.SECONDS);
        assertEquals(1, legacy.writeBulkCalls);
        assertEquals(64, legacy.blocksWritten);

        DirectFillWorld direct = new DirectFillWorld();
        BatchQueueImpl directQueue = new BatchQueueImpl(new NowScheduler(), direct);
        AsyncEditSession s2 = new AsyncEditSession("p2", directQueue);
        assertTrue(s2.fillBox(BlockPos3i.of(0, 64, 0), BlockPos3i.of(3, 67, 3), STONE));
        s2.commit().get(30, TimeUnit.SECONDS);
        assertEquals(1, direct.fillBoxCalls);
        assertEquals(0, direct.setBlockCalls);
    }

    @Test
    void cancellationStopsRemainingBoxFillSlices() throws Exception {
        RecordingBulkWorld world = new RecordingBulkWorld();
        BatchQueueImpl queue = new BatchQueueImpl(new NowScheduler(), world);
        BoxFillBatchOperation op = new BoxFillBatchOperation(
            "b-cancel", "p-cancel", 0, 0, 64, 0, 31, 95, 31, STONE);
        op.cancel();
        queue.submit(op).get(30, TimeUnit.SECONDS);
        assertEquals(0, world.fillBoxBulkCalls);
        assertEquals(0, world.blocks.size());
    }

    @Test
    void nonBulkBoxFillAndPackedRangeStopOnDeadlineAndResumeAcrossTicks() throws Exception {
        class TickedScheduler implements Scheduler {
            final ConcurrentLinkedQueue<Runnable> tickEndTasks = new ConcurrentLinkedQueue<>();
            final long tickBudgetNs;
            int tick;

            TickedScheduler(long tickBudgetNs) {
                this.tickBudgetNs = tickBudgetNs;
            }

            @Override public CompletableFuture<Void> runAsync(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
            @Override public CompletableFuture<Void> runSync(Runnable task) { tickEndTasks.add(task); return CompletableFuture.completedFuture(null); }
            @Override public CompletableFuture<Void> runAtTickEnd(Runnable task) { tickEndTasks.add(task); return CompletableFuture.completedFuture(null); }
            @Override public CompletableFuture<Void> runLater(Runnable task, int delayTicks) { tickEndTasks.add(task); return CompletableFuture.completedFuture(null); }
            @Override public void runRepeating(Runnable task, int intervalTicks) { }
            @Override public CompletableFuture<Void> runAsyncCpu(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
            @Override public int getCurrentTick() { return tick; }
            @Override public long availableEditBudgetNanos(int capMs) { return tickBudgetNs; }

            int drainUntilDone(CompletableFuture<?> future) throws InterruptedException {
                int ticksRun = 0;
                long deadline = System.currentTimeMillis() + 10_000L;
                while (!future.isDone()) {
                    assertTrue(System.currentTimeMillis() < deadline, "timed out waiting for sliced batch");
                    Runnable task = tickEndTasks.poll();
                    if (task != null) {
                        tick++;
                        ticksRun++;
                        task.run();
                    } else {
                        Thread.sleep(1L);
                    }
                }
                return ticksRun;
            }
        }

        class RecordingNonBulkWorld implements WorldAccess, BulkBlockWriter {
            final Map<Long, Block> blocks = new HashMap<>();
            final Map<Long, Integer> writeCounts = new HashMap<>();

            @Override public boolean writesInBulk() { return false; }

            @Override
            public int writeBulk(long[] positions, int[] ids, Block[] palette, int from, int to, ChangeSink changes) {
                throw new AssertionError("non-bulk world must not use writeBulk");
            }

            @Override
            public Block getBlock(BlockPos3i pos) {
                return blocks.getOrDefault(PackedPos.pack(pos.getX(), pos.getY(), pos.getZ()), AIR);
            }

            @Override
            public void setBlock(BlockPos3i pos, Block block) {
                long t0 = System.nanoTime();
                while (System.nanoTime() == t0) {
                    // Advance past 1ns clock tick so deadline slicing triggers deterministically on Java 8
                }
                long p = PackedPos.pack(pos.getX(), pos.getY(), pos.getZ());
                blocks.put(p, block);
                writeCounts.merge(p, 1, Integer::sum);
            }

            @Override public String getWorldName() { return "test-nonbulk"; }
            @Override public void flush() { }
        }

        BlockProvider blocks = id -> SimpleBlock.of(id.contains(":") ? id : "minecraft:" + id);

        // 1. BoxFillBatchOperation (fast off equivalent: BulkBlockWriter with writesInBulk() == false)
        RecordingNonBulkWorld boxWorld = new RecordingNonBulkWorld();
        TickedScheduler boxScheduler = new TickedScheduler(1L);
        HistoryServiceImpl boxHistory = new HistoryServiceImpl(10);
        HistoryAwareBatchQueue boxQueue = new HistoryAwareBatchQueue(boxScheduler, boxWorld, boxHistory, true);
        AsyncEditSession boxSession = new AsyncEditSession("p-slice", boxQueue);
        SelectionCommandContext boxCtx = new SelectionCommandContext(
            matchSet("stone"), boxSession, blocks, boxWorld,
            BlockPos3i.of(0, 64, 0), BlockPos3i.of(3, 67, 7), null, null);
        CompletableFuture<?> boxFuture = new SetSelectionCommand().execute(boxCtx);
        int boxTicks = boxScheduler.drainUntilDone(boxFuture);
        boxFuture.get(1, TimeUnit.SECONDS);

        assertTrue(boxTicks >= 3, "non-bulk box fill should yield across ticks on deadline, ticks=" + boxTicks);
        assertEquals(128, boxWorld.blocks.size());
        assertEquals(128, boxWorld.writeCounts.size());
        for (int c : boxWorld.writeCounts.values()) assertEquals(1, c);
        List<ChangeSet> boxUndos = boxHistory.undoList("p-slice", 1);
        assertEquals(1, boxUndos.size());
        assertEquals(128, boxUndos.get(0).size());
        boxUndos.get(0).revert(boxWorld);
        for (Block b : boxWorld.blocks.values()) assertEquals(AIR, b);

        // 2. Packed positions range (mixed pattern, writesInBulk() == false)
        RecordingNonBulkWorld rangeWorld = new RecordingNonBulkWorld();
        TickedScheduler rangeScheduler = new TickedScheduler(1L);
        HistoryServiceImpl rangeHistory = new HistoryServiceImpl(10);
        HistoryAwareBatchQueue rangeQueue = new HistoryAwareBatchQueue(rangeScheduler, rangeWorld, rangeHistory, true);
        AsyncEditSession rangeSession = new AsyncEditSession("p-range", rangeQueue);
        SelectionCommandContext rangeCtx = new SelectionCommandContext(
            matchSet("stone,dirt"), rangeSession, blocks, rangeWorld,
            BlockPos3i.of(0, 64, 0), BlockPos3i.of(3, 67, 7), null, null);
        CompletableFuture<?> rangeFuture = new SetSelectionCommand().execute(rangeCtx);
        int rangeTicks = rangeScheduler.drainUntilDone(rangeFuture);
        rangeFuture.get(1, TimeUnit.SECONDS);

        assertTrue(rangeTicks >= 3, "non-bulk packed range should yield across ticks on deadline, ticks=" + rangeTicks);
        assertEquals(128, rangeWorld.blocks.size());
        assertEquals(128, rangeWorld.writeCounts.size());
        for (int c : rangeWorld.writeCounts.values()) assertEquals(1, c);
        List<ChangeSet> rangeUndos = rangeHistory.undoList("p-range", 1);
        assertEquals(1, rangeUndos.size());
        assertEquals(128, rangeUndos.get(0).size());
        rangeUndos.get(0).revert(rangeWorld);
        for (Block b : rangeWorld.blocks.values()) assertEquals(AIR, b);
    }

    @Test
    void pumpCoalescesContiguousSameColumnBoxSlicesIntoOneBulkCall() throws Exception {
        class TickedScheduler implements Scheduler {
            final ConcurrentLinkedQueue<Runnable> tickEndTasks = new ConcurrentLinkedQueue<>();

            @Override public CompletableFuture<Void> runAsync(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
            @Override public CompletableFuture<Void> runSync(Runnable task) { tickEndTasks.add(task); return CompletableFuture.completedFuture(null); }
            @Override public CompletableFuture<Void> runAtTickEnd(Runnable task) { tickEndTasks.add(task); return CompletableFuture.completedFuture(null); }
            @Override public CompletableFuture<Void> runLater(Runnable task, int delayTicks) { tickEndTasks.add(task); return CompletableFuture.completedFuture(null); }
            @Override public void runRepeating(Runnable task, int intervalTicks) { }
            @Override public CompletableFuture<Void> runAsyncCpu(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
            @Override public long availableEditBudgetNanos(int capMs) { return 50_000_000L; }

            void drainUntilDone(CompletableFuture<?> future) throws InterruptedException {
                long deadline = System.currentTimeMillis() + 10_000L;
                while (!future.isDone()) {
                    assertTrue(System.currentTimeMillis() < deadline);
                    Runnable task = tickEndTasks.poll();
                    if (task != null) {
                        task.run();
                    } else {
                        Thread.sleep(1L);
                    }
                }
            }
        }

        RecordingBulkWorld world = new RecordingBulkWorld();
        TickedScheduler scheduler = new TickedScheduler();
        HistoryServiceImpl history = new HistoryServiceImpl(10);
        HistoryAwareBatchQueue queue = new HistoryAwareBatchQueue(scheduler, world, history, true);
        AsyncEditSession session = new AsyncEditSession("p-coal", queue);
        // 16x160x16 column = 10 sections -> 5 slices of 32 height -> should coalesce into 1 fillBoxBulk call!
        assertTrue(session.fillBox(BlockPos3i.of(0, 0, 0), BlockPos3i.of(15, 159, 15), STONE));
        CompletableFuture<?> future = session.commit();
        // Wait briefly for BatchQueueWorker to move all 5 box slices into ready before the tick-end pump runs.
        long prepDeadline = System.currentTimeMillis() + 5_000L;
        while (queue.getQueueSize() > 0 && System.currentTimeMillis() < prepDeadline) {
            Thread.sleep(1L);
        }
        Thread.sleep(25L);
        scheduler.drainUntilDone(future);
        future.get(1, TimeUnit.SECONDS);

        assertTrue(world.fillBoxBulkCalls < 5, "expected coalescing to reduce fillBoxBulk calls (<5), got " + world.fillBoxBulkCalls);
        assertEquals(40_960, world.blocks.size());
        List<ChangeSet> undos = history.undoList("p-coal", 1);
        assertEquals(1, undos.size());
        assertEquals(40_960, undos.get(0).size());
        undos.get(0).revert(world);
        for (Block b : world.blocks.values()) assertEquals(AIR, b);
    }

    @Test
    void columnSlicingAndDirectBulkEnqueueFinish4MScaleInOnePumpPass() throws Exception {
        List<BoxFillBatchOperation> slices = BoxFillBatchOperation.sliceByChunkColumns(
            "p-col", 0, 0, 0, 0, 159, 159, 159, STONE);
        assertEquals(100, slices.size());
        long sum = 0;
        Set<Long> cols = new HashSet<>();
        for (BoxFillBatchOperation s : slices) {
            assertEquals(s.minX >> 4, s.maxX >> 4);
            assertEquals(s.minZ >> 4, s.maxZ >> 4);
            assertTrue(s.getBlockCount() <= 65_536);
            assertEquals(40_960, s.getBlockCount());
            cols.add(((long) (s.minX >> 4) << 32) | ((s.minZ >> 4) & 0xFFFFFFFFL));
            sum += s.getBlockCount();
        }
        assertEquals(100, cols.size());
        assertEquals(4_096_000L, sum);

        class SingleTickScheduler implements Scheduler {
            final ConcurrentLinkedQueue<Runnable> tickEndTasks = new ConcurrentLinkedQueue<>();
            int tickEndExecutions;

            @Override public CompletableFuture<Void> runAsync(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
            @Override public CompletableFuture<Void> runSync(Runnable task) { tickEndTasks.add(task); return CompletableFuture.completedFuture(null); }
            @Override public CompletableFuture<Void> runAtTickEnd(Runnable task) { tickEndTasks.add(task); return CompletableFuture.completedFuture(null); }
            @Override public CompletableFuture<Void> runLater(Runnable task, int delayTicks) { tickEndTasks.add(task); return CompletableFuture.completedFuture(null); }
            @Override public void runRepeating(Runnable task, int intervalTicks) { }
            @Override public CompletableFuture<Void> runAsyncCpu(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
            @Override public long availableEditBudgetNanos(int capMs) { return 50_000_000L; }

            void drain(CompletableFuture<?> future) {
                while (!future.isDone()) {
                    Runnable task = tickEndTasks.poll();
                    assertNotNull(task, "direct bulk enqueue must keep ready non-empty until pump runs once");
                    tickEndExecutions++;
                    task.run();
                }
            }
        }

        RecordingBulkWorld world = new RecordingBulkWorld();
        SingleTickScheduler scheduler = new SingleTickScheduler();
        HistoryServiceImpl history = new HistoryServiceImpl(10);
        HistoryAwareBatchQueue queue = new HistoryAwareBatchQueue(scheduler, world, history, true);
        AsyncEditSession session = new AsyncEditSession("p-direct", queue);
        assertTrue(session.fillBox(BlockPos3i.of(0, 0, 0), BlockPos3i.of(31, 31, 31), STONE));
        CompletableFuture<?> future = session.commit();
        // No wait for BatchQueueWorker needed: direct bulk enqueue already populated ready & kicked pump once.
        assertFalse(queue.hasWorker(), "direct bulk path should not need to spawn a worker thread");
        assertEquals(0, queue.getQueueSize());
        assertEquals(4, queue.getActiveCount());

        scheduler.drain(future);
        future.get(1, TimeUnit.SECONDS);

        assertEquals(1, scheduler.tickEndExecutions);
        assertEquals(4, world.fillBoxBulkCalls);
        assertEquals(32_768, world.blocks.size());
        List<ChangeSet> undos = history.undoList("p-direct", 1);
        assertEquals(1, undos.size());
        assertEquals(32_768, undos.get(0).size());
        undos.get(0).revert(world);
        for (Block b : world.blocks.values()) assertEquals(AIR, b);
    }

    @Test
    void blockMaskSingleBlockIdHandlesVanillaAliases() {
        assertEquals("minecraft:stone",
            new dev.buildpali.core.logic.edit.mask.BlockMask("stone").singleBlockId());
        assertEquals("minecraft:stone",
            new dev.buildpali.core.logic.edit.mask.BlockMask("minecraft:stone").singleBlockId());
        assertEquals("modid:custom",
            new dev.buildpali.core.logic.edit.mask.BlockMask("modid:custom").singleBlockId());
        assertNull(new dev.buildpali.core.logic.edit.mask.BlockMask("stone", "dirt").singleBlockId());
        assertNull(new dev.buildpali.core.logic.edit.mask.BlockMask("modid:a", "modid:b").singleBlockId());
    }

    @Test
    void sliceByChunkAndSectionsPreservesFromBlockId() {
        List<BoxFillBatchOperation> slices = BoxFillBatchOperation.sliceByChunkAndSections(
            "p-rep", 0, 0, 0, 0, 31, 63, 31, SimpleBlock.of("minecraft:dirt"), "minecraft:stone");
        assertFalse(slices.isEmpty());
        for (BoxFillBatchOperation s : slices) {
            assertEquals("minecraft:stone", s.fromBlockId);
        }
    }

    @Test
    void replaceBoxCoalescedRoutesToReplaceBoxBulkNotFillBoxBulk() throws Exception {
        RecordingBulkWorld world = new RecordingBulkWorld();
        Block granite = SimpleBlock.of("minecraft:granite");
        world.blocks.put(PackedPos.pack(0, 64, 0), STONE);
        world.blocks.put(PackedPos.pack(1, 64, 0), granite);
        NowScheduler scheduler = new NowScheduler();
        HistoryServiceImpl history = new HistoryServiceImpl(10);
        HistoryAwareBatchQueue queue = new HistoryAwareBatchQueue(scheduler, world, history, true);
        AsyncEditSession session = new AsyncEditSession("p-rep-coalesce", queue);
        BlockProvider blocks = id -> SimpleBlock.of(id.contains(":") ? id : "minecraft:" + id);
        java.util.regex.Matcher m = java.util.regex.Pattern
            .compile("^(?://|/?bp\\s+)?replace\\s+(\\S+)\\s+(\\S*\\{.*\\}\\S*|\\S+)$")
            .matcher("replace stone dirt");
        assertTrue(m.matches());
        SelectionCommandContext rctx = new SelectionCommandContext(
            m, session, blocks, world,
            BlockPos3i.of(0, 64, 0), BlockPos3i.of(31, 79, 31), null, null);
        CompletableFuture<?> future = new dev.buildpali.core.logic.command.worldedit.selection.ReplaceSelectionCommand().execute(rctx);
        future.get(1, TimeUnit.SECONDS);

        assertEquals(0, world.fillBoxBulkCalls, "replace must never call fillBoxBulk");
        assertTrue(world.replaceBoxBulkCalls > 0, "replace must route through replaceBoxBulk");
        assertEquals(DIRT, world.blocks.get(PackedPos.pack(0, 64, 0)));
        assertEquals(granite, world.blocks.get(PackedPos.pack(1, 64, 0)));
    }
}
