package dev.buildpali.core.logic.shape.maze;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.maze.PolarMaze.Column;
import dev.buildpali.core.logic.shape.maze.PolarMaze.Drawing;
import dev.buildpali.core.logic.shape.maze.PolarMaze.Shape;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Ways in ({@code -e}): read from text, placed where asked on round, half, quarter and box mazes, and each one a real
 * way to every room - with a closed maze ({@code -e 0}) as the control that nothing gets in otherwise.
 */
class MazeEntrancesTest {

    private static final int MIN = 0, MAX_X = 40, MAX_Z = 35;

    // ------------------------------------------------------------------ reading

    @Test
    void readsCountsPlacesAndRefusesTheRest() {
        assertTrue(MazeEntrances.parse(null).isRandom());
        assertTrue(MazeEntrances.parse(" ").isRandom());
        assertEquals(3, MazeEntrances.parse("3").count());
        assertEquals(0, MazeEntrances.parse("0").count());
        MazeEntrances places = MazeEntrances.parse("n,SE,45d,in");
        assertEquals(-1, places.count());
        assertEquals(Arrays.asList(0.0, 135.0, 45.0), places.bearings());
        assertTrue(places.inner());
        assertEquals(Collections.singletonList(270.0), MazeEntrances.parse("-90d").bearings(), "bearings wrap round");
        IllegalArgumentException bad = assertThrows(IllegalArgumentException.class, () -> MazeEntrances.parse("n,up"));
        assertEquals("up", bad.getMessage(), "the refusal names the item");
        assertThrows(IllegalArgumentException.class, () -> MazeEntrances.parse("99"));
        assertThrows(IllegalArgumentException.class, () -> MazeEntrances.parse("2,n"), "a count is given alone");
    }

    // ------------------------------------------------------------------ ring mazes

    @Test
    void aCountGivesThatManyWaysEachReachingEveryRoom() {
        for (Shape shape : Shape.values()) {
            for (int n = 1; n <= 5; n++) {
                PolarMaze.Result m = ring(shape, MazeEntrances.count(n), 11L * n);
                String what = shape + " -e " + n;
                // one way in per outer cell at most: a count past that opens every outer cell
                int outer = m.grid().count(m.grid().rings() - 1);
                assertEquals(Math.min(n, outer), m.entrances().size(), what);
                assertEquals(m.entrances().size(), new HashSet<>(m.entrances()).size(), what + ": each on its own cell");
                for (int c : m.entrances()) assertEquals(m.grid().rings() - 1, m.grid().ring(c), what + ": on the outer ring");
                Drawing draw = drawing(m);
                for (BlockPos3i door : m.doors()) {
                    assertNotNull(door, what);
                    assertEquals(allCells(m), cellsReached(draw, door), what + ": from the way in at " + door);
                }
            }
        }
    }

    @Test
    void placesOpenOnTheSideAskedFor() {
        double[][] want = {{0, 0, -1}, {90, 1, 0}, {180, 0, 1}, {270, -1, 0}};   // bearing, dx, dz sign
        for (double[] w : want) {
            PolarMaze.Result m = ring(Shape.CIRCLE, MazeEntrances.parse(((int) w[0]) + "d"), 5);
            BlockPos3i door = m.doors().get(0);
            double dx = door.getX() + 0.5 - m.layout().ox(), dz = door.getZ() + 0.5 - m.layout().oz();
            String what = "bearing " + w[0] + " door at " + dx + "," + dz;
            if (w[1] != 0) assertTrue(Math.signum(dx) == w[1] && Math.abs(dx) > Math.abs(dz), what);
            else assertTrue(Math.signum(dz) == w[2] && Math.abs(dz) > Math.abs(dx), what);
        }
        // compass words land on the same cells as their bearings
        PolarMaze.Result words = ring(Shape.CIRCLE, MazeEntrances.parse("n,e,s,w"), 9);
        PolarMaze.Result degrees = ring(Shape.CIRCLE, MazeEntrances.parse("0d,90d,180d,270d"), 9);
        assertEquals(degrees.entrances(), words.entrances());
        assertEquals(4, words.entrances().size());
    }

