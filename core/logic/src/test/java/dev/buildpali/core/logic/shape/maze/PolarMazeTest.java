package dev.buildpali.core.logic.shape.maze;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.maze.PolarMaze.Column;
import dev.buildpali.core.logic.shape.maze.PolarMaze.Drawing;
import dev.buildpali.core.logic.shape.maze.PolarMaze.Grid;
import dev.buildpali.core.logic.shape.maze.PolarMaze.Shape;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Arrays;
import java.util.Collections;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Round, half and quarter mazes: the carved graph is a spanning tree, and the blocks drawn from it connect exactly the
 * cells the tree connects - checked by walking the drawn columns, with walls closed (no passage may leak) and with one
 * passage cut (the cells behind it must fall out of reach) as controls.
 */
class PolarMazeTest {

    private static final int[][] SIZES = {{2, 1}, {2, 2}, {3, 1}, {3, 2}, {5, 1}, {2, 3}};
    /** 41 x 36: the round one's centre falls on a block centre across x and on a block corner across z. */
    private static final int MIN = 0, MAX_X = 40, MAX_Z = 35;
    /** Aim points: none and three corners, so halves and quarters are drawn facing several ways. */
    private static final double[][] TOWARD = {{Double.NaN, Double.NaN}, {40, 35}, {40, 0}, {0, 35}};

    @Test
    void carvedGraphIsASpanningTree() {
        for (Shape shape : Shape.values()) {
            for (String algo : PolarMaze.ALGORITHMS) {
                for (int seed = 1; seed <= 3; seed++) {
                    Grid g = PolarMaze.grid(7, shape, PolarMaze.core(shape, 4, 1), 4, 1);
                    Set<Long> open = PolarMaze.carve(g, algo, new Random(seed));
                    assertEquals(g.size() - 1, open.size(), shape + " " + algo + ": a tree has cells-1 passages");
                    assertEquals(g.size(), reachableCells(g, open, 0, -1).size(), shape + " " + algo + ": every cell joined");
                    Set<Long> walls = new HashSet<>(g.edges());
                    assertTrue(walls.containsAll(open), shape + " " + algo + ": passages only between neighbours");
                }
            }
        }
    }

    @Test
    void ringsSplitSoEveryCellHasOneInwardNeighbour() {
        Grid g = PolarMaze.grid(8, Shape.CIRCLE, 4, 4, 1);
        assertEquals(1, g.count(0));
        assertEquals(6, g.count(1), "the first ring's inner edge is 2pi cells long");
        for (int r = 1; r < g.rings(); r++) {
            assertEquals(0, g.count(r) % g.count(r - 1), "ring " + r + " is a multiple of the one inside");
            // the cells stay at least one cell long on their inner edge
            assertTrue(2 * Math.PI * (4 + (r - 1) * 4.0) / g.count(r) >= 4 - 1e-9, "ring " + r + " cells too narrow");
        }
        for (int c = 1; c < g.size(); c++) {
            int p = g.parent(c);
            assertEquals(g.ring(c) - 1, g.ring(p));
            assertTrue(g.neighbours(p).contains(c), "parent lists its child");
        }
        // wrap only on a full turn
        Grid q = PolarMaze.grid(6, Shape.QUARTER, PolarMaze.core(Shape.QUARTER, 4, 1), 4, 1);
        int last = q.id(q.rings() - 1, q.count(q.rings() - 1) - 1);
        assertFalse(q.neighbours(last).contains(q.id(q.rings() - 1, 0)), "a quarter's ends do not meet");
        int lastC = g.id(3, g.count(3) - 1);
        assertTrue(g.neighbours(lastC).contains(g.id(3, 0)), "a round ring closes on itself");
    }

    @Test
    void drawnBlocksConnectExactlyTheTree() {
        for (Shape shape : Shape.values()) {
            for (int[] size : SIZES) {
                for (String algo : PolarMaze.ALGORITHMS) for (int seed = 0; seed < TOWARD.length; seed++) {
                    PolarMaze.Result m = PolarMaze.generate(MIN, 64, MIN, MAX_X, 66, MAX_Z, shape, size[0], size[1], algo,
                        TOWARD[seed][0], TOWARD[seed][1], new Random(size[0] * 31 + size[1] + 1000L * seed));
                    String what = shape + " room " + size[0] + " wall " + size[1] + " " + algo + " aim " + seed;
                    assertNotNull(m, what);
                    assertTrue(m.grid().rings() >= 2, what);
                    assertNotNull(m.entranceAt(), what + ": the outer wall has a way in");
                    Drawing draw = new Drawing(m.grid(), m.passages(), m.layout(), size[0], size[1], new HashSet<>(m.entrances()), false);

                    // every cell reached from the entrance
                    assertEquals(allCells(m.grid()), cellsReached(draw, m.entranceAt()), what);

                    // cut one passage: exactly the cells the cut tree still joins to the entrance stay in reach
                    long cut = m.passages().iterator().next();
                    Set<Long> less = new HashSet<>(m.passages());
                    less.remove(cut);
                    Drawing cutDraw = new Drawing(m.grid(), less, m.layout(), size[0], size[1], new HashSet<>(m.entrances()), false);
                    Set<Integer> expected = reachableCells(m.grid(), less, m.entrance(), -1);
                    assertTrue(expected.size() < m.grid().size(), what + ": the cut splits the tree");
                    assertEquals(expected, cellsReached(cutDraw, m.entranceAt()), what + ": cut passage " + cut);
                }
            }
        }
    }

