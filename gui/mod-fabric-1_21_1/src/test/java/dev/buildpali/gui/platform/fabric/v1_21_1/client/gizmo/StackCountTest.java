package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks how many copies a stack drag makes: none for a nudge, rounding to the nearest selection length, one per
 * block for 1x1.
 */
class StackCountTest {

    @Test
    void aNudgeStacksNothing() {
        assertEquals(0, SelectionGrabPreviewHelper.stackCount(1, 10));
        assertEquals(0, SelectionGrabPreviewHelper.stackCount(-4, 10));
    }

    @Test
    void copiesRoundToTheNearestLength() {
        assertEquals(1, SelectionGrabPreviewHelper.stackCount(5, 10));
        assertEquals(1, SelectionGrabPreviewHelper.stackCount(14, 10));
        assertEquals(2, SelectionGrabPreviewHelper.stackCount(15, 10));
        assertEquals(3, SelectionGrabPreviewHelper.stackCount(-30, 10), "either way along the axis");
    }

    @Test
    void aOneBlockSelectionStacksABlockPerBlockDragged() {
        assertEquals(4, SelectionGrabPreviewHelper.stackCount(4, 1));
    }
}
