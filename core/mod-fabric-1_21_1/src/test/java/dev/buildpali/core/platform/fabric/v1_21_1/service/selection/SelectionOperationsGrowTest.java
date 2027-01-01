package dev.buildpali.core.platform.fabric.v1_21_1.service.selection;

import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Regression test ensuring SelectionOperations.growSelection expands by at most one block per step
 * even on an infinite solid floor (preventing runaway expansion and heap OOM).
 */
class SelectionOperationsGrowTest {

    @Test
    void growSelectionOnInfiniteFloorExpandsByExactStepCount() {
        BlockPos3i min = new BlockPos3i(190, -59, 220);
        BlockPos3i max = new BlockPos3i(190, -59, 220);

        // Infinite flat solid world at y <= -59
        BlockPos3i[] grown1 = SelectionOperations.growSelection(min, max, 1, -64, 320, (x, y, z) -> y <= -59);
        assertEquals(new BlockPos3i(189, -60, 219), grown1[0]);
        assertEquals(new BlockPos3i(191, -59, 221), grown1[1]);

        BlockPos3i[] grown3 = SelectionOperations.growSelection(min, max, 3, -64, 320, (x, y, z) -> y <= -59);
        assertEquals(new BlockPos3i(187, -62, 217), grown3[0]);
        assertEquals(new BlockPos3i(193, -59, 223), grown3[1]);
    }

    @Test
    void growSelectionRespectsWorldBottomBoundary() {
        BlockPos3i min = new BlockPos3i(0, -64, 0);
        BlockPos3i max = new BlockPos3i(0, -64, 0);

        BlockPos3i[] grown = SelectionOperations.growSelection(min, max, 2, -64, 320, (x, y, z) -> true);
        assertEquals(-64, grown[0].getY());
        assertEquals(-62, grown[1].getY());
    }
}
