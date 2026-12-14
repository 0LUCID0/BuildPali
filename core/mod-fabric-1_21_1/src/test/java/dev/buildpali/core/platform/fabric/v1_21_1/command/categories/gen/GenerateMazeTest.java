package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.logic.command.syntax.FlagDictionary;
import dev.buildpali.core.logic.command.worldedit.selection.MazeSelectionCommand;
import dev.buildpali.core.logic.shape.maze.PolarLayout;
import dev.buildpali.core.logic.shape.maze.PolarMaze;
import dev.buildpali.core.logic.type.Direction;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeCommandExecutor;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies point-based maze box sizing, half/quarter aim coordinates, option formatting, and trailing coordinate placement.
 */
class GenerateMazeTest {

    @Test
    void mazeBoxCentresHorizontallyAndStacksLevelsFromAnchorFloor() {
        BlockPos3i anchor = BlockPos3i.of(10, 64, 20);

        BlockPos3i[] odd = GenExecutionHelper.mazeBox(anchor, 21, 15, 4, 1, -64, 319);
        assertEquals(BlockPos3i.of(0, 64, 13), odd[0]);
        assertEquals(BlockPos3i.of(20, 67, 27), odd[1]);

        BlockPos3i[] evenMulti = GenExecutionHelper.mazeBox(anchor, 20, 10, 4, 3, -64, 319);
        assertEquals(BlockPos3i.of(0, 64, 15), evenMulti[0]);
        assertEquals(BlockPos3i.of(19, 75, 24), evenMulti[1]);

        BlockPos3i[] clamped = GenExecutionHelper.mazeBox(BlockPos3i.of(0, 315, 0), 5, 5, 4, 3, -64, 319);
        assertEquals(315, clamped[0].getY());
        assertEquals(319, clamped[1].getY());
    }

    @Test
    void mazeAimCoordsOrientHalfAndQuarterLayouts() {
        BlockPos3i min = BlockPos3i.of(-10, 64, -10);
        BlockPos3i max = BlockPos3i.of(10, 67, 10);

        int[] northAim = GenExecutionHelper.mazeAimCoords(min, max, Direction.NORTH, 0f);
        assertEquals(0.0, PolarLayout.fit(PolarMaze.Shape.HALF, min.getX(), min.getZ(), max.getX(), max.getZ(),
            northAim[0] + 0.5, northAim[2] + 0.5).start(), 1e-6);

        int[] eastAim = GenExecutionHelper.mazeAimCoords(min, max, Direction.EAST, 0f);
        assertEquals(Math.PI / 2, PolarLayout.fit(PolarMaze.Shape.HALF, min.getX(), min.getZ(), max.getX(), max.getZ(),
            eastAim[0] + 0.5, eastAim[2] + 0.5).start(), 1e-6);

        int[] southAim = GenExecutionHelper.mazeAimCoords(min, max, Direction.SOUTH, 0f);
        assertEquals(Math.PI, PolarLayout.fit(PolarMaze.Shape.HALF, min.getX(), min.getZ(), max.getX(), max.getZ(),
            southAim[0] + 0.5, southAim[2] + 0.5).start(), 1e-6);

        int[] westAim = GenExecutionHelper.mazeAimCoords(min, max, Direction.WEST, 0f);
        assertEquals(3 * Math.PI / 2, PolarLayout.fit(PolarMaze.Shape.HALF, min.getX(), min.getZ(), max.getX(), max.getZ(),
            westAim[0] + 0.5, westAim[2] + 0.5).start(), 1e-6);

        BlockPos3i wideMin = BlockPos3i.of(-20, 64, -6);
        BlockPos3i wideMax = BlockPos3i.of(19, 67, 5);
        int[] neYawAim = GenExecutionHelper.mazeAimCoords(wideMin, wideMax, null, -135f);
        assertEquals(Math.PI / 2, PolarLayout.fit(PolarMaze.Shape.QUARTER, wideMin.getX(), wideMin.getZ(),
            wideMax.getX(), wideMax.getZ(), neYawAim[0] + 0.5, neYawAim[2] + 0.5).start(), 1e-6);

        int[] swYawAim = GenExecutionHelper.mazeAimCoords(wideMin, wideMax, null, 45f);
        assertEquals(3 * Math.PI / 2, PolarLayout.fit(PolarMaze.Shape.QUARTER, wideMin.getX(), wideMin.getZ(),
            wideMax.getX(), wideMax.getZ(), swYawAim[0] + 0.5, swYawAim[2] + 0.5).start(), 1e-6);
    }

    @Test
    void appendCoordsKeepsMazeOptionsBeforeAimPointAndReordersShapes() {
        int[] coords = {100, 64, -50};
        String mazeCmd = ShapeCommandExecutor.appendCoords("maze stone 5 1 shape=half seed=42 height=4", coords);
        assertEquals("maze stone 5 1 shape=half seed=42 height=4 100 64 -50", mazeCmd);
        assertTrue(Pattern.compile(new MazeSelectionCommand().getPatternString()).matcher(mazeCmd).matches());

        String pyramidCmd = ShapeCommandExecutor.appendCoords("shape pyramid stone 10 hollow height=6", coords);
        assertEquals("shape pyramid stone 10 100 64 -50 hollow height=6", pyramidCmd);
    }

    @Test
    void mazeEngineOptionsOmitsAtWhileEditMazeLineAppendsIt() throws Exception {
        Map<String, CommandOptions.Kind> declared = Map.of(
            "algo", CommandOptions.Kind.VALUE,
            "shape", CommandOptions.Kind.VALUE,
            "at", CommandOptions.Kind.VALUE
        );
        CommandOptions options = CommandOptions.parse("algo=prim shape=circle at=12,64,-8", declared, new FlagDictionary(), null);
        assertEquals("algo=prim shape=circle", GenMazeAndShapeCommandHandler.mazeEngineOptions(options));
    }
}
