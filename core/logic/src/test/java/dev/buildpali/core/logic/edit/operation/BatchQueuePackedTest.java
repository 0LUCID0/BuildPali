package dev.buildpali.core.logic.edit.operation;
import dev.buildpali.core.logic.pos.PackedPos;
import dev.buildpali.api.edit.operation.BatchQueue.BatchResult;


import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that the batch queue places every block of a submitted batch through the packed path and reports no failures.
 */
class BatchQueuePackedTest {

    private static final class FakeScheduler implements Scheduler {
        @Override
        public CompletableFuture<Void> runAsync(Runnable task) {
            return CompletableFuture.runAsync(task);
        }

        @Override
        public CompletableFuture<Void> runSync(Runnable task) {
            // For tests, run immediately on same thread
            task.run();
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public CompletableFuture<Void> runLater(Runnable task, int delayTicks) {
            // Simulate tick delay by executing immediately for unit test
            task.run();
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public void runRepeating(Runnable task, int intervalTicks) {
            // Not needed for test
        }

        @Override
        public CompletableFuture<Void> runAsyncCpu(Runnable task) {
            return CompletableFuture.runAsync(task);
        }
    }

    private static final class CapturingWorld implements WorldAccess {
        final AtomicInteger placed = new AtomicInteger(0);
        final List<Long> positions = new ArrayList<>();

        @Override
        public String getWorldName() { return "test"; }

        @Override
        public Block getBlock(BlockPos3i pos) { return new Block() {
            @Override public String getId() { return "minecraft:air"; }
            @Override public Map<String, String> getProperties() { return Collections.<String, String>emptyMap(); }
            @Override public Block withProperty(String name, String value) { return this; }
        }; }

        @Override
        public void setBlock(BlockPos3i pos, Block block) {
            positions.add(PackedPos.pack(pos.getX(), pos.getY(), pos.getZ()));
            placed.incrementAndGet();
        }

        @Override
        public void setBlockPacked(long packedPos, int blockId) {
            positions.add(packedPos);
            placed.incrementAndGet();
        }

        @Override public void flush() { }
        // other WorldAccess methods have default implementations; no-op implementations can be used when needed
    }

    private static final class TestBatch implements BatchOperation {
        private final String id;
        private final String source;
        private final List<BlockChange> changes = new ArrayList<>();
        private volatile boolean cancelled = false;

        TestBatch(String id, String source) { this.id = id; this.source = source; }

        @Override public String getBatchId() { return id; }
        @Override public int getBlockCount() { return changes.size(); }
        @Override public int getPriority() { return 0; }
        @Override public boolean isCancelled() { return cancelled; }
        @Override public void cancel() { cancelled = true; }
        @Override public String getSourceId() { return source; }

        public void add(BlockPos3i pos, Block b) {
            BlockChange bc = new BlockChange() {
                @Override public BlockPos3i getPosition() { return pos; }
                @Override public Block getBlock() { return b; }
            };
            changes.add(bc);
        }

        @Override public Iterable<BlockChange> getBlockChanges() { return changes; }

        @Override public void addBlockChange(BlockPos3i pos, Block block) { add(pos, block); }
    }

    @Test
    void packedPathProcessesAllBlocks() throws Exception {
        FakeScheduler scheduler = new FakeScheduler();
        CapturingWorld world = new CapturingWorld();
        BatchQueueImpl queue = new BatchQueueImpl(scheduler, world);

        TestBatch batch = new TestBatch("test-1", "player");
        final int total = 2 * 8192 + 37;
        for (int i = 0; i < total; i++) {
            final int x = i;
            BlockPos3i pos = new BlockPos3i(x, 64, 0);
            Block b = new Block() {
                @Override public String getId() { return "minecraft:stone"; }
                @Override public Map<String, String> getProperties() { return Collections.emptyMap(); }
                @Override public Block withProperty(String name, String value) { return this; }
            };
            batch.add(pos, b);
        }

        CompletableFuture<BatchResult> fut = queue.submit(batch);
        BatchResult res = fut.get(5, TimeUnit.SECONDS);

        assertEquals(total, res.getSuccessCount());
        assertEquals(0, res.getFailureCount());
        assertEquals(total, world.placed.get());
        assertEquals(total, world.positions.stream().distinct().count());
    }
}
