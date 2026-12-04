package dev.buildpali.gui.platform.fabric.v1_21_1.client.camera;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks the editor camera's flight speed steps: reachable by scrolling both ways, off-step snapping, and the label.
 */
class FlightSpeedStepsTest {

    @Test
    void zeroPointNineScrollsToOneAndBack() {
        assertEquals(1.0f, FlightSpeedSteps.next(0.9f, true));
        assertEquals(0.9f, FlightSpeedSteps.next(1.0f, false));
    }

    @Test
    void everyStepIsReachableBothWays() {
        float s = FlightSpeedSteps.STEPS[0];
        for (int i = 1; i < FlightSpeedSteps.STEPS.length; i++) {
            s = FlightSpeedSteps.next(s, true);
            assertEquals(FlightSpeedSteps.STEPS[i], s);
        }
        for (int i = FlightSpeedSteps.STEPS.length - 2; i >= 0; i--) {
            s = FlightSpeedSteps.next(s, false);
            assertEquals(FlightSpeedSteps.STEPS[i], s);
        }
    }

    @Test
    void offStepSpeedsMoveToTheNeighbouringStep() {
        // 1.08 is what the old x1.2 left behind
        assertEquals(1.2f, FlightSpeedSteps.next(1.08f, true));
        assertEquals(1.0f, FlightSpeedSteps.next(1.08f, false));
        // float noise around a step does not skip it
        assertEquals(1.0f, FlightSpeedSteps.next(0.9000001f, true));
    }

    @Test
    void endsHold() {
        assertEquals(20.0f, FlightSpeedSteps.next(20.0f, true));
        assertEquals(0.05f, FlightSpeedSteps.next(0.05f, false));
    }

    @Test
    void formatShowsTheValueInUse() {
        assertEquals("0.05", FlightSpeedSteps.format(0.05f));
        assertEquals("0.9", FlightSpeedSteps.format(0.9f));
        assertEquals("1", FlightSpeedSteps.format(1.0f));
        assertEquals("2.5", FlightSpeedSteps.format(2.5f));
        assertEquals("20", FlightSpeedSteps.format(20.0f));
    }
}
