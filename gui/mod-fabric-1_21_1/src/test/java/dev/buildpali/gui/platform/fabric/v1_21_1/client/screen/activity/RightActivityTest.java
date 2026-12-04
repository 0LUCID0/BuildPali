package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks that the right inspector has five tabs and that every panel type routes to its activity group.
 */
class RightActivityTest {

    @Test
    void inspectorConsolidatesIntoFiveCoherentTabs() {
        List<DockablePanel.PanelType> tabs = RightActivity.INSPECTOR.getPanelTypes();
        assertEquals(5, tabs.size());
        assertEquals(DockablePanel.PanelType.PROPERTIES, tabs.get(0));
        assertTrue(tabs.contains(DockablePanel.PanelType.BLOCK_STATE_INSPECTOR));
        assertTrue(tabs.contains(DockablePanel.PanelType.REGION_INFO));
        assertTrue(tabs.contains(DockablePanel.PanelType.BLOCK_HISTORY));
        assertTrue(tabs.contains(DockablePanel.PanelType.ENTITY_MANAGER));

        // Legacy standalone tabs merged into PROPERTIES and BLOCK_STATE_INSPECTOR
        assertFalse(tabs.contains(DockablePanel.PanelType.NBT_EDITOR));
        assertFalse(tabs.contains(DockablePanel.PanelType.BLOCK_VIEWPORT_3D));
    }

    @Test
    void fromPanelTypeRoutesEveryActivityGroupCorrectly() {
        for (RightActivity activity : RightActivity.values()) {
            assertEquals(activity.primaryPanel, activity.getPanelTypes().get(0));
            for (DockablePanel.PanelType type : activity.getPanelTypes()) {
                assertTrue(activity.matches(type));
                assertEquals(activity, RightActivity.fromPanelType(type));
            }
        }
        assertEquals(RightActivity.INSPECTOR, RightActivity.fromPanelType(null));
    }
}
