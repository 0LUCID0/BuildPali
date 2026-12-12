package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.history.EditEvents;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.history.HistoryServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * An edit's ID is fixed when its job starts writing and kept in history, and the queue says when that edit started and
 * how it ended, so a caller can wait for its own edit by ID and an undo can name what it reverted.
 */
class HistoryAwareBatchQueueEditEventsTest {

    private static final class NowScheduler implements Scheduler {
        @Override public CompletableFuture<Void> runAsync(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public CompletableFuture<Void> runSync(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public CompletableFuture<Void> runLater(Runnable task, int delayTicks) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public void runRepeating(Runnable task, int intervalTicks) { }
        @Override public CompletableFuture<Void> runAsyncCpu(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
    }

    private static final class MapWorld implements WorldAccess {
        final Map<BlockPos3i, Block> blocks = new ConcurrentHashMap<>();
        @Override public String getWorldName() { return "test"; }
        @Override public Block getBlock(BlockPos3i pos) { return blocks.getOrDefault(pos, new SimpleBlock("minecraft:air")); }
        @Override public void setBlock(BlockPos3i pos, Block block) { blocks.put(pos, block); }
        @Override public void flush() { }
    }

    private final List<String> events = new CopyOnWriteArrayList<>();
    private final EditEvents.Listener listener = new EditEvents.Listener() {
        @Override public void started(String sourceId, String editId) { events.add("started " + sourceId + " " + editId); }
        @Override public void finished(String sourceId, String editId, EditEvents.Status status, int changed) {
            events.add(status + " " + sourceId + " " + editId + " " + changed);
        }
    };

    @AfterEach
    void stopListening() {
        EditEvents.removeListener(listener);
    }

    @Test
    void theEditStartsAndIsRecordedUnderTheIdHistoryKeeps() throws Exception {
        MapWorld world = new MapWorld();
        HistoryServiceImpl history = new HistoryServiceImpl(10);
        HistoryAwareBatchQueue queue = new HistoryAwareBatchQueue(new NowScheduler(), world, history, true);
        EditEvents.addListener(listener);

        AsyncEditSession session = new AsyncEditSession("player", queue);
        for (int x = 0; x < 3; x++) {
            session.setBlock(BlockPos3i.of(x, 64, 0), new SimpleBlock("minecraft:stone"));
        }
        session.commit().get(30, TimeUnit.SECONDS);

        List<ChangeSet> undo = history.undoList("player", 1);
        String id = undo.get(0).getId();
        assertEquals(java.util.Arrays.asList("started player " + id, "RECORDED player " + id + " 3"), events);

        List<ChangeSet> reverted = history.undoChangeSets("player", 1, world);
        assertEquals(id, reverted.get(0).getId(), "undo names the edit it reverted");
    }
}
