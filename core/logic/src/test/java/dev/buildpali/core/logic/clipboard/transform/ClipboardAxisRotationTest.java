package dev.buildpali.core.logic.clipboard.transform;

import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform.Rotation;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform.RotationAxis;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import java.util.Arrays;

/** Rotation about X and Z: cells, sizes and block states, each a quarter turn of its own plane as the Y turn is. */
class ClipboardAxisRotationTest {

    @Test
    void yIsTheOldRotation() {
        // a 3 x 1 x 2 clipboard: (2, 0, 1) -> (L-1-z, y, x) = (0, 0, 2) as rotate(Rotation) maps it
        assertArrayEquals(new int[]{0, 0, 2}, ClipboardTransform.rotatedPosition(2, 0, 1, 3, 1, 2, RotationAxis.Y, Rotation.CW_90));
        assertArrayEquals(new int[]{2, 1, 3}, ClipboardTransform.rotatedSize(3, 1, 2, RotationAxis.Y, Rotation.CW_90));
    }

    @Test
    void xTurnsUpToSouth() {
        // a column 1 wide, 3 tall, 1 long, about X a quarter: 1 wide, 1 tall, 3 long; its top cell at the south end
        assertArrayEquals(new int[]{1, 1, 3}, ClipboardTransform.rotatedSize(1, 3, 1, RotationAxis.X, Rotation.CW_90));
        assertArrayEquals(new int[]{0, 0, 2}, ClipboardTransform.rotatedPosition(0, 2, 0, 1, 3, 1, RotationAxis.X, Rotation.CW_90));
        assertEquals("minecraft:observer[facing=south]",
            ClipboardTransform.rotateAboutHorizontal("minecraft:observer[facing=up]", RotationAxis.X, Rotation.CW_90));
        assertEquals("minecraft:oak_log[axis=z]",
            ClipboardTransform.rotateAboutHorizontal("minecraft:oak_log[axis=y]", RotationAxis.X, Rotation.CW_90));
    }

    @Test
    void zTurnsEastToUp() {
        // a row 3 wide along X, about Z a quarter: 3 tall; its east cell on top
        assertArrayEquals(new int[]{1, 3, 1}, ClipboardTransform.rotatedSize(3, 1, 1, RotationAxis.Z, Rotation.CW_90));
        assertArrayEquals(new int[]{0, 2, 0}, ClipboardTransform.rotatedPosition(2, 0, 0, 3, 1, 1, RotationAxis.Z, Rotation.CW_90));
        assertEquals("minecraft:observer[facing=up]",
            ClipboardTransform.rotateAboutHorizontal("minecraft:observer[facing=east]", RotationAxis.Z, Rotation.CW_90));
        assertEquals("minecraft:oak_log[axis=y]",
            ClipboardTransform.rotateAboutHorizontal("minecraft:oak_log[axis=x]", RotationAxis.Z, Rotation.CW_90));
    }

    @Test
    void aHalfTurnTurnsTopAndBottomOver() {
        String turned = ClipboardTransform.rotateAboutHorizontal("minecraft:oak_stairs[facing=north,half=bottom]", RotationAxis.X, Rotation.CW_180);
        assertEquals("minecraft:oak_stairs[facing=south,half=top]", sorted(turned));
        assertEquals("minecraft:stone_slab[type=top]",
            ClipboardTransform.rotateAboutHorizontal("minecraft:stone_slab[type=bottom]", RotationAxis.Z, Rotation.CW_180));
    }

    @Test
    void fourQuartersAreWhereItStarted() {
        for (RotationAxis axis : RotationAxis.values()) {
            int[] p = {1, 2, 3};
            int[] d = {4, 5, 6};
            for (int i = 0; i < 4; i++) {
                p = ClipboardTransform.rotatedPosition(p[0], p[1], p[2], d[0], d[1], d[2], axis, Rotation.CW_90);
                d = ClipboardTransform.rotatedSize(d[0], d[1], d[2], axis, Rotation.CW_90);
            }
            assertArrayEquals(new int[]{1, 2, 3}, p, axis.name());
            assertArrayEquals(new int[]{4, 5, 6}, d, axis.name());
        }
    }

    /** "id[b=..,a=..]" with its properties in name order (the map's order isn't the point here). */
    private static String sorted(String state) {
        int open = state.indexOf('[');
        String[] kv = state.substring(open + 1, state.length() - 1).split(",");
        Arrays.sort(kv);
        return state.substring(0, open) + "[" + String.join(",", kv) + "]";
    }

    /** An entity in the middle of a cell stays in the middle of the cell its block goes to. */
    @Test
    void pointsTurnWithTheirCells() {
        int[] size = {4, 2, 3};
        for (ClipboardTransform.RotationAxis axis : ClipboardTransform.RotationAxis.values()) {
            for (int degrees = 0; degrees < 360; degrees += 90) {
                ClipboardTransform.Rotation r = ClipboardTransform.Rotation.fromDegrees(degrees);
                int[] turned = ClipboardTransform.rotatedSize(4, 2, 3, axis, r);
                int[] cell = ClipboardTransform.rotatedPosition(3, 1, 0, 4, 2, 3, axis, r);
                double[] p = ClipboardTransform.turnedPoint(new double[]{3.5, 1.5, 0.5}, size, turned, axis, degrees);
                for (int i = 0; i < 3; i++) {
                    assertEquals(cell[i] + 0.5, p[i], 1e-9, axis + " " + degrees + " coordinate " + i);
                }
            }
        }
    }

    @Test
    void aPointTurnsAnyAngleAboutTheMiddle() {
        double[] p = ClipboardTransform.turnedPoint(new double[]{3, 0, 1}, new int[]{4, 1, 2}, new int[]{4, 1, 4},
            ClipboardTransform.RotationAxis.Y, 30);
        assertArrayEquals(new double[]{2 + Math.cos(Math.PI / 6), 0, 2.5}, p, 1e-9);
    }
}
