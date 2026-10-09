package dev.buildpali.core.platform.fabric.v1_21_1.command;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.maze.MazeEntrances;
import dev.buildpali.core.logic.shape.maze.MazeLevels;
import dev.buildpali.core.logic.shape.maze.MazeStyle;
import dev.buildpali.core.logic.shape.maze.PolarMaze;
import dev.buildpali.core.logic.shape.maze.RegionMaze;
import dev.buildpali.core.logic.shape.maze.UltimateMazeGenerator;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The maze's block count before it runs (for the limit check and the progress bar) against what the generators really
 * place: within a third for the box, the round shapes and levels; the box-only estimate the shapes used to get is far off
 * for a round maze (the control).
 */
class MazeBlockEstimateTest {

    private static final BlockPos3i P1 = BlockPos3i.of(0, 64, 0), P2 = BlockPos3i.of(80, 66, 80);

    @Test
    void estimatesFollowTheShapeAndLevels() {
        int box = new UltimateMazeGenerator().generate(0, 64, 0, 80, 66, 80, "3", 1, "dfs", 7L, 0).getWallPositions().size();
        near("maze stone 3 1 -a dfs", box);

        int circle = PolarMaze.generate(0, 64, 0, 80, 66, 80, PolarMaze.Shape.CIRCLE, 3, 1, "dfs", Double.NaN, Double.NaN,
            new Random(7)).blocks().getWallPositions().size();
        near("maze stone 3 1 -a dfs -s circle", circle);
        // control: counted as a box, a round maze is overestimated by more than a third
        assertTrue(BlockCountEstimator.estimate("maze stone 3 1 -a dfs", P1, P2) > circle * 4 / 3,
            "the box estimate is wrong for a round maze, so the shape matters");

        int quarter = PolarMaze.generate(0, 64, 0, 80, 66, 80, PolarMaze.Shape.QUARTER, 3, 1, "dfs", Double.NaN, Double.NaN,
            new Random(7)).blocks().getWallPositions().size();
        near("maze stone 3 1 -s quarter", quarter);

        BlockPos3i tall = BlockPos3i.of(80, 72, 80);
        RegionMaze.Result levels = RegionMaze.generate(0, 64, 0, 80, 72, 80, p -> true, 3, 1, "dfs", MazeEntrances.count(1),
            MazeLevels.of(3, 64, 72), MazeStyle.DEFAULT, new Random(7));
        int placed = levels.blocks().getWallPositions().size() + levels.climbs().size();
        int est = BlockCountEstimator.estimate("maze stone 3 1 -l 3 -e s", P1, tall);
        assertEquals(placed, est, placed / 3.0, "3 levels: estimate " + est + " for " + placed);
    }

    private static void near(String command, int actual) {
        int est = BlockCountEstimator.estimate(command, P1, P2);
        assertEquals(actual, est, actual / 3.0, command + ": estimate " + est + " for " + actual);
    }
}
