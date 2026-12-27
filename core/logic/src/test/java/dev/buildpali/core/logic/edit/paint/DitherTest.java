package dev.buildpali.core.logic.edit.paint;

import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Dither thresholds are even on a floor and on both walls, and the chosen cells touch less than random ones do. */
class DitherTest {

    private interface Plane {
        double at(int a, int b);
    }

    private static Plane[] planes(Dither d) {
        return new Plane[]{(a, b) -> d.at(a, b, -7), (a, b) -> d.at(a, 5, b), (a, b) -> d.at(-3, a, b)};
    }

    /** Of the cells below {@code level}, how many have a side neighbour below it too, as a share of all cells. */
    private static double touching(Plane p, double level) {
        int touching = 0;
        for (int a = -32; a < 32; a++) {
            for (int b = -32; b < 32; b++) {
                if (p.at(a, b) < level && (p.at(a + 1, b) < level || p.at(a, b + 1) < level)) touching++;
            }
        }
        return touching / 4096.0;
    }

    @Test
    void everyPlaneGetsTheShareAsked() {
        for (Dither d : new Dither[]{Dither.BLUE, Dither.BAYER}) {
            for (Plane p : planes(d)) {
                for (double level : new double[]{0.125, 0.25, 0.5, 0.75}) {
                    int below = 0;
                    for (int a = -32; a < 32; a++) for (int b = -32; b < 32; b++) if (p.at(a, b) < level) below++;
                    assertEquals(level, below / 4096.0, 0.001, d + " at " + level);
                }
            }
        }
    }

    @Test
    void theyClumpLessThanRandom() {
        SplittableRandom rnd = new SplittableRandom(1);
        double[][] white = new double[65][65];
        for (double[] row : white) for (int i = 0; i < row.length; i++) row[i] = rnd.nextDouble();
        double random = touching((a, b) -> white[a + 32][b + 32], 0.125);
        for (Dither d : new Dither[]{Dither.BLUE, Dither.BAYER}) {
            for (Plane p : planes(d)) {
                double share = touching(p, 0.125);
                assertTrue(share < random / 3, d + " touches " + share + ", random " + random);
            }
        }
    }

    @Test
    void bayerRepeatsEveryEightBlocks() {
        for (int i = -20; i < 20; i++) {
            assertEquals(Dither.BAYER.at(i, 3, 2 * i), Dither.BAYER.at(i + 8, 3 - 8, 2 * i + 16));
        }
        assertEquals(0.5, Dither.NONE.at(1, 2, 3));
    }
}
