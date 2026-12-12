package dev.buildpali.core.logic.shape.maze;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.maze.PolarMaze.Shape;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import java.util.function.Predicate;

/**
 * Mazes in levels: one tree through every level, each slab closed but for the holes the passages up go through, and
 * every room on every level reached from the ground-floor way in - by climbing (the same walk without climbing stays
 * on the ground floor, the control).
 */
class MazeLevelsTest {

    private static final int MIN = 0, MAX = 30, Y = 64;

    @Test
    void heightsSplitIntoLevels() {
        MazeLevels l = MazeLevels.of(3, 64, 72);
        assertNotNull(l);
        assertEquals(64, l.floor(0));
        assertEquals(66, l.slab(0));
        assertEquals(67, l.floor(1));
        assertEquals(69, l.slab(1));
        assertEquals(70, l.floor(2));
        assertEquals(72, l.top(2), "the top level walls go to the top");
        assertEquals(65, l.top(0));
        assertNull(MazeLevels.of(3, 64, 71), "8 layers are not 3 levels of 3");
        assertNotNull(MazeLevels.of(1, 64, 64), "one level is any height");
        assertNull(MazeLevels.of(MazeLevels.MAX_LEVELS + 1, 0, 300));
        assertNull(MazeLevels.of(0, 0, 10));
    }

    @Test
    void oneTreeThroughEveryLevel() {
        PolarMaze.Grid plan = PolarMaze.grid(5, Shape.CIRCLE, 4, 4, 1);
        MazeLevels.Graph all = new MazeLevels.Graph(plan, 3);
        for (String algo : MazeAlgorithmKind.anyGraphWords()) {
            Set<Long> open = PolarMaze.carve(all, algo, new Random(5));
            assertEquals(all.size() - 1, open.size(), algo + ": a tree");
            Set<Integer> seen = new HashSet<>(Collections.singletonList(0));
            ArrayDeque<Integer> todo = new ArrayDeque<>(Collections.singletonList(0));
            while (!todo.isEmpty()) {
                int c = todo.poll();
                for (int n : all.neighbours(c)) if (open.contains(PolarMaze.key(c, n)) && seen.add(n)) todo.add(n);
            }
            assertEquals(all.size(), seen.size(), algo + ": every cell on every level joined");
            assertFalse(all.upFrom(open, 0).isEmpty(), algo + ": a way up from the ground floor");
            assertFalse(all.upFrom(open, 1).isEmpty(), algo + ": a way up from the middle floor");
            assertTrue(all.upFrom(open, 2).isEmpty(), "nothing above the top");
        }
        // the same cell on the next level is a neighbour; on the level after that it is not
        assertTrue(all.neighbours(3).contains(3 + plan.size()));
        assertFalse(all.neighbours(3).contains(3 + 2 * plan.size()));
    }

    @Test
    void boxAndShapeMazesClimbToEveryRoom() {
        for (String algo : MazeAlgorithmKind.anyGraphWords()) {
            MazeLevels lv = MazeLevels.of(3, Y, Y + 8);
            RegionMaze.Result m = RegionMaze.generate(MIN, Y, MIN, MAX, Y + 8, MAX, p -> true, 3, 1, algo,
                MazeEntrances.parse("n"), lv, new Random(9));
            assertNotNull(m, algo);
            Walk walk = new Walk(m.blocks().getWallPositions(), m.climbs(), lv);
            Set<String> reached = walk.from(m.doors().get(0), true);
            Set<String> flat = walk.from(m.doors().get(0), false);
            // the door's cell: the room nearest the door
            BlockPos3i door = m.doors().get(0);
            int doorCell = 0;
            for (int c = 1; c < m.roomMiddles().size(); c++) {
                if (dist(m.roomMiddles().get(c), door) < dist(m.roomMiddles().get(doorCell), door)) doorCell = c;
            }
            Set<Integer> groundOnly = groundJoined(m.graph(), m.passages(), m.cells().size(), doorCell);
            for (int l = 0; l < 3; l++) {
                for (int c = 0; c < m.roomMiddles().size(); c++) {
                    BlockPos3i r = m.roomMiddles().get(c);
                    String at = r.getX() + "," + l + "," + r.getZ();
                    assertTrue(reached.contains(at), algo + ": room " + at + " reached by climbing");
                    // control: without climbing, exactly the ground rooms the tree joins on the ground floor
                    assertEquals(l == 0 && groundOnly.contains(c), flat.contains(at), algo + ": without climbing (" + at + ")");
                }
            }
            walk.assertSlabsClosedButHoles(m.blocks().getFloorPositions(), algo);
            // a hole per passage up, nothing else
            int ups = 0;
            for (int l = 0; l < 2; l++) ups += ((MazeLevels.Graph) m.graph()).upFrom(m.passages(), l).size();
            assertEquals(ups, walk.holes(), algo + ": one hole per passage up");
        }
    }

