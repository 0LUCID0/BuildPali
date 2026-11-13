package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import java.util.List;

/** The world panel's picture as data: the unit level, no game. */
class SliceLayoutTest {

    @Test
    void thePictureHasNoProblems() {
        assertEquals(List.of(), SliceLayout.problems());
    }

    @Test
    void aCellFilledInTheCaveCutsTheAirAndIsReported() {
        // the negative control: closing the shaft from the mine to the deep chamber leaves the chamber's air cut off
        long shaft = SliceLayout.key(0, 15);
        SliceLayout.FILLED.add(shaft);
        try {
            assertTrue(SliceLayout.problems().stream().anyMatch(p -> p.contains("cut off from the sky")), SliceLayout.problems().toString());
        } finally {
            SliceLayout.FILLED.remove(shaft);
        }
        assertFalse(SliceLayout.air(0, 6), "the dripstone block is not air");
        assertTrue(SliceLayout.air(0, 8), "under the dripstone is air");
    }
}
