package dev.buildpali.core.logic.shape.maze;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.maze.PolarMaze.Shape;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Loops (-b), difficulties (-d), the goal (-g), ways in on upper levels and ladders (-c) - each against a control.
 */
class MazeExtrasTest {

    private static final int MIN = 0, MAX = 40, Y = 64;

    @Test
    void loopsOpenTheShareOfDeadEndsAskedAndLeakNowhere() {
        for (double share : new double[]{0.25, 0.5}) {
            RegionMaze.Result plain = region(new MazeStyle(2, 0.02, 0, MazeStyle.Climb.SCAFFOLDING), 1, MazeEntrances.count(0));
            RegionMaze.Result loops = region(new MazeStyle(2, 0.02, share, MazeStyle.Climb.SCAFFOLDING), 1, MazeEntrances.count(0));
            int n = plain.cells().size();
            assertEquals(n - 1, plain.passages().size(), "control: no loops, a tree");
            int dead0 = MazePaths.deadEnds(plain.cells(), plain.passages()), dead1 = MazePaths.deadEnds(loops.cells(), loops.passages());
            int added = loops.passages().size() - (n - 1);
            assertTrue(added > 0 && added <= Math.round(share * dead0), share + ": passages added " + added + " of at most " + Math.round(share * dead0));
            assertTrue(dead1 <= dead0 - added, share + ": each added passage removes at least one dead end (" + dead0 + " -> " + dead1 + ")");
            // still every room joined, and closed to the outside
            assertEquals(n, reached(loops.cells(), loops.passages(), 0), "all joined");
            assertEquals(0, roomsFromEdge(loops), "no way in was asked: nothing reached from outside");
        }
        // round mazes too
        PolarMaze.Result ring0 = ring(new MazeStyle(2, 0.02, 0, MazeStyle.Climb.SCAFFOLDING));
        PolarMaze.Result ring1 = ring(new MazeStyle(2, 0.02, 0.5, MazeStyle.Climb.SCAFFOLDING));
        assertEquals(ring0.grid().size() - 1, ring0.passages().size());
        assertTrue(ring1.passages().size() > ring1.grid().size() - 1, "loops in the round maze");
        assertTrue(MazePaths.deadEnds(ring1.grid(), ring1.passages()) < MazePaths.deadEnds(ring0.grid(), ring0.passages()));
        // levels: loops stay on their level, the ways up stay as asked
        MazeLevels lv = MazeLevels.of(3, Y, Y + 8);
        RegionMaze.Result up0 = RegionMaze.generate(MIN, Y, MIN, MAX, Y + 8, MAX, p -> true, 3, 1, "dfs", MazeEntrances.count(1),
            lv, new MazeStyle(2, 0.05, 0, MazeStyle.Climb.SCAFFOLDING), new Random(4));
        RegionMaze.Result up1 = RegionMaze.generate(MIN, Y, MIN, MAX, Y + 8, MAX, p -> true, 3, 1, "dfs", MazeEntrances.count(1),
            lv, new MazeStyle(2, 0.05, 0.5, MazeStyle.Climb.SCAFFOLDING), new Random(4));
        assertEquals(((MazeLevels.Graph) up0.graph()).upShare(up0.passages()), ((MazeLevels.Graph) up1.graph()).upShare(up1.passages()), 1e-9);
    }

    @Test
    void difficultiesFillInOnlyWhatIsLeftOut() {
        Map<Character, String> hard = new HashMap<>(), easy = new HashMap<>(), own = new HashMap<>();
        hard.put('d', "hard");
        easy.put('d', "easy");
        own.put('d', "hard");
        own.put('a', "prim");
        assertEquals("dfs", build(hard).algorithm);
        assertEquals("kruskal", build(easy).algorithm);
        assertEquals("prim", build(own).algorithm, "an algorithm given wins over the difficulty");
        Map<Character, String> bad = new HashMap<>();
        bad.put('d', "extreme");
        assertEquals("msg.engine.maze_difficulty", build(bad).refusal);
        assertEquals(0.02, MazeStyle.DEFAULT.upShare(), 1e-9, "the usual share of ways up is low (each is a shortcut)");
    }

