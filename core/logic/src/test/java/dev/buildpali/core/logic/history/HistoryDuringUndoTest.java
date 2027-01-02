package dev.buildpali.core.logic.history;

import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.*;

/**
 * While a worker undoes a large edit the server thread can read that player's history and add to it without waiting, and nothing added is lost.
 */
class HistoryDuringUndoTest {

    private static final Block AIR = SimpleBlock.of("minecraft:air"), GOLD = SimpleBlock.of("minecraft:gold_block");
    private static final String A = "7f1f5c1e-0000-0000-0000-00000000000a";

    /** A world that stops the undo at its first block until it is let go. */
    private static final class World implements WorldAccess {
        final Map<BlockPos3i, Block> blocks = new ConcurrentHashMap<>();
        final CountDownLatch reached = new CountDownLatch(1), go = new CountDownLatch(1);
        volatile boolean stops;

        private void stop() {
            if (!stops) return;
            reached.countDown();
            try {
                assertTrue(go.await(20, TimeUnit.SECONDS));
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
        }

        @Override public String getWorldName() { return "minecraft:overworld"; }
        @Override public Block getBlock(BlockPos3i pos) { stop(); return blocks.getOrDefault(pos, AIR); }
        @Override public void setBlock(BlockPos3i pos, Block block) { stop(); blocks.put(pos, block); }
        @Override public void flush() { }
    }

    private final World world = new World();
    private final List<String> added = new ArrayList<>();
    private HistoryServiceImpl history;
    private ExecutorService worker, server;

    @BeforeEach
    void start() {
        worker = Executors.newSingleThreadExecutor();
        server = Executors.newSingleThreadExecutor();
        history = new HistoryServiceImpl(100) {
            @Override protected void stepAdded(String sourceId) { added.add(sourceId); }
        };
    }

    @AfterEach
    void stop() {
        world.go.countDown();
        worker.shutdownNow();
        server.shutdownNow();
    }

    private ChangeSet edit(String name, int x) {
        ChangeSetImpl made = new ChangeSetImpl(name, A);
        made.recordBlockChange(BlockPos3i.of(x, 64, 0), AIR, GOLD);
        world.blocks.put(BlockPos3i.of(x, 64, 0), GOLD);
        return made;
    }

    private static List<String> names(List<ChangeSet> steps) {
        List<String> names = new ArrayList<>();
        for (ChangeSet cs : steps) names.add(cs.getDescription());
        return names;
    }

    /** What the server thread gets, which may not wait for the undo. */
    private <T> T atOnce(Callable<T> ask) throws Exception {
        Future<T> answer = server.submit(ask);
        try {
            return answer.get(3, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            throw new AssertionError("the server thread waited for the undo");
        }
    }

    private Future<Integer> undoThatStops() throws Exception {
        world.stops = true;
        Future<Integer> undo = worker.submit(() -> history.undo(A, 1, world));
        assertTrue(world.reached.await(10, TimeUnit.SECONDS));
        return undo;
    }

    private void letGo(Future<Integer> undo) throws Exception {
        world.stops = false;
        world.go.countDown();
        assertEquals(1, undo.get(10, TimeUnit.SECONDS));
    }

    @Test
    void readersGetTheStateBeforeIt() throws Exception {
        history.record(A, edit("one", 1));
        history.record(A, edit("two", 2));
        history.record(A, edit("three", 3));
        history.undo(A, 1, world);
        Future<Integer> undo = undoThatStops();
        assertEquals(Arrays.asList("two", "one"), names(atOnce(() -> history.undoList(A, 60))));
        assertEquals(Arrays.asList("two"), names(atOnce(() -> history.undoList(A, 1))));
        assertEquals(Arrays.asList("three"), names(atOnce(() -> history.redoList(A, 60))));
        assertEquals(1, atOnce(() -> history.branchCount(A)));
        assertEquals(1, atOnce(() -> history.getBranches(A)).size());
        assertEquals(1, atOnce(() -> history.lastChanged(A)));
        assertEquals(0, atOnce(() -> history.lastAcrossOthers(A) + history.lastChangedSince(A) + history.lastSkipped(A).size()));
        assertFalse(atOnce(() -> history.isCompoundActive(A)));
        letGo(undo);
        assertEquals(Arrays.asList("one"), names(history.undoList(A, 60)));
        assertEquals(Arrays.asList("two", "three"), names(history.redoList(A, 60)));
    }

    @Test
    void whatIsAddedMeanwhileComesAfterIt() throws Exception {
        history.record(A, edit("one", 1));
        history.record(A, edit("two", 2));
        added.clear();
        Future<Integer> undo = undoThatStops();
        ChangeSet three = edit("three", 3), four = edit("four", 4), five = edit("five", 5);
        OthersReach.View other = history.reach().view("another", "minecraft:overworld");
        assertTrue(atOnce(() -> {
            history.record(A, three);
            history.startCompound(A, "both");
            boolean open = history.isCompoundActive(A);
            history.record(A, four);
            history.record(A, five);
            history.endCompound(A);
            history.setMaxDepth(50);
            return open && !history.isCompoundActive(A);
        }));
        assertTrue(other.mayReach(900, 0, 900, 901, 1, 901), "where they lie is told once they are in");
        letGo(undo);
        assertEquals(Arrays.asList("both", "three", "one"), names(history.undoList(A, 60)));
        assertEquals(Arrays.asList(A, A), added, "told of each step once");
        assertFalse(other.mayReach(900, 0, 900, 901, 1, 901));
        assertEquals(3, history.undo(A, 3, world));
        assertEquals(AIR, world.getBlock(BlockPos3i.of(4, 64, 0)));
    }

    /** Closing the server waits for the undo, as the step it moves and the ones added behind it have to be in the saved list. */
    @RepeatedTest(8)
    void closingWaitsAndKeepsEverything(@TempDir Path dir) throws Exception {
        history.configureStorage(HistoryStorageMode.HYBRID, dir, 100, 1L << 30);
        history.record(A, edit("one", 1));
        history.record(A, edit("two", 2));
        Future<Integer> undo = undoThatStops();
        ChangeSet three = edit("three", 3);
        atOnce(() -> {
            history.record(A, three);
            return null;
        });
        Future<?> closing = server.submit(() -> history.close());
        assertThrows(TimeoutException.class, () -> closing.get(100, TimeUnit.MILLISECONDS));
        letGo(undo);
        closing.get(10, TimeUnit.SECONDS);
        HistoryServiceImpl next = new HistoryServiceImpl(100, HistoryStorageMode.HYBRID, dir, 100, 1L << 30);
        assertEquals(3, next.load());
        assertEquals(Arrays.asList("three", "one"), names(next.undoList(A, 60)));
        next.close();
    }
}
