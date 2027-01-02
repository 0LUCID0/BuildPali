package dev.buildpali.core.logic.history;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.logic.edit.operation.HistoryAwareBatchQueue;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * A rollback leaves the world as if the player's edits had never been made, and refuses or stops instead of taking all the memory.
 */
class RollbackPlanTest {

    private static final Block AIR = SimpleBlock.of("minecraft:air");
    private static final Block GOLD = SimpleBlock.of("minecraft:gold_block");
    private static final Block DIAMOND = SimpleBlock.of("minecraft:diamond_block");
    private static final Block[] BLOCKS = {AIR, GOLD, DIAMOND};
    private static final String A = "7f1f5c1e-0000-0000-0000-00000000000a", B = "7f1f5c1e-0000-0000-0000-00000000000b",
        C = "7f1f5c1e-0000-0000-0000-00000000000c";

    private static final class NowScheduler implements Scheduler {
        private static CompletableFuture<Void> now(Runnable task) {
            task.run();
            return CompletableFuture.completedFuture(null);
        }

        @Override public CompletableFuture<Void> runAsync(Runnable task) { return now(task); }
        @Override public CompletableFuture<Void> runSync(Runnable task) { return now(task); }
        @Override public CompletableFuture<Void> runLater(Runnable task, int delayTicks) { return now(task); }
        @Override public void runRepeating(Runnable task, int intervalTicks) { }
        @Override public CompletableFuture<Void> runAsyncCpu(Runnable task) { return now(task); }
    }

    private static final class World implements WorldAccess {
        final Map<BlockPos3i, Block> blocks = new HashMap<>();
        @Override public String getWorldName() { return "minecraft:overworld"; }
        @Override public Block getBlock(BlockPos3i pos) { return blocks.getOrDefault(pos, AIR); }
        @Override public void setBlock(BlockPos3i pos, Block block) { blocks.put(pos, block); }
        @Override public void flush() { }
    }

    private final World world = new World();
    private HistoryServiceImpl history = new HistoryServiceImpl(100);

    private static BlockPos3i at(int x) {
        return BlockPos3i.of(x, 64, 0);
    }

