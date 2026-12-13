package dev.buildpali.core.logic.shape.maze;

import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Round mazes a mask or the selection's shape cuts (rooms left out, the rest sealed), the solution path (-p), and the
 * note when an algorithm asked for could not be used - each against a control.
 */
class MazeCutAndPathTest {

    private static final int Y = 64, MAX = 50;
    /** A 9 x 9 pillar in the middle and the south-east corner left out. */
    private static final Predicate<BlockPos3i> CUT = p -> !(Math.abs(p.getX() - 25) <= 4 && Math.abs(p.getZ() - 25) <= 4)
        && !(p.getX() > 38 && p.getZ() > 38);

    @Test
    void aCutRoundMazeLeavesThoseRoomsOutAndStaysSealed() {
        for (String shape : new String[]{"circle", "half", "quarter"}) {
            MazeBuilder.Built whole = build(shape, "0", null, 1);
            MazeBuilder.Built cut = build(shape, "0", CUT, 1);
            assertNull(whole.refusal, shape);
            assertNull(cut.refusal, shape + ": cut, not refused");
            assertFalse(whole.fitted, "control: nothing cut");
            assertTrue(cut.fitted, shape + ": fitted");
            assertTrue(cut.roomCount < whole.roomCount, shape + ": rooms left out " + cut.roomCount + " < " + whole.roomCount);
            // nothing where the region says no
            for (BlockPos3i p : cut.walls) assertTrue(CUT.test(p), shape + ": wall in the cut at " + p);
            for (BlockPos3i p : cut.floors) assertTrue(CUT.test(p), shape + ": floor in the cut at " + p);
            // closed (-e 0): no floor spot opens to the outside; every floor spot is joined to every other
            assertEquals(0, openToOutside(cut).size(), shape + ": the cut maze leaks");
            assertEquals(cut.floors.size(), reach(cut, cut.floors.get(0)), shape + ": not all joined");
            // control: a way in opens it
            MazeBuilder.Built open = build(shape, "1", CUT, 1);
            assertFalse(openToOutside(open).isEmpty(), shape + ": the way in is missing");
        }
    }

    @Test
    void aCutRoundMazeInLevelsKeepsItsWaysUpOnRoomsLeft() {
        MazeBuilder.Built cut = build("circle", "1", CUT, 3);
        assertNull(cut.refusal);
        assertTrue(cut.waysUp > 0);
        for (BlockPos3i c : cut.climbs) assertTrue(CUT.test(c), "scaffolding in the cut at " + c);
        Set<BlockPos3i> floors = new HashSet<>(cut.floors);
        for (BlockPos3i c : cut.climbs) {
            if (c.getY() == Y) assertTrue(floors.contains(c), "scaffolding stands in a room: " + c);
        }
    }

    @Test
    void aRoundMazeInACylinderAsWideIsPulledInRatherThanCut() {
        // a cylinder selection of radius 25 round the box's middle: the round maze's rim would poke out of it
        Predicate<BlockPos3i> cylinder = p -> {
            double dx = p.getX() + 0.5 - 25.5, dz = p.getZ() + 0.5 - 25.5;
            return dx * dx + dz * dz <= 25 * 25;
        };
        MazeBuilder.Built b = build("circle", "2", cylinder, 1);
        assertNull(b.refusal);
        assertFalse(b.fitted, "pulled in by a block or two: nothing cut");
        for (BlockPos3i p : b.walls) assertTrue(cylinder.test(p), "wall outside the cylinder at " + p);
        assertEquals(2, b.waysIn);
        // control: a pillar in the middle cannot be avoided by pulling in, so rooms are left out
        assertTrue(build("circle", "2", CUT, 1).fitted);
    }

    @Test
    void tooLittleLeftIsRefused() {
        // only a 6 x 6 corner: fewer than two rooms of a round maze
        MazeBuilder.Built tiny = build("circle", "1", p -> p.getX() < 6 && p.getZ() < 6, 1);
        assertEquals("msg.engine.maze_mask", tiny.refusal);
        assertNull(build("circle", "1", p -> true, 1).refusal, "control: a region allowing everything");
    }

