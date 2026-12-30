package dev.buildpali.core.logic.edit;

import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Verifies {@link RevolveMath} radial angles, coordinate rotation, radial sampling distance, and quarter-turn snapping.
 */
class RevolveMathTest {

    @Test
    void copyAnglesExcludeSourceAndAreEvenlySpaced() {
        List<Double> angles = RevolveMath.copyAnglesRadians(4);
        assertEquals(3, angles.size());
        assertEquals(Math.PI * 0.5, angles.get(0), 1e-9);
        assertEquals(Math.PI, angles.get(1), 1e-9);
        assertEquals(Math.PI * 1.5, angles.get(2), 1e-9);
    }

    @Test
    void rotatesHorizontalOffsetQuarterTurnAndFullTurn() {
        assertEquals(BlockPos3i.of(0, 3, 4), RevolveMath.rotateOffset(4, 3, 0, Math.PI * 0.5));
        assertEquals(BlockPos3i.of(-4, 3, 0), RevolveMath.rotateOffset(4, 3, 0, Math.PI));
        assertEquals(BlockPos3i.of(4, 3, 0), RevolveMath.rotateOffset(4, 3, 0, Math.PI * 2.0));
    }

    @Test
    void radialDistanceAndQuarterTurnSnappingMatchExpectedValues() {
        assertEquals(5, RevolveMath.radialDistance(3, 4));
        assertEquals(0, RevolveMath.snapQuarterTurn(12.0));
        assertEquals(90, RevolveMath.snapQuarterTurn(55.0));
        assertEquals(180, RevolveMath.snapQuarterTurn(170.0));
        assertEquals(270, RevolveMath.snapQuarterTurn(-80.0));
    }
}
