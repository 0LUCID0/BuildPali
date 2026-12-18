package dev.buildpali.core.platform.fabric.v1_21_1.util;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Verifies {@link SkyShadowPrezero#darkColumns}: only columns REACH steps from every light entry count as dark.
 */
class SkyShadowPrezeroTest {

    private static final int W = 40;

    private static int[] terrainWithRoof(int roofFrom, int roofTo) {
        int[] surface = new int[W * W];
        for (int z = 0; z < W; z++) {
            for (int x = 0; x < W; x++) {
                boolean roof = x >= roofFrom && x <= roofTo && z >= roofFrom && z <= roofTo;
                surface[z * W + x] = roof ? 100 : 64;
            }
        }
        return surface;
    }

    private static boolean[] allSealed() {
        boolean[] sealed = new boolean[W * W];
        Arrays.fill(sealed, true);
        return sealed;
    }

    @Test
    void onlyTheCoreFourteenStepsInsideTheRoofEdgeIsDark() {
        boolean[] dark = SkyShadowPrezero.darkColumns(terrainWithRoof(5, 34), allSealed(), W, W);
        int count = 0;
        for (int z = 0; z < W; z++) {
            for (int x = 0; x < W; x++) {
                boolean expected = x >= 19 && x <= 20 && z >= 19 && z <= 20;
                assertEquals(expected, dark[z * W + x], "column " + x + "," + z);
                if (dark[z * W + x]) count++;
            }
        }
        assertEquals(4, count);
    }

    @Test
    void anUnsealedSurfaceBlockLetsLightInAndClearsItsSurroundings() {
        boolean[] sealed = allSealed();
        sealed[20 * W + 20] = false;
        boolean[] dark = SkyShadowPrezero.darkColumns(terrainWithRoof(5, 34), sealed, W, W);
        for (boolean d : dark) assertFalse(d);
    }

    @Test
    void aLowerNeighbourSurfaceInsideTheRoofIsAnEntry() {
        int[] surface = terrainWithRoof(0, 39);
        surface[20 * W + 5] = 90;
        boolean[] dark = SkyShadowPrezero.darkColumns(surface, allSealed(), W, W);
        // Neighbours of the dip are entries; a column 13 steps from them stays lit, 14 steps is dark.
        assertFalse(dark[20 * W + 5 + 14]);
        assertEquals(true, dark[20 * W + 5 + 15]);
    }
}
