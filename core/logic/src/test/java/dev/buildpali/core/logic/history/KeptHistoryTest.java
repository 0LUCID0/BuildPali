package dev.buildpali.core.logic.history;

import dev.buildpali.api.history.ChangeSet;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.EntityData;
import dev.buildpali.api.world.impl.SimpleBlock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Undo over a restart: the steps come back, go only over blocks that are still theirs, and survive a stop at any moment
 * with a world that was saved whole, not at all or in part.
 */
class KeptHistoryTest {

    private static final Block AIR = SimpleBlock.of("minecraft:air");
    private static final Block STONE = SimpleBlock.of("minecraft:stone");
    private static final Block GOLD = SimpleBlock.of("minecraft:gold_block");
    private static final Block DIAMOND = SimpleBlock.of("minecraft:diamond_block");
    private static final String P = "7f1f5c1e-0000-0000-0000-000000000001", Q = "7f1f5c1e-0000-0000-0000-000000000002";

    private static final class World implements WorldAccess {
        final Map<BlockPos3i, Block> blocks = new HashMap<>();

        World() { }
        World(World other) { blocks.putAll(other.blocks); }

        @Override public Block getBlock(BlockPos3i pos) { return blocks.getOrDefault(pos, AIR); }
        @Override public void setBlock(BlockPos3i pos, Block block) {
            if ("minecraft:air".equals(block.getId())) blocks.remove(pos);
            else blocks.put(pos, block);
        }
        @Override public String getWorldName() { return "minecraft:overworld"; }
        @Override public void flush() { }
        @Override public void spawnEntity(EntityData e) { }
        @Override public void removeEntity(EntityData e) { }
        @Override public void modifyEntity(EntityData a, EntityData b) { }
    }

    private static HistoryServiceImpl open(Path dir, HistoryStorageMode mode) {
        HistoryServiceImpl h = new HistoryServiceImpl(100, mode, dir, 2, 1L << 20);
        h.load();
        return h;
    }

    private static BlockPos3i at(int x) {
        return new BlockPos3i(x, 64, 0);
    }

    /** An edit of the cells from..to-1, written and recorded. */
    private static void edit(HistoryServiceImpl h, World w, String who, int from, int to, Block block) {
        ChangeSetImpl cs = new ChangeSetImpl("set " + block.getId(), who).madeIn("minecraft:overworld");
        for (int x = from; x < to; x++) {
            Block was = w.getBlock(at(x));
            if (BlockChangeTable.sameBlock(was, block)) continue;
            cs.recordBlockChange(at(x), was, block);
            w.setBlock(at(x), block);
        }
        h.record(who, cs);
    }

    private static String row(World w, int n) {
        StringBuilder s = new StringBuilder();
        for (int x = 0; x < n; x++) s.append(w.getBlock(at(x)).getId().charAt(10));   // a s g d
        return s.toString();
    }

    @Test
    void undoAndRedoGoOnAfterARestart(@TempDir Path dir) {
        for (HistoryStorageMode mode : new HistoryStorageMode[]{HistoryStorageMode.HYBRID, HistoryStorageMode.DISK}) {
            Path d = dir.resolve(mode.name());
            World w = new World();
            HistoryServiceImpl h = open(d, mode);
            for (int i = 0; i < 6; i++) edit(h, w, P, i, i + 2, i % 2 == 0 ? STONE : GOLD);
            assertEquals(1, h.undo(P, 1, w));
            String stood = row(w, 8);
            h.close();
            assertTrue(h.undoList(P, 9).isEmpty());

            h = open(d, mode);
            assertEquals(5, h.undoList(P, 99).size(), mode + ": the steps to undo");
            assertEquals(1, h.redoList(P, 99).size(), mode + ": the undone one to redo");
            assertEquals("set minecraft:stone", h.undoList(P, 1).get(0).getDescription());
            assertEquals(1, h.redo(P, 1, w));
            assertEquals(1, h.undo(P, 1, w));
            assertEquals(stood, row(w, 8));
            edit(h, w, P, 0, 3, DIAMOND);   // new steps go on top of the kept ones
            assertEquals(6, h.undo(P, 99, w));
            assertEquals("mmmmmmmm".replace('m', 'a'), row(w, 8));
            assertEquals(0, h.lastChangedSince(P));
            h.close();
        }
    }

