package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessChunks;
import net.minecraft.block.Block;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.core.LightFillCases.*;

/**
 * Editor harness case: a row of edits against the game's own {@code /fill}, cell by cell, and their undo and redo.
 *
 * <p>Box edits of every shape the bulk writer treats differently (whole sections, parts of a section, one layer, one
 * cell, replaces) go one after another into a box with {@code /fill}, then into the same box (the same ground and light
 * around it) with BuildPali. After each one the blocks, the block entities' contents, sky and block light and the chunks' height maps must be the same. Each undo
 * must then bring back what was there before that edit, and each redo what was there after it.</p>
 */
public final class VanillaParityCases {

    private VanillaParityCases() {}

    private static final String NAME = "edit.row_matches_vanilla_fill";
    /** Blocks whose state does not depend on their neighbours: dark, clear, half covered, glowing. */
    private static final String[] BLOCKS = {"stone", "air", "glass", "glowstone", "oak_slab[type=top]", "tinted_glass",
        "stone_slab", "magma_block", "air", "sea_lantern"};
    private static final int RANDOM_EDITS = 16;
    /** As many edits as a player's history keeps (historyMaxUndoCount): an older one could not be undone. */
    private static final int MOST = 20;

    /** One edit inside the box; {@code from} null: every cell, else only cells of that block. */
    private record Edit(BlockPos lo, BlockPos hi, String from, String to) {
        @Override
        public String toString() {
            return (from == null ? "set " : "replace " + from + " ") + to + " " + xyz(lo) + ".." + xyz(hi);
        }
    }

    /** What a box holds: block states, block entity contents by cell, light in and around it. */
    private record Reading(int[] states, Map<Integer, String> contents, int[] light) {
        static final Reading NONE = new Reading(new int[0], Map.of(), new int[0]);
    }

    private enum Phase { VANILLA, CLEARED, EDIT, UNDO, REDO, CLEAN, DONE }

    private static final List<Edit> edits = new ArrayList<>();
    /** By the game's command: before the first edit, then after each one that changed something (the others are dropped). */
    private static final List<Reading> wanted = new ArrayList<>();
    /** The same by BuildPali, one undo step each. */
    private static final List<Reading> readings = new ArrayList<>();
    private static final List<Edit> done = new ArrayList<>();
    private static final List<String> problems = new ArrayList<>();
    private static Phase phase = Phase.DONE;
    private static int next, at, compared;
    private static int clientWait;
    private static boolean sent;
    private static int[] mapsBefore = {-1, -1};

    private static BlockPos box() {
        return fillBox(0).add(0, 0, 192);
    }

    private static void plan() {
        edits.clear();
        int top = FILL - 1;
        edits.add(new Edit(new BlockPos(0, 0, 0), new BlockPos(top, top, top), null, "stone"));          // eight whole sections
        edits.add(new Edit(new BlockPos(3, 3, 3), new BlockPos(28, 20, 28), null, "air"));                // a closed dark room
        edits.add(new Edit(new BlockPos(10, 8, 10), new BlockPos(12, 8, 12), null, "glowstone"));
        edits.add(new Edit(new BlockPos(5, 5, 5), new BlockPos(20, 5, 20), null, "barrel[facing=up]"));   // filled by fillBarrels
        edits.add(new Edit(new BlockPos(0, 0, 0), new BlockPos(15, 15, 15), null, "glass"));              // over them, one section
        edits.add(new Edit(new BlockPos(0, 0, 0), new BlockPos(top, top, top), "stone", "oak_slab[type=top]"));
        edits.add(new Edit(new BlockPos(0, 0, 0), new BlockPos(top, top, top), "barrel", "sea_lantern"));
        edits.add(new Edit(new BlockPos(0, top, 0), new BlockPos(top, top, top), null, "stone"));         // a roof: one layer
        edits.add(new Edit(new BlockPos(16, top, 16), new BlockPos(16, top, 16), null, "air"));           // a hole in it
        edits.add(new Edit(new BlockPos(0, 16, 0), new BlockPos(15, top, 15), null, "air"));              // a section emptied
        Random r = new Random(20270101);
        for (int i = 0; i < RANDOM_EDITS; i++) {
            int[] lo = new int[3], hi = new int[3];
            for (int k = 0; k < 3; k++) {
                int a = r.nextInt(FILL), b = r.nextInt(FILL);
                lo[k] = Math.min(a, b);
                hi[k] = Math.max(a, b);
            }
            String from = r.nextInt(3) == 0 ? plain(BLOCKS[r.nextInt(BLOCKS.length)]) : null;
            String to = BLOCKS[r.nextInt(BLOCKS.length)];
            if (plain(to).equals(from)) from = null;
            edits.add(new Edit(new BlockPos(lo[0], lo[1], lo[2]), new BlockPos(hi[0], hi[1], hi[2]), from, to));
        }
    }

