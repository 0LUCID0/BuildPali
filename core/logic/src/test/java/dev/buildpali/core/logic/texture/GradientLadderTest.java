package dev.buildpali.core.logic.texture;

import dev.buildpali.core.logic.edit.Oklab;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins how a gradient picks its middle blocks: even colour steps, a matching surface, no visible seams, no dip through grey.
 */
class GradientLadderTest {

    /** A flat face of Oklab lightness {@code l} (grey). */
    private static FaceFeatures grey(double l) {
        int rgb = Oklab.toRgb(l, 0, 0);
        int[] px = new int[256];
        Arrays.fill(px, 0xFF000000 | rgb);
        return TextureFeatures.compute(new int[][]{px}, 16);
    }

    /** A face of lightness about {@code l} with ±{@code spread} noise. */
    private static FaceFeatures noisy(double l, double spread, long seed) {
        Random r = new Random(seed);
        int[] px = new int[256];
        for (int i = 0; i < 256; i++) px[i] = 0xFF000000 | Oklab.toRgb(l + (r.nextDouble() * 2 - 1) * spread, 0, 0);
        return TextureFeatures.compute(new int[][]{px}, 16);
    }

    /** A flat face of lightness {@code l} with a one-cell ring {@code ring} lighter. */
    private static FaceFeatures ringed(double l, double ring) {
        int[] px = new int[256];
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                boolean edge = x == 0 || y == 0 || x == 15 || y == 15;
                px[y * 16 + x] = 0xFF000000 | Oklab.toRgb(edge ? l + ring : l, 0, 0);
            }
        }
        return TextureFeatures.compute(new int[][]{px}, 16);
    }

    @Test
    void picksEvenStepsInOrder() {
        List<FaceFeatures> faces = new ArrayList<>();
        faces.add(grey(20));                                 // 0: start
        faces.add(grey(80));                                 // 1: end
        for (int l = 30; l <= 70; l += 10) faces.add(grey(l));   // 2..6: 30 40 50 60 70
        faces.add(grey(52));                                 // 7: near the middle, uneven for 7 rungs
        faces.add(TextureFeatures.compute(new int[][]{fill(0xFFFF0000)}, 16));   // 8: red, off the line
        GradientLadder.Result r = GradientLadder.ladder(faces, 0, 1, 7);
        assertArrayEquals(new int[]{0, 2, 3, 4, 5, 6, 1}, r.rungs);
        // three rungs: the one nearest halfway
        GradientLadder.Result three = GradientLadder.ladder(faces, 0, 1, 3);
        assertArrayEquals(new int[]{0, 4, 1}, three.rungs);
        // the control: by a plain sum of costs a direct jump costs no more than the steps (why squares)
        double direct = GradientLadder.cost(faces.get(0), faces.get(1));
        double viaSteps = 0;
        for (double c : r.stepCosts) viaSteps += c;
        assertTrue(direct <= viaSteps + 1e-9, "direct " + direct + " vs steps " + viaSteps);
        assertTrue(r.squaredTotal() < direct * direct, "squares favour the steps");
    }

    private static int[] fill(int argb) {
        int[] px = new int[256];
        Arrays.fill(px, argb);
        return px;
    }

    @Test
    void keepsTheSurfaceLikeTheEnds() {
        // two blocks halfway in colour: one as smooth as the ends, one rough
        List<FaceFeatures> faces = Arrays.asList(grey(30), grey(70), noisy(50, 12, 1), grey(50));
        assertTrue(faces.get(2).dInternal > 3, "the rough one is rough: " + faces.get(2).dInternal);
        assertArrayEquals(new int[]{0, 3, 1}, GradientLadder.ladder(faces, 0, 1, 3).rungs);
    }

    @Test
    void avoidsAVisibleSeam() {
        // the same mean colour: a flat face, and one whose light ring stands out against both ends
        FaceFeatures ring = ringed(46, 28), plain = grey(ring.l);
        assertEquals(plain.l, ring.l, 0.3);   // 8-bit steps
        FaceFeatures low = grey(40), high = grey(62);
        assertTrue(GradientLadder.boundary(low, ring) > GradientLadder.boundary(low, plain));
        assertTrue(GradientLadder.boundary(ring, high) > GradientLadder.boundary(plain, high));
        List<FaceFeatures> faces = Arrays.asList(low, high, ring, plain);
        assertArrayEquals(new int[]{0, 3, 1}, GradientLadder.ladder(faces, 0, 1, 3).rungs);
    }

    @Test
    void aJunctionSmootherThanTheBlocksCostsNothing() {
        FaceFeatures a = grey(50);
        assertEquals(0, GradientLadder.cost(a, grey(50)), 1e-6, "identical flat faces");
        FaceFeatures n1 = noisy(50, 10, 3), n2 = noisy(50, 10, 4);
        // the junction is as rough as each face's own seam: no boundary cost, only the small colour part
        assertTrue(GradientLadder.cost(n1, n2) < 0.3, "two noisy faces alike: " + GradientLadder.cost(n1, n2));
        assertEquals(GradientLadder.cost(n1, n2), GradientLadder.cost(n2, n1), 1e-9, "symmetric");
    }

    @Test
    void neverUsesABlockTwiceAndStopsAtWhatThereIs() {
        List<FaceFeatures> faces = Arrays.asList(grey(20), grey(80), grey(50));
        GradientLadder.Result r = GradientLadder.ladder(faces, 0, 1, 10);
        assertArrayEquals(new int[]{0, 2, 1}, r.rungs, "three blocks make three rungs");
        assertThrows(IllegalArgumentException.class, () -> GradientLadder.ladder(faces, 0, 0, 3));
        List<FaceFeatures> withNull = Arrays.asList(grey(20), null, grey(80), grey(50));
        assertArrayEquals(new int[]{0, 3, 2}, GradientLadder.ladder(withNull, 0, 2, 5).rungs);
    }

    /** A flat face of Oklab (l, a, b). */
    private static FaceFeatures lab(double l, double a, double b) {
        int[] px = new int[256];
        Arrays.fill(px, 0xFF000000 | Oklab.toRgb(l, a, b));
        return TextureFeatures.compute(new int[][]{px}, 16);
    }

    /** A face of Oklab (l, a, b) with ±{@code spread} lightness noise. */
    private static FaceFeatures noisyLab(double l, double a, double b, double spread, long seed) {
        Random r = new Random(seed);
        int[] px = new int[256];
        for (int i = 0; i < 256; i++) px[i] = 0xFF000000 | Oklab.toRgb(l + (r.nextDouble() * 2 - 1) * spread, a, b);
        return TextureFeatures.compute(new int[][]{px}, 16);
    }

    @Test
    void aColourfulLadderDoesNotDipThroughGrey() {
        // sandy to orange, both grainy; halfway a grainy grey (sand to andesite in the game) and a smooth warm block
        FaceFeatures sandy = noisyLab(80, 1, 8, 8, 1), orange = noisyLab(60, 8, 10, 8, 2);
        FaceFeatures grey = noisyLab(70, 0, 0.5, 8, 3), warm = lab(70, 5, 10);
        List<FaceFeatures> faces = Arrays.asList(sandy, orange, grey, warm);
        // the control: by cost alone the grey is the cheaper middle (its grain matches the ends)
        double viaGrey = sq(GradientLadder.cost(sandy, grey)) + sq(GradientLadder.cost(grey, orange));
        double viaWarm = sq(GradientLadder.cost(sandy, warm)) + sq(GradientLadder.cost(warm, orange));
        assertTrue(viaGrey < viaWarm, "grey " + viaGrey + " vs warm " + viaWarm);
        GradientLadder.Result r = GradientLadder.ladder(faces, 0, 1, 3);
        assertArrayEquals(new int[]{0, 3, 1}, r.rungs);
        assertFalse(r.greyAllowed);
    }

    @Test
    void oppositeColoursGoRoundNotThroughGrey() {
        FaceFeatures yellow = lab(85, -2, 16), blue = lab(50, -2, -18);
        FaceFeatures grey = lab(68, -2, 0), green = lab(68, -14, 4);
        GradientLadder.Result r = GradientLadder.ladder(Arrays.asList(yellow, blue, grey, green), 0, 1, 3);
        assertArrayEquals(new int[]{0, 3, 1}, r.rungs);
    }

    @Test
    void greyEndsMayUseGreysAndTheRuleGivesWayWhenItMust() {
        // white to black: greys are the ladder
        assertArrayEquals(new int[]{0, 2, 1}, GradientLadder.ladder(Arrays.asList(grey(90), grey(20), grey(55)), 0, 1, 3).rungs);
        // only a grey to go between two colourful ends: used, and said so
        GradientLadder.Result r = GradientLadder.ladder(Arrays.asList(lab(80, 1, 8), lab(60, 8, 10), lab(70, 0, 0.5)), 0, 1, 3);
        assertArrayEquals(new int[]{0, 2, 1}, r.rungs);
        assertTrue(r.greyAllowed);
    }

    private static double sq(double v) {
        return v * v;
    }

    @Test
    void theLargestColourJumpStaysNearTheSmallestPossible() {
        // grainy ends (stone to deepslate); look-alikes of the start (same grain, nearly its colour) and an even, flat middle
        FaceFeatures start = noisyLab(70, 0, 0, 8, 11), end = noisyLab(40, 0, 0, 8, 15);
        List<FaceFeatures> faces = new ArrayList<>(Arrays.asList(start, end,
            noisyLab(69, 0, 0, 8, 12), noisyLab(68, 0, 0, 8, 13), noisyLab(67, 0, 0, 8, 14),
            lab(62.5, 0, 0), lab(55, 0, 0), lab(47.5, 0, 0)));
        GradientLadder.Result free = GradientLadder.ladder(faces, 0, 1, 5, new GradientLadder.Params(GradientLadder.SIGMA_C, 0));
        GradientLadder.Result limited = GradientLadder.ladder(faces, 0, 1, 5);
        double freeMax = maxColourStep(faces, free), limitedMax = maxColourStep(faces, limited);
        // the control: by cost alone the look-alikes win and one big jump is left at the end
        assertTrue(freeMax > 15, "free ladder's largest jump " + freeMax + " " + Arrays.toString(free.rungs));
        // the smallest possible largest jump here is 7.5 (70 > 62.5 > 55 > 47.5 > 40)
        assertTrue(limitedMax <= 7.5 * GradientLadder.SLACK + 1e-6, "limited " + limitedMax + " " + Arrays.toString(limited.rungs));
        assertArrayEquals(new int[]{0, 5, 6, 7, 1}, limited.rungs);
    }

    private static double maxColourStep(List<FaceFeatures> faces, GradientLadder.Result r) {
        double m = 0;
        for (int k = 1; k < r.rungs.length; k++) m = Math.max(m, GradientLadder.colourStep(faces.get(r.rungs[k - 1]), faces.get(r.rungs[k])));
        return m;
    }

    @Test
    void manyBlocksAreCutToThoseOnTheWayAndGiveTheSameLadder() {
        // 2000 colourful blocks far off the grey line first, then 40 greys between white and black at the end of the list
        List<FaceFeatures> near = new ArrayList<>();
        near.add(grey(95));
        for (int i = 1; i <= 38; i++) near.add(grey(95 - i * 80.0 / 39));
        near.add(grey(15));
        List<FaceFeatures> all = new ArrayList<>();
        Random r = new Random(11);
        for (int i = 0; i < 2000; i++) {
            double h = r.nextDouble() * 2 * Math.PI;
            all.add(lab(30 + r.nextDouble() * 50, 22 * Math.cos(h), 22 * Math.sin(h)));
        }
        int offset = all.size();
        all.addAll(near);
        long t0 = System.nanoTime();
        GradientLadder.Result big = GradientLadder.ladder(all, offset, offset + near.size() - 1, 6);
        double seconds = (System.nanoTime() - t0) / 1e9;
        GradientLadder.Result small = GradientLadder.ladder(near, 0, near.size() - 1, 6);
        int[] shifted = new int[small.rungs.length];
        for (int i = 0; i < shifted.length; i++) shifted[i] = small.rungs[i] + offset;
        assertArrayEquals(shifted, big.rungs, "the cut keeps the greys and maps back to the full list's indexes");
        assertTrue(seconds < 5, "took " + seconds + " s");
        // the cut keeps start and end and the nearest to the line, and no more than the cap
        int[] keep = GradientLadder.leastDetour(all, offset, offset + near.size() - 1, GradientLadder.MAX_CANDIDATES);
        assertEquals(GradientLadder.MAX_CANDIDATES, keep.length);
        int greys = 0;
        for (int k : keep) if (k >= offset) greys++;
        assertEquals(near.size(), greys, "every grey on the line is kept");
    }

    @Test
    void theCutKeepsAColourfulLadderColourful() {
        // yellow to blue: the straight line runs through grey. 1500 greys near it, then a ring of colourful blocks
        // through green: the cut must keep the colourful ones, so the ladder doesn't dip through grey nor jump
        List<FaceFeatures> all = new ArrayList<>();
        all.add(lab(80, -2, 16));    // yellow-ish
        all.add(lab(40, -2, -16));   // blue-ish
        Random r = new Random(3);
        for (int i = 0; i < 1500; i++) all.add(lab(40 + r.nextDouble() * 40, (r.nextDouble() - 0.5) * 2, (r.nextDouble() - 0.5) * 2));
        int ringFrom = all.size();
        for (int i = 1; i < 20; i++) {
            double t = i / 20.0, h = Math.PI / 2 + Math.PI * t;   // from yellow's hue round through green to blue's
            all.add(lab(80 - 40 * t, 16 * Math.cos(h), 16 * Math.sin(h)));
        }
        GradientLadder.Result res = GradientLadder.ladder(all, 0, 1, 6);
        assertFalse(res.greyAllowed, "the colourful blocks make the ladder");
        for (int i = 1; i < res.rungs.length - 1; i++) {
            assertTrue(res.rungs[i] >= ringFrom, "rung " + i + " is grey: " + res.rungs[i]);
        }
        // the control: with the colourful ring gone the rule has to give way (greys allowed)
        GradientLadder.Result greys = GradientLadder.ladder(all.subList(0, ringFrom), 0, 1, 6);
        assertTrue(greys.greyAllowed);
    }
}