    @Test
    void whatChangedSinceIsLeftAndCounted(@TempDir Path dir) {
        World w = new World();
        HistoryServiceImpl h = open(dir, HistoryStorageMode.HYBRID);
        edit(h, w, P, 0, 6, STONE);
        edit(h, w, P, 2, 6, GOLD);
        h.close();
        w.setBlock(at(1), DIAMOND);   // somebody built here after the restart
        w.setBlock(at(4), DIAMOND);

        h = open(dir, HistoryStorageMode.HYBRID);
        assertEquals(1, h.undo(P, 1, w));
        assertEquals("sdssds", row(w, 6));
        assertEquals(1, h.lastChangedSince(P));
        assertEquals(3, h.lastChanged(P), "not the four the edit changed");
        assertEquals(1, h.redo(P, 1, w));
        assertEquals("sdggdg", row(w, 6));
        assertEquals(1, h.lastChangedSince(P));
        assertEquals(3, h.lastChanged(P));
        assertEquals(2, h.undo(P, 2, w));
        assertEquals("adaada", row(w, 6));
        assertEquals(7, h.lastChanged(P));
        edit(h, w, P, 0, 6, GOLD);
        assertEquals(1, h.undo(P, 1, w));
        assertEquals(6, h.lastChanged(P), "a step of this run");
        h.close();
    }

    /** What the game changes by itself is still the edit's block; what a person turned is not. */
    @Test
    void theGamesOwnChangesDoNotCount(@TempDir Path dir) {
        World w = new World();
        HistoryServiceImpl h = open(dir, HistoryStorageMode.HYBRID);
        edit(h, w, P, 0, 1, new SimpleBlock("minecraft:oak_fence", Collections.singletonMap("north", "false")));
        edit(h, w, P, 1, 2, new SimpleBlock("minecraft:oak_stairs", Collections.singletonMap("facing", "north")));
        h.close();
        w.setBlock(at(0), new SimpleBlock("minecraft:oak_fence", Collections.singletonMap("north", "true")));
        w.setBlock(at(1), new SimpleBlock("minecraft:oak_stairs", Collections.singletonMap("facing", "east")));
        h = open(dir, HistoryStorageMode.HYBRID);
        assertEquals(1, h.undo(P, 1, w));
        assertEquals(1, h.lastChangedSince(P));
        assertEquals(1, h.undo(P, 1, w));
        assertEquals(0, h.lastChangedSince(P));
        assertEquals(AIR, w.getBlock(at(0)));
        assertEquals("east", w.getBlock(at(1)).getProperties().get("facing"));
        h.close();
    }

    /** Two players on the same cells: one's undo before the restart, the other's after it. */
    @Test
    void othersEditsStayTheirsOverARestart(@TempDir Path dir) {
        World w = new World();
        w.setBlock(at(0), STONE);
        HistoryServiceImpl h = open(dir, HistoryStorageMode.HYBRID);
        edit(h, w, P, 0, 2, GOLD);
        edit(h, w, Q, 0, 2, DIAMOND);
        assertEquals(1, h.undo(P, 1, w));   // under Q's: Q's undo must give what was there before both
        assertEquals("dd", row(w, 2));
        h.close();
        h = open(dir, HistoryStorageMode.HYBRID);
        assertEquals(1, h.undo(Q, 1, w));
        assertEquals("sa", row(w, 2));
        h.close();

        Path other = dir.resolve("other");
        w = new World();
        h = open(other, HistoryStorageMode.HYBRID);
        edit(h, w, P, 0, 4, GOLD);
        edit(h, w, Q, 2, 6, DIAMOND);
        h.close();
        h = open(other, HistoryStorageMode.HYBRID);
        assertEquals(1, h.undo(P, 1, w));   // both from before the restart
        assertEquals("aadddd", row(w, 6));
        assertEquals(2, h.lastAcrossOthers(P));
        assertEquals(0, h.lastChangedSince(P));
        assertEquals(1, h.undo(Q, 1, w));
        assertEquals("aaaaaa", row(w, 6));
        h.close();
    }

