package dev.buildpali.core.logic.texture;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.IntBinaryOperator;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins that gradient blocks are turned so seams between neighbours stay smooth, choosing the cheapest whole run.
 */
class FaceOrientationTest {

    private static FaceFeatures face(IntBinaryOperator px) {
        int[] p = new int[256];
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) p[y * 16 + x] = px.applyAsInt(x, y);
        return TextureFeatures.compute(new int[][]{p}, 16);
    }

    /** A grey picture with a dark top row: turned four ways (0: top dark, 1: right, 2: bottom, 3: left). */
    private static List<FaceFeatures> turns(int dark, int grey) {
        List<FaceFeatures> out = new ArrayList<>();
        out.add(face((x, y) -> y == 0 ? dark : grey));
        out.add(face((x, y) -> x == 15 ? dark : grey));
        out.add(face((x, y) -> y == 15 ? dark : grey));
        out.add(face((x, y) -> x == 0 ? dark : grey));
        return out;
    }

    @Test
    void seamsReadTheTouchingCells() {
        List<FaceFeatures> t = turns(0xFF202020, 0xFF909090);
        // a dark top row meets a grey bottom row
        assertTrue(FaceOrientation.seam(t.get(0), FaceFeatures.Edge.TOP, t.get(1), FaceFeatures.Edge.BOTTOM) > 10);
        // dark against dark
        assertEquals(0, FaceOrientation.seam(t.get(0), FaceFeatures.Edge.TOP, t.get(2), FaceFeatures.Edge.BOTTOM), 1e-6);
    }

    @Test
    void aBandMeetsItselfSmoothlyWhenItCan() {
        // one rung that tiles along x: the dark line should lie along the run (top or bottom), not across it
        List<FaceFeatures> t = turns(0xFF202020, 0xFF909090);
        int[] pick = FaceOrientation.choose(Collections.singletonList(t), FaceFeatures.Edge.RIGHT);
        assertTrue(pick[0] == 0 || pick[0] == 2, "dark edge along the run: " + pick[0]);
        // the control: across the run (left or right) the band's own seam is dark against grey
        assertTrue(FaceOrientation.seam(t.get(1), FaceFeatures.Edge.RIGHT, t.get(1), FaceFeatures.Edge.LEFT) > 10);
    }

    @Test
    void neighboursTurnToMatch() {
        // a fixed rung with a dark right edge, then a turnable one: running right, the next should show its dark edge
        // on its left to meet it — and itself keep a smooth band, which a dark left edge alone can't (left vs right):
        // the cheapest whole is found, not rung by rung
        FaceFeatures fixed = face((x, y) -> x == 15 ? 0xFF202020 : 0xFF909090);
        List<FaceFeatures> turnable = turns(0xFF202020, 0xFF909090);
        List<List<FaceFeatures>> options = Arrays.asList(Collections.singletonList(fixed), turnable);
        int[] pick = FaceOrientation.choose(options, FaceFeatures.Edge.RIGHT);
        assertEquals(0, pick[0]);
        double chosen = total(options, pick, FaceFeatures.Edge.RIGHT);
        for (int j = 0; j < 4; j++) {
            assertTrue(chosen <= total(options, new int[]{0, j}, FaceFeatures.Edge.RIGHT) + 1e-9, "no turn is better than the pick: " + j);
        }
    }

    @Test
    void theWholeLadderIsBestNotEachStep() {
        List<FaceFeatures> a = turns(0xFF202020, 0xFF909090), b = turns(0xFF303030, 0xFFA0A0A0), c = turns(0xFF202020, 0xFF808080);
        List<List<FaceFeatures>> options = Arrays.asList(a, b, c);
        int[] pick = FaceOrientation.choose(options, FaceFeatures.Edge.BOTTOM);
        double chosen = total(options, pick, FaceFeatures.Edge.BOTTOM);
        for (int i = 0; i < 4; i++) for (int j = 0; j < 4; j++) for (int k = 0; k < 4; k++) {
            assertTrue(chosen <= total(options, new int[]{i, j, k}, FaceFeatures.Edge.BOTTOM) + 1e-9);
        }
        assertArrayEquals(new int[0], FaceOrientation.choose(new ArrayList<List<FaceFeatures>>(), FaceFeatures.Edge.TOP));
    }

    private static double total(List<List<FaceFeatures>> options, int[] pick, FaceFeatures.Edge toward) {
        FaceFeatures.Edge back = FaceOrientation.opposite(toward);
        double t = 0;
        for (int k = 0; k < pick.length; k++) {
            FaceFeatures f = options.get(k).get(pick[k]);
            t += FaceOrientation.seam(f, toward, f, back);
            if (k > 0) t += FaceOrientation.seam(options.get(k - 1).get(pick[k - 1]), toward, f, back);
        }
        return t;
    }
}
