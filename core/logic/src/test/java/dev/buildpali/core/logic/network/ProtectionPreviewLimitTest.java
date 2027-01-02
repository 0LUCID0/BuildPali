package dev.buildpali.core.logic.network;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A changed client cannot make the server ask claim mods all day; the editor's own looks are never dropped. */
class ProtectionPreviewLimitTest {

    @Test
    void aFloodOfTheLargestBoxesGetsFourASecond() {
        RateLimiter limit = ProtectionPreviewLimit.limiter();
        long cells = 0;
        for (int ms = 0; ms < 10_000; ms += 10) {
            int side = ProtectionPreviewLimit.side(64);
            if (limit.take("flood", 1, ms)) cells += (long) side * side * side;
        }
        // the burst and four a second, 48 to a side; the limits before let 125 boxes of 64 through
        assertTrue(cells <= 42L * 48 * 48 * 48, "cells asked in ten seconds: " + cells);
    }

    @Test
    void looksOfTheEditorThatArriveUnevenlyAreAllAnswered() {
        RateLimiter limit = ProtectionPreviewLimit.limiter();
        int[] late = {0, 120, 10, 200, 0, 90, 240, 5, 130, 0};
        for (int i = 0; i < 400; i++) {
            long arrives = i * ProtectionPreviewLimit.INTERVAL_MS + late[i % late.length];
            assertTrue(limit.take("editor", 1, arrives), "look " + i + " was dropped");
        }
    }

    @Test
    void aSideIsCutNotRefused() {
        assertEquals(48, ProtectionPreviewLimit.side(64));
        assertEquals(1, ProtectionPreviewLimit.side(-3));
        assertEquals(20, ProtectionPreviewLimit.side(20));
    }
}