    /**
     * A server killed at any moment. The world on disk is the newest state in some places and an older saved state in
     * others; the history is what was written until then. Undoing everything must never touch a cell no edit touched,
     * never leave a block no state of the cell had, and give the start back wherever the history is whole.
     */
    @Test
    void aWorldSavedInPartIsUndoneWithoutHarm(@TempDir Path dir) throws IOException {
        Block[] kinds = {STONE, GOLD, DIAMOND, AIR};
        int cells = 48;
        for (int seed = 0; seed < 60; seed++) {
            Random r = new Random(seed);
            Path live = dir.resolve("live" + seed), killed = dir.resolve("killed" + seed);
            World w = new World();
            for (int x = 0; x < cells; x++) if (r.nextBoolean()) w.setBlock(at(x), kinds[r.nextInt(3)]);
            World start = new World(w), saved = new World(w);
            Map<BlockPos3i, java.util.Set<String>> had = new HashMap<>();
            HistoryServiceImpl h = open(live, HistoryStorageMode.HYBRID);
            int edits = 3 + r.nextInt(8), save = r.nextInt(edits);
            for (int i = 0; i < edits; i++) {
                int from = r.nextInt(cells - 8);
                edit(h, w, P, from, from + 1 + r.nextInt(8), kinds[r.nextInt(4)]);
                if (i == save) saved = new World(w);
                for (int x = 0; x < cells; x++) had.computeIfAbsent(at(x), k -> new java.util.HashSet<>()).add(w.getBlock(at(x)).getId());
            }
            for (int x = 0; x < cells; x++) had.get(at(x)).add(start.getBlock(at(x)).getId());
            h.close();
            copy(live, killed, f -> true);
            // chunk by chunk (8 cells) the disk holds the last state or the older saved one
            World disk = new World();
            for (int c = 0; c < cells; c += 8) {
                World from = r.nextBoolean() ? w : saved;
                for (int x = c; x < c + 8; x++) disk.setBlock(at(x), from.getBlock(at(x)));
            }
            h = open(killed, HistoryStorageMode.HYBRID);
            assertEquals(edits, h.undo(P, 99, disk), "seed " + seed);
            assertEquals(row(start, cells), row(disk, cells), "seed " + seed + ": the history is whole, so the start comes back");
            h.close();

            // and a history that lost steps (the disk was full, or the stop came first) harms nothing either
            List<Path> steps;
            try (Stream<Path> walk = Files.walk(live)) {
                steps = walk.filter(f -> f.toString().endsWith(".bph")).sorted().collect(Collectors.toList());
            }
            Path lost = steps.get(r.nextInt(steps.size()));
            Path less = dir.resolve("less" + seed);
            copy(live, less, f -> !f.equals(lost));
            disk = new World(w);
            h = open(less, HistoryStorageMode.HYBRID);
            assertEquals(edits - 1, h.undo(P, 99, disk), "seed " + seed + ": the others still undo");
            for (int x = 0; x < cells; x++) {
                assertTrue(had.get(at(x)).contains(disk.getBlock(at(x)).getId()), "seed " + seed + " cell " + x + ": a block that never was there");
            }
            h.close();
        }
    }

    private static void copy(Path from, Path to, Predicate<Path> which) throws IOException {
        try (Stream<Path> walk = Files.walk(from)) {
            for (Path f : walk.collect(Collectors.toList())) {
                Path t = to.resolve(from.relativize(f).toString());
                if (Files.isDirectory(f)) Files.createDirectories(t);
                else if (which.test(f)) Files.copy(f, t);
            }
        }
    }

    /** Files cut short or spoiled, and leftovers of a stop between two writes. */
    @Test
    void brokenFilesCostOnlyTheirOwnStep(@TempDir Path dir) throws IOException {
        World w = new World();
        HistoryServiceImpl h = open(dir, HistoryStorageMode.DISK);
        edit(h, w, P, 0, 1, STONE);
        edit(h, w, P, 1, 2, STONE);
        edit(h, w, P, 2, 3, STONE);
        edit(h, w, Q, 3, 4, STONE);
        h.shutdown();
        List<ChangeSet> list = h.undoList(P, 9);
        Path cut = ((DiskBackedChangeSet) list.get(1)).diskFile();
        h.close();
        byte[] whole = Files.readAllBytes(cut);
        Files.write(cut, java.util.Arrays.copyOf(whole, whole.length / 2));
        Path stray = cut.resolveSibling("99_e-stray.bph"), tmp = cut.resolveSibling("98_x.bph.tmp"), mine = cut.resolveSibling("notes.txt");
        for (Path f : new Path[]{stray, tmp, mine}) Files.write(f, new byte[]{1});
        h = open(dir, HistoryStorageMode.DISK);
        assertEquals(2, h.undoList(P, 9).size());
        assertFalse(Files.exists(stray) || Files.exists(tmp) || Files.exists(cut));
        assertTrue(Files.exists(mine), "not a file of ours");
        assertEquals(2, h.undo(P, 9, w));
        assertEquals("asas", row(w, 4));
        h.close();

        // a list that cannot be read costs its own source, nobody else's
        Path steps = cut.resolveSibling("steps.bpi");
        Files.write(steps, new byte[]{1, 2, 3});
        h = open(dir, HistoryStorageMode.DISK);
        assertTrue(h.undoList(P, 9).isEmpty());
        assertEquals(1, h.undo(Q, 9, w));
        h.close();
    }