    @Test
    void aHalfOrQuarterTakesOnlyPlacesOnItsArc() {
        // not aimed: the quarter's corner is north-west, its arc faces east to south
        assertNotNull(ring(Shape.QUARTER, MazeEntrances.parse("se"), 1));
        assertNotNull(ring(Shape.QUARTER, MazeEntrances.parse("e,s"), 1));
        MazeEntrances.Outside out = assertThrows(MazeEntrances.Outside.class,
            () -> ring(Shape.QUARTER, MazeEntrances.parse("nw"), 1));
        assertEquals(315.0, out.bearing);
        // a half on the north side faces east, south and west, not north
        assertNotNull(ring(Shape.HALF, MazeEntrances.parse("e,s,w"), 1));
        assertThrows(MazeEntrances.Outside.class, () -> ring(Shape.HALF, MazeEntrances.parse("n"), 1));
    }

    @Test
    void inOpensTheCentreRoomThroughTheCornerOrFlatSide() {
        for (Shape shape : new Shape[]{Shape.QUARTER, Shape.HALF}) {
            // only the inner way: every room is reached from it
            PolarMaze.Result in = ring(shape, MazeEntrances.parse("in"), 3);
            assertTrue(in.entrances().isEmpty(), shape + ": no outer way in asked for");
            assertNotNull(in.innerAt(), shape.id());
            Drawing draw = drawing(in);
            assertEquals(allCells(in), cellsReached(draw, in.innerAt()), shape + ": from the inner way out");
            // it sits on the box edge: the corner (quarter) or the flat side (half)
            BlockPos3i at = in.innerAt();
            if (shape == Shape.QUARTER) {
                assertEquals(MIN, at.getX(), "quarter: at the corner");
                assertEquals(MIN, at.getZ(), "quarter: at the corner");
            } else {
                assertEquals(MIN, at.getZ(), "half: on the flat side");
            }
            // control: without in that column is wall
            PolarMaze.Result shut = ring(shape, MazeEntrances.count(1), 3);
            assertNull(shut.innerAt());
            assertEquals(Column.WALL, drawing(shut).at(at.getX() + 0.5, at.getZ() + 0.5), shape + ": closed without in");
        }
        assertThrows(IllegalArgumentException.class, () -> ring(Shape.CIRCLE, MazeEntrances.parse("in"), 1),
            "a round maze has no flat side or corner");
    }

    @Test
    void zeroClosesTheMaze() {
        for (Shape shape : Shape.values()) {
            PolarMaze.Result m = ring(shape, MazeEntrances.count(0), 4);
            assertTrue(m.entrances().isEmpty());
            assertTrue(m.doors().isEmpty());
            // control: from every open column on the box's edge, no room is reached
            Drawing draw = drawing(m);
            Set<Long> outside = new HashSet<>();
            for (int x = MIN; x <= MAX_X; x++) for (int z = MIN; z <= MAX_Z; z++) {
                boolean edge = x == MIN || z == MIN || x == MAX_X || z == MAX_Z;
                if (!edge) continue;
                if (draw.at(x + 0.5, z + 0.5) == Column.OPEN) outside.addAll(PolarMaze.reach(draw, MIN, MIN, MAX_X, MAX_Z, x, z));
            }
            for (int c = 0; c < m.grid().size(); c++) {
                double[] p = draw.middle(c);
                assertFalse(outside.contains(PolarMaze.col((int) Math.floor(p[0]), (int) Math.floor(p[1]))),
                    shape + ": cell " + c + " reached with no way in");
            }
        }
    }

    // ------------------------------------------------------------------ box mazes

    @Test
    void boxMazesAreClosedUntilOpenedWhereAsked() {
        for (String algo : new String[]{"dfs", "prim", "kruskal"}) {
            Box closed = box(algo, MazeEntrances.count(0));
            assertTrue(closed.doors.isEmpty());
            assertTrue(closed.reachedFromOutside().isEmpty(), algo + ": a closed box maze lets nothing in from any side");

            Box north = box(algo, MazeEntrances.parse("n"));
            assertEquals(1, north.doors.size(), algo);
            assertEquals(MIN, north.doors.get(0).getZ(), algo + ": n opens the north side");
            assertEquals(north.roomCount(), north.reachedFrom(north.doors.get(0)).size(), algo + ": every room from n");

            Box four = box(algo, MazeEntrances.count(4));
            assertEquals(4, four.doors.size(), algo);
            Set<String> sides = new HashSet<>();
            for (BlockPos3i d : four.doors) {
                sides.add(d.getZ() == MIN ? "n" : d.getX() == four.maxX ? "e" : d.getZ() == four.maxZ ? "s" : d.getX() == MIN ? "w" : "?");
                assertEquals(four.roomCount(), four.reachedFrom(d).size(), algo + ": every room from " + d);
            }
            assertEquals(new HashSet<>(Arrays.asList("n", "e", "s", "w")), sides, algo + ": one on each side");
        }
        assertThrows(IllegalArgumentException.class, () -> box("dfs", MazeEntrances.parse("in")));
    }

