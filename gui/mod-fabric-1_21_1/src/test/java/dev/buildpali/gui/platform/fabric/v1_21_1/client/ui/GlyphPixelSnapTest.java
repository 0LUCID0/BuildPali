package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks that text at fractional GUI scales lands on whole pixels, moves a line as one, and leaves whole scales
 * unchanged.
 */
class GlyphPixelSnapTest {

    private static double screen(float pen, float edge, float axisScale, float translate, double guiScale) {
        return ((double) axisScale * (pen + edge) + translate) * guiScale;
    }

    private static void assertWholePixel(double screen) {
        assertEquals(Math.rint(screen), screen, 1e-3, "glyph edge on screen pixel " + screen);
    }

    @Test
    void halfPixelEdgeLandsOnAWholePixel() {
        // logical 10 at 1.25x is screen 12.5: the case that cut each glyph's right column
        float pen = GlyphPixelSnap.snap(10f, 0f, 1f, 0f, 1.25);
        assertWholePixel(screen(pen, 0f, 1f, 0f, 1.25));
        assertEquals(10f, pen, 1f / 1.25f, "moves by under one screen pixel");
    }

    @Test
    void everyGlyphOfALineMovesTheSameWay() {
        // advances that are whole screen pixels (7 px at 1.25x) keep their spacing after snapping
        double scale = 1.25;
        float advance = 7f / 1.25f;
        float edge = 1f / 1.25f;
        float pen = 10f;
        double previous = Double.NaN;
        for (int i = 0; i < 40; i++, pen += advance) {
            double snapped = screen(GlyphPixelSnap.snap(pen, edge, 1f, 0f, scale), edge, 1f, 0f, scale);
            assertWholePixel(snapped);
            if (!Double.isNaN(previous)) assertEquals(7.0, snapped - previous, 1e-3, "glyph " + i);
            previous = snapped;
        }
    }

    @Test
    void matrixTranslationAndScaleAreCounted() {
        float pen = GlyphPixelSnap.snap(3.3f, 0.4f, 0.8f, 17.1f, 1.5);
        assertWholePixel(screen(pen, 0.4f, 0.8f, 17.1f, 1.5));
    }

    @Test
    void wholePixelsAndUnusableMatricesStayPut() {
        assertEquals(8f, GlyphPixelSnap.snap(8f, 0f, 1f, 0f, 1.25)); // 8 * 1.25 = 10
        assertEquals(3.3f, GlyphPixelSnap.snap(3.3f, 0f, -1f, 0f, 1.25));
        assertEquals(3.3f, GlyphPixelSnap.snap(3.3f, 0f, 0f, 0f, 1.25));
        assertEquals(3.3f, GlyphPixelSnap.snap(3.3f, 0f, 1f, 0f, 0.0));
    }

    @Test
    void onlyFractionalScalesSnap() {
        assertFalse(GlyphPixelSnap.isFractional(1.0));
        assertFalse(GlyphPixelSnap.isFractional(2.0));
        assertFalse(GlyphPixelSnap.isFractional(0.0));
        assertTrue(GlyphPixelSnap.isFractional(1.25));
        assertTrue(GlyphPixelSnap.isFractional(2.65));
    }
}
