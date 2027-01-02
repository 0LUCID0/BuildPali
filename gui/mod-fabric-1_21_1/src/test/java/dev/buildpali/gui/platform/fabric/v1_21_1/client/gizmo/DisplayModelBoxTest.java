package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** {@link DisplayModelBox}: the preview of a one-way size change leaves the far face where it is. */
class DisplayModelBoxTest {

    /** Where the model's coordinate {@code at} is drawn along the axis once the preview has grown and moved it. */
    private static float shown(DisplayModelBox box, int sign, float at, float shift, float was, float now) {
        return (shift + was * at) * (now / was) + box.moved(0, sign, shift, was, now);
    }

    @Test
    void theFarFaceStaysWhereverTheModelStartsAndIsShifted() {
        DisplayModelBox block = new DisplayModelBox(new Vector3f(), new Vector3f(1f), true);
        DisplayModelBox item = new DisplayModelBox(new Vector3f(-0.5f), new Vector3f(0.5f), true);
        for (DisplayModelBox box : new DisplayModelBox[]{block, item}) {
            for (float shift : new float[]{-0.5f, 0f, 0.8f}) {
                assertEquals(shift + 2f * box.lo().x, shown(box, 1, box.lo().x, shift, 2f, 3f), 1e-5f);
                assertEquals(shift + 2f * box.hi().x, shown(box, -1, box.hi().x, shift, 2f, 3f), 1e-5f);
                assertEquals(1.0, box.growing(0, 1), 1e-6);
            }
        }
    }

    @Test
    void aTextStandsOnItsPointAndGrowsAboutIt() {
        DisplayModelBox text = DisplayModelBox.ofText(80, 2);
        assertEquals(1.0, text.growing(0, 1), 1e-6);
        assertEquals(1.0, text.growing(0, -1), 1e-6);
        assertEquals(0.5, text.growing(1, 1), 1e-6);
        assertEquals(0f, text.moved(0, 1, 0f, 1f, 2f));
    }
}