    // ------------------------------------------------------------------ helpers

    private static PolarMaze.Result ring(Shape shape, MazeEntrances ways, long seed) {
        return PolarMaze.generate(MIN, 64, MIN, MAX_X, 64, MAX_Z, shape, 3, 1, "dfs", Double.NaN, Double.NaN, ways,
            new Random(seed));
    }

    private static Drawing drawing(PolarMaze.Result m) {
        return new Drawing(m.grid(), m.passages(), m.layout(), 3, 1, new HashSet<>(m.entrances()), m.inner());
    }

    private static Set<Integer> allCells(PolarMaze.Result m) {
        Set<Integer> all = new HashSet<>();
        for (int c = 0; c < m.grid().size(); c++) all.add(c);
        return all;
    }

    private static Set<Integer> cellsReached(Drawing draw, BlockPos3i from) {
        Set<Long> reach = PolarMaze.reach(draw, MIN, MIN, MAX_X, MAX_Z, from.getX(), from.getZ());
        Set<Integer> cells = new HashSet<>();
        for (int c = 0; c < draw.g.size(); c++) {
            double[] p = draw.middle(c);
            if (reach.contains(PolarMaze.col((int) Math.floor(p[0]), (int) Math.floor(p[1])))) cells.add(c);
        }
        return cells;
    }

    /** A box maze over the test box, opened by {@code ways}. */
    private static Box box(String algo, MazeEntrances ways) {
        MazeAlgorithm.MazeResult r = new RecursiveBacktrackingMaze(algo).generate(MIN, 64, MIN, MAX_X, 64, MAX_Z,
            RoomSizeSpec.parse("3"), 1, new Random(17));
        List<BlockPos3i> doors = new ArrayList<>();
        List<BlockPos3i> walls = ways.openBox(r.getWallPositions(), r.getRooms(), MIN, MIN, MAX_X, MAX_Z, new Random(3), doors);
        return new Box(walls, r.getRooms(), doors);
    }

    private static final class Box {
        final Set<Long> wall = new HashSet<>();
        final List<MazeAlgorithm.Room> rooms;
        final List<BlockPos3i> doors;
        final int maxX = MAX_X, maxZ = MAX_Z;

        Box(List<BlockPos3i> walls, List<MazeAlgorithm.Room> rooms, List<BlockPos3i> doors) {
            for (BlockPos3i p : walls) wall.add(MazeEntrances.col(p.getX(), p.getZ()));
            this.rooms = rooms;
            this.doors = doors;
        }

        int roomCount() { return rooms.size(); }

        /** The rooms whose middle column is reached from {@code start} by side steps through non-wall columns. */
        Set<Integer> reachedFrom(BlockPos3i start) {
            return roomsIn(flood(Collections.singletonList(new int[]{start.getX(), start.getZ()})));
        }

        /** The rooms reached from any open column on the box's edge. */
        Set<Integer> reachedFromOutside() {
            List<int[]> starts = new ArrayList<>();
            for (int x = MIN; x <= maxX; x++) for (int z = MIN; z <= maxZ; z++) {
                if ((x == MIN || z == MIN || x == maxX || z == maxZ) && !wall.contains(MazeEntrances.col(x, z))) starts.add(new int[]{x, z});
            }
            return roomsIn(flood(starts));
        }

        private Set<Long> flood(List<int[]> starts) {
            Set<Long> seen = new HashSet<>();
            ArrayDeque<int[]> todo = new ArrayDeque<>();
            for (int[] s : starts) if (!wall.contains(MazeEntrances.col(s[0], s[1])) && seen.add(MazeEntrances.col(s[0], s[1]))) todo.add(s);
            int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            while (!todo.isEmpty()) {
                int[] p = todo.poll();
                for (int[] st : steps) {
                    int x = p[0] + st[0], z = p[1] + st[1];
                    if (x < MIN || z < MIN || x > maxX || z > maxZ || wall.contains(MazeEntrances.col(x, z))) continue;
                    if (seen.add(MazeEntrances.col(x, z))) todo.add(new int[]{x, z});
                }
            }
            return seen;
        }

        private Set<Integer> roomsIn(Set<Long> cols) {
            Set<Integer> out = new HashSet<>();
            for (int i = 0; i < rooms.size(); i++) {
                MazeAlgorithm.Room r = rooms.get(i);
                if (cols.contains(MazeEntrances.col(r.x + r.width / 2, r.z + r.depth / 2))) out.add(i);
            }
            return out;
        }
    }
}
