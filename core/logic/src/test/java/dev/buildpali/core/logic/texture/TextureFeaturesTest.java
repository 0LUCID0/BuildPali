package dev.buildpali.core.logic.texture;

import dev.buildpali.core.logic.edit.Oklab;
import org.junit.jupiter.api.Test;

import java.util.Random;
import java.util.function.IntBinaryOperator;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.HashSet;
import java.util.Set;

/**
 * Pins the texture measures (linear-light colour, stripes, seams, borders, edge bands) and that pack resolution does not move them.
 */
class TextureFeaturesTest {

    private static final int DARK = 0xFF404040, LIGHT = 0xFFC0C0C0, MID = 0xFF808080;

    private static int[] picture(int size, IntBinaryOperator px) {
        int[] out = new int[size * size];
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) out[y * size + x] = px.applyAsInt(x, y);
        return out;
    }

    private static FaceFeatures measure(int size, IntBinaryOperator px) {
        return TextureFeatures.compute(new int[][]{picture(size, px)}, size);
    }

    private static int ring(int x, int y, int n) {
        return Math.min(Math.min(x, y), Math.min(n - 1 - x, n - 1 - y));
    }

    private static int grey(int v) {
        return 0xFF000000 | (v << 16) | (v << 8) | v;
    }

    @Test
    void aFlatColourHasNoPattern() {
        FaceFeatures f = measure(16, (x, y) -> MID);
        assertEquals(0x808080, f.rgb);
        assertEquals(0, f.dGlobal, 1e-4);
        assertEquals(0, f.dLocal, 1e-4);
        assertEquals(0, f.sSeam, 1e-4);
        assertEquals(0, f.pPeriod, 1e-6);
        assertEquals(0, f.bevel);
        assertEquals(0, f.aOpen, 1e-9);
        assertEquals(0, f.flags);
    }

    @Test
    void theColourIsTheMeanOfTheLight() {
        // a black and white checker reads as sRGB 188 from afar, not 128
        FaceFeatures f = measure(16, (x, y) -> (x + y) % 2 == 0 ? 0xFF000000 : 0xFFFFFFFF);
        assertEquals(0xBCBCBC, f.rgb);
        assertEquals(100, f.dLocal, 0.01, "every neighbour pair is black against white");
    }

    @Test
    void patternMeasuresDoNotDependOnThePackResolution() {
        Random rnd = new Random(7);
        int[] base = new int[256];
        for (int i = 0; i < 256; i++) base[i] = grey(60 + rnd.nextInt(120));
        FaceFeatures at16 = TextureFeatures.compute(new int[][]{base}, 16);
        // the same picture with every pixel doubled, as a 32x pack would draw it
        FaceFeatures at32 = measure(32, (x, y) -> base[(y / 2) * 16 + x / 2]);
        assertEquals(at16.dLocal, at32.dLocal, 1e-3);
        assertEquals(at16.dGlobal, at32.dGlobal, 1e-3);
        assertEquals(at16.sSeam, at32.sSeam, 1e-3);
        assertEquals(at16.rgb, at32.rgb);
        // at its own resolution half the neighbour pairs are the same pixel: the fine measure sees that
        assertEquals(at16.dLocal, at16.dFine, 1e-6, "16 pixels: fine is the 16x16 measure");
        assertEquals(at16.dLocal / 2, at32.dFine, at16.dLocal * 0.05);
        // an 8x8 picture spreads each pixel over 2x2 cells
        FaceFeatures at8 = measure(8, (x, y) -> (x + y) % 2 == 0 ? DARK : LIGHT);
        FaceFeatures blocks16 = measure(16, (x, y) -> ((x / 2) + (y / 2)) % 2 == 0 ? DARK : LIGHT);
        assertEquals(blocks16.dLocal, at8.dLocal, 1e-3);
    }

    @Test
    void stripesRepeatAtTheirPeriod() {
        FaceFeatures stripes = measure(16, (x, y) -> (x / 2) % 2 == 0 ? DARK : LIGHT);
        assertEquals(4, stripes.periodShift);
        assertEquals(1, stripes.pPeriod, 1e-6);
        // the same stripes lying down repeat along y
        FaceFeatures rows = measure(16, (x, y) -> (y / 2) % 2 == 0 ? DARK : LIGHT);
        assertEquals(4, rows.periodShift);
        // bricks: rows of 4 with a mortar line, every other row offset by half
        FaceFeatures bricks = measure(16, (x, y) -> y % 4 == 3 || (x + (y / 4 % 2) * 4) % 8 == 7 ? DARK : LIGHT);
        assertTrue(bricks.pPeriod > 0.5, "bricks repeat: " + bricks.pPeriod + " at " + bricks.periodShift);
        Random rnd = new Random(3);
        FaceFeatures noise = measure(16, (x, y) -> grey(60 + rnd.nextInt(120)));
        assertTrue(noise.pPeriod < 0.5, "noise has no strong repeat: " + noise.pPeriod);
    }

    @Test
    void aHardWrapShowsAsASeam() {
        // lightness rising left to right: smooth inside, a jump from the last column back to the first
        FaceFeatures ramp = measure(16, (x, y) -> grey(40 + x * 12));
        assertTrue(ramp.sSeam > 5 * ramp.dLocal, "seam " + ramp.sSeam + " vs inside " + ramp.dLocal);
        FaceFeatures flat = measure(16, (x, y) -> MID);
        assertEquals(0, flat.sSeam, 1e-6);
    }

    @Test
    void bordersAreFoundByWidth() {
        FaceFeatures one = measure(16, (x, y) -> ring(x, y, 16) < 1 ? LIGHT : MID);
        assertEquals(1, one.bevel);
        assertTrue(one.dLocal > 0);
        assertEquals(0, one.dInternal, 1e-4, "inside the border the face is flat");
        assertFalse(one.has(FaceFeatures.FLAG_PANEL));

        FaceFeatures two = measure(16, (x, y) -> ring(x, y, 16) < 2 ? DARK : MID);
        assertEquals(2, two.bevel);
        assertTrue(two.has(FaceFeatures.FLAG_PANEL));
        assertEquals(0, two.dInternal, 1e-4);

        FaceFeatures frame = measure(16, (x, y) -> ring(x, y, 16) < 3 ? DARK : LIGHT);
        assertEquals(3, frame.bevel);
        assertTrue(frame.has(FaceFeatures.FLAG_FRAME));
        assertEquals(frame.dLocal, frame.dInternal, 1e-6, "a frame keeps its border");
        assertEquals(Oklab.fromRgb(DARK & 0xFFFFFF)[0], frame.frameBorder[0], 0.1);
        assertEquals(Oklab.fromRgb(LIGHT & 0xFFFFFF)[0], frame.frameInner[0], 0.1);
        assertNull(one.frameBorder);
    }

    @Test
    void noiseAndMixedRingsAreNotBorders() {
        Random rnd = new Random(11);
        // strong noise: most edge cells are far from the mean, but on both sides
        FaceFeatures noise = measure(16, (x, y) -> grey(30 + rnd.nextInt(200)));
        assertEquals(0, noise.bevel);
        // an outer ring half lighter, half darker
        FaceFeatures mixed = measure(16, (x, y) -> ring(x, y, 16) == 0 ? (x < 8 ? LIGHT : DARK) : MID);
        assertEquals(0, mixed.bevel);
    }

    @Test
    void seeThroughPixelsOnlyCountAsOpen() {
        FaceFeatures f = measure(16, (x, y) -> x < 8 ? 0x00FF0000 : MID);
        assertEquals(0.5, f.aOpen, 1e-9);
        assertTrue(f.has(FaceFeatures.FLAG_OPEN));
        assertEquals(0x808080, f.rgb, "the invisible red is not in the colour");
        assertEquals(0, f.dLocal, 1e-4);
        assertNull(f.cell(0, 0));
        assertNotNull(f.cell(15, 0));
    }

    @Test
    void framesAreAveragedAndTheirChangeKept() {
        int[] a = picture(16, (x, y) -> DARK), b = picture(16, (x, y) -> LIGHT);
        FaceFeatures f = TextureFeatures.compute(new int[][]{a, b}, 16);
        assertTrue(f.has(FaceFeatures.FLAG_ANIMATED));
        assertEquals(Oklab.distance(DARK & 0xFFFFFF, LIGHT & 0xFFFFFF), f.dAnim, 0.01);
        Oklab.Mean m = new Oklab.Mean();
        m.add(0x40, 0x40, 0x40);
        m.add(0xC0, 0xC0, 0xC0);
        assertEquals(m.rgb(), f.rgb);
        assertEquals(0, measure(16, (x, y) -> DARK).dAnim, 1e-9);
    }

    @Test
    void edgeBandsReadFromTheEdgeInwards() {
        FaceFeatures f = measure(16, (x, y) -> y == 0 ? LIGHT : x == 15 ? DARK : MID);
        float light = (float) Oklab.fromRgb(LIGHT & 0xFFFFFF)[0], mid = (float) Oklab.fromRgb(MID & 0xFFFFFF)[0];
        float dark = (float) Oklab.fromRgb(DARK & 0xFFFFFF)[0];
        float[] top = f.edgeBand(FaceFeatures.Edge.TOP, 2);
        assertEquals(16 * 2 * 3, top.length);
        assertEquals(light, top[0], 0.01);      // along 0, depth 0: the top row
        assertEquals(mid, top[3], 0.01);        // along 0, depth 1: one row in
        float[] right = f.edgeBand(FaceFeatures.Edge.RIGHT, 1);
        assertEquals(light, right[0], 0.01);    // the top-right corner belongs to the top row
        assertEquals(dark, right[3], 0.01);     // then down the right column
        assertArrayEquals(new float[]{top[0], top[1], top[2]}, f.cell(0, 0), 1e-6f);
    }

    @Test
    void refusesWrongSizes() {
        assertThrows(IllegalArgumentException.class, () -> TextureFeatures.compute(new int[][]{new int[10]}, 16));
        assertThrows(IllegalArgumentException.class, () -> TextureFeatures.compute(new int[0][], 16));
    }

    @Test
    void sparseSpotsShowInThePeakAndTheSkew() {
        // 12 of 256 cells white on a flat red: the mean distance stays small, the 95th percentile doesn't
        Set<Integer> spots = new HashSet<>();
        for (int i = 0; i < 12; i++) spots.add(i * 21 + 3);
        FaceFeatures spotted = measure(16, (x, y) -> spots.contains(y * 16 + x) ? 0xFFF0F0F0 : 0xFFC03030);
        assertTrue(spotted.dPeak > 4 * spotted.dGlobal, "peak " + spotted.dPeak + " vs mean " + spotted.dGlobal);
        assertTrue(spotted.lSkew > 2, "a few much lighter cells: skew " + spotted.lSkew);
        assertTrue(spotted.contrast() > spotted.dGlobal + 2, "the spots count in the contrast: " + spotted.contrast());
        // dark mortar lines: skewed the other way; even noise: about none; flat: none
        FaceFeatures mortar = measure(16, (x, y) -> y % 4 == 3 ? 0xFF303030 : 0xFFA0A0A0);
        assertTrue(mortar.lSkew < -0.8, "mortar skew " + mortar.lSkew);
        Random r = new Random(5);
        FaceFeatures noise = measure(16, (x, y) -> grey(80 + r.nextInt(80)));
        assertTrue(Math.abs(noise.lSkew) < 0.5, "noise skew " + noise.lSkew);
        FaceFeatures flat = measure(16, (x, y) -> MID);
        assertEquals(0, flat.dPeak, 1e-6);
        assertEquals(0, flat.lSkew, 1e-9);
        assertEquals(0, flat.contrast(), 1e-6);
        // even noise: the mean already says it, the peak adds nothing
        assertEquals(noise.dGlobal, noise.contrast(), 1e-6);
    }
}