    @Test
    void roundMazesClimbToo() {
        MazeLevels lv = MazeLevels.of(2, Y, Y + 5);
        PolarMaze.Result m = PolarMaze.generate(MIN, Y, MIN, MAX, Y + 5, MAX, Shape.CIRCLE, 3, 1, "dfs",
            Double.NaN, Double.NaN, MazeEntrances.parse("s"), lv, new Random(4));
        Walk walk = new Walk(m.blocks().getWallPositions(), m.climbs(), lv);
        Set<String> reached = walk.from(m.doors().get(0), true);
        Set<String> flat = walk.from(m.doors().get(0), false);
        Set<Integer> groundOnly = groundJoined(m.graph(), m.passages(), m.grid().size(), m.entrance());
        PolarDrawing d = new PolarDrawing(m.grid(), Collections.<Long>emptySet(), m.layout(), 3, 1,
            Collections.<Integer, Double>emptyMap(), false);
        for (int l = 0; l < 2; l++) {
            for (int c = 0; c < m.grid().size(); c++) {
                double[] p = d.middle(c);
                String at = (int) Math.floor(p[0]) + "," + l + "," + (int) Math.floor(p[1]);
                assertTrue(reached.contains(at), "cell " + c + " level " + l + " reached");
                assertEquals(l == 0 && groundOnly.contains(c), flat.contains(at), "without climbing: cell " + c + " level " + l);
            }
        }
        walk.assertSlabsClosedButHoles(m.blocks().getFloorPositions(), "circle");
    }

    @Test
    void aSlabSpotTheSelectionLeavesOutDropsItsCell() {
        // everything allowed but the slab between the two levels at (15, 15): a hole there would drop people through,
        // so no cell may cover that column
        MazeLevels lv = MazeLevels.of(2, Y, Y + 5);
        Predicate<BlockPos3i> region = p -> !(p.getX() == 15 && p.getZ() == 15 && p.getY() == lv.slab(0));
        RegionMaze.Result m = RegionMaze.generate(MIN, Y, MIN, MAX, Y + 5, MAX, region, 3, 1, "dfs",
            MazeEntrances.count(1), lv, new Random(3));
        for (BlockPos3i p : m.blocks().getWallPositions()) assertFalse(p.getX() == 15 && p.getZ() == 15, "a wall at " + p);
        for (BlockPos3i p : m.blocks().getFloorPositions()) assertFalse(p.getX() == 15 && p.getZ() == 15, "a floor at " + p);
        Walk walk = new Walk(m.blocks().getWallPositions(), m.climbs(), lv);
        walk.assertSlabsClosedButHoles(m.blocks().getFloorPositions(), "with a gap");
        // control: allowed there, the column is part of the maze
        RegionMaze.Result whole = RegionMaze.generate(MIN, Y, MIN, MAX, Y + 5, MAX, p -> true, 3, 1, "dfs",
            MazeEntrances.count(1), lv, new Random(3));
        boolean used = false;
        for (BlockPos3i p : whole.blocks().getWallPositions()) used |= p.getX() == 15 && p.getZ() == 15;
        for (BlockPos3i p : whole.blocks().getFloorPositions()) used |= p.getX() == 15 && p.getZ() == 15;
        assertTrue(used);
    }

    @Test
    void oneLevelIsTheSameAsBefore() {
        RegionMaze.Result m = RegionMaze.generate(MIN, Y, MIN, MAX, Y + 2, MAX, p -> true, 3, 1, "dfs",
            MazeEntrances.count(1), new Random(2));
        assertTrue(m.climbs().isEmpty());
        for (BlockPos3i w : m.blocks().getWallPositions()) assertTrue(w.getY() >= Y && w.getY() <= Y + 2);
    }

    private static double dist(BlockPos3i a, BlockPos3i b) {
        return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
    }

    /** The plan cells joined to {@code from} by passages on the ground floor alone. */
    private static Set<Integer> groundJoined(MazeGraph g, Set<Long> open, int n, int from) {
        Set<Integer> seen = new HashSet<>(Collections.singletonList(from));
        ArrayDeque<Integer> todo = new ArrayDeque<>(Collections.singletonList(from));
        while (!todo.isEmpty()) {
            int c = todo.poll();
            for (int m : g.neighbours(c)) if (m < n && open.contains(PolarMaze.key(c, m)) && seen.add(m)) todo.add(m);
        }
        return seen;
    }

