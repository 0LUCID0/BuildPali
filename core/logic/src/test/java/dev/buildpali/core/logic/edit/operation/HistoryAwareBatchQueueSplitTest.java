package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.history.HistoryServiceImpl;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * History has to hear every block of an edit, or its undo leaves the rest standing: the parts of a batch bigger
 * than one of the queue's micro-batches (8192 blocks), and every batch of an edit the session sent in several
 * flushes (they were named by chunk and a per-flush count, so two flushes' batches for one chunk shared a name,
 * and history closed the edit when the first of them finished — a 4M set kept 3.81M).
 */
class HistoryAwareBatchQueueSplitTest {

    /** Everything on the calling thread, at once. */
    private static final class NowScheduler implements Scheduler {
        @Override public CompletableFuture<Void> runAsync(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public CompletableFuture<Void> runSync(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public CompletableFuture<Void> runLater(Runnable task, int delayTicks) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public void runRepeating(Runnable task, int intervalTicks) { }
        @Override public CompletableFuture<Void> runAsyncCpu(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
    }

    private static class MapWorld implements WorldAccess {
        final Map<BlockPos3i, Block> blocks = new ConcurrentHashMap<>();
        @Override public String getWorldName() { return "test"; }
        @Override public Block getBlock(BlockPos3i pos) { return blocks.getOrDefault(pos, new SimpleBlock("minecraft:air")); }
        @Override public void setBlock(BlockPos3i pos, Block block) { blocks.put(pos, block); }
        @Override public void flush() { }
    }

    /** A world whose writes take a moment, so an edit's later batches are still going when it's committed. */
    private static final class SlowWorld extends MapWorld {
        private int n = 0;
        @Override public void setBlock(BlockPos3i pos, Block block) {
            super.setBlock(pos, block);
            if (++n % 500 == 0) {
                try { Thread.sleep(1); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            }
        }
    }

    @Test
    void historyHearsEveryFlushOfOneChunk() throws Exception {
        SlowWorld world = new SlowWorld();
        HistoryServiceImpl history = new HistoryServiceImpl(10);
        HistoryAwareBatchQueue queue = new HistoryAwareBatchQueue(new NowScheduler(), world, history, true);
        // 2000 at a time: one chunk's 16384 blocks go out in 9 flushes, each a batch for that chunk
        AsyncEditSession session = new AsyncEditSession("player", queue).setBufferSize(2000);
        int total = 0;
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < 64; y++) {
                for (int z = 0; z < 16; z++) {
                    session.setBlock(BlockPos3i.of(x, y, z), new SimpleBlock("minecraft:stone"));
                    total++;
                }
            }
        }
        session.commit().get(60, TimeUnit.SECONDS);

        List<ChangeSet> undo = history.undoList("player", 1);
        assertEquals(1, undo.size());
        assertEquals(total, undo.get(0).size(), "history heard every flush's batch");
    }

    @Test
    void historyHearsEveryPartOfASplitEdit() throws Exception {
        MapWorld world = new MapWorld();
        HistoryServiceImpl history = new HistoryServiceImpl(10);
        HistoryAwareBatchQueue queue = new HistoryAwareBatchQueue(new NowScheduler(), world, history, true);
        AsyncEditSession session = new AsyncEditSession("player", queue);
        // one chunk, 64 high: the session batches by chunk, so this is one batch of 16384, split in two
        int total = 0;
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < 64; y++) {
                for (int z = 0; z < 16; z++) {
                    session.setBlock(BlockPos3i.of(x, y, z), new SimpleBlock("minecraft:stone"));
                    total++;
                }
            }
        }
        session.commit().get(30, TimeUnit.SECONDS);

        List<ChangeSet> undo = history.undoList("player", 1);
        assertEquals(1, undo.size());
        assertEquals(total, undo.get(0).size(), "history heard every block of the edit");

        history.undo("player", 1, world);
        long left = world.blocks.values().stream().filter(b -> b.getId().equals("minecraft:stone")).count();
        assertEquals(0, left, "undo took all of it back");
    }
}