    private static String plain(String block) {
        int i = block.indexOf('[');
        return i < 0 ? block : block.substring(0, i);
    }

    private static Reading read(BlockPos c) {
        Reading blocks = onServer(sv -> {
            var w = sv.getOverworld();
            int[] states = new int[FILL * FILL * FILL];
            Map<Integer, String> contents = new TreeMap<>();
            BlockPos.Mutable p = new BlockPos.Mutable();
            int i = 0;
            for (int x = 0; x < FILL; x++)
                for (int y = 0; y < FILL; y++)
                    for (int z = 0; z < FILL; z++, i++) {
                        p.set(c.getX() + x, c.getY() + y, c.getZ() + z);
                        states[i] = Block.getRawIdFromState(w.getBlockState(p));
                        BlockEntity be = w.getBlockEntity(p);
                        if (be != null) contents.put(i, be.createNbtWithId(w.getRegistryManager()).toString());
                    }
            return new Reading(states, contents, null);
        }, Reading.NONE);
        return new Reading(blocks.states(), blocks.contents(), fillLight(c));
    }

    /** Settled and read twice the same (see {@code HarnessLight.lightStable}), or null. */
    private static Reading settled(BlockPos c) {
        if (!lightSettled() || bpJobs() > 0) return null;
        Reading r = read(c);
        return lightStable(join(r.states(), r.light())) ? r : null;
    }

    private static void compare(String when, Reading got, Reading want) {
        compared++;
        int states = diffCount(got.states(), want.states()), light = diffCount(got.light(), want.light());
        boolean contents = got.contents().equals(want.contents());
        if (got.states().length == 0) problems.add(when + ": nothing read");
        if (states == 0 && light == 0 && contents) return;
        String first = "";
        for (int i = 0; i < Math.min(got.states().length, want.states().length) && first.isEmpty(); i++) {
            if (got.states()[i] != want.states()[i]) {
                first = " first at " + i / (FILL * FILL) + "," + i / FILL % FILL + "," + i % FILL + ": "
                    + Block.getStateFromRawId(got.states()[i]) + " for " + Block.getStateFromRawId(want.states()[i]);
            }
        }
        int n = FILL + 6;
        for (int i = 0, shown = 0; i < Math.min(got.light().length, want.light().length) && shown < 3; i++) {
            if (got.light()[i] == want.light()[i]) continue;
            shown++;
            first += String.format(java.util.Locale.ROOT, " (%d,%d,%d sky %d for %d, block %d for %d)", i / (n * n) - 3, i / n % n - 3, i % n - 3,
                got.light()[i] / 16, want.light()[i] / 16, got.light()[i] % 16, want.light()[i] % 16);
        }
        problems.add(when + ": blocks " + states + first + ", light " + light
            + (contents ? "" : ", block entities " + got.contents().size() + " for " + want.contents().size()));
    }

    private static String at(BlockPos box, BlockPos p) {
        return xyz(box.add(p)).replace(',', ' ');
    }

    /** {@code e} in the vanilla box, by the game's own command. */
    private static void sendVanilla(Edit e) {
        BlockPos b = box();
        runRaw("fill " + at(b, e.lo()) + " " + at(b, e.hi()) + " " + e.to() + (e.from() == null ? "" : " replace " + e.from()));
    }

    private static void sendOurs(Edit e) {
        BlockPos a = box();
        runCommand("selection pos1 " + at(a, e.lo()));
        runCommand("selection pos2 " + at(a, e.hi()));
        runCommand(e.from() == null ? "edit set " + e.to() : "edit replace " + e.from() + " " + e.to());
    }

    /** Things in two of the barrels (outside history): an edit over them must be able to bring them back. */
    private static void fillBarrels() {
        runRaw("item replace block " + at(box(), new BlockPos(5, 5, 5)) + " container.0 with diamond 5");
        runRaw("item replace block " + at(box(), new BlockPos(20, 5, 16)) + " container.26 with written_book 1");
    }

    private static void clearBox() {
        runRaw("fill " + at(box(), BlockPos.ORIGIN) + " " + at(box(), new BlockPos(FILL - 1, FILL - 1, FILL - 1)) + " air");
    }