    @Test
    void closedWallsLeakNowhere() {
        // control: no passages, no entrance - every cell's room is its own island
        for (Shape shape : Shape.values()) {
            for (int[] size : SIZES) for (double[] aim : TOWARD) {
                PolarMaze.Result m = PolarMaze.generate(MIN, 64, MIN, MAX_X, 64, MAX_Z, shape, size[0], size[1], "dfs",
                    aim[0], aim[1], new Random(7));
                Drawing shut = new Drawing(m.grid(), Collections.<Long>emptySet(), m.layout(), size[0], size[1], Collections.<Integer>emptySet(), false);
                Set<Long> seen = new HashSet<>();
                for (int c = 0; c < m.grid().size(); c++) {
                    int[] at = column(shut, c);
                    String what = shape + " room " + size[0] + " wall " + size[1] + " cell " + c;
                    assertEquals(Column.OPEN, shut.at(at[0] + 0.5, at[1] + 0.5), what + ": room has space");
                    Set<Long> island = PolarMaze.reach(shut, MIN, MIN, MAX_X, MAX_Z, at[0], at[1]);
                    for (long k : island) assertTrue(seen.add(k), what + " shares its room with another cell");
                }
            }
        }
    }

    @Test
    void halfAndQuarterFaceTheAimedSide() {
        // quarter aimed at the south-east corner: apex there, the far north-west corner outside
        PolarMaze.Result se = PolarMaze.generate(0, 64, 0, 30, 64, 30, Shape.QUARTER, 3, 1, "dfs", 30, 30, new Random(1));
        assertEquals(31, se.layout().ox());
        assertEquals(31, se.layout().oz());
        assertTrue(hasWall(se, 30, 30), "the apex corner is wall");
        assertFalse(hasAny(se, 0, 0), "the opposite corner is outside the quarter");
        // not aimed: north-west apex
        PolarMaze.Result nw = PolarMaze.generate(0, 64, 0, 30, 64, 30, Shape.QUARTER, 3, 1, "dfs", Double.NaN, Double.NaN, new Random(1));
        assertTrue(hasWall(nw, 0, 0));
        assertFalse(hasAny(nw, 30, 30));
        // half aimed east: flat side x = 31, nothing at the west edge's middle
        PolarMaze.Result east = PolarMaze.generate(0, 64, 0, 40, 64, 20, Shape.HALF, 3, 1, "dfs", 40, 10, new Random(1));
        assertEquals(41, east.layout().ox());
        assertFalse(hasAny(east, 0, 10));
        assertTrue(hasWall(east, 40, 10), "the flat side is wall");
        // a round one leaves the box corners alone
        PolarMaze.Result round = PolarMaze.generate(0, 64, 0, 30, 64, 30, Shape.CIRCLE, 3, 1, "dfs", Double.NaN, Double.NaN, new Random(1));
        assertFalse(hasAny(round, 0, 0));
        assertTrue(hasAny(round, 15, 15));
    }

    @Test
    void oneBlockCorridorsAreWidened() {
        PolarMaze.Result m = PolarMaze.generate(0, 0, 0, 40, 0, 36, Shape.CIRCLE, 1, 1, "dfs", Double.NaN, Double.NaN, new Random(2));
        assertEquals(PolarMaze.MIN_ROOM, m.blocks().getActualRoomWidth());
        Drawing draw = new Drawing(m.grid(), m.passages(), m.layout(), PolarMaze.MIN_ROOM, 1, new HashSet<>(m.entrances()), false);
        assertEquals(allCells(m.grid()), cellsReached(draw, m.entranceAt()));
    }

    @Test
    void wallsSpanTheBoxHeight() {
        PolarMaze.Result m = PolarMaze.generate(0, 10, 0, 20, 13, 20, Shape.CIRCLE, 2, 1, "prim", Double.NaN, Double.NaN, new Random(3));
        Set<Integer> ys = new HashSet<>();
        for (BlockPos3i p : m.blocks().getWallPositions()) ys.add(p.getY());
        assertEquals(new HashSet<>(Arrays.asList(10, 11, 12, 13)), ys);
    }