    @Test
    void theGoalIsTheRoomFarthestFromTheWayIn() {
        for (int seed = 1; seed <= 3; seed++) {
            RegionMaze.Result m = RegionMaze.generate(MIN, Y, MIN, MAX, Y + 2, MAX, p -> true, 3, 1, "dfs",
                MazeEntrances.parse("s"), MazeLevels.of(1, Y, Y + 2), MazeStyle.DEFAULT, new Random(seed));
            // walking the blocks from the door: no room middle is farther than the goal
            Map<Long, Integer> dist = walk(m.blocks().getWallPositions(), m.doors().get(0));
            int goalDist = dist.getOrDefault(PolarMaze.col(m.goal().getX(), m.goal().getZ()), -1);
            assertTrue(goalDist > 0, "the goal is reached");
            for (BlockPos3i r : m.roomMiddles()) {
                assertTrue(dist.getOrDefault(PolarMaze.col(r.getX(), r.getZ()), -1) <= goalDist + 2, "room " + r + " is farther than the goal");
            }
            // control: the room by the door is much nearer
            assertTrue(goalDist > 20);
        }
        PolarMaze.Result c = PolarMaze.generate(MIN, Y, MIN, MAX, Y + 2, MAX, Shape.CIRCLE, 3, 1, "dfs", Double.NaN, Double.NaN,
            MazeEntrances.parse("n"), MazeLevels.of(1, Y, Y + 2), MazeStyle.DEFAULT, new Random(2));
        int[] d = MazePaths.distances(c.grid(), c.passages(), c.entrance());
        int max = Arrays.stream(d).max().getAsInt();
        PolarMaze.Drawing draw = new PolarMaze.Drawing(c.grid(), c.passages(), c.layout(), 3, 1, c.doorAngles(), false);
        int goalCell = -1;
        for (int i = 0; i < c.grid().size(); i++) {
            double[] mid = draw.middle(i);
            if ((int) Math.floor(mid[0]) == c.goal().getX() && (int) Math.floor(mid[1]) == c.goal().getZ()) goalCell = i;
        }
        assertTrue(goalCell >= 0);
        assertEquals(max, d[goalCell], "the round maze's goal is its farthest cell");
    }

    @Test
    void waysInOnUpperLevelsAndLadders() {
        MazeLevels lv = MazeLevels.of(3, Y, Y + 8);
        RegionMaze.Result m = RegionMaze.generate(MIN, Y, MIN, MAX, Y + 8, MAX, p -> true, 3, 1, "dfs",
            MazeEntrances.parse("s,top:n"), lv, new MazeStyle(2, 0.03, 0, MazeStyle.Climb.LADDER), new Random(6));
        assertEquals(2, m.doors().size());
        BlockPos3i top = m.doors().get(1);
        assertEquals(lv.floor(2), top.getY(), "the top way in is on the top level");
        assertTrue(top.getZ() < 5, "on the north side: " + top);
        // ladders: each stands against a solid block west of it, all the way up its column
        Set<String> wall = new HashSet<>();
        for (BlockPos3i p : m.blocks().getWallPositions()) wall.add(p.getX() + "," + p.getY() + "," + p.getZ());
        assertFalse(m.ladders().isEmpty());
        for (BlockPos3i p : m.ladders()) assertTrue(wall.contains((p.getX() - 1) + "," + p.getY() + "," + p.getZ()), "nothing behind the ladder at " + p);
        // control: with scaffolding asked for there are no ladders
        RegionMaze.Result s = RegionMaze.generate(MIN, Y, MIN, MAX, Y + 8, MAX, p -> true, 3, 1, "dfs",
            MazeEntrances.parse("s,top:n"), lv, new MazeStyle(2, 0.03, 0, MazeStyle.Climb.SCAFFOLDING), new Random(6));
        assertTrue(s.ladders().isEmpty());
        assertFalse(s.climbs().isEmpty());
        // a level the maze does not have is refused
        Map<Character, String> o = new HashMap<>();
        o.put('l', "2");
        o.put('e', "s,5:n");
        assertEquals("msg.engine.maze_entrance_level",
            MazeBuilder.build(MIN, Y, MIN, MAX, Y + 5, MAX, 3, 1, o, null, Double.NaN, Double.NaN, 1).refusal);
    }

