package dev.buildpali.core.logic.shape.maze;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.maze.PolarMaze.Shape;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The same rules for every shape: how many rooms have a way up (-v), how wide doorways are (-w), a seed rebuilding the
 * same maze (-r), and box mazes sitting in the middle of the selection.
 */
class MazeStyleTest {

    @Test
    void theShareOfRoomsWithAWayUpIsWhatWasAsked() {
        PolarMaze.Grid plan = PolarMaze.grid(9, Shape.CIRCLE, 3, 3, 1);
        MazeLevels.Graph all = new MazeLevels.Graph(plan, 3);
        for (String algo : MazeAlgorithmKind.anyGraphWords()) {
            // control: carved with no weights, about a third of the rooms go up
            double plain = all.upShare(PolarMaze.carve(all, algo, new Random(3)));
            assertTrue(plain > 0.15, algo + ": unweighted share " + plain);
            for (double want : new double[]{0.05, 0.10, 0.25}) {
                Set<Long> open = all.carve(algo, want, new Random(3));
                assertEquals(all.size() - 1, open.size(), algo + ": still one tree");
                // to within one room per level pair (the share is a count of rooms)
                assertEquals(want, all.upShare(open), 1.0 / (plan.size() * 2) + 1e-9, algo + ": share for " + want);
            }
            // asking for none gives the least a tree can have: about one way up per level
            Set<Long> least = all.carve(algo, 0, new Random(3));
            assertTrue(all.upShare(least) <= 0.02, algo + ": share for 0 was " + all.upShare(least));
            assertFalse(all.upFrom(least, 0).isEmpty(), algo + ": the levels are still joined");
        }
    }

    @Test
    void doorwaysAreAsWideAsAsked() {
        // the same seed carves the same passages: each passage and way in opens wall x width columns
        for (int[] rw : new int[][]{{3, 1}, {4, 2}}) {
            int room = rw[0], wall = rw[1];
            RegionMaze.Result one = region(room, wall, new MazeStyle(1, 0.1), 5);
            RegionMaze.Result three = region(room, wall, new MazeStyle(3, 0.1), 5);
            assertEquals(one.passages(), three.passages(), "same seed, same passages");
            int openings = one.passages().size() + one.doors().size();
            assertEquals(openings * wall * 2, three.blocks().getFloorPositions().size() - one.blocks().getFloorPositions().size(),
                "room " + room + " wall " + wall + ": each opening is 2 columns wider per wall layer");
            assertEquals(1, one.door());
            assertEquals(3, three.door());
        }
        // never wider than the room, never under 1
        assertEquals(3, new MazeStyle(9, 0.1).doorFor(3));
        assertEquals(1, new MazeStyle(0, 0.1).doorFor(3));
        // round mazes: at least 2 (a 1-wide cut through a curve can come out as a staircase), more opens more
        assertEquals(2, new MazeStyle(1, 0.1).curvedDoorFor(4));
        PolarMaze.Result two = ring(new MazeStyle(2, 0.1), 7), four = ring(new MazeStyle(4, 0.1), 7);
        assertEquals(two.passages(), four.passages());
        assertTrue(four.blocks().getFloorPositions().size() > two.blocks().getFloorPositions().size());
        assertEquals(4, four.door());
    }

    @Test
    void aSeedBuildsTheSameMazeAgain() {
        PolarMaze.Result a = ring(MazeStyle.DEFAULT, 77), b = ring(MazeStyle.DEFAULT, 77), c = ring(MazeStyle.DEFAULT, 78);
        assertEquals(cols(a.blocks().getWallPositions()), cols(b.blocks().getWallPositions()), "same seed, same maze");
        assertNotEquals(cols(a.blocks().getWallPositions()), cols(c.blocks().getWallPositions()), "another seed, another maze");
        RegionMaze.Result r1 = region(3, 1, MazeStyle.DEFAULT, 77), r2 = region(3, 1, MazeStyle.DEFAULT, 77);
        assertEquals(cols(r1.blocks().getWallPositions()), cols(r2.blocks().getWallPositions()));
        assertEquals(r1.doors(), r2.doors(), "the random way in too");
        MazeAlgorithm.MazeResult b1 = new UltimateMazeGenerator().generate(0, 0, 0, 40, 0, 40, "3", 1, "eller", 77L, 0);
        MazeAlgorithm.MazeResult b2 = new UltimateMazeGenerator().generate(0, 0, 0, 40, 0, 40, "3", 1, "eller", 77L, 0);
        assertEquals(cols(b1.getWallPositions()), cols(b2.getWallPositions()), "the box generator too");
    }

    @Test
    void boxMazesSitInTheMiddle() {
        // 43 wide with 4-wide cells: 10 cells and a wall make 41, one spare column on each side
        MazeAlgorithm.MazeResult box = new RecursiveBacktrackingMaze("dfs").generate(0, 0, 0, 42, 0, 42,
            RoomSizeSpec.parse("3"), 1, new Random(1));
        assertEquals(1, minX(box.getWallPositions()));
        assertEquals(41, maxX(box.getWallPositions()));
        RegionMaze.Result shaped = RegionMaze.generate(0, 0, 0, 42, 0, 42, p -> true, 3, 1, "dfs",
            MazeEntrances.count(0), new Random(1));
        assertEquals(1, minX(shaped.blocks().getWallPositions()));
        assertEquals(41, maxX(shaped.blocks().getWallPositions()));
        // control: a width that divides evenly has no spare
        MazeAlgorithm.MazeResult even = new RecursiveBacktrackingMaze("dfs").generate(0, 0, 0, 40, 0, 40,
            RoomSizeSpec.parse("3"), 1, new Random(1));
        assertEquals(0, minX(even.getWallPositions()));
        assertEquals(40, maxX(even.getWallPositions()));
    }

    // ------------------------------------------------------------------ helpers

    private static RegionMaze.Result region(int room, int wall, MazeStyle style, long seed) {
        return RegionMaze.generate(0, 64, 0, 40, 64, 40, p -> true, room, wall, "dfs", MazeEntrances.count(2),
            MazeLevels.of(1, 64, 64), style, new Random(seed));
    }

    private static PolarMaze.Result ring(MazeStyle style, long seed) {
        return PolarMaze.generate(0, 64, 0, 40, 64, 40, Shape.CIRCLE, 4, 1, "dfs", Double.NaN, Double.NaN,
            MazeEntrances.count(1), MazeLevels.of(1, 64, 64), style, new Random(seed));
    }

    private static Set<Long> cols(List<BlockPos3i> blocks) {
        Set<Long> out = new HashSet<>();
        for (BlockPos3i p : blocks) out.add(PolarMaze.col(p.getX(), p.getZ()));
        return out;
    }

    private static int minX(List<BlockPos3i> blocks) {
        int m = Integer.MAX_VALUE;
        for (BlockPos3i p : blocks) m = Math.min(m, p.getX());
        return m;
    }

    private static int maxX(List<BlockPos3i> blocks) {
        int m = Integer.MIN_VALUE;
        for (BlockPos3i p : blocks) m = Math.max(m, p.getX());
        return m;
    }
}