    @Test
    void thePathRunsFromTheGoalRoomOutStepByStep() {
        for (String shape : new String[]{"rect", "circle"}) {
            for (int levels : new int[]{1, 3}) {
                Map<Character, String> o = options(shape, "s", levels);
                o.put('g', "gold_block");
                o.put('p', "red_carpet");
                MazeBuilder.Built b = MazeBuilder.build(0, Y, 0, MAX, Y + 3 * levels - 1, MAX, 3, 1, o, null, Double.NaN, Double.NaN, 1);
                String at = shape + " x" + levels;
                assertNull(b.refusal, at);
                assertFalse(b.path.isEmpty(), at + ": no path");
                assertEquals("red_carpet", b.pathBlock);
                // the solution from the goal: a floor spot beside the goal first, then each step one block over (or a
                // level through a scaffolding column), the last beside the outside
                List<BlockPos3i> full = MazePaths.solution(b.floors, b.walls, b.climbs, MazeLevels.of(levels, Y, Y + 3 * levels - 1), b.goal);
                assertEquals(b.goal, full.get(0), at);
                for (int i = 1; i < full.size(); i++) {
                    BlockPos3i p = full.get(i - 1), q = full.get(i);
                    int side = Math.abs(p.getX() - q.getX()) + Math.abs(p.getZ() - q.getZ());
                    assertTrue(side == 1 && p.getY() == q.getY() || side == 0 && p.getY() != q.getY(), at + ": a jump " + p + " -> " + q);
                }
                assertTrue(openToOutside(b).contains(full.get(full.size() - 1)), at + ": does not end at the way in");
                // the shortest: no floor spot beside the outside is nearer the goal
                assertEquals(distanceOut(b, levels), full.size() - 1, at + ": not the shortest way out");
                // the marked blocks: the path less the goal and the scaffolding
                Set<BlockPos3i> climbs = new HashSet<>(b.climbs);
                for (BlockPos3i p : b.path) {
                    assertFalse(climbs.contains(p) || p.equals(b.goal), at);
                }
            }
        }
        // control: with no way in there is no way out
        Map<Character, String> closed = options("rect", "0", 1);
        closed.put('g', "gold_block");
        closed.put('p', "red_carpet");
        MazeBuilder.Built none = MazeBuilder.build(0, Y, 0, MAX, Y + 2, MAX, 3, 1, closed, null, Double.NaN, Double.NaN, 1);
        assertNull(none.refusal);
        assertTrue(none.path.isEmpty(), "closed: no path");
        // control: no -p, no path
        assertTrue(MazeBuilder.build(0, Y, 0, MAX, Y + 2, MAX, 3, 1, options("rect", "s", 1), null, Double.NaN, Double.NaN, 1).path.isEmpty());
    }

    @Test
    void thePathCanRunToTheFirstWayIn() {
        for (String shape : new String[]{"rect", "circle"}) {
            Map<Character, String> o = options(shape, "n,s", 1);
            o.put('g', "gold_block");
            o.put('p', "red_carpet,first");
            MazeBuilder.Built first = MazeBuilder.build(0, Y, 0, MAX, Y + 2, MAX, 3, 1, o, null, Double.NaN, Double.NaN, 1);
            o.put('p', "red_carpet");
            MazeBuilder.Built near = MazeBuilder.build(0, Y, 0, MAX, Y + 2, MAX, 3, 1, o, null, Double.NaN, Double.NaN, 1);
            assertNull(first.refusal, shape);
            assertTrue(first.pathToFirst, shape);
            assertFalse(near.pathToFirst, shape + ": control, the nearest way out");
            assertEquals("red_carpet", first.pathBlock, shape + ": the block name without ,first");
            MazeLevels lv = MazeLevels.of(1, Y, Y + 2);
            List<BlockPos3i> toFirst = MazePaths.solution(first.floors, first.walls, first.climbs, lv, first.goal, first.firstWayIn);
            List<BlockPos3i> toNear = MazePaths.solution(near.floors, near.walls, near.climbs, lv, near.goal);
            assertEquals(first.firstWayIn, toFirst.get(toFirst.size() - 1), shape + ": ends in the first way in");
            assertTrue(toNear.size() <= toFirst.size(), shape + ": the nearest way out is no farther than the first way in");
        }
    }

