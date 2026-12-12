package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.mask.AdjacentMask;
import dev.buildpali.core.logic.edit.mask.CompositeMask;
import dev.buildpali.core.logic.edit.mask.ExpressionMask;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.edit.mask.OffsetMask;
import dev.buildpali.core.logic.edit.mask.PercentMask;
import dev.buildpali.core.logic.edit.mask.ReadDistance;
import dev.buildpali.core.logic.edit.mask.SurfaceMask;
import dev.buildpali.core.logic.edit.pattern.MaskedPattern;
import dev.buildpali.core.logic.edit.pattern.SessionPatternContext;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * An edit whose mask or pattern reads neighbouring cells gives the same result in any processing order, even past
 * the session's 50,000-cell flush (roadmap item 1, step 4), and composite masks keep the read distance of their parts.
 */
class NeighbourReadOrderTest {

    private static final Block STONE = SimpleBlock.of("minecraft:stone");
    // 60 x 30 x 30 = 54,000 cells: past the session's default 50,000-cell buffer
    private static final int SX = 60, SY = 30, SZ = 30;

    /** A world in a map, written the moment a batch is submitted (the worst case for reading back one's own writes). */
    private static final class MapWorld implements WorldAccess {
        final Map<BlockPos3i, Block> blocks = new HashMap<>();

        @Override public synchronized Block getBlock(BlockPos3i pos) {
            return blocks.get(BlockPos3i.of(pos.getX(), pos.getY(), pos.getZ()));
        }
        @Override public synchronized void setBlock(BlockPos3i pos, Block block) {
            blocks.put(BlockPos3i.of(pos.getX(), pos.getY(), pos.getZ()), block);
        }
        @Override public String getWorldName() { return "test"; }
        @Override public void flush() {}
    }

    /** Writes every submitted batch into the world at once. */
    private static final class WriteNowQueue implements BatchQueue {
        final MapWorld world;
        int batches;
        WriteNowQueue(MapWorld world) { this.world = world; }

        @Override public CompletableFuture<BatchResult> submit(BatchOperation batch) {
            int n = 0;
            for (BatchOperation.BlockChange c : batch.getBlockChanges()) {
                world.setBlock(c.getPosition(), c.getBlock());
                n++;
            }
            batches++;
            return CompletableFuture.completedFuture(new BatchResultImpl(batch.getBatchId(), n, 0, 0, false));
        }
        @Override public int cancelAllForSource(String sourceId) { return 0; }
        @Override public int stopAllForSource(String sourceId) { return 0; }
        @Override public boolean cancelBatch(String batchId) { return false; }
        @Override public int getQueueSize() { return 0; }
        @Override public int getActiveCount() { return 0; }
        @Override public BatchStats getStatsForSource(String sourceId) { return null; }
        @Override public void setMaxConcurrent(int maxConcurrent) {}
        @Override public void setRateLimit(int blocksPerSecond) {}
    }

