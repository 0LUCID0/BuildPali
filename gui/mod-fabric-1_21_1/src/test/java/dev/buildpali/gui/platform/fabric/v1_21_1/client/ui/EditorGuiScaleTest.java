package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks editor GUI scale steps, clamping and labels, and the integer/even fallback for bitmap and Unicode fonts.
 */
class EditorGuiScaleTest {

    @Test
    void quantizeSnapsToFivePercentStepsAndClamps() {
        assertEquals(0.0, EditorGuiScale.quantize(0.0));
        assertEquals(0.0, EditorGuiScale.quantize(-1.0));
        assertEquals(1.0, EditorGuiScale.quantize(0.5));
        assertEquals(1.0, EditorGuiScale.quantize(0.75));
        assertEquals(1.2, EditorGuiScale.quantize(1.21), 1e-9);
        assertEquals(1.55, EditorGuiScale.quantize(1.54), 1e-9);
        assertEquals(4.0, EditorGuiScale.quantize(5.0));
    }

    @Test
    void formatScaleAvoidsRedundantTrailingZeros() {
        assertEquals("Auto", EditorGuiScale.formatScale(0.0));
        assertEquals("1x", EditorGuiScale.formatScale(1.0));
        assertEquals("1.05x", EditorGuiScale.formatScale(1.05));
        assertEquals("1.3x", EditorGuiScale.formatScale(1.3));
        assertEquals("2x", EditorGuiScale.formatScale(2.0));
        assertEquals("2.65x", EditorGuiScale.formatScale(2.65));
    }

    @Test
    void autoKeepsControlsReadableAndGivesBigScreensRoom() {
        Object[][] cases = {
            {640, 360, 1.0}, {854, 480, 1.15}, {1024, 576, 1.4}, {1280, 720, 1.5}, {1600, 900, 1.5},
            {1920, 1080, 1.5}, {1920, 1200, 1.5}, {2560, 1440, 2.0}, {2560, 1377, 2.0}, {3440, 1440, 2.0},
            {3840, 2160, 3.0}, {5120, 2880, 4.0}};
        for (Object[] c : cases) {
            assertEquals((double) c[2], EditorGuiScale.resolve(0.0, (int) c[0], (int) c[1], true, true), 1e-9, c[0] + "x" + c[1]);
        }
    }

    @Test
    void autoNeverLeavesLessThanTheSmallestWorkspace() {
        for (int h = 360; h <= 2160; h += 7) {
            int w = h * 16 / 9 + 1;
            double scale = EditorGuiScale.resolve(0.0, w, h, true, true);
            assertTrue(w / scale >= EditorGuiScale.MIN_W - 1e-6 && h / scale >= EditorGuiScale.MIN_H - 1e-6, w + "x" + h + " at " + scale);
        }
    }

    @Test
    void explicitFractionalScaleClampsToMinAndWindowFloor() {
        // Below 1.0x clamps up to 1.0x to prevent Hangul stroke drop
        assertEquals(1.0, EditorGuiScale.resolve(0.75, 854, 480, true, false), 1e-9);
        // 854x480 max allowed for 320x240 floor is 2.0x (480 / 240 = 2.0)
        assertEquals(1.75, EditorGuiScale.resolve(1.75, 854, 480, true, false), 1e-9);
        assertEquals(2.0, EditorGuiScale.resolve(3.0, 854, 480, true, false), 1e-9);
        // 1920x1080 supports fine 0.05x steps
        assertEquals(2.15, EditorGuiScale.resolve(2.15, 1920, 1080, true, false), 1e-9);
    }

    @Test
    void legacyBitmapFontFallsBackToIntegerAndEvenForUnicode() {
        assertEquals(2.0, EditorGuiScale.resolve(0.0, 1920, 1080, false, true));
        assertEquals(2.0, EditorGuiScale.resolve(3.0, 1920, 1080, false, true));
        assertEquals(3.0, EditorGuiScale.resolve(3.0, 1920, 1080, false, false));
    }
}
