package dev.buildpali.core.platform.fabric.v1_21_1.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How many brush applies the server takes from one editor: a stroke's last dab always, a flood never. */
class EditorApplyPaceTest {

    @Test
    void aStrokesLastDabIsTakenRightAfterTheOneBefore() {
        long paid = 0;
        for (long at : new long[]{1000, 1110, 1220, 1221}) {
            paid = EditorBrushActionDispatcher.paidAfter(paid, at);
            assertTrue(paid > 0, "dropped the apply at " + at);
        }
    }

    @Test
    void aFloodIsHeldToOneApplyPer40Ms() {
        long paid = 0;
        int taken = 0;
        for (long at = 1000; at < 2000; at++) {
            long next = EditorBrushActionDispatcher.paidAfter(paid, at);
            if (next < 0) continue;
            paid = next;
            taken++;
        }
        assertEquals(28, taken);   // 25 a second and the few let through at once at the start
    }
}