    @Test
    void noHollowRoomIsLeftBesideTheCut() {
        // with the cut area solid (a pillar the mask keeps), every empty column in the box that is neither wall nor floor
        // must be reachable from the box's edge: a left-out room walled in beside the maze would not be
        for (String ways : new String[]{"0", "1"}) {
            MazeBuilder.Built b = build("circle", ways, CUT, 1);
            Set<Long> wall = new HashSet<>(), floor = new HashSet<>();
            for (BlockPos3i p : b.walls) if (p.getY() == Y) wall.add(PolarMaze.col(p.getX(), p.getZ()));
            for (BlockPos3i p : b.floors) floor.add(PolarMaze.col(p.getX(), p.getZ()));
            Set<Long> seen = new HashSet<>();
            ArrayDeque<int[]> todo = new ArrayDeque<>();
            for (int x = 0; x <= MAX; x++) for (int z = 0; z <= MAX; z++) {
                boolean edge = x == 0 || z == 0 || x == MAX || z == MAX;
                long k = PolarMaze.col(x, z);
                if (edge && empty(x, z, wall, floor) && seen.add(k)) todo.add(new int[]{x, z});
            }
            int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            while (!todo.isEmpty()) {
                int[] q = todo.poll();
                for (int[] sd : sides) {
                    int x = q[0] + sd[0], z = q[1] + sd[1];
                    if (x < 0 || z < 0 || x > MAX || z > MAX || !empty(x, z, wall, floor)) continue;
                    if (seen.add(PolarMaze.col(x, z))) todo.add(new int[]{x, z});
                }
            }
            int hollow = 0;
            for (int x = 0; x <= MAX; x++) for (int z = 0; z <= MAX; z++) {
                if (empty(x, z, wall, floor) && !seen.contains(PolarMaze.col(x, z))) hollow++;
            }
            assertEquals(0, hollow, "-e " + ways + ": empty columns walled in beside the maze");
        }
    }

    /** Neither wall nor floor, and not in the cut (the cut counts as solid). */
    private static boolean empty(int x, int z, Set<Long> wall, Set<Long> floor) {
        long k = PolarMaze.col(x, z);
        return !wall.contains(k) && !floor.contains(k) && CUT.test(BlockPos3i.of(x, Y, z));
    }

    @Test
    void anAlgorithmThatCannotBeUsedHereIsNamed() {
        Map<Character, String> round = options("circle", "1", 1);
        round.put('a', "division");
        MazeBuilder.Built r = MazeBuilder.build(0, Y, 0, MAX, Y + 2, MAX, 3, 1, round, null, Double.NaN, Double.NaN, 1);
        assertEquals("division", r.fellBackFrom);
        assertEquals("dfs", r.algorithm);
        // a selection shape cut out of the box
        Map<Character, String> shaped = options("rect", "1", 1);
        shaped.put('a', "eller");
        MazeBuilder.Built s = MazeBuilder.build(0, Y, 0, MAX, Y + 2, MAX, 3, 1, shaped, CUT, Double.NaN, Double.NaN, 1);
        assertEquals("eller", s.fellBackFrom);
        // controls: division on a plain box, and the backtracker by its other name
        Map<Character, String> box = options("rect", "1", 2);
        box.put('a', "division");
        assertNull(MazeBuilder.build(0, Y, 0, MAX, Y + 5, MAX, 3, 1, box, null, Double.NaN, Double.NaN, 1).fellBackFrom);
        Map<Character, String> named = options("circle", "1", 1);
        named.put('a', "backtracker");
        assertNull(MazeBuilder.build(0, Y, 0, MAX, Y + 2, MAX, 3, 1, named, null, Double.NaN, Double.NaN, 1).fellBackFrom);
    }

