package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.history.HistoryServiceImpl;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** An edit cancelled at any point leaves the world and the history as they were; a stopped one keeps what it wrote as one step. */
class EndedEditTest {

    private static final int SIZE = 20_000;   // three batches

    /** Tick-end work waits for {@link #tick}, as does what another thread, or the tick itself, asks of this one; the rest runs at once. */
    private static final class Ticks implements Scheduler {
        final Queue<Runnable> due = new ArrayDeque<>();
        final Thread server = Thread.currentThread();
        boolean ticking;

        @Override public CompletableFuture<Void> runAsync(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public CompletableFuture<Void> runSync(Runnable task) { if (ticking || Thread.currentThread() != server) return runAtTickEnd(task); task.run(); return CompletableFuture.completedFuture(null); }
        @Override public CompletableFuture<Void> runLater(Runnable task, int delayTicks) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public void runRepeating(Runnable task, int intervalTicks) { }
        @Override public CompletableFuture<Void> runAsyncCpu(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public synchronized CompletableFuture<Void> runAtTickEnd(Runnable task) { due.add(task); return new CompletableFuture<>(); }

        boolean tick() {
            Runnable next;
            synchronized (this) {
                next = due.poll();
            }
            ticking = true;
            if (next != null) next.run();
            ticking = false;
            return next != null;
        }
    }

    /** A world whose {@code stopAt}th write runs {@code then}, as a thread of its own would; {@link #edit} runs {@code between} after a tick. */
    private static final class MapWorld implements WorldAccess {
        final Map<BlockPos3i, Block> blocks = new HashMap<>();
        int writes, stopAt = -1;
        Runnable then, between;

        @Override public String getWorldName() { return "test"; }
        @Override public Block getBlock(BlockPos3i pos) { return blocks.getOrDefault(pos, new SimpleBlock("minecraft:air")); }
        @Override public void setBlock(BlockPos3i pos, Block block) {
            if (block.getId().endsWith(":air")) blocks.remove(pos);
            else blocks.put(pos, block);
            if (++writes == stopAt) then.run();
        }
        @Override public void flush() { }
    }

    private final Ticks ticks = new Ticks();
    private final MapWorld world = new MapWorld();
    private final HistoryServiceImpl history = new HistoryServiceImpl(10);

    private CompletableFuture<?> edit(HistoryAwareBatchQueue queue, String player, String block) throws Exception {
        AsyncEditSession session = new AsyncEditSession(player, queue);
        for (int i = 0; i < SIZE; i++) session.setBlock(BlockPos3i.of(i % 200, 64, i / 200), new SimpleBlock(block));
        CompletableFuture<?> done = session.commit();
        long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (!done.isDone() && System.nanoTime() < until) {
            if (!ticks.tick()) Thread.sleep(1);
            if (world.between == null || world.writes == 0) continue;
            Runnable command = world.between;   // in the middle of the edit: one batch a tick
            world.between = null;
            command.run();
        }
        assertTrue(done.isDone(), "the edit ends");
        return done;
    }

    private HistoryAwareBatchQueue queue() {
        HistoryAwareBatchQueue queue = new HistoryAwareBatchQueue(ticks, world, history, true);
        queue.setMaxConcurrent(1);
        return queue;
    }

    @Test
    void aCancelAtAnyPointLeavesTheWorldAndTheHistoryAsTheyWere() throws Exception {
        edit(queue(), "Alice", "minecraft:stone");
        Map<BlockPos3i, Block> before = new HashMap<>(world.blocks);
        for (int at : new int[]{1, SIZE / 100, SIZE / 2, SIZE - 1}) {
            HistoryAwareBatchQueue queue = queue();
            world.writes = 0;
            world.stopAt = at;
            world.then = () -> assertTrue(queue.cancel());
            CompletableFuture<?> done = edit(queue, "Alice", "minecraft:gold_block");

            assertInstanceOf(CancellationException.class, assertThrows(ExecutionException.class, done::get).getCause());
            int written = queue.takenBack().get();
            assertTrue(written >= at && written < at + 8192 + 1, at + " written, " + written + " taken back");
            assertEquals(before.size(), world.blocks.size());
            before.forEach((p, b) -> assertEquals(b.getId(), world.getBlock(p).getId(), p.toString()));
            assertEquals(1, history.undoList("Alice", 10).size(), "no step is left");
        }
    }

    @Test
    void aCancelBetweenTwoTicksTakesBackWhatTheFirstWrote() throws Exception {
        HistoryAwareBatchQueue queue = queue();
        world.between = () -> assertTrue(queue.cancel());
        CompletableFuture<?> done = edit(queue, "Alice", "minecraft:stone");

        assertTrue(done.isCompletedExceptionally());
        int written = queue.takenBack().get();
        assertTrue(written > 0 && written < SIZE, written + " taken back");
        assertTrue(world.blocks.isEmpty());
        assertTrue(history.undoList("Alice", 10).isEmpty());
    }

    @Test
    void aCancelledEditThatIsStillWorkedOutWritesNothing() throws Exception {
        HistoryAwareBatchQueue queue = queue();
        assertTrue(queue.cancel());
        CompletableFuture<?> done = edit(queue, "Alice", "minecraft:stone");

        assertInstanceOf(CancellationException.class, assertThrows(ExecutionException.class, done::get).getCause());
        assertEquals(0, queue.takenBack().get());
        assertEquals(0, world.writes);
        assertTrue(history.undoList("Alice", 10).isEmpty());
    }

    @Test
    void anEditThatIsOverCanNotBeCancelled() throws Exception {
        HistoryAwareBatchQueue queue = queue();
        edit(queue, "Alice", "minecraft:stone").get();

        assertFalse(queue.cancel());
        assertEquals(-1, queue.stop());
        assertEquals(SIZE, world.blocks.size());
    }

    @Test
    void aStoppedEditKeepsWhatItWroteAsOneStep() throws Exception {
        HistoryAwareBatchQueue queue = queue();
        int[] told = {0};
        world.between = () -> told[0] = queue.stop();
        edit(queue, "Alice", "minecraft:stone").get();

        int kept = world.blocks.size();
        assertTrue(kept > 0 && kept < SIZE, kept + " kept");
        assertEquals(kept, told[0]);
        assertEquals(1, history.undo("Alice", 1, world));
        assertTrue(world.blocks.isEmpty());
    }

    @Test
    void whatALineHadDoneBeforeIsTakenBackWithoutTheCellsOthersChangedSince() throws Exception {
        history.startCompound("Alice", "line");
        edit(queue(), "Alice", "minecraft:stone");
        AsyncEditSession other = new AsyncEditSession("Bob", queue());
        other.setBlock(BlockPos3i.of(5, 64, 5), new SimpleBlock("minecraft:diamond_block"));
        CompletableFuture<?> bobs = other.commit();
        while (!bobs.isDone()) if (!ticks.tick()) Thread.sleep(1);

        HistoryServiceImpl.Dropped dropped = history.dropCompound("Alice");
        assertEquals(SIZE - 1, history.takeBack("Alice", dropped, world));

        assertEquals(1, world.blocks.size());
        assertTrue(history.undoList("Alice", 10).isEmpty());
        assertEquals(1, history.undo("Bob", 1, world));
        assertTrue(world.blocks.isEmpty(), "nothing of the line comes back under the other's undo");
    }
}
