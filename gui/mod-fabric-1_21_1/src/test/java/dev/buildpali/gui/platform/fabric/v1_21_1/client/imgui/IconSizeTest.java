package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorGuiScale;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks that icons keep whole pixels, and a readable share of their button, at the scale each common screen gets. */
class IconSizeTest {

    private static final int[][] SCREENS = {{854, 480}, {1280, 720}, {1366, 768}, {1600, 900}, {1920, 1080}, {2560, 1440},
        {3440, 1440}, {3840, 2160}};

    @Test
    void everyIconPixelIsAWholeNumberOfScreenPixels() {
        for (int[] screen : SCREENS) {
            double scale = EditorGuiScale.resolve(0, screen[0], screen[1], true, false);
            for (float box : new float[]{18f, 20f, 22f}) {
                double pixels = IconSize.fit(box, scale) * scale / IconSize.PIXELS;
                assertEquals(Math.rint(pixels), pixels, 1e-3, screen[0] + " wide, box " + box);
                assertTrue(IconSize.fit(box, scale) <= box, "inside its box");
            }
        }
    }

    @Test
    void aBiggerScreenGivesABiggerIcon() {
        assertEquals(16, IconSize.fit(18f, 1.0) * 1.0, 1e-3);    // 480p
        assertEquals(32, IconSize.fit(18f, 2.0) * 2.0, 1e-3);    // 1080p
        assertEquals(48, IconSize.fit(20f, 2.65) * 2.65, 1e-3);  // 1440p
        assertEquals(64, IconSize.fit(18f, 4.0) * 4.0, 1e-3);    // 4K
    }

    @Test
    void anIconStartsOnAScreenPixel() {
        float side = IconSize.fit(20f, 1.3);
        double at = IconSize.centred(10.4f, 20f, side, 1.3) * 1.3;
        assertEquals(Math.rint(at), at, 1e-3);
    }

    @Test
    void aBoxSmallerThanThePictureStillHoldsIt() {
        assertTrue(IconSize.fit(9f, 1.0) <= 9f);
    }
}