    // ------------------------------------------------------------------ helpers

    private static Map<Character, String> options(String shape, String ways, int levels) {
        Map<Character, String> o = new HashMap<>();
        o.put('s', shape);
        o.put('e', ways);
        o.put('l', String.valueOf(levels));
        o.put('r', "7");
        return o;
    }

    private static MazeBuilder.Built build(String shape, String ways, Predicate<BlockPos3i> region, int levels) {
        return MazeBuilder.build(0, Y, 0, MAX, Y + 3 * levels - 1, MAX, 3, 1, options(shape, ways, levels), region,
            Double.NaN, Double.NaN, 1);
    }

    /** Floor spots with a side that is neither floor nor wall: where people step out. */
    private static Set<BlockPos3i> openToOutside(MazeBuilder.Built b) {
        Set<BlockPos3i> floor = new HashSet<>(b.floors), wall = new HashSet<>(b.walls), out = new HashSet<>();
        int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (BlockPos3i p : b.floors) {
            for (int[] s : sides) {
                BlockPos3i n = BlockPos3i.of(p.getX() + s[0], p.getY(), p.getZ() + s[1]);
                if (!floor.contains(n) && !wall.contains(n)) out.add(p);
            }
        }
        return out;
    }

    /** Floor spots reached from {@code start} by side steps on its layer. */
    private static int reach(MazeBuilder.Built b, BlockPos3i start) {
        Set<BlockPos3i> floor = new HashSet<>(b.floors), seen = new HashSet<>();
        ArrayDeque<BlockPos3i> todo = new ArrayDeque<>();
        seen.add(start);
        todo.add(start);
        int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!todo.isEmpty()) {
            BlockPos3i p = todo.poll();
            for (int[] s : sides) {
                BlockPos3i n = BlockPos3i.of(p.getX() + s[0], p.getY(), p.getZ() + s[1]);
                if (floor.contains(n) && seen.add(n)) todo.add(n);
            }
        }
        return seen.size();
    }

    /** Steps from the goal to the nearest floor spot beside the outside, by a plain search of its own. */
    private static int distanceOut(MazeBuilder.Built b, int levels) {
        MazeLevels lv = MazeLevels.of(levels, Y, Y + 3 * levels - 1);
        Set<BlockPos3i> floor = new HashSet<>(b.floors), climb = new HashSet<>(b.climbs), exits = openToOutside(b);
        Map<BlockPos3i, Integer> dist = new HashMap<>();
        ArrayDeque<BlockPos3i> todo = new ArrayDeque<>();
        dist.put(b.goal, 0);
        todo.add(b.goal);
        while (!todo.isEmpty()) {
            BlockPos3i p = todo.poll();
            if (exits.contains(p)) return dist.get(p);
            List<BlockPos3i> next = new ArrayList<>();
            for (int[] s : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) next.add(BlockPos3i.of(p.getX() + s[0], p.getY(), p.getZ() + s[1]));
            for (int l = 0; l + 1 < levels; l++) {
                if (climb.contains(BlockPos3i.of(p.getX(), lv.slab(l), p.getZ()))) {
                    if (p.getY() == lv.floor(l)) next.add(BlockPos3i.of(p.getX(), lv.floor(l + 1), p.getZ()));
                    if (p.getY() == lv.floor(l + 1)) next.add(BlockPos3i.of(p.getX(), lv.floor(l), p.getZ()));
                }
            }
            for (BlockPos3i n : next) {
                if (floor.contains(n) && !dist.containsKey(n)) {
                    dist.put(n, dist.get(p) + 1);
                    todo.add(n);
                }
            }
        }
        return -1;
    }
}
