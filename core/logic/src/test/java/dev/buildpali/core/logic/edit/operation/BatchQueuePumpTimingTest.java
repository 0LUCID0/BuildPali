package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.edit.operation.BatchQueue;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks when the batch pump writes: a batch handed over from another thread is written by a server task as soon as the
 * server can run one, not only at the next tick end, and the pump still runs once however many ways it was asked for.
 */
class BatchQueuePumpTimingTest {

    private final ExecutorService server = Executors.newSingleThreadExecutor(r -> new Thread(r, "fake server"));

    /** A server thread with a task queue (runSync) and a tick-end list the test runs by hand. */
    private final class FakeServer implements Scheduler {
        final List<Runnable> tickEnd = new CopyOnWriteArrayList<>();
        final AtomicInteger syncTasks = new AtomicInteger();

        @Override public CompletableFuture<Void> runAsync(Runnable task) { return CompletableFuture.runAsync(task); }
        @Override public CompletableFuture<Void> runSync(Runnable task) {
            syncTasks.incrementAndGet();
            return CompletableFuture.runAsync(task, server);
        }
        @Override public CompletableFuture<Void> runLater(Runnable task, int delayTicks) { return runAtTickEnd(task); }
        @Override public CompletableFuture<Void> runAtTickEnd(Runnable task) { tickEnd.add(task); return new CompletableFuture<>(); }
        @Override public void runRepeating(Runnable task, int intervalTicks) { }
        @Override public CompletableFuture<Void> runAsyncCpu(Runnable task) { return CompletableFuture.runAsync(task); }

        /** Runs the tasks due at this tick's end on the server thread. */
        void endTick() throws Exception {
            server.submit(() -> {
                List<Runnable> due = new ArrayList<>(tickEnd);
                tickEnd.removeAll(due);
                due.forEach(Runnable::run);
            }).get(10, TimeUnit.SECONDS);
        }
    }

    private static final class CountingWorld implements WorldAccess {
        final AtomicInteger filled = new AtomicInteger();

        @Override
        public int fillBox(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, Block block) {
            int n = (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
            filled.addAndGet(n);
            return n;
        }

        @Override public Block getBlock(BlockPos3i pos) { return SimpleBlock.of("minecraft:air"); }
        @Override public void setBlock(BlockPos3i pos, Block block) { }
        @Override public String getWorldName() { return "test"; }
        @Override public void flush() { }
    }

    @AfterEach
    void stopServer() {
        server.shutdownNow();
    }

    private static BoxFillBatchOperation box(String id) {
        return new BoxFillBatchOperation(id, "player", 0, 0, 60, 0, 7, 67, 7, SimpleBlock.of("minecraft:stone"));
    }

    @Test
    void aBatchFromAWorkerIsWrittenBeforeTheNextTickEnd() throws Exception {
        FakeServer scheduler = new FakeServer();
        CountingWorld world = new CountingWorld();
        BatchQueueImpl queue = new BatchQueueImpl(scheduler, world);

        // the first batch waits for a tick end: the pump has not seen the server thread yet
        CompletableFuture<BatchQueue.BatchResult> first = queue.submit(box("first"));
        scheduler.endTick();
        first.get(10, TimeUnit.SECONDS);

        // the next one, from this (worker) thread, is written by a server task with no tick end in between
        CompletableFuture<BatchQueue.BatchResult> second = queue.submit(box("second"));
        second.get(10, TimeUnit.SECONDS);
        assertEquals(2 * 512, world.filled.get());

        // the tick-end copy of that kick finds the batch written and pumps nothing twice
        scheduler.endTick();
        assertEquals(2 * 512, world.filled.get());
        assertTrue(scheduler.syncTasks.get() >= 1);
    }
}
