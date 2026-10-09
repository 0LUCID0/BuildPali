package dev.buildpali.core.logic.command.worldedit.selection;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** The maze command line: options in any order, block places with negative coordinates, the aim point last. */
class MazeSelectionCommandTest {

    private static final Pattern P = Pattern.compile(new MazeSelectionCommand().getPatternString());

    @Test
    void optionsInAnyOrderWithBlockPlacesAndAnAimPoint() {
        Matcher m = P.matcher("maze oak_leaves[persistent=true] 2 1 -e -12/-40,in -s quarter -a kruskal 10 64 -7");
        assertTrue(m.matches());
        Map<Character, String> o = MazeSelectionCommand.options(m.group(4));
        assertEquals("-12/-40,in", o.get('e'));
        assertEquals("quarter", o.get('s'));
        assertEquals("kruskal", o.get('a'));
        assertEquals("10", m.group(5));
        assertEquals("-7", m.group(7));

        Matcher plain = P.matcher("maze stone 3 1 -a dfs");
        assertTrue(plain.matches());
        assertNull(MazeSelectionCommand.options(plain.group(4)).get('e'));
        assertNull(plain.group(5), "no aim point");
    }

    @Test
    void aRoundMazeCountsTheColumnsAMaskLeavesOut() {
        dev.buildpali.core.logic.shape.maze.MazeLevels lv = dev.buildpali.core.logic.shape.maze.MazeLevels.of(2, 64, 69);
        dev.buildpali.core.logic.shape.maze.PolarMaze.Result m = dev.buildpali.core.logic.shape.maze.PolarMaze.generate(
            0, 64, 0, 30, 69, 30, dev.buildpali.core.logic.shape.maze.PolarMaze.Shape.CIRCLE, 3, 1, "dfs", Double.NaN, Double.NaN,
            dev.buildpali.core.logic.shape.maze.MazeEntrances.count(1), lv, dev.buildpali.core.logic.shape.maze.MazeStyle.DEFAULT,
            new java.util.Random(1));
        assertEquals(0, MazeSelectionCommand.maskedColumns(m.blocks(), lv, p -> true), "nothing masked");
        // a mask that leaves out the head layer of the ground floor in a 3 x 3 patch at the middle
        assertEquals(9, MazeSelectionCommand.maskedColumns(m.blocks(), lv,
            p -> !(p.getY() == 65 && Math.abs(p.getX() - 15) <= 1 && Math.abs(p.getZ() - 15) <= 1)));
        // and one that leaves out the slab over the ground floor at one column
        assertEquals(1, MazeSelectionCommand.maskedColumns(m.blocks(), lv,
            p -> !(p.getY() == lv.slab(0) && p.getX() == 15 && p.getZ() == 15)));
        // above the walking layers on the top level does not matter (the walls only grow shorter there)
        assertEquals(0, MazeSelectionCommand.maskedColumns(m.blocks(), lv, p -> p.getY() != 69));
    }

    @Test
    void refusesWhatIsNotAnOption() {
        assertFalse(P.matcher("maze stone 3 1 -x foo").matches(), "an unknown flag");
        assertFalse(P.matcher("maze stone 3 1 -e").matches(), "a flag without its value");
        assertFalse(P.matcher("maze stone 3 1 -e n;s").matches(), "a character no place uses");
    }
}
