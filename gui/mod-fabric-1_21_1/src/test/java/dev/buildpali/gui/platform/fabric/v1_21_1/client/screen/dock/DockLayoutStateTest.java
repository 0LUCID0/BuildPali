package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DockLayoutStateTest {

    @BeforeEach
    void resetState() {
        DockLayoutState.get().reset();
    }

    @Test
    void toggleRightSplitSelectsSensibleCompanionsAndTogglesOff() {
        DockLayoutState state = DockLayoutState.get();

        assertEquals(DockablePanel.PanelType.MONITORING, state.toggleRightSplit(DockablePanel.PanelType.WORLD));
        assertNull(state.toggleRightSplit(DockablePanel.PanelType.WORLD));

        assertEquals(DockablePanel.PanelType.WORLD, state.toggleRightSplit(DockablePanel.PanelType.AI));
        assertNull(state.toggleRightSplit(DockablePanel.PanelType.AI));

        assertEquals(DockablePanel.PanelType.BLOCK_STATE_INSPECTOR, state.toggleRightSplit(DockablePanel.PanelType.PROPERTIES));
        state.setRightSplitBottom(null);

        assertEquals(DockablePanel.PanelType.AI, state.toggleRightSplit(DockablePanel.PanelType.IO));
    }

    @Test
    void isRightSplitEffectiveEnforcesMinHeightAndNonDuplicatePanel() {
        DockLayoutState state = DockLayoutState.get();
        state.setRightSplitBottom(DockablePanel.PanelType.MONITORING, DockablePanel.PanelType.WORLD);

        assertFalse(state.isRightSplitEffective(DockLayoutState.MIN_SPLIT_HEIGHT - 1, DockablePanel.PanelType.WORLD));
        assertTrue(state.isRightSplitEffective(DockLayoutState.MIN_SPLIT_HEIGHT, DockablePanel.PanelType.WORLD));
        assertFalse(state.isRightSplitEffective(540, DockablePanel.PanelType.MONITORING));

        state.setRightSplitBottom(DockablePanel.PanelType.WORLD, DockablePanel.PanelType.WORLD);
        assertNull(state.getRightSplitBottom());
    }

    @Test
    void cycleRightSplitBottomSkipsPrimaryPanel() {
        DockLayoutState state = DockLayoutState.get();
        DockablePanel.PanelType primary = DockablePanel.PanelType.WORLD;
        for (int i = 0; i < 6; i++) {
            DockablePanel.PanelType next = state.cycleRightSplitBottom(primary);
            assertNotEquals(primary, next);
        }
    }

    @Test
    void splitRatioClampsToBoundsAndHandlesNonFiniteValues() {
        DockLayoutState state = DockLayoutState.get();

        state.setSplitRatio(0.10f);
        assertEquals(DockLayoutState.MIN_SPLIT_RATIO, state.getSplitRatio(), 0.0001f);
        assertEquals(30, state.topPercent());
        assertEquals(70, state.bottomPercent());

        state.setSplitRatio(0.95f);
        assertEquals(DockLayoutState.MAX_SPLIT_RATIO, state.getSplitRatio(), 0.0001f);
        assertEquals(70, state.topPercent());
        assertEquals(30, state.bottomPercent());

        state.setSplitRatio(Float.NaN);
        assertEquals(DockLayoutState.DEFAULT_SPLIT_RATIO, state.getSplitRatio(), 0.0001f);
        assertEquals(50, state.topPercent());
        assertEquals(50, state.bottomPercent());
    }

    @Test
    void floatingPanelClampsToScreenAndBlocksViewportHits() {
        DockLayoutState state = DockLayoutState.get();
        assertFalse(state.isFloatingPanelOpen());
        assertFalse(state.isFloatingHit(200, 150, 960, 540));

        assertEquals(DockablePanel.PanelType.WORLD,
                state.toggleFloatingPanel(DockablePanel.PanelType.WORLD, 960, 540));
        assertTrue(state.isFloatingPanelOpen());

        int x = state.getFloatingX();
        int y = state.getFloatingY();
        assertTrue(state.isFloatingHit(x + 10, y + 10, 960, 540));
        assertFalse(state.isFloatingHit(x - 5, y - 5, 960, 540));

        // Drag via header title bar and verify screen boundary clamping
        assertTrue(state.beginFloatingDrag(x + 12, y + 8, 0, 960, 540));
        assertTrue(state.isDraggingFloating());
        assertTrue(state.updateFloatingDrag(-500, -500, 960, 540));
        assertEquals(4, state.getFloatingX());
        assertEquals(DockLayoutState.SCREEN_TOP_RESERVE + 2, state.getFloatingY());
        assertTrue(state.endFloatingDrag(0));
        assertFalse(state.isDraggingFloating());

        // Toggle same panel again closes floating window
        assertNull(state.toggleFloatingPanel(DockablePanel.PanelType.WORLD, 960, 540));
        assertFalse(state.isFloatingPanelOpen());
    }

    @Test
    void pinningRightPrimaryPanelSwitchesRightAwayAndPromotesSplitBottom() {
        DockLayoutState state = DockLayoutState.get();

        // With split active, pinning the right primary promotes split bottom cleanly
        state.setRightSplitBottom(DockablePanel.PanelType.MONITORING, DockablePanel.PanelType.WORLD);
        DockablePanel.PanelType nextRight = state.onPanelPinnedToLeft(
                DockablePanel.PanelType.WORLD,
                DockablePanel.PanelType.WORLD,
                List.of(DockablePanel.PanelType.PROPERTIES, DockablePanel.PanelType.WORLD));
        assertEquals(DockablePanel.PanelType.MONITORING, nextRight);
        assertNull(state.getRightSplitBottom());

        // Without split active, pinning picks another enabled tab and clears any matching floating panel
        state.toggleFloatingPanel(DockablePanel.PanelType.PROPERTIES, 960, 540);
        DockablePanel.PanelType fallbackRight = state.onPanelPinnedToLeft(
                DockablePanel.PanelType.PROPERTIES,
                DockablePanel.PanelType.PROPERTIES,
                List.of(DockablePanel.PanelType.PROPERTIES, DockablePanel.PanelType.WORLD));
        assertEquals(DockablePanel.PanelType.WORLD, fallbackRight);
        assertFalse(state.isFloatingPanelOpen());
    }

    @Test
    void floatingAndRightActivationEliminateDuplicateHostingAcrossSlots() {
        DockLayoutState state = DockLayoutState.get();
        state.setRightSplitBottom(DockablePanel.PanelType.AI, DockablePanel.PanelType.PROPERTIES);

        // Activating AI on right primary closes duplicate split bottom (and floating if equal)
        state.toggleFloatingPanel(DockablePanel.PanelType.AI, 960, 540);
        state.onRightPrimaryActivated(DockablePanel.PanelType.AI);
        assertNull(state.getRightSplitBottom());
        assertFalse(state.isFloatingPanelOpen());

        // Floating the current right primary shifts right primary to another tab
        DockablePanel.PanelType opened = state.toggleFloatingPanel(DockablePanel.PanelType.WORLD, 960, 540);
        assertEquals(DockablePanel.PanelType.WORLD, opened);
        DockablePanel.PanelType nextRight = state.onPanelFloated(
                opened,
                DockablePanel.PanelType.WORLD,
                List.of(DockablePanel.PanelType.WORLD, DockablePanel.PanelType.MONITORING));
        assertEquals(DockablePanel.PanelType.MONITORING, nextRight);
    }

    @Test
    void splitToggleAndCycleExcludePrimaryPinnedLeftAndFloatingPanels() {
        DockLayoutState state = DockLayoutState.get();
        state.toggleFloatingPanel(DockablePanel.PanelType.MONITORING, 960, 540);

        // default companion for WORLD is MONITORING, which is floating, so toggle skips it
        DockablePanel.PanelType picked = state.toggleRightSplit(
                DockablePanel.PanelType.WORLD,
                DockablePanel.PanelType.AI);
        assertNotEquals(DockablePanel.PanelType.WORLD, picked);
        assertNotEquals(DockablePanel.PanelType.AI, picked);
        assertNotEquals(DockablePanel.PanelType.MONITORING, picked);
        assertFalse(state.isRightSplitEffective(540, DockablePanel.PanelType.WORLD, picked));

        for (int i = 0; i < 6; i++) {
            DockablePanel.PanelType next = state.cycleRightSplitBottom(
                    DockablePanel.PanelType.WORLD,
                    DockablePanel.PanelType.AI);
            assertNotEquals(DockablePanel.PanelType.WORLD, next);
            assertNotEquals(DockablePanel.PanelType.AI, next);
            assertNotEquals(DockablePanel.PanelType.MONITORING, next);
        }
    }
}