    /** An edit of the cells from..to-1 as the server makes one; whether it became a history step. */
    private boolean set(String who, int from, int to, Block block) {
        int steps = history.undoList(who, 999).size();
        AsyncEditSession session = new AsyncEditSession(who, new HistoryAwareBatchQueue(new NowScheduler(), world, history, true));
        for (int x = from; x < to; x++) session.setBlock(at(x), block);
        try {
            session.commit().get(20, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
        return history.undoList(who, 999).size() > steps;
    }

    /** All of {@code who}'s edits in {@code worldName} (null: any), taken back. */
    static RollbackPlan rollback(HistoryServiceImpl history, String worldName, String who) {
        return history.rollbackPlan(worldName, who, 0L, Long.MAX_VALUE, false, p -> true, () -> false);
    }

    static Map<BlockPos3i, Block> writes(RollbackPlan plan) {
        Map<BlockPos3i, Block> writes = new HashMap<>();
        plan.forEach(writes::put);
        assertEquals(plan.cells(), writes.size(), "it says how many cells it writes");
        return writes;
    }

    private void write(RollbackPlan plan) {
        AsyncEditSession session = new AsyncEditSession(C, new HistoryAwareBatchQueue(new NowScheduler(), world, history, true));
        plan.write(session);
        try {
            session.commit().get(20, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    /** Whatever two players did on the same cells, the same block over the same block too. */
    @Test
    void aRollbackLeavesTheWorldAsIfTheEditsWereNeverMade() {
        for (int seed = 0; seed < 300; seed++) {
            Random random = new Random(seed);
            world.blocks.clear();
            history = new HistoryServiceImpl(100);
            Map<BlockPos3i, Block> withoutA = new HashMap<>();
            for (int i = 0, edits = 1 + random.nextInt(8); i < edits; i++) {
                String who = random.nextBoolean() ? A : B;
                int from = random.nextInt(40) - 20, to = from + 1 + random.nextInt(20);
                Block block = BLOCKS[random.nextInt(3)];
                set(who, from, to, block);
                if (who.equals(B)) for (int x = from; x < to; x++) withoutA.put(at(x), block);
            }
            Map<BlockPos3i, Block> was = new HashMap<>(world.blocks);
            write(rollback(history, null, A));
            for (int x = -20; x < 40; x++) {
                assertEquals(withoutA.getOrDefault(at(x), AIR).getId(), world.getBlock(at(x)).getId(), "seed " + seed + ", x " + x);
            }
            history.undo(C, 1, world);   // a rollback is undone like any edit
            for (int x = -20; x < 40; x++) {
                assertEquals(was.getOrDefault(at(x), AIR).getId(), world.getBlock(at(x)).getId(), "undone, seed " + seed + ", x " + x);
            }
        }
    }

    @Test
    void aRerunPutsBackTheLastBlockAlsoWhereItWasThereAlready() {
        set(A, 0, 2, DIAMOND);
        set(B, 1, 2, GOLD);
        set(A, 0, 2, GOLD);   // one cell of it held gold already
        world.blocks.clear();
        write(history.rollbackPlan(null, A, 0L, Long.MAX_VALUE, true, p -> true, () -> false));
        assertEquals("minecraft:gold_block", world.getBlock(at(0)).getId());
        assertEquals("minecraft:gold_block", world.getBlock(at(1)).getId());
    }

    @Test
    void takingOneEditBackLeavesWhatAnybodyChangedSince() {
        set(A, 0, 4, GOLD);
        set(A, 1, 2, DIAMOND);
        set(B, 2, 3, GOLD);
        List<ChangeSet> steps = history.undoList(A, 9);
        RollbackPlan plan = history.rollbackPlanOfOne(null, A, cs -> cs == steps.get(1), () -> false);
        assertEquals(2, plan.kept());
        write(plan);
        assertEquals("minecraft:air", world.getBlock(at(0)).getId());
        assertEquals("minecraft:diamond_block", world.getBlock(at(1)).getId());
        assertEquals("minecraft:gold_block", world.getBlock(at(2)).getId(), "B set it again");
        assertEquals("minecraft:air", world.getBlock(at(3)).getId());
        assertNull(history.rollbackPlanOfOne(null, A, cs -> false, () -> false));
    }

    @Test
    void itRefusesWhatWouldTakeTooMuchMemory() {
        HistoryServiceImpl.Node edit = edit(3);   // in three chunks
        RollbackPlan plan = new RollbackPlan(null, p -> true, false, 2, () -> false);
        InputException refused = assertThrows(InputException.class, () -> plan.take(edit, leaves(edit)));
        assertEquals("msg.history.rollback.too_large", refused.getKey());
        RollbackPlan roomy = new RollbackPlan(null, p -> true, false, 3, () -> false);
        roomy.take(edit, leaves(edit));
        roomy.take(edit, leaves(edit));   // more edits of the same cells take no more room
        assertEquals(3, roomy.cells());
    }

    @Test
    void itStopsWhenTheJobIsCancelled() {
        HistoryServiceImpl.Node edit = edit(3);
        boolean[] cancelled = {false};
        RollbackPlan plan = new RollbackPlan(null, p -> true, false, 9, () -> cancelled[0]);
        plan.take(edit, leaves(edit));
        cancelled[0] = true;
        AsyncEditSession session = new AsyncEditSession(C, new HistoryAwareBatchQueue(new NowScheduler(), world, history, true));
        assertThrows(CancellationException.class, () -> plan.write(session));
        assertTrue(world.blocks.isEmpty(), "nothing is written any more");
        assertThrows(CancellationException.class, () -> plan.take(edit, leaves(edit)));
    }

    private static HistoryServiceImpl.Node edit(int chunks) {
        ChangeSetImpl cs = new ChangeSetImpl("set", A);
        for (int i = 0; i < chunks; i++) cs.recordBlockChange(at(i * 16), AIR, GOLD);
        return new HistoryServiceImpl.Node(cs, null);
    }

    private static List<ChangeSetImpl> leaves(HistoryServiceImpl.Node edit) {
        return Collections.singletonList((ChangeSetImpl) edit.changeSet);
    }
}
