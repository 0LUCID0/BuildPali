package dev.buildpali.core.logic.texture;

import dev.buildpali.core.logic.edit.Oklab;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Pins that shifting a palette by its anchor moves the other blocks by the same lightness, warmth and roughness change.
 */
class PaletteShiftTest {

    private static FaceFeatures lab(double l, double a, double b) {
        int[] px = new int[256];
        Arrays.fill(px, 0xFF000000 | Oklab.toRgb(l, a, b));
        return TextureFeatures.compute(new int[][]{px}, 16);
    }

    private static FaceFeatures noisy(double l, double spread, long seed) {
        Random r = new Random(seed);
        int[] px = new int[256];
        for (int i = 0; i < 256; i++) px[i] = 0xFF000000 | Oklab.toRgb(l + (r.nextDouble() * 2 - 1) * spread, 0, 0);
        return TextureFeatures.compute(new int[][]{px}, 16);
    }

    @Test
    void aDarkerAnchorDarkensTheOthersByAsMuch() {
        // stone 60 becomes 40: a lighter block at 80 should become the 60 one, not stay or jump to 40
        List<FaceFeatures> candidates = Arrays.asList(lab(80, 0, 0), lab(60, 0, 0), lab(40, 0, 0), lab(20, 0, 0));
        assertEquals(1, PaletteShift.pick(lab(80, 0, 0), lab(60, 0, 0), lab(40, 0, 0), candidates));
        // and a darker one at 40 to the 20 one
        assertEquals(3, PaletteShift.pick(lab(40, 0, 0), lab(60, 0, 0), lab(40, 0, 0), candidates));
    }

    @Test
    void aWarmerAnchorWarmsTheOthers() {
        // grey 60 becomes a warm 60: a lighter grey 75 should become the warm 75, not the grey 75
        FaceFeatures warm75 = lab(75, 6, 10), grey75 = lab(75, 0, 0), warm60 = lab(60, 6, 10);
        assertEquals(0, PaletteShift.pick(grey75, lab(60, 0, 0), warm60, Arrays.asList(warm75, grey75, warm60)));
    }

    @Test
    void roughnessMovesWithTheAnchor() {
        // a smooth anchor becomes a rough one of the same colour: a smooth source picks the rough look-alike
        FaceFeatures smooth = lab(55, 0, 0), rough = noisy(55, 10, 1);
        FaceFeatures smoothSource = lab(70, 0, 0), smoothCandidate = lab(70, 0, 0), roughCandidate = noisy(70, 10, 2);
        List<FaceFeatures> candidates = Arrays.asList(smoothCandidate, roughCandidate);
        assertEquals(1, PaletteShift.pick(smoothSource, smooth, rough, candidates));
        // the control: with the anchor staying smooth, the smooth one
        assertEquals(0, PaletteShift.pick(smoothSource, smooth, lab(55, 0, 0), candidates));
    }

    @Test
    void nothingToPickFromIsMinusOne() {
        assertEquals(-1, PaletteShift.pick(lab(50, 0, 0), lab(50, 0, 0), lab(40, 0, 0), Arrays.asList(null, null)));
    }
}
