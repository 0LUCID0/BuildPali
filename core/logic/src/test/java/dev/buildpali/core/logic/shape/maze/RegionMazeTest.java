package dev.buildpali.core.logic.shape.maze;

import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Arrays;

/**
 * Mazes cut to the selection's shape: every block inside the shape, the kept cells joined by exactly one way, the
 * curved or slanted edge closed except at the ways in - with a closed maze as the control that nothing leaks in along
 * the edge.
 */
class RegionMazeTest {

    private static final int MIN = 0, MAX = 40, Y = 64;

    /** A cylinder round the box's middle. */
    private static final Predicate<BlockPos3i> DISC = p -> sq(p.getX() + 0.5 - 20.5) + sq(p.getZ() + 0.5 - 20.5) <= sq(19.5);
    /** A triangle: the north edge, narrowing to a point at the south. */
    private static final Predicate<BlockPos3i> TRIANGLE = p -> Math.abs(p.getX() + 0.5 - 20.5) <= (40.5 - (p.getZ() + 0.5)) / 2;
    /** Two discs joined by a bridge 2 wide: too narrow for a cell, so two groups. */
    private static final Predicate<BlockPos3i> DUMBBELL = p -> sq(p.getX() + 0.5 - 10) + sq(p.getZ() + 0.5 - 20) <= sq(10)
        || sq(p.getX() + 0.5 - 33) + sq(p.getZ() + 0.5 - 20) <= sq(7)
        || (p.getX() >= 10 && p.getX() <= 33 && p.getZ() >= 19 && p.getZ() <= 20);

    private static double sq(double v) { return v * v; }

    @Test
    void everyBlockIsInsideTheShapeAndCellsJoinByOneWay() {
        Object[][] shapes = {{"disc", DISC}, {"triangle", TRIANGLE}};
        for (Object[] s : shapes) {
            @SuppressWarnings("unchecked") Predicate<BlockPos3i> shape = (Predicate<BlockPos3i>) s[1];
            for (String algo : MazeAlgorithmKind.anyGraphWords()) {
                for (int[] size : new int[][]{{2, 1}, {3, 1}, {3, 2}}) {
                    String what = s[0] + " " + algo + " room " + size[0] + " wall " + size[1];
                    RegionMaze.Result m = gen(shape, size[0], size[1], algo, MazeEntrances.count(1), 7);
                    assertNotNull(m, what);
                    for (BlockPos3i p : m.blocks().getWallPositions()) assertTrue(shape.test(p), what + ": wall outside the shape at " + p);
                    for (BlockPos3i p : m.blocks().getFloorPositions()) assertTrue(shape.test(p), what + ": floor outside the shape at " + p);
                    assertEquals(m.cells().size() - 1, m.passages().size(), what + ": a tree");
                    assertEquals(m.cells().size(), joined(m.cells(), m.passages()), what + ": every cell joined");
                    // from the one way in, every room
                    Walk walk = new Walk(m);
                    assertEquals(m.cells().size(), walk.roomsFrom(m.doors().get(0)), what + ": every room from the way in");
                }
            }
        }
    }

    @Test
    void aClosedShapeLetsNothingInAlongItsEdge() {
        for (Predicate<BlockPos3i> shape : Arrays.asList(DISC, TRIANGLE)) {
            RegionMaze.Result m = gen(shape, 3, 1, "dfs", MazeEntrances.count(0), 3);
            assertTrue(m.doors().isEmpty());
            assertEquals(0, new Walk(m).roomsFromOutside(), "no room reached from outside the maze");
            // control: the same maze with one way in is entered
            RegionMaze.Result open = gen(shape, 3, 1, "dfs", MazeEntrances.count(1), 3);
            assertEquals(open.cells().size(), new Walk(open).roomsFromOutside());
        }
    }

    @Test
    void theShapeIsFollowedNotTheBox() {
        RegionMaze.Result disc = gen(DISC, 3, 1, "dfs", MazeEntrances.count(1), 5);
        Set<Long> used = new HashSet<>();
        for (BlockPos3i p : disc.blocks().getWallPositions()) used.add(PolarMaze.col(p.getX(), p.getZ()));
        for (BlockPos3i p : disc.blocks().getFloorPositions()) used.add(PolarMaze.col(p.getX(), p.getZ()));
        assertFalse(used.contains(PolarMaze.col(0, 0)), "the box corner outside the disc is left alone");
        assertFalse(used.contains(PolarMaze.col(40, 40)));
        // the disc's middle and its far reaches are maze
        assertTrue(used.contains(PolarMaze.col(20, 20)));
        assertTrue(used.contains(PolarMaze.col(20, 4)) || used.contains(PolarMaze.col(20, 5)), "near the north edge of the disc");
        // a plain box selection is not cut: fillsBox tells the command to keep the box maze
        assertTrue(RegionMaze.fillsBox(p -> true, MIN, Y, MIN, MAX, Y + 2, MAX));
        assertFalse(RegionMaze.fillsBox(DISC, MIN, Y, MIN, MAX, Y + 2, MAX));
        assertTrue(RegionMaze.fillsBox(null, MIN, Y, MIN, MAX, Y + 2, MAX), "no region: the box itself");
    }

