package dev.buildpali.core.logic.shape.maze;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins that a maze's height option counts wall height up from the floor per level and never goes past the selection top.
 */
class MazeHeightTest {

    @Test
    void withoutHeightTheWallsAreTheSelectionsHeight() {
        assertEquals(189, MazeBuilder.top(64, 189, opts()));
    }

    @Test
    void heightCountsUpFromTheFloorPerLevel() {
        assertEquals(66, MazeBuilder.top(64, 189, opts('h', "3")));
        assertEquals(64 + 4 * 3 - 1, MazeBuilder.top(64, 189, opts('h', "4", 'l', "3")));
    }

    @Test
    void heightNeverPassesTheSelection() {
        assertEquals(70, MazeBuilder.top(64, 70, opts('h', "32")));
        assertEquals(70, MazeBuilder.top(64, 70, opts('h', "x")));
    }

    @Test
    void aMazeWithHeightKeepsItsWallsUnderTheTop() {
        Map<Character, String> o = opts('h', "3", 'r', "7");
        int top = MazeBuilder.top(0, 40, o);
        MazeBuilder.Built b = MazeBuilder.build(0, 0, 0, 16, top, 16, 3, 1, o, null, Double.NaN, Double.NaN, 1L);
        assertTrue(!b.refused() && !b.walls.isEmpty());
        assertTrue(b.walls.stream().allMatch(p -> p.getY() <= 2), "walls stop at height 3");
    }

    /** Option letters and values in pairs ('h', "3", ...). */
    private static Map<Character, String> opts(Object... kv) {
        Map<Character, String> m = new HashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) m.put((Character) kv[i], (String) kv[i + 1]);
        return m;
    }
}
