package dev.buildpali.gui.platform.fabric.v1_21_1.client.docking;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;

/**
 * Calculates screen bounds [x, y, width, height] for docked panels based on docking mode,
 * screen dimensions and split ratio.
 */
public final class DockedPanelLayoutCalculator {

    private DockedPanelLayoutCalculator() {}

    public static int[] calculatePanelBounds(
            int dockMode,
            int screenWidth,
            int screenHeight,
            int toolbarHeight,
            int tabBarHeight,
            float splitRatio
    ) {
        int panelStartY = toolbarHeight + tabBarHeight;
        int availableHeight = screenHeight - panelStartY;

        switch (dockMode) {
            case DockingSystem.DOCK_LEFT:
                return new int[]{
                        0, panelStartY,
                        GuiLayoutConstants.LEFT_PANEL_WIDTH,
                        availableHeight
                };

            case DockingSystem.DOCK_RIGHT:
                return new int[]{
                        screenWidth - GuiLayoutConstants.RIGHT_PANEL_WIDTH, panelStartY,
                        GuiLayoutConstants.RIGHT_PANEL_WIDTH,
                        availableHeight
                };

            case DockingSystem.DOCK_SPLIT_LEFT_TOP:
                int topHeight = (int) (availableHeight * splitRatio);
                return new int[]{
                        0, panelStartY,
                        GuiLayoutConstants.LEFT_PANEL_WIDTH,
                        topHeight
                };

            case DockingSystem.DOCK_SPLIT_LEFT_BOTTOM:
                topHeight = (int) (availableHeight * splitRatio);
                int bottomHeight = availableHeight - topHeight;
                return new int[]{
                        0, panelStartY + topHeight + tabBarHeight,
                        GuiLayoutConstants.LEFT_PANEL_WIDTH,
                        bottomHeight
                };

            case DockingSystem.DOCK_SPLIT_RIGHT_TOP:
                topHeight = (int) (availableHeight * splitRatio);
                return new int[]{
                        screenWidth - GuiLayoutConstants.RIGHT_PANEL_WIDTH, panelStartY,
                        GuiLayoutConstants.RIGHT_PANEL_WIDTH,
                        topHeight
                };

            case DockingSystem.DOCK_SPLIT_RIGHT_BOTTOM:
                topHeight = (int) (availableHeight * splitRatio);
                bottomHeight = availableHeight - topHeight;
                return new int[]{
                        screenWidth - GuiLayoutConstants.RIGHT_PANEL_WIDTH,
                        panelStartY + topHeight + tabBarHeight,
                        GuiLayoutConstants.RIGHT_PANEL_WIDTH,
                        bottomHeight
                };

            default:
                return null;
        }
    }
}
