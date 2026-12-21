package dev.buildpali.core.logic.shape.maze;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Checks that a maze's {@code seed=} alone decides it: the same seed builds the same maze whatever the fallback seed the
 * command draws, so the GUI preview and a repeated command match (gen.maze_seed_and_doors).
 */
class MazeSeedTest {

    private static MazeBuilder.Built build(String seed, long fallback) {
        Map<Character, String> o = new HashMap<>();
        o.put('w', "3");
        o.put('e', "n");
        if (seed != null) o.put('r', seed);
        MazeBuilder.Built b = MazeBuilder.build(0, -60, 0, 20, -56, 20, 3, 1, o, null, Double.NaN, Double.NaN, fallback);
        assertNull(b.refusal);
        return b;
    }

    @Test
    void sameSeedBuildsTheSameMaze() {
        for (long fallback : new long[] {2L, 99L, -7L}) {
            assertEquals(build("42", 1L).walls, build("42", fallback).walls, "fallback " + fallback);
        }
    }

    @Test
    void anotherSeedBuildsAnotherMaze() {
        assertNotEquals(build("42", 1L).walls, build("43", 1L).walls);
    }
}
