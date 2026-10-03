package dev.buildpali.core.logic.clipboard.transform;

import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform.Rotation;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform.RotationAxis;
import dev.buildpali.core.logic.clipboard.transform.ClipboardTransform.TransformedClipboard;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Rotation by any angle: each turned cell takes its nearest source cell; states the nearest quarter turn. */
class ClipboardFreeRotationTest {

    private static TransformedClipboard solid(int w, int h, int l, String state) {
        TransformedClipboard c = new TransformedClipboard(w, h, l);
        for (int x = 0; x < w; x++) for (int y = 0; y < h; y++) for (int z = 0; z < l; z++) c.setBlock(x, y, z, state);
        return c;
    }

    @Test
    void aQuarterTurnIsTheExactRotation() {
        TransformedClipboard src = new TransformedClipboard(3, 1, 2);
        src.setBlock(2, 0, 1, "minecraft:gold_block");
        TransformedClipboard free = ClipboardTransform.rotateFree(src, RotationAxis.Y, 90.0, ClipboardTransform.DEFAULT_STATES);
        TransformedClipboard exact = ClipboardTransform.rotate(src, RotationAxis.Y, Rotation.CW_90, ClipboardTransform.DEFAULT_STATES);
        assertEquals(exact.getWidth(), free.getWidth());
        assertEquals(exact.getLength(), free.getLength());
        assertEquals("minecraft:gold_block", free.getBlock(0, 0, 2));
    }

    @Test
    void fortyFiveDegreesLaysARowOnTheDiagonal() {
        TransformedClipboard row = solid(9, 1, 1, "minecraft:stone");
        TransformedClipboard t = ClipboardTransform.rotateFree(row, RotationAxis.Y, 45.0, ClipboardTransform.DEFAULT_STATES);
        assertArrayEquals(new int[]{7, 1, 7}, ClipboardTransform.freeRotatedSize(9, 1, 1, RotationAxis.Y, 45.0));
        int cells = 0;
        for (int x = 0; x < t.getWidth(); x++) {
            for (int z = 0; z < t.getLength(); z++) {
                if (!"minecraft:air".equals(t.getBlock(x, 0, z))) {
                    cells++;
                    assertTrue(Math.abs(x - z) <= 1, "off the diagonal at " + x + "," + z);   // east turned towards south
                }
            }
        }
        assertTrue(cells >= 7, "the row kept its length: " + cells);
    }

    @Test
    void aSolidBlockTurnedHasNoHoles() {
        // a 6 x 6 square turned 30 degrees: every turned cell whose source is inside the square is filled
        TransformedClipboard sq = solid(6, 1, 6, "minecraft:stone");
        TransformedClipboard t = ClipboardTransform.rotateFree(sq, RotationAxis.Y, 30.0, ClipboardTransform.DEFAULT_STATES);
        int[] size = {t.getWidth(), 1, t.getLength()};
        for (int x = 0; x < size[0]; x++) {
            for (int z = 0; z < size[2]; z++) {
                int[] src = ClipboardTransform.freeSource(x, 0, z, new int[]{6, 1, 6}, size, RotationAxis.Y, 30.0);
                assertEquals(src != null, !"minecraft:air".equals(t.getBlock(x, 0, z)), x + "," + z);
            }
        }
    }

    @Test
    void statesTakeTheNearestQuarterTurn() {
        TransformedClipboard one = new TransformedClipboard(1, 1, 1);
        one.setBlock(0, 0, 0, "minecraft:oak_stairs[facing=east]");
        assertEquals("minecraft:oak_stairs[facing=east]",
            ClipboardTransform.rotateFree(one, RotationAxis.Y, 30.0, ClipboardTransform.DEFAULT_STATES).getBlock(0, 0, 0));
        assertEquals("minecraft:oak_stairs[facing=south]",
            ClipboardTransform.rotateFree(one, RotationAxis.Y, 60.0, ClipboardTransform.DEFAULT_STATES).getBlock(0, 0, 0));
    }

    @Test
    void aTurnAboutXStandsAColumnOnItsSide() {
        TransformedClipboard col = solid(1, 5, 1, "minecraft:stone");
        TransformedClipboard t = ClipboardTransform.rotateFree(col, RotationAxis.X, 90.0 - 1e-12, ClipboardTransform.DEFAULT_STATES);
        assertEquals(5, t.getLength());
        assertEquals(1, t.getHeight());
    }
}
