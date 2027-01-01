package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.pos.PackedPos;
import dev.buildpali.core.logic.shape.CuboidShape;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies property-preserving box coalescing, non-negative activeCount cancellation, and 64-bit cuboid volume math.
 */
class BatchQueueCoalesceAndCancelTest {

    /** Simulates an ID-only Block.equals implementation to verify pump coalescing still distinguishes properties. */
    private static final class IdOnlyBlock implements Block {
        private final String id;
        private final Map<String, String> props;

        IdOnlyBlock(String id, Map<String, String> props) {
            this.id = id;
            this.props = Collections.unmodifiableMap(new HashMap<String, String>(props));
        }

        @Override public String getId() { return id; }
        @Override public Map<String, String> getProperties() { return props; }
        @Override public Block withProperty(String name, String value) {
            Map<String, String> m = new HashMap<String, String>(props);
            m.put(name, value);
            return new IdOnlyBlock(id, m);
        }
        @Override public boolean equals(Object o) { return o instanceof Block && id.equals(((Block) o).getId()); }
        @Override public int hashCode() { return id.hashCode(); }
    }

    private static final class DeferredScheduler implements Scheduler {
        final Queue<Runnable> tickEnd = new ArrayDeque<Runnable>();
        @Override public CompletableFuture<Void> runAsync(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public CompletableFuture<Void> runSync(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public CompletableFuture<Void> runLater(Runnable task, int delayTicks) { tickEnd.add(task); return CompletableFuture.completedFuture(null); }
        @Override public CompletableFuture<Void> runAtTickEnd(Runnable task) { tickEnd.add(task); return CompletableFuture.completedFuture(null); }
        @Override public void runRepeating(Runnable task, int intervalTicks) { }
        void drainTickEnd() {
            while (!tickEnd.isEmpty()) {
                tickEnd.poll().run();
            }
        }
    }

    private static final class RecordingBulkWorld implements WorldAccess, BulkBlockWriter {
        final Map<Long, Block> placed = new HashMap<Long, Block>();
        @Override public boolean writesInBulk() { return true; }
        @Override
        public int fillBoxBulk(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, Block block, ChangeSink changes) {
            int n = 0;
            for (int x = minX; x <= maxX; x++) {
                for (int y = minY; y <= maxY; y++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        placed.put(PackedPos.pack(x, y, z), block);
                        n++;
                    }
                }
            }
            return n;
        }
        @Override public int writeBulk(long[] p, int[] i, Block[] pal, int f, int t, ChangeSink c) { return t - f; }
        @Override public Block getBlock(BlockPos3i pos) { return placed.getOrDefault(PackedPos.pack(pos.getX(), pos.getY(), pos.getZ()), SimpleBlock.of("minecraft:air")); }
        @Override public void setBlock(BlockPos3i pos, Block block) { placed.put(PackedPos.pack(pos.getX(), pos.getY(), pos.getZ()), block); }
        @Override public String getWorldName() { return "test"; }
        @Override public void flush() { }
    }

    @Test
    void adjacentVerticalBoxesWithDifferentPropertiesAreNotCoalesced() {
        DeferredScheduler scheduler = new DeferredScheduler();
        RecordingBulkWorld world = new RecordingBulkWorld();
        BatchQueueImpl queue = new BatchQueueImpl(scheduler, world);

        Block northStairs = new IdOnlyBlock("minecraft:oak_stairs", Collections.singletonMap("facing", "north"));
        Block southStairs = new IdOnlyBlock("minecraft:oak_stairs", Collections.singletonMap("facing", "south"));

        queue.submit(new BoxFillBatchOperation("b1", "p1", 0, 0, 0, 0, 3, 15, 3, northStairs));
        queue.submit(new BoxFillBatchOperation("b2", "p1", 0, 0, 16, 0, 3, 31, 3, southStairs));
        scheduler.drainTickEnd();

        assertEquals("north", world.getBlock(BlockPos3i.of(1, 5, 1)).getProperties().get("facing"));
        assertEquals("south", world.getBlock(BlockPos3i.of(1, 20, 1)).getProperties().get("facing"));
        queue.shutdown();
    }

    @Test
    void cancelAndPumpFinishNeverDriveActiveCountNegative() {
        DeferredScheduler scheduler = new DeferredScheduler();
        RecordingBulkWorld world = new RecordingBulkWorld();
        BatchQueueImpl queue = new BatchQueueImpl(scheduler, world);

        Block stone = SimpleBlock.of("minecraft:stone");
        for (int i = 0; i < 8; i++) {
            queue.submit(new BoxFillBatchOperation("bc" + i, "p1", 0, i * 16, 0, 0, i * 16 + 15, 15, 15, stone));
        }
        queue.stopAllForSource("p1");
        scheduler.drainTickEnd();

        assertEquals(0, queue.getActiveCount());
        queue.shutdown();
    }

    @Test
    void cuboidShapeEstimateBlockCountDoesNotOverflowInt() {
        CuboidShape hollow = new CuboidShape(2048, 256, 4096, true);
        CuboidShape solid = new CuboidShape(2048, 256, 4096, false);

        assertEquals(2_147_483_648L, solid.estimateBlockCount());
        long expectedInner = 2046L * 254L * 4094L;
        assertEquals(2_147_483_648L - expectedInner, hollow.estimateBlockCount());
    }
}
