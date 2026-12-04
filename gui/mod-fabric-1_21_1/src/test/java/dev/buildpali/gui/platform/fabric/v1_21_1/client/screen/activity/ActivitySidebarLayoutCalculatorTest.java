package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks that a viewport too small for both docks hides them instead of squeezing them below their minimum width.
 */
class ActivitySidebarLayoutCalculatorTest {

    @Test
    void compact854x480KeepsSingleDockAtLeastMinWidthAndPreservesViewport() {
        // 854x480 at GUI scale 2 -> 427x240 logical pixels
        int screenW = 427;
        var res = ActivitySidebarLayoutCalculator.fitToScreenWidth(
            screenW,
            GuiLayoutConstants.LEFT_PANEL_WIDTH,
            GuiLayoutConstants.RIGHT_PANEL_WIDTH,
            false, false, false, false, true
        );
        assertTrue(res.leftDockHidden(), "compact viewport should hide non-preferred dock");
        assertFalse(res.rightDockHidden(), "preferred right dock should stay visible");
        assertTrue(res.effectiveRightWidth() >= ActivitySidebarLayoutCalculator.MIN_DOCK_WIDTH);
        int center = screenW - ActivitySidebarLayoutCalculator.LEFT_ACTIVITY_W
            - ActivitySidebarLayoutCalculator.RIGHT_ACTIVITY_W - res.effectiveRightWidth();
        assertTrue(center >= Math.max(
            ActivitySidebarLayoutCalculator.MIN_CENTER_PX,
            Math.round(screenW * ActivitySidebarLayoutCalculator.MIN_CENTER_SHARE)));
    }

    @Test
    void desktop1920x1080AllowsBothDocksAtDefaultSymmetricWidth() {
        // 1920x1080 at GUI scale 2 -> 960x540 logical pixels
        int screenW = 960;
        var res = ActivitySidebarLayoutCalculator.fitToScreenWidth(
            screenW,
            GuiLayoutConstants.LEFT_PANEL_WIDTH,
            GuiLayoutConstants.RIGHT_PANEL_WIDTH,
            false, false, false, false, true
        );
        assertFalse(res.leftDockHidden());
        assertFalse(res.rightDockHidden());
        assertEquals(GuiLayoutConstants.LEFT_PANEL_WIDTH, res.effectiveLeftWidth());
        assertEquals(GuiLayoutConstants.RIGHT_PANEL_WIDTH, res.effectiveRightWidth());
    }

    @Test
    void tinyViewportHidesBothDocksRatherThanSqueezingBelowMinWidth() {
        int screenW = 300;
        var res = ActivitySidebarLayoutCalculator.fitToScreenWidth(
            screenW, 180, 180, false, false, false, false, false
        );
        assertTrue(res.leftDockHidden());
        assertTrue(res.rightDockHidden());
        assertEquals(0, res.effectiveLeftWidth());
        assertEquals(0, res.effectiveRightWidth());
    }
}