    /** One look at the work under way; true when all of it is done. */
    private static boolean advance() {
        switch (phase) {
            case VANILLA -> {   // an edit that changes nothing is no undo step: dropped
                Reading a = settled(box());
                if (a == null) return false;
                if (wanted.isEmpty()) {
                    wanted.add(a);
                    mapsBefore = fillMaps(box());
                } else if (filled(edits.get(next))) {
                    return false;
                } else if (Arrays.equals(a.states(), wanted.get(wanted.size() - 1).states())) {
                    edits.remove(next);
                } else {
                    wanted.add(a);
                    if (++next == MOST) edits.subList(next, edits.size()).clear();
                }
                if (next < edits.size()) {
                    sendVanilla(edits.get(next));
                    return false;
                }
                clearBox();
                phase = Phase.CLEARED;
            }
            case CLEARED -> {
                Reading a = settled(box());
                if (a == null) return false;
                compare("before", a, wanted.get(0));
                readings.add(a);
                next = 0;
                sendOurs(edits.get(next));
                phase = Phase.EDIT;
            }
            case EDIT -> {
                Reading a = settled(box());
                if (a == null) return false;
                Edit e = edits.get(next);
                if (filled(e)) return false;
                compare("edit " + next + " " + e, a, wanted.get(next + 1));
                int[] maps = fillMaps(box());
                if (!noneNewOff(maps, mapsBefore)) problems.add("edit " + next + ": height maps or sky surface off " + Arrays.toString(maps));
                readings.add(a);
                done.add(e);
                next++;
                if (next < edits.size()) {
                    sendOurs(edits.get(next));
                    return false;
                }
                at = done.size();
                phase = Phase.UNDO;
            }
            case UNDO -> {
                if (at == 0) {
                    phase = Phase.REDO;
                    return false;
                }
                if (!stepped("undo")) return false;
                Reading a = settled(box());
                if (a == null) return false;
                at--;
                sent = false;
                compare("undo of " + done.get(at), a, readings.get(at));
            }
            case REDO -> {
                if (at == done.size()) {
                    BlockPos lo = box(), hi = lo.add(FILL - 1, 0, FILL - 1);
                    boolean has = MC.world.isChunkLoaded(lo) && MC.world.isChunkLoaded(hi);
                    int client = has ? fillClientDiff(lo) : -1;
                    if (client != 0 && ++clientWait < 200) return false;   // the last redo may still be on its way
                    if (client != 0) problems.add(has ? "the client shows " + client + " other blocks" : "the client has no land there");
                    runCommand("history undo block " + done.size());
                    phase = Phase.CLEAN;
                    return false;
                }
                if (!stepped("redo")) return false;
                Reading a = settled(box());
                if (a == null) return false;
                at++;
                sent = false;
                Reading want = readings.get(at);
                if (done.get(at - 1).to().startsWith("barrel")) {
                    want = new Reading(want.states(), a.contents(), want.light());   // filled after the edit: not part of it
                    fillBarrels();   // the edits after it covered full barrels
                }
                compare("redo of " + done.get(at - 1), a, want);
            }
            case CLEAN -> {
                Reading a = settled(box());
                if (a == null) return false;
                compare("all undone at once", a, readings.get(0));
                clearBox();
                phase = Phase.DONE;
            }
            case DONE -> {
                return true;
            }
        }
        return false;
    }

    /** Puts the things into the barrels {@code e} just placed; true on the look that did, read again after it. */
    private static boolean filled(Edit e) {
        if (sent || !e.to().startsWith("barrel")) return sent = false;
        fillBarrels();
        return sent = true;
    }

    /** Sends one history step; false on the look that sent it. */
    private static boolean stepped(String way) {
        if (sent) return true;
        runCommand("history " + way + " block");
        sent = true;
        return false;
    }

    public static void add(List<Case> CASES) {
        HarnessChunks.alsoHold(NAME, () -> new BlockPos[]{box().add(-3, -3, -3), box().add(FILL + 3, FILL + 3, FILL + 3)});
        CASES.add(new Case(NAME, 464,
            () -> { },
            () -> {
                plan();
                wanted.clear();
                readings.clear();
                done.clear();
                problems.clear();
                next = at = compared = clientWait = 0;
                // beside the box: the client is to have it too
                runRaw("tp @s " + xyz(box().add(-4, 2, FILL / 2)).replace(',', ' '));
                sent = false;
                phase = Phase.VANILLA;
                runCommand("system configuration fast on");
                clearBox();   // a run that stopped halfway leaves its blocks
            },
            () -> { },
            VanillaParityCases::advance,
            () -> {
                if (phase != Phase.DONE) {
                    problems.add("stopped in " + phase + " at edit " + next + ", step " + at);
                    clearBox();
                }
                if (done.size() < 20) problems.add("only " + done.size() + " edits changed anything");
                return (problems.isEmpty() ? "PASS" : "FAIL " + problems.size() + " " + problems.subList(0, Math.min(6, problems.size())))
                    + " || " + done.size() + " edits, " + compared + " comparisons of " + FILL * FILL * FILL + " cells";
            }, 0));
    }
}
