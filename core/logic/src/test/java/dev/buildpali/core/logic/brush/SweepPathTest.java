package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** The sweep brush's copies: places along the curve and its heading there. */
class SweepPathTest {

    @Test
    void aStraightRunHeadsOneWayAndIsSpacedEvenly() {
        List<double[]> f = SweepPath.frames(Arrays.asList(BlockPos3i.of(0, 5, 0), BlockPos3i.of(10, 5, 0)), -1, 2);
        assertEquals(6, f.size());   // 0, 2, 4, 6, 8, 10
        for (int i = 0; i < f.size(); i++) {
            assertEquals(2.0 * i, f.get(i)[0], 1e-6);
            assertEquals(5, f.get(i)[1], 1e-6);
            assertEquals(0, f.get(i)[3], 1e-6);   // along +x
        }
    }

    @Test
    void copiesSpreadFromEndToEnd() {
        List<double[]> f = SweepPath.frames(Arrays.asList(BlockPos3i.of(0, 0, 0), BlockPos3i.of(0, 0, 12)), 4, 0);
        assertEquals(4, f.size());
        assertEquals(0, f.get(0)[2], 1e-6);
        assertEquals(12, f.get(3)[2], 1e-6);
        assertEquals(Math.PI / 2, f.get(1)[3], 1e-6);   // along +z
    }

    @Test
    void theHeadingTurnsWithTheCurve() {
        List<double[]> f = SweepPath.frames(Arrays.asList(
            BlockPos3i.of(0, 0, 0), BlockPos3i.of(10, 0, 0), BlockPos3i.of(10, 0, 10)), -1, 1);
        assertEquals(0, f.get(0)[3], 0.3);
        assertEquals(Math.PI / 2, f.get(f.size() - 1)[3], 0.3);
    }

    @Test
    void oneOrNoPointsMakeNoFrames() {
        assertTrue(SweepPath.frames(Arrays.asList(BlockPos3i.of(0, 0, 0)), -1, 1).isEmpty());
    }
}
