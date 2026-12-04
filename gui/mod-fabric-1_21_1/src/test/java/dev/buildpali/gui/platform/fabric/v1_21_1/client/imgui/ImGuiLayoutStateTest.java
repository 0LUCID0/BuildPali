package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorSettingsState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks dock slide animation speed, dock width clamping, and collapsing one dock when the screen is narrow.
 */
class ImGuiLayoutStateTest {

    @Test
    void dockTransitionRespectsSpeedAndKeepsViewportAdjacent() {
        var settings = new EditorSettingsState();
        var layout = new ImGuiLayoutState();
        var open = layout.compute(1000, 600);
        layout.setLeftCollapsed(true, 1000);
        int previous = open.leftDock().width();
        for (float speed : new float[]{0.5f, 1f, 2f, 0f}) {
            settings.uiAnimationSpeed = speed;
            var frame = layout.compute(1000, 600, open, settings.animationAlpha(20f, 0.016f));
            assertTrue(frame.leftDock().width() < previous);
            assertEquals(frame.leftDock().x() + frame.leftDock().width(), frame.viewport().x());
            previous = frame.leftDock().width();
        }
        assertEquals(0, previous);
    }

    @Test
    void clampsDocksAndCollapsesOneDockOnNarrowScreen() {
        ImGuiLayoutState state = new ImGuiLayoutState();
        state.setRequestedLeftWidth(450);
        assertEquals(ImGuiLayoutState.MAX_DOCK_WIDTH, state.requestedLeftWidth());
        state.setRequestedLeftWidth(40);
        assertEquals(ImGuiLayoutState.MIN_DOCK_WIDTH, state.requestedLeftWidth());

        // Narrow screen < 720 collapses one dock automatically to keep viewport usable
        var narrow = state.compute(680, 480);
        assertTrue(narrow.leftDock().width() == 0 ^ narrow.rightDock().width() == 0);
        assertTrue(narrow.viewport().width() >= ImGuiLayoutState.MIN_VIEWPORT_WIDTH);

        // Wide screen shows both docks
        var wide = state.compute(1280, 720);
        assertTrue(wide.leftDock().width() >= ImGuiLayoutState.MIN_DOCK_WIDTH);
        assertTrue(wide.rightDock().width() >= ImGuiLayoutState.MIN_DOCK_WIDTH);
        assertTrue(wide.viewport().width() >= ImGuiLayoutState.MIN_VIEWPORT_WIDTH);
    }
}