    /** A step of the right size with other content: undo and redo go past it and say which it was. */
    @Test
    void aSpoiledStepIsSkippedAndTheOnesAroundItStayRight(@TempDir Path dir) throws IOException {
        for (boolean restarted : new boolean[]{true, false}) {
            for (int spoil = 0; spoil < 40; spoil++) {   // wherever in the file the damage is
                Path d = dir.resolve(restarted + "" + spoil);
                World w = new World();
                HistoryServiceImpl h = open(d, HistoryStorageMode.DISK);
                edit(h, w, P, 0, 4, STONE);
                edit(h, w, P, 2, 6, GOLD);
                edit(h, w, P, 5, 8, DIAMOND);
                h.shutdown();
                Path file = ((DiskBackedChangeSet) h.undoList(P, 9).get(1)).diskFile();
                byte[] bytes = Files.readAllBytes(file);
                bytes[spoil * bytes.length / 40] ^= 0x15;
                if (restarted) h.close();
                Files.write(file, bytes);
                if (restarted) h = open(d, HistoryStorageMode.DISK);
                String was = restarted + " " + spoil;
                assertEquals(3, h.undoList(P, 9).size(), was);

                assertEquals(1, h.undo(P, 1, w), was);
                assertEquals("ssggggaa", row(w, 8), was);
                HistoryServiceImpl at = h;
                InputException said = assertThrows(InputException.class, () -> at.undo(P, 1, w), was);
                assertEquals("msg.history.skipped", said.getKey());
                assertTrue(String.valueOf(said.getArgs()[3]).contains("set minecraft:gold_block, " + file.getFileName()), was);
                assertEquals("ssggggaa", row(w, 8), was);
                assertEquals(1, h.undo(P, 1, w), was);
                assertEquals("aaggggaa", row(w, 8), was + ": the skipped edit's blocks stay");
                assertEquals(2, h.lastChanged(P), was);
                assertEquals(2, h.lastChangedSince(P), was);

                assertEquals(2, h.redo(P, 9, w), was);
                assertEquals(1, h.lastSkipped(P).size(), was);
                assertEquals("ssgggddd", row(w, 8), was);
                List<ChangeSet> undone = h.undoChangeSets(P, 9, w);
                assertEquals(2, undone.size(), was);
                assertEquals("set minecraft:stone", undone.get(1).getDescription(), was);
                assertEquals("aaggggaa", row(w, 8), was);
                h.close();
            }
        }
    }

    /** Nobody has to edit first. */
    @Test
    void stepsPastTheirAgeAreForgottenWhenTheWorldIsOpened(@TempDir Path dir) throws Exception {
        World w = new World();
        HistoryServiceImpl h = open(dir, HistoryStorageMode.HYBRID);
        edit(h, w, P, 0, 1, STONE);
        edit(h, w, Q, 1, 2, STONE);
        assertEquals(1, h.undo(Q, 1, w));
        h.close();
        Thread.sleep(20);
        h = new HistoryServiceImpl(100, HistoryStorageMode.HYBRID, dir, 2, 1L << 20);
        h.setDiskLimits(Long.MAX_VALUE, 10);
        h.load();
        assertEquals(0, h.undoList(P, 9).size() + h.redoList(Q, 9).size());
        h.close();
        h = open(dir, HistoryStorageMode.HYBRID);
        assertEquals(0, h.undoList(P, 9).size() + h.redoList(Q, 9).size(), "nor do they come back");
        h.close();
    }

