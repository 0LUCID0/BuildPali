package dev.buildpali.core.logic.history;

import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.logic.edit.operation.HistoryAwareBatchQueue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Cells a player set to the block another player had put there are theirs too: every order of undoing leaves each cell to the newest edit still in the world.
 */
class SameBlockUndoTest {

    private static final Block AIR = SimpleBlock.of("minecraft:air");
    private static final Block GOLD = SimpleBlock.of("minecraft:gold_block");
    private static final Block DIAMOND = SimpleBlock.of("minecraft:diamond_block");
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

    private String row(int n) {
        StringBuilder s = new StringBuilder();
        for (int x = 0; x < n; x++) s.append(world.getBlock(at(x)).getId().charAt(10));   // a g d
        return s.toString();
    }

    @Test
    void theFirstPlayersUndoLeavesTheSecondsCells() {
        set(A, 0, 4, GOLD);
        set(B, 2, 6, GOLD);
        assertEquals(2, history.undoList(B, 1).get(0).size(), "only cells that changed count");
        history.undo(A, 1, world);
        assertEquals("aagggg", row(6));
        assertEquals(2, history.lastChanged(A));
        assertEquals(2, history.lastAcrossOthers(A));
        history.undo(B, 1, world);
        assertEquals("aaaaaa", row(6), "what was there before A, not A's gold");
        assertEquals(4, history.lastChanged(B));
    }

    @Test
    void theSecondPlayersUndoLeavesTheFirsts() {
        set(A, 0, 4, GOLD);
        set(B, 2, 6, GOLD);
        history.undo(B, 1, world);
        assertEquals("ggggaa", row(6));
        history.undo(A, 1, world);
        assertEquals("aaaaaa", row(6));
    }

    @Test
    void anEditThatChangedNothingIsAStepOnlyWhereAnotherPlayerBuilt() {
        set(A, 0, 4, GOLD);
        assertFalse(set(A, 0, 4, GOLD), "nobody else here: nothing to remember");
        assertTrue(set(B, 0, 4, GOLD));
        assertFalse(history.dropUnchanged(B, world), "its claim on the cells must not be lost");
        history.undo(A, 1, world);
        assertEquals("gggg", row(4));
        history.undo(B, 1, world);
        assertEquals("aaaa", row(4));
    }

    /** A redo is a new edit made now (CMD-HISTORY-03), so it writes over B's air; its undo gives that back. */
    @Test
    void aRedoOverTheOldBlockSetThereAgainIsTakenBackToIt() {
        set(A, 0, 3, GOLD);
        history.undo(A, 1, world);
        assertTrue(set(B, 0, 2, AIR), "A's redo could come back over these");
        history.redo(A, 1, world);
        assertEquals("ggg", row(3));
        assertEquals(2, history.lastAcrossOthers(A));
        history.undo(A, 1, world);
        assertEquals("aaa", row(3));
    }

    @Test
    void aRedoneEditUnderNothingOfOthersPutsBackWhatItFindsNow() {
        set(A, 0, 1, GOLD);
        set(B, 0, 1, DIAMOND);
        history.undo(B, 1, world);
        history.undo(A, 1, world);
        history.redo(B, 1, world);
        history.undo(B, 1, world);
        assertEquals("a", row(1), "A's gold was undone long before");
    }

    @Test
    void aRollbackLeavesWhatAnotherPlayerSetAgain() {
        set(A, 0, 4, GOLD);
        set(B, 2, 4, GOLD);
        HistoryServiceImpl.RollbackPlan plan = history.rollbackPlan(null, A, 0L, Long.MAX_VALUE, p -> true, null);
        assertEquals(2, plan.kept);
        assertEquals(new HashSet<>(Arrays.asList(at(0), at(1))), plan.writes.keySet());
    }

    @Test
    void wholeSectionsAreKeptToo(@TempDir Path dir) throws Exception {
        ChangeSetImpl cs = new ChangeSetImpl("set", B).madeIn("minecraft:overworld");
        cs.recordKeptBox(-16, 0, 0, 20, 15, 15, GOLD);
        cs.recordKept(dev.buildpali.core.logic.pos.PackedPos.pack(40, 3, 5), DIAMOND);
        assertEquals(0, cs.size());
        assertFalse(cs.isEmpty());
        Path file = dir.resolve("step");
        BinaryChangeSetCodec.write(file, cs);
        for (ChangeSetImpl got : new ChangeSetImpl[]{cs, (ChangeSetImpl) BinaryChangeSetCodec.read(file)}) {
            int[] n = {0};
            got.kept().forEach((p, b) -> {
                n[0]++;
                assertEquals(b.getId(), got.kept().at(p).getId());
            });
            assertEquals(37 * 16 * 16 + 1, n[0]);
            assertNull(got.kept().at(BlockPos3i.of(21, 0, 0)));
            assertNull(got.kept().at(BlockPos3i.of(-17, 0, 0)));
            assertEquals(GOLD.getId(), got.kept().at(BlockPos3i.of(20, 15, 15)).getId());
            assertEquals(DIAMOND.getId(), got.kept().at(BlockPos3i.of(40, 3, 5)).getId());
        }
    }