    @Test
    void namesAndRefusals() {
        assertEquals(Shape.CIRCLE, Shape.parse("Circle"));
        assertEquals(Shape.CIRCLE, Shape.parse("round"));
        assertEquals(Shape.HALF, Shape.parse("semicircle"));
        assertEquals(Shape.QUARTER, Shape.parse("quarter"));
        assertNull(Shape.parse("rect"), "the box maze is not a ring maze");
        assertNull(Shape.parse("triangle"));
        assertEquals("kruskal", PolarMaze.algorithmFor("kruskal"));
        assertEquals("dfs", PolarMaze.algorithmFor("backtracker"));
        assertEquals("dfs", PolarMaze.algorithmFor("div"), "row-only algorithms fall back");
        assertEquals("dfs", PolarMaze.algorithmFor("eller"));
        assertNull(PolarMaze.generate(0, 0, 0, 6, 0, 6, Shape.CIRCLE, 3, 1, "dfs", Double.NaN, Double.NaN, new Random(1)),
            "a box too small for two rings");
        assertNotNull(PolarMaze.generate(0, 0, 0, 20, 0, 20, Shape.CIRCLE, 3, 1, "dfs", Double.NaN, Double.NaN, new Random(1)));
    }

    @Test
    void everyPassageIsADoorwayOnItsOwn() {
        // with only one passage open, its two rooms join (and the closed-walls control shows nothing else does)
        for (Shape shape : Shape.values()) for (int[] size : SIZES) for (int seed = 0; seed < TOWARD.length; seed++) {
            PolarMaze.Result m = PolarMaze.generate(MIN, 64, MIN, MAX_X, 64, MAX_Z, shape, size[0], size[1], "kruskal",
                TOWARD[seed][0], TOWARD[seed][1], new Random(64 + seed));
            for (long e : m.passages()) {
                int a = (int) (e >>> 32), b = (int) e;
                Drawing one = new Drawing(m.grid(), Collections.singleton(e), m.layout(), size[0], size[1], Collections.<Integer>emptySet(), false);
                int[] pa = column(one, a), pb = column(one, b);
                assertTrue(PolarMaze.reach(one, MIN, MIN, MAX_X, MAX_Z, pa[0], pa[1]).contains(PolarMaze.col(pb[0], pb[1])),
                    shape + " room " + size[0] + " wall " + size[1] + " aim " + seed + ": passage " + a + "-" + b + " (rings "
                        + m.grid().ring(a) + "/" + m.grid().ring(b) + ") has no doorway");
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    private static Set<Integer> allCells(Grid g) {
        Set<Integer> all = new HashSet<>();
        for (int c = 0; c < g.size(); c++) all.add(c);
        return all;
    }

    /** Cells joined to {@code from} through {@code open} passages. */
    private static Set<Integer> reachableCells(Grid g, Set<Long> open, int from, int unused) {
        Set<Integer> seen = new HashSet<>(Collections.singletonList(from));
        ArrayDeque<Integer> todo = new ArrayDeque<>(Collections.singletonList(from));
        while (!todo.isEmpty()) {
            int c = todo.poll();
            for (int n : g.neighbours(c)) {
                if (open.contains(PolarMaze.key(c, n)) && seen.add(n)) todo.add(n);
            }
        }
        return seen;
    }

    /** The cells whose rooms the columns reachable from the entrance cover. */
    private static Set<Integer> cellsReached(Drawing draw, BlockPos3i entrance) {
        Set<Long> reach = PolarMaze.reach(draw, MIN, MIN, MAX_X, MAX_Z, entrance.getX(), entrance.getZ());
        Set<Integer> cells = new HashSet<>();
        for (int c = 0; c < draw.g.size(); c++) {
            int[] at = column(draw, c);
            if (reach.contains(PolarMaze.col(at[0], at[1]))) cells.add(c);
        }
        return cells;
    }

    private static int[] column(Drawing draw, int cell) {
        double[] p = draw.middle(cell);
        return new int[]{(int) Math.floor(p[0]), (int) Math.floor(p[1])};
    }

    private static boolean hasWall(PolarMaze.Result m, int x, int z) {
        for (BlockPos3i p : m.blocks().getWallPositions()) if (p.getX() == x && p.getZ() == z) return true;
        return false;
    }

    private static boolean hasAny(PolarMaze.Result m, int x, int z) {
        if (hasWall(m, x, z)) return true;
        for (BlockPos3i p : m.blocks().getFloorPositions()) if (p.getX() == x && p.getZ() == z) return true;
        return false;
    }
}
