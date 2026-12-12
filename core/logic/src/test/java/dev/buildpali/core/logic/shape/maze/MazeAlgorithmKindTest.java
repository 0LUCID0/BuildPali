package dev.buildpali.core.logic.shape.maze;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Checks that maze algorithm names come from one set: old names read as the canonical one, unknown ones are refused. */
class MazeAlgorithmKindTest {

    @Test
    void oldNamesReadAsTheCanonicalAlgorithm() {
        assertEquals(MazeAlgorithmKind.DFS, MazeAlgorithmKind.of("Backtracker"));
        assertEquals(MazeAlgorithmKind.GROW, MazeAlgorithmKind.of("growing"));
        assertEquals(MazeAlgorithmKind.DIV, MazeAlgorithmKind.of(" division "));
        assertEquals(MazeAlgorithmKind.BSP, MazeAlgorithmKind.of("dungeon"));
        assertNull(MazeAlgorithmKind.of("wilson"));
        assertNull(MazeAlgorithmKind.of(null));
        assertEquals(Arrays.asList("dfs", "prim", "kruskal", "grow", "div", "eller", "bsp"), MazeAlgorithmKind.words());
    }

    @Test
    void rowAlgorithmsFallBackToDfsOnAnyGraph() {
        assertEquals("grow", PolarMaze.algorithmFor("growing"));
        assertEquals("kruskal", PolarMaze.algorithmFor("kruskal"));
        assertEquals("dfs", PolarMaze.algorithmFor("eller"));
        assertEquals("dfs", PolarMaze.algorithmFor("bsp"));
        assertEquals(Arrays.asList("dfs", "prim", "kruskal", "grow"), MazeAlgorithmKind.anyGraphWords());
        assertEquals("div", RegionMaze.gridAlgorithm("division"));
        assertNull(RegionMaze.gridAlgorithm("prim"));
        assertNull(MazeBuilder.fellBack("backtracker", "dfs"), "an old name for the algorithm used is no fallback");
        assertEquals("div", MazeBuilder.fellBack("division", "dfs"));
    }

    @Test
    void anUnknownAlgorithmIsRefusedNotReplaced() {
        Map<Character, String> o = new HashMap<>();
        o.put('a', "wilson");
        MazeBuilder.Built b = MazeBuilder.build(0, 64, 0, 40, 69, 40, 3, 1, o, null, Double.NaN, Double.NaN, 1);
        assertEquals("msg.engine.maze_algorithm", b.refusal);
    }
}