    /** One step of the model: the cells it holds, each with its block, and when it was made or redone last. */
    private static final class Step {
        final Map<Integer, Block> cells = new HashMap<>();
        long order;
    }

    private static final int CELLS = 5;

    private String model(Map<String, List<Step>> done) {
        StringBuilder s = new StringBuilder();
        for (int x = 0; x < CELLS; x++) {
            Step top = null;
            for (List<Step> steps : done.values()) {
                for (Step st : steps) if (st.cells.containsKey(x) && (top == null || st.order > top.order)) top = st;
            }
            s.append((top == null ? AIR : top.cells.get(x)).getId().charAt(10));
        }
        return s.toString();
    }

    private static void leaves(ChangeSet cs, Step into) {
        ChangeSet whole = cs instanceof DiskBackedChangeSet ? ((DiskBackedChangeSet) cs).materialize() : cs;
        ChangeSetImpl step = (ChangeSetImpl) whole;
        for (int x = 0; x < CELLS; x++) {
            ChangeSetImpl.BlockChange ch = step.getBlockChangesInternal().get(at(x));
            Block left = ch != null ? ch.getAfter() : step.kept().at(at(x));
            if (left != null) into.cells.put(x, left);
        }
    }

    /** Any order of edits, undos and redos by three players: a cell always shows the newest edit of it not undone. */
    @Test
    void threePlayersInAnyOrder() throws Exception {
        for (int seed = 0; seed < 3000; seed++) play(seed, null);
    }

    /** The same with the server stopped and started again in between, after which only undos are asked for. */
    @Test
    void threePlayersOverARestart(@TempDir Path dir) throws Exception {
        for (int seed = 0; seed < 60; seed++) play(seed, dir.resolve("s" + seed));
    }

    private void play(int seed, Path dir) {
        world.blocks.clear();
        history = dir == null ? new HistoryServiceImpl(100) : new HistoryServiceImpl(100, HistoryStorageMode.HYBRID, dir, 2, 1L << 20);
        Random r = new Random(seed);
        String[] who = {A, B, C};
        Map<String, List<Step>> done = new HashMap<>(), undone = new HashMap<>();
        for (String w : who) {
            done.put(w, new ArrayList<>());
            undone.put(w, new ArrayList<>());
        }
        StringBuilder log = new StringBuilder("seed " + seed + ":");
        long order = 0;
        int moves = 12;
        for (int i = 0; i < moves; i++) {
            String w = who[r.nextInt(3)];
            String name = " " + "ABC".charAt(w.charAt(w.length() - 1) - 'a');
            int kind = r.nextInt(5);
            List<Step> mine = done.get(w), back = undone.get(w);
            if (kind < 3) {
                int from = r.nextInt(CELLS), to = from + 1 + r.nextInt(CELLS - from);
                Block block = new Block[]{GOLD, GOLD, DIAMOND, AIR}[r.nextInt(4)];
                log.append(name).append(" sets ").append(from).append("..").append(to).append(' ').append(block.getId().charAt(10));
                if (set(w, from, to, block)) {
                    Step st = new Step();
                    leaves(history.undoList(w, 1).get(0), st);
                    st.order = ++order;
                    mine.add(st);
                    back.clear();
                }
            } else if (kind == 3 && !mine.isEmpty()) {
                log.append(name).append(" undoes");
                assertEquals(1, history.undo(w, 1, world), log.toString());
                back.add(mine.remove(mine.size() - 1));
            } else if (kind == 4 && !back.isEmpty()) {
                log.append(name).append(" redoes");
                assertEquals(1, history.redo(w, 1, world), log.toString());
                Step st = back.remove(back.size() - 1);
                st.order = ++order;
                mine.add(st);
            }
            assertEquals(model(done), row(CELLS), log.toString());
        }
        if (dir != null) {
            history.close();
            history = new HistoryServiceImpl(100, HistoryStorageMode.HYBRID, dir, 2, 1L << 20);
            history.load();
            log.append(" restart");
        }
        Set<String> left = new HashSet<>(Arrays.asList(who));
        while (!left.isEmpty()) {
            String w = who[r.nextInt(3)];
            List<Step> mine = done.get(w);
            if (mine.isEmpty()) {
                left.remove(w);
                continue;
            }
            log.append(' ').append("ABC".charAt(w.charAt(w.length() - 1) - 'a')).append(" undoes");
            assertEquals(1, history.undo(w, 1, world), log.toString());
            mine.remove(mine.size() - 1);
            assertEquals(model(done), row(CELLS), log.toString());
        }
        history.close();
    }
}
