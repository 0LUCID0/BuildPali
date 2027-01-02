package dev.buildpali.core.logic.shape.maze;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Checks that maze algorithm names come from one set: word aliases read as the canonical one, unknown ones are refused. */
class MazeAlgorithmKindTest {

    @Test
    void wordAliasesReadAsTheCanonicalAlgorithm() {
        assertNull(MazeAlgorithmKind.of("div"), "short words and other names come from the alias packs");
        java.util.Map<String, String> words = new java.util.HashMap<>();
        words.put("div", "division");
        words.put("backtracker", "dfs");
        dev.buildpali.core.logic.type.KeywordSet.setWordAliases(words);
        try {
            assertEquals(MazeAlgorithmKind.DIVISION, MazeAlgorithmKind.of(" DIV "));
            assertEquals(MazeAlgorithmKind.DFS, MazeAlgorithmKind.of("backtracker"));
        } finally {
            dev.buildpali.core.logic.type.KeywordSet.setWordAliases(java.util.Collections.<String, String>emptyMap());
        }
        assertEquals(MazeAlgorithmKind.DIVISION, MazeAlgorithmKind.of(" division "));
        assertNull(MazeAlgorithmKind.of("wilson"));
        assertNull(MazeAlgorithmKind.of(null));
        assertEquals(Arrays.asList("dfs", "prim", "kruskal", "grow", "division", "eller", "bsp"), MazeAlgorithmKind.words());
    }

    @Test
    void rowAlgorithmsFallBackToDfsOnAnyGraph() {
        assertEquals("grow", PolarMaze.algorithmFor("grow"));
        assertEquals("kruskal", PolarMaze.algorithmFor("kruskal"));
        assertEquals("dfs", PolarMaze.algorithmFor("eller"));
        assertEquals("dfs", PolarMaze.algorithmFor("bsp"));
        assertEquals(Arrays.asList("dfs", "prim", "kruskal", "grow"), MazeAlgorithmKind.anyGraphWords());
        assertEquals("division", RegionMaze.gridAlgorithm("division"));
        assertNull(RegionMaze.gridAlgorithm("prim"));
        assertNull(MazeBuilder.fellBack("dfs", "dfs"), "the algorithm used is no fallback");
        assertEquals("division", MazeBuilder.fellBack("division", "dfs"));
    }

    @Test
    void anUnknownAlgorithmIsRefusedNotReplaced() {
        Map<Character, String> o = new HashMap<>();
        o.put('a', "wilson");
        MazeBuilder.Built b = MazeBuilder.build(0, 64, 0, 40, 69, 40, 3, 1, o, null, Double.NaN, Double.NaN, 1);
        assertEquals("msg.engine.maze_algorithm", b.refusal);
    }
}