    /** Walking on the blocks: a level wherever there is floor under you and two free blocks, up and down by climbing. */
    private static final class Walk {
        final Set<String> wall = new HashSet<>(), climb = new HashSet<>();
        final MazeLevels lv;

        Walk(List<BlockPos3i> walls, List<BlockPos3i> climbs, MazeLevels lv) {
            for (BlockPos3i p : walls) wall.add(p.getX() + "," + p.getY() + "," + p.getZ());
            for (BlockPos3i p : climbs) climb.add(p.getX() + "," + p.getY() + "," + p.getZ());
            this.lv = lv;
        }

        boolean solid(int x, int y, int z) { return wall.contains(x + "," + y + "," + z); }

        /** Whether someone stands on level l at (x, z): floor under (the ground, a slab or scaffolding) and room above. */
        boolean stand(int x, int l, int z) {
            if (x < MIN || z < MIN || x > MAX || z > MAX) return false;
            int y = lv.floor(l);
            if (solid(x, y, z) || solid(x, y + 1, z)) return false;
            return l == 0 || solid(x, lv.slab(l - 1), z) || climb.contains(x + "," + lv.slab(l - 1) + "," + z);
        }

        Set<String> from(BlockPos3i start, boolean climbing) {
            Set<String> seen = new HashSet<>();
            ArrayDeque<int[]> todo = new ArrayDeque<>();
            seen.add(start.getX() + ",0," + start.getZ());
            todo.add(new int[]{start.getX(), 0, start.getZ()});
            int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            while (!todo.isEmpty()) {
                int[] p = todo.poll();
                for (int[] s : steps) visit(p[0] + s[0], p[1], p[2] + s[1], seen, todo);
                if (!climbing) continue;
                // up or down a scaffolding column through the hole in the slab
                if (p[1] + 1 < lv.count() && climb.contains(p[0] + "," + lv.slab(p[1]) + "," + p[2])) visit(p[0], p[1] + 1, p[2], seen, todo);
                if (p[1] > 0 && climb.contains(p[0] + "," + lv.slab(p[1] - 1) + "," + p[2])) visit(p[0], p[1] - 1, p[2], seen, todo);
            }
            return seen;
        }

        private void visit(int x, int l, int z, Set<String> seen, ArrayDeque<int[]> todo) {
            if (stand(x, l, z) && seen.add(x + "," + l + "," + z)) todo.add(new int[]{x, l, z});
        }

        int holes() {
            int n = 0;
            for (int l = 0; l + 1 < lv.count(); l++) {
                for (String c : climb) if (c.split(",")[1].equals(String.valueOf(lv.slab(l)))) n++;
            }
            return n;
        }

        /** Every column of the maze is slab over each level but the top, except the holes (which hold scaffolding). */
        void assertSlabsClosedButHoles(List<BlockPos3i> floors, String what) {
            Set<String> columns = new HashSet<>();
            for (BlockPos3i p : floors) columns.add(p.getX() + "," + p.getZ());
            for (String w : wall) {
                String[] t = w.split(",");
                columns.add(t[0] + "," + t[2]);
            }
            for (int l = 0; l + 1 < lv.count(); l++) {
                for (String c : columns) {
                    String[] t = c.split(",");
                    String at = t[0] + "," + lv.slab(l) + "," + t[1];
                    assertTrue(wall.contains(at) ^ climb.contains(at), what + ": slab over level " + l + " at " + c
                        + " is " + (wall.contains(at) ? "wall" : "") + (climb.contains(at) ? "scaffolding" : "") + "(want exactly one)");
                    if (climb.contains(at)) {
                        for (int y = lv.floor(l); y <= lv.slab(l); y++) {
                            assertTrue(climb.contains(t[0] + "," + y + "," + t[1]), what + ": the scaffolding reaches the floor below at " + c);
                        }
                    }
                }
            }
        }
    }

    @Test
    void eachLayerBelongsToItsLevel() {
        MazeLevels lv = MazeLevels.of(3, 64, 72);
        for (int l = 0; l < 3; l++) {
            assertEquals(l, lv.levelOf(lv.floor(l)), "floor of " + l);
            assertEquals(l, lv.levelOf(lv.top(l)), "top wall layer of " + l);
            if (l < 2) assertEquals(l, lv.levelOf(lv.slab(l)), "the slab over " + l + " is its");
        }
        // control: the next level starts right over the slab
        assertEquals(1, lv.levelOf(lv.slab(0) + 1));
    }
}
