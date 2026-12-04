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
    void autoFractionalModernFontTargetsUniform960x540AcrossResolutions() {
        // 854x480 -> floored at 1.0x (854x480)
        assertEquals(1.0, EditorGuiScale.resolve(0.0, 854, 480, true, true), 1e-9);
        // 1024x576 -> 1.05x (976x549)
        assertEquals(1.05, EditorGuiScale.resolve(0.0, 1024, 576, true, true), 1e-9);
        // 1280x720 -> 1.30x (985x554)
        assertEquals(1.3, EditorGuiScale.resolve(0.0, 1280, 720, true, true), 1e-9);
        // 1600x900 -> 1.65x (970x546)
        assertEquals(1.65, EditorGuiScale.resolve(0.0, 1600, 900, true, true), 1e-9);
        // 1920x1080 -> 2.00x (960x540)
        assertEquals(2.0, EditorGuiScale.resolve(0.0, 1920, 1080, true, true), 1e-9);
        // 2560x1440 -> 2.65x (967x544)
        assertEquals(2.65, EditorGuiScale.resolve(0.0, 2560, 1440, true, true), 1e-9);
        // 3840x2160 -> 4.00x (960x540)
        assertEquals(4.0, EditorGuiScale.resolve(0.0, 3840, 2160, true, true), 1e-9);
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
