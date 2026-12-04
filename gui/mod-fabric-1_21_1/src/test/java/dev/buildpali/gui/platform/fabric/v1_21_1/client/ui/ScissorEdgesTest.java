package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

/**
 * Checks that a panel body's clip area starts right under its header at fractional scales and is unchanged at whole
 * scales.
 */
class ScissorEdgesTest {

    @Test
    void rightActivityBarReachesTheWindowEdgeAt125() {
        // x 951 width 26 in a 977-wide GUI over 1221 pixels: truncated, it stopped at pixel 1219
        int[] r = ScissorEdges.toWindow(951, 28, 26, 522, 1.25, 1221, 687);
        assertArrayEquals(new int[] { 1189, 687 - 687, 1221 - 1189, 687 - 35 }, r);
    }

    @Test
    void bodyStartsRightUnderTheHeader() {
        // header 0..28 logical = pixels 0..35: the body clip starts at pixel 35, not 36
        int[] r = ScissorEdges.toWindow(0, 28, 100, 100, 1.25, 1221, 687);
        int top = 687 - r[1] - r[3];
        assertArrayEquals(new int[] { 35 }, new int[] { top });
    }

    @Test
    void wholeScaleIsUnchanged() {
        assertArrayEquals(new int[] { 20, 400 - 80, 60, 40 }, ScissorEdges.toWindow(10, 20, 30, 20, 2.0, 800, 400));
    }
}