    @Test
    void aShapeInTwoPartsKeepsTheBiggerOne() {
        RegionMaze.Result m = gen(DUMBBELL, 3, 1, "dfs", MazeEntrances.count(1), 9);
        assertTrue(m.dropped() > 0, "the small disc's cells are left out");
        for (BlockPos3i p : m.blocks().getWallPositions()) assertTrue(p.getX() < 22, "only the big disc is maze: " + p);
        assertEquals(m.cells().size(), new Walk(m).roomsFrom(m.doors().get(0)));
    }

    @Test
    void waysInOpenWhereAsked() {
        RegionMaze.Result north = gen(DISC, 3, 1, "dfs", MazeEntrances.parse("n"), 4);
        assertTrue(north.doors().get(0).getZ() < 8, "n opens the north edge: " + north.doors().get(0));
        RegionMaze.Result east = gen(DISC, 3, 1, "dfs", MazeEntrances.parse("e"), 4);
        assertTrue(east.doors().get(0).getX() > 33, "e opens the east edge: " + east.doors().get(0));
        // a block just outside the west edge: the door is the nearest edge spot to it
        RegionMaze.Result west = gen(DISC, 3, 1, "dfs", MazeEntrances.parse("-3/20"), 4);
        BlockPos3i d = west.doors().get(0);
        assertTrue(d.getX() < 8 && Math.abs(d.getZ() - 20) <= 4, "near 0/20: " + d);
        // four ways in, on four sides, each reaching every room
        RegionMaze.Result four = gen(DISC, 3, 1, "dfs", MazeEntrances.count(4), 4);
        assertEquals(4, four.doors().size());
        Walk walk = new Walk(four);
        for (BlockPos3i door : four.doors()) assertEquals(four.cells().size(), walk.roomsFrom(door));
        assertThrows(IllegalArgumentException.class, () -> gen(DISC, 3, 1, "dfs", MazeEntrances.parse("in"), 1));
    }

    @Test
    void tooSmallGivesNothing() {
        assertNull(gen(p -> sq(p.getX() + 0.5 - 20.5) + sq(p.getZ() + 0.5 - 20.5) <= sq(3), 3, 1, "dfs", MazeEntrances.count(1), 1));
    }

    // ------------------------------------------------------------------ helpers

    private static RegionMaze.Result gen(Predicate<BlockPos3i> shape, int room, int wall, String algo, MazeEntrances ways, long seed) {
        return RegionMaze.generate(MIN, Y, MIN, MAX, Y + 2, MAX, shape, room, wall, algo, ways, new Random(seed));
    }

    private static int joined(MazeGraph g, Set<Long> open) {
        Set<Integer> seen = new HashSet<>(Collections.singletonList(0));
        ArrayDeque<Integer> todo = new ArrayDeque<>(Collections.singletonList(0));
        while (!todo.isEmpty()) {
            int c = todo.poll();
            for (int n : g.neighbours(c)) if (open.contains(PolarMaze.key(c, n)) && seen.add(n)) todo.add(n);
        }
        return seen.size();
    }

    /** Side steps on the floor layer through anything but the maze's walls, inside the test box. */
    private static final class Walk {
        final Set<Long> wall = new HashSet<>();
        final RegionMaze.Result m;

        Walk(RegionMaze.Result m) {
            this.m = m;
            for (BlockPos3i p : m.blocks().getWallPositions()) wall.add(PolarMaze.col(p.getX(), p.getZ()));
        }

        int roomsFrom(BlockPos3i start) {
            return rooms(flood(Collections.singletonList(new int[]{start.getX(), start.getZ()})));
        }

        /** Rooms reached from the box's edge (all of it lies outside every shape here). */
        int roomsFromOutside() {
            List<int[]> starts = new ArrayList<>();
            for (int i = MIN; i <= MAX; i++) {
                starts.add(new int[]{i, MIN});
                starts.add(new int[]{i, MAX});
                starts.add(new int[]{MIN, i});
                starts.add(new int[]{MAX, i});
            }
            return rooms(flood(starts));
        }

        private Set<Long> flood(List<int[]> starts) {
            Set<Long> seen = new HashSet<>();
            ArrayDeque<int[]> todo = new ArrayDeque<>();
            for (int[] s : starts) if (!wall.contains(PolarMaze.col(s[0], s[1])) && seen.add(PolarMaze.col(s[0], s[1]))) todo.add(s);
            int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            while (!todo.isEmpty()) {
                int[] p = todo.poll();
                for (int[] st : steps) {
                    int x = p[0] + st[0], z = p[1] + st[1];
                    if (x < MIN || z < MIN || x > MAX || z > MAX || wall.contains(PolarMaze.col(x, z))) continue;
                    if (seen.add(PolarMaze.col(x, z))) todo.add(new int[]{x, z});
                }
            }
            return seen;
        }

        private int rooms(Set<Long> cols) {
            int n = 0;
            for (BlockPos3i r : m.roomMiddles()) if (cols.contains(PolarMaze.col(r.getX(), r.getZ()))) n++;
            return n;
        }
    }
}