    private static final Pattern STONE_PATTERN = new Pattern() {
        @Override public String getId() { return "stone"; }
        @Override public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) { return STONE; }
    };

    /** "Stone where the cell at x-1 is air": every cell of an empty box, if each reads the world as it was. */
    private static Pattern stoneWhereWestIsAir() {
        Mask westAir = new OffsetMask(-1, 0, 0, (pos, id) -> Mask.isAir(id));
        return new MaskedPattern(westAir, STONE_PATTERN, null);
    }

    private static Set<BlockPos3i> run(boolean ascending, int heldLimit) throws Exception {
        MapWorld world = new MapWorld();
        WriteNowQueue queue = new WriteNowQueue(world);
        AsyncEditSession session = new AsyncEditSession("p", queue)
            .setPatternEnvironment(world::getBlock, SessionPatternContext.of(world, "p", 1L));
        if (heldLimit > 0) session.setHeldWritesLimit(heldLimit);
        Pattern pattern = stoneWhereWestIsAir();
        for (int i = 0; i < SX; i++) {
            int x = ascending ? i : SX - 1 - i;
            for (int y = 0; y < SY; y++) {
                for (int z = 0; z < SZ; z++) session.setBlockWithPattern(BlockPos3i.of(x, y, z), pattern);
            }
        }
        session.commit().get(60, TimeUnit.SECONDS);
        Set<BlockPos3i> stone = new HashSet<>();
        for (Map.Entry<BlockPos3i, Block> e : world.blocks.entrySet()) {
            if (e.getValue() != null && "minecraft:stone".equals(e.getValue().getId())) stone.add(e.getKey());
        }
        return stone;
    }

    @Test
    void aNeighbourReadingEditOver50000CellsIsTheSameInAnyOrder() throws Exception {
        Set<BlockPos3i> forward = run(true, 0);
        Set<BlockPos3i> backward = run(false, 0);
        // every cell read the box as it was before the edit (all air), so every cell became stone
        assertEquals(SX * SY * SZ, backward.size());
        assertEquals(backward, forward, "processing order changed the result");
    }

    /** Past a small hold limit, through the session's pre-edit view: it writes as it goes and reads remembered blocks. */
    private static Set<BlockPos3i> runPastTheLimit(boolean ascending, int[] batchesBeforeCommit) throws Exception {
        MapWorld world = new MapWorld();
        WriteNowQueue queue = new WriteNowQueue(world);
        AsyncEditSession session = new AsyncEditSession("p", queue).setBufferSize(1000).setHeldWritesLimit(5000);
        WorldAccess reads = session.preEditView(world);
        session.setPatternEnvironment(reads::getBlock, SessionPatternContext.of(reads, "p", 1L));
        Pattern pattern = stoneWhereWestIsAir();
        for (int i = 0; i < SX; i++) {
            int x = ascending ? i : SX - 1 - i;
            for (int y = 0; y < SY; y++) {
                for (int z = 0; z < SZ; z++) session.setBlockWithPattern(BlockPos3i.of(x, y, z), pattern);
            }
        }
        batchesBeforeCommit[0] = queue.batches;
        session.commit().get(60, TimeUnit.SECONDS);
        Set<BlockPos3i> stone = new HashSet<>();
        for (Map.Entry<BlockPos3i, Block> e : world.blocks.entrySet()) {
            if (e.getValue() != null && "minecraft:stone".equals(e.getValue().getId())) stone.add(e.getKey());
        }
        return stone;
    }

    @Test
    void pastTheHoldLimitAnEditWithAPreEditViewGoesOnAndIsTheSameInAnyOrder() throws Exception {
        int[] forwardBatches = {0}, backwardBatches = {0};
        Set<BlockPos3i> forward = runPastTheLimit(true, forwardBatches);
        Set<BlockPos3i> backward = runPastTheLimit(false, backwardBatches);
        assertTrue(forwardBatches[0] > 0 && backwardBatches[0] > 0, "changes went to the queue before commit");
        assertEquals(SX * SY * SZ, forward.size(), "every cell read the box as it was (all air)");
        assertEquals(forward, backward, "processing order changed the result");
    }

    @Test
    void anEditPastTheHoldLimitIsRefusedBeforeWritingAnything() {
        MapWorld world = new MapWorld();
        WriteNowQueue queue = new WriteNowQueue(world);
        AsyncEditSession session = new AsyncEditSession("p", queue)
            .setPatternEnvironment(world::getBlock, SessionPatternContext.of(world, "p", 1L))
            .setBufferSize(1000)
            .setHeldWritesLimit(5000);
        Pattern pattern = stoneWhereWestIsAir();
        HeldWritesLimitException e = assertThrows(HeldWritesLimitException.class, () -> {
            for (int x = 0; x < SX; x++) {
                for (int y = 0; y < SY; y++) {
                    for (int z = 0; z < SZ; z++) session.setBlockWithPattern(BlockPos3i.of(x, y, z), pattern);
                }
            }
        });
        assertEquals("msg.engine.neighbour_reads_too_large", e.getKey());
        assertEquals(0, queue.batches, "nothing handed to the queue");
        assertTrue(world.blocks.isEmpty());
        assertTrue(!session.holdsWrites(), "the session starts over for its next edit");
    }

    @Test
    void anOwnCellEditStillFlushesAsItGoes() throws Exception {
        MapWorld world = new MapWorld();
        WriteNowQueue queue = new WriteNowQueue(world);
        AsyncEditSession session = new AsyncEditSession("p", queue).setBufferSize(1000);
        for (int x = 0; x < 100; x++) {
            for (int z = 0; z < 100; z++) session.setBlockWithPattern(BlockPos3i.of(x, 0, z), STONE_PATTERN);
        }
        assertTrue(queue.batches > 0, "a full buffer went to the queue before commit");
        assertTrue(!session.holdsWrites());
        session.commit().get(60, TimeUnit.SECONDS);
        assertEquals(10_000, world.blocks.size());
    }

    @Test
    void compositesAndWrappersCarryTheirPartsReadDistance() {
        Mask own = (pos, id) -> true;
        Mask surface = new SurfaceMask();
        assertEquals(0, own.readDistance());
        assertEquals(1, surface.readDistance());
        assertEquals(1, CompositeMask.and(own, surface).readDistance());
        assertEquals(1, own.or(surface).readDistance());
        assertEquals(1, surface.negate().readDistance());
        assertEquals(4, new OffsetMask(0, 3, 0, surface).readDistance());
        assertEquals(2, new AdjacentMask(surface, 1, 6, false).readDistance());
        assertEquals(ReadDistance.UNBOUNDED, CompositeMask.xor(own, new ExpressionMask("is('stone', x, 0, 0)")).readDistance());
        assertEquals(1, new MaskedPattern(surface, STONE_PATTERN, null).readDistance());
        assertEquals(0, new MaskedPattern(own, STONE_PATTERN, null).readDistance());
        assertEquals(ReadDistance.UNBOUNDED, ReadDistance.plus(ReadDistance.UNBOUNDED, 3));
    }

    @Test
    void aPercentMaskPicksTheSameCellsForTheSameSeed() {
        Set<BlockPos3i> a = picked(42L);
        assertEquals(a, picked(42L));
        assertNotEquals(a, picked(43L));
        assertTrue(a.size() > 4000 && a.size() < 6000, "about half of 10,000: " + a.size());
    }

    private static Set<BlockPos3i> picked(long seed) {
        Mask half = MaskBinding.bind(new PercentMask(50), new MapWorld(), null, null, null, null, seed);
        Set<BlockPos3i> out = new HashSet<>();
        for (int x = 0; x < 100; x++) {
            for (int z = 0; z < 100; z++) {
                BlockPos3i p = BlockPos3i.of(x, 0, z);
                if (half.test(p, "minecraft:air")) out.add(p);
            }
        }
        return out;
    }
}
