package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** An edit over its player's block limit writes nothing, whichever way its blocks come in; one at the limit is whole. */
class BlockLimitTest {

    private static final Block STONE = SimpleBlock.of("minecraft:stone");

    private final Map<BlockPos3i, Block> world = new HashMap<>();

    private AsyncEditSession session(int limit, int buffer) {
        Scheduler now = new Scheduler() {
            @Override public CompletableFuture<Void> runAsync(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
            @Override public CompletableFuture<Void> runSync(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
            @Override public CompletableFuture<Void> runLater(Runnable task, int delayTicks) { return runSync(task); }
            @Override public void runRepeating(Runnable task, int intervalTicks) { }
            @Override public CompletableFuture<Void> runAsyncCpu(Runnable task) { return runSync(task); }
        };
        WorldAccess access = new WorldAccess() {
            @Override public Block getBlock(BlockPos3i pos) { return world.getOrDefault(pos, SimpleBlock.of("minecraft:air")); }
            @Override public void setBlock(BlockPos3i pos, Block block) { world.put(pos, block); }
            @Override public String getWorldName() { return "test"; }
            @Override public void flush() { }
        };
        return new AsyncEditSession("player", new BatchQueueImpl(now, access)).setBufferSize(buffer).setBlockLimit(limit);
    }

    private static BlockPos3i at(int i) {
        return BlockPos3i.of(i % 40, 64, i / 40);
    }

    @Test
    void oneBlockTooManyWritesNothingThoughTheBufferWasFlushedBefore() {
        AsyncEditSession session = session(100, 8);
        for (int i = 0; i < 100; i++) session.setBlock(at(i), STONE);
        assertEquals(0, world.size());   // nothing may be out while the edit can still be refused
        assertThrows(BlockLimitException.class, () -> session.setBlock(at(100), STONE));
        assertEquals(0, world.size());
    }

    @Test
    void anEditAtItsLimitIsWritten() throws Exception {
        AsyncEditSession session = session(100, 8);
        for (int i = 0; i < 100; i++) session.setBlock(at(i), STONE);
        session.commit().get(10, TimeUnit.SECONDS);
        assertEquals(100, world.size());
    }

    @Test
    void boxesAndMapsCountToo() throws Exception {
        AsyncEditSession box = session(1000, 8);
        box.fillBox(BlockPos3i.of(0, 64, 0), BlockPos3i.of(9, 73, 9), STONE);
        assertThrows(BlockLimitException.class, () -> box.setBlock(at(0), STONE));
        assertThrows(BlockLimitException.class, () -> session(999, 8).fillBox(BlockPos3i.of(0, 64, 0), BlockPos3i.of(9, 73, 9), STONE));
        assertThrows(BlockLimitException.class,
            () -> session(999, 8).replaceBox(BlockPos3i.of(0, 64, 0), BlockPos3i.of(9, 73, 9), "minecraft:air", STONE));
        Map<BlockPos3i, Block> many = new LinkedHashMap<>();
        for (int i = 0; i < 101; i++) many.put(at(i), STONE);
        assertThrows(BlockLimitException.class, () -> session(100, 8).setBlocks(many));
        assertEquals(0, world.size());
    }
}
