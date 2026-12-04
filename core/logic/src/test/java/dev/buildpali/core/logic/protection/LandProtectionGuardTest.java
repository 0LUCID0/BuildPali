package dev.buildpali.core.logic.protection;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.logic.edit.operation.HistoryAwareBatchQueue;
import dev.buildpali.core.logic.history.HistoryServiceImpl;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins that an edit skips blocks in protected land and leaves them out of undo, so undo cannot write into claims.
 */
class LandProtectionGuardTest {

    private static final class NowScheduler implements Scheduler {
        @Override public CompletableFuture<Void> runAsync(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public CompletableFuture<Void> runSync(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public CompletableFuture<Void> runLater(Runnable task, int delayTicks) { task.run(); return CompletableFuture.completedFuture(null); }
        @Override public void runRepeating(Runnable task, int intervalTicks) {}
        @Override public CompletableFuture<Void> runAsyncCpu(Runnable task) { task.run(); return CompletableFuture.completedFuture(null); }
    }

    private static final class MockProtectedWorld implements WorldAccess, ProtectedWorldAccess {
        final Map<BlockPos3i, Block> blocks = new ConcurrentHashMap<BlockPos3i, Block>();
        private final LandProtectionGuard guard;

        MockProtectedWorld(LandProtectionChecker checker) {
            this.guard = new LandProtectionGuard(checker);
        }

        @Override public String getWorldName() { return "test"; }
        @Override public Block getBlock(BlockPos3i pos) {
            Block b = blocks.get(pos);
            return b != null ? b : new SimpleBlock("minecraft:air");
        }
        @Override public void setBlock(BlockPos3i pos, Block block) { blocks.put(pos, block); }
        @Override public void flush() {}
        @Override public boolean isProtectionActive() { return guard.isActive(); }
        @Override public boolean canWriteBlock(int x, int y, int z) { return guard.canModifyAndCount(x, y, z); }
        @Override public long getProtectionSkippedCount() { return guard.skippedCount(); }
    }

    @Test
    void allowAllNeverSkips() {
        assertFalse(LandProtectionGuard.ALLOW_ALL.isActive());
        assertTrue(LandProtectionGuard.ALLOW_ALL.canModifyAndCount(10, 64, -5));
        assertEquals(0L, LandProtectionGuard.ALLOW_ALL.skippedCount());
    }

    @Test
    void protectedBlocksAreClippedAndExcludedFromUndoHistory() throws Exception {
        // Claims protect x >= 2; x in [0, 1] is owned/allowed.
        MockProtectedWorld world = new MockProtectedWorld((x, y, z) -> x < 2);
        HistoryServiceImpl history = new HistoryServiceImpl(10);
        HistoryAwareBatchQueue queue = new HistoryAwareBatchQueue(new NowScheduler(), world, history, true);
        AsyncEditSession session = new AsyncEditSession("player", queue);

        for (int x = 0; x < 4; x++) {
            for (int z = 0; z < 2; z++) {
                session.setBlock(BlockPos3i.of(x, 64, z), new SimpleBlock("minecraft:stone"));
            }
        }
        session.commit().get(15, TimeUnit.SECONDS);

        // 4 blocks at x=0,1 allowed -> written; 4 blocks at x=2,3 skipped
        assertEquals(4, world.blocks.size());
        assertEquals(4L, world.getProtectionSkippedCount());
        assertEquals("minecraft:stone", world.getBlock(BlockPos3i.of(0, 64, 0)).getId());
        assertEquals("minecraft:stone", world.getBlock(BlockPos3i.of(1, 64, 1)).getId());
        assertEquals("minecraft:air", world.getBlock(BlockPos3i.of(2, 64, 0)).getId());
        assertEquals("minecraft:air", world.getBlock(BlockPos3i.of(3, 64, 1)).getId());

        List<ChangeSet> undo = history.undoList("player", 1);
        assertEquals(1, undo.size());
        assertEquals(4, undo.get(0).size());
    }
}
