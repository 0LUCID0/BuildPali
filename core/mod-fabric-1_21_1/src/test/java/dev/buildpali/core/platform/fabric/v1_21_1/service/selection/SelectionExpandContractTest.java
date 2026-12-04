package dev.buildpali.core.platform.fabric.v1_21_1.service.selection;

import dev.buildpali.api.world.BlockPos3i;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Pins that expand and contract move the named face whichever corner is pos1, and that contract never flips the box.
 */
class SelectionExpandContractTest {

    private static String box(BlockPos3i[] b) {
        return b[0].getX() + "," + b[0].getY() + "," + b[0].getZ() + " " + b[1].getX() + "," + b[1].getY() + "," + b[1].getZ();
    }

    @Test
    void expandEastMovesTheEastFaceWhicheverCornerIsPos1() {
        int[] east2 = { 2, 0, 0 };
        // made low to high, and high to low (pos1 east of pos2): both grow on the east
        assertEquals("0,0,0 7,4,4", box(SelectionOperations.expandBox(BlockPos3i.of(0, 0, 0), BlockPos3i.of(5, 4, 4), east2)));
        assertEquals("0,0,0 7,4,4", box(SelectionOperations.expandBox(BlockPos3i.of(5, 4, 4), BlockPos3i.of(0, 0, 0), east2)));
    }

    @Test
    void expandDownMovesTheBottom() {
        assertEquals("0,-3,0 5,4,4", box(SelectionOperations.expandBox(BlockPos3i.of(5, 4, 4), BlockPos3i.of(0, 0, 0), new int[]{ 0, -3, 0 })));
    }

    @Test
    void contractEastPullsTheEastFaceInWhicheverCornerIsPos1() {
        int[] east2 = { 2, 0, 0 };
        assertEquals("0,0,0 3,4,4", box(SelectionOperations.contractBox(BlockPos3i.of(5, 4, 4), BlockPos3i.of(0, 0, 0), east2)));
    }

    @Test
    void contractNeverTurnsTheBoxInsideOut() {
        // 6 wide, pulled in 20: it stops at one block on the west face
        assertEquals("0,0,0 0,4,4", box(SelectionOperations.contractBox(BlockPos3i.of(0, 0, 0), BlockPos3i.of(5, 4, 4), new int[]{ 20, 0, 0 })));
    }
}
