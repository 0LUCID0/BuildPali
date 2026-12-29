package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks that a drag rests on its marks, is never thrown forward or back, and is at the mouse again away from them.
 */
class SliderRestTest {

    @Test
    void restsOnAMarkAndLetsGoWithoutAJump() {
        double[] marks = {20, 60, 72};
        assertEquals(20, SliderRest.rest(23, marks), 1e-9);
        assertEquals(60, SliderRest.rest(58, marks), 1e-9);
        assertEquals(40, SliderRest.rest(40, marks), 1e-9);
        double last = SliderRest.rest(0, marks);
        for (double at = 0; at < 100; at += 0.1) {
            double now = SliderRest.rest(at, marks);
            assertTrue(now >= last - 1e-9 && now - last < 0.3, at + ": " + last + " to " + now);
            last = now;
        }
    }

    @Test
    void noMarksLeaveTheMouseAlone() {
        assertEquals(12.5, SliderRest.rest(12.5), 1e-9);
        assertEquals(12.5, SliderRest.rest(12.5, 12.5, 12.5), 1e-9);
    }
}