    // ------------------------------------------------------------------ helpers

    private static RegionMaze.Result region(MazeStyle style, long seed, MazeEntrances ways) {
        return RegionMaze.generate(MIN, Y, MIN, MAX, Y + 2, MAX, p -> true, 3, 1, "dfs", ways, MazeLevels.of(1, Y, Y + 2), style, new Random(seed));
    }

    private static PolarMaze.Result ring(MazeStyle style) {
        return PolarMaze.generate(MIN, Y, MIN, MAX, Y + 2, MAX, Shape.CIRCLE, 3, 1, "kruskal", Double.NaN, Double.NaN,
            MazeEntrances.count(0), MazeLevels.of(1, Y, Y + 2), style, new Random(3));
    }

    private static MazeBuilder.Built build(Map<Character, String> o) {
        return MazeBuilder.build(MIN, Y, MIN, MAX, Y + 2, MAX, 3, 1, o, null, Double.NaN, Double.NaN, 1);
    }

    private static int reached(MazeGraph g, Set<Long> open, int from) {
        int n = 0;
        for (int d : MazePaths.distances(g, open, from)) if (d >= 0) n++;
        return n;
    }

    /** Rooms reached walking in from any open column on the box edge. */
    private static int roomsFromEdge(RegionMaze.Result m) {
        Set<Long> wall = new HashSet<>();
        for (BlockPos3i p : m.blocks().getWallPositions()) wall.add(PolarMaze.col(p.getX(), p.getZ()));
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> todo = new ArrayDeque<>();
        for (int i = MIN; i <= MAX; i++) for (int[] e : new int[][]{{i, MIN}, {i, MAX}, {MIN, i}, {MAX, i}}) {
            if (!wall.contains(PolarMaze.col(e[0], e[1])) && seen.add(PolarMaze.col(e[0], e[1]))) todo.add(e);
        }
        flood(wall, seen, todo);
        int n = 0;
        for (BlockPos3i r : m.roomMiddles()) if (seen.contains(PolarMaze.col(r.getX(), r.getZ()))) n++;
        return n;
    }

    private static Map<Long, Integer> walk(List<BlockPos3i> walls, BlockPos3i from) {
        Set<Long> wall = new HashSet<>();
        for (BlockPos3i p : walls) wall.add(PolarMaze.col(p.getX(), p.getZ()));
        Map<Long, Integer> dist = new HashMap<>();
        ArrayDeque<int[]> todo = new ArrayDeque<>();
        dist.put(PolarMaze.col(from.getX(), from.getZ()), 0);
        todo.add(new int[]{from.getX(), from.getZ()});
        int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!todo.isEmpty()) {
            int[] p = todo.poll();
            int dHere = dist.get(PolarMaze.col(p[0], p[1]));
            for (int[] s : steps) {
                int x = p[0] + s[0], z = p[1] + s[1];
                long k = PolarMaze.col(x, z);
                if (x < MIN || z < MIN || x > MAX || z > MAX || wall.contains(k) || dist.containsKey(k)) continue;
                dist.put(k, dHere + 1);
                todo.add(new int[]{x, z});
            }
        }
        return dist;
    }

    private static void flood(Set<Long> wall, Set<Long> seen, ArrayDeque<int[]> todo) {
        int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!todo.isEmpty()) {
            int[] p = todo.poll();
            for (int[] s : steps) {
                int x = p[0] + s[0], z = p[1] + s[1];
                if (x < MIN || z < MIN || x > MAX || z > MAX || wall.contains(PolarMaze.col(x, z))) continue;
                if (seen.add(PolarMaze.col(x, z))) todo.add(new int[]{x, z});
            }
        }
    }
}