    @Test
    void oldStepsAndTooManyBytesAreForgottenOldestFirst(@TempDir Path dir) throws Exception {
        World w = new World();
        HistoryServiceImpl h = open(dir, HistoryStorageMode.HYBRID);
        for (int i = 0; i < 6; i++) edit(h, w, i % 2 == 0 ? P : Q, i, i + 1, STONE);
        h.shutdown();
        long each = ((DiskBackedChangeSet) stored(dir, h)).bytes();
        h.setDiskLimits(each * 3 + each / 2, Long.MAX_VALUE);
        h.shutdown();
        assertEquals(1, h.undoList(P, 9).size());
        assertEquals(2, h.undoList(Q, 9).size());
        h.close();
        h = new HistoryServiceImpl(100, HistoryStorageMode.HYBRID, dir, 2, 1L << 20);
        assertEquals(3, h.load(), "the files of the forgotten ones are gone with them");
        h.setDiskLimits(1, Long.MAX_VALUE);
        h.shutdown();
        assertEquals(1, h.undoList(P, 9).size() + h.undoList(Q, 9).size(), "the newest always stays");
        Thread.sleep(20);
        h.setDiskLimits(Long.MAX_VALUE, 10);
        h.shutdown();
        assertEquals(0, h.undoList(P, 9).size() + h.undoList(Q, 9).size());
        h.close();
    }

    private static ChangeSet stored(Path dir, HistoryServiceImpl h) {
        HistoryServiceImpl again = open(dir, HistoryStorageMode.HYBRID);
        ChangeSet cs = again.undoList(P, 1).get(0);
        again.shutdown();
        return cs;
    }

    @Test
    void aClearedHistoryStaysCleared(@TempDir Path dir) {
        World w = new World();
        HistoryServiceImpl h = open(dir, HistoryStorageMode.HYBRID);
        edit(h, w, P, 0, 1, STONE);
        edit(h, w, Q, 1, 2, STONE);
        h.clearHistory(P);
        h.close();
        h = open(dir, HistoryStorageMode.HYBRID);
        assertTrue(h.undoList(P, 9).isEmpty());
        assertEquals(1, h.undoList(Q, 9).size());
        h.close();
    }

    /** Rolling back what a player did before the restart leaves what was built there since. */
    @Test
    void aRollbackComparesToo(@TempDir Path dir) {
        World w = new World();
        HistoryServiceImpl h = open(dir, HistoryStorageMode.HYBRID);
        edit(h, w, P, 0, 3, STONE);
        h.close();
        w.setBlock(at(1), DIAMOND);
        h = open(dir, HistoryStorageMode.HYBRID);
        edit(h, w, P, 2, 4, GOLD);
        HistoryServiceImpl.RollbackPlan plan = h.rollbackPlan("minecraft:overworld", P, 0, Long.MAX_VALUE, p -> true, null);
        assertEquals(1, HistoryServiceImpl.dropChangedSince(plan.writes, plan.left, w::getBlock));
        plan.writes.forEach(w::setBlock);
        assertEquals("adaa", row(w, 4));
        h.close();
    }

    @Test
    void snapshotsAreKept(@TempDir Path dir) throws Exception {
        Map<BlockPos3i, String> blocks = new HashMap<>();
        blocks.put(at(0), "minecraft:stone");
        blocks.put(at(-3), "minecraft:oak_stairs[facing=east]");
        try {
            SnapshotManager.open(dir, Long.MAX_VALUE);
            SnapshotManager.save(P, "집", "minecraft:the_nether", blocks);
            SnapshotManager.save(P, "Gone", "minecraft:overworld", blocks);
            SnapshotManager.save(Q, "a/b", "minecraft:overworld", blocks);
            SnapshotManager.delete(P, "gone");
            SnapshotManager.close();
            assertTrue(SnapshotManager.list(P).isEmpty());

            SnapshotManager.open(dir, Long.MAX_VALUE);
            assertEquals(Collections.singletonList("집"), SnapshotManager.list(P));
            assertEquals(2, SnapshotManager.get(P, "집").size());
            assertEquals(blocks, SnapshotManager.get(P, "집").blocks());
            assertEquals(blocks, SnapshotManager.get(Q, "A/B").blocks());
            assertEquals("minecraft:the_nether", SnapshotManager.get(P, "집").world);
            assertEquals("minecraft:overworld", SnapshotManager.get(Q, "a/b").world);
            assertFalse(SnapshotManager.isFull());
            SnapshotManager.setMaxDiskBytes(10);
            assertTrue(SnapshotManager.isFull());
        } finally {
            SnapshotManager.close();
        }
    }
}
