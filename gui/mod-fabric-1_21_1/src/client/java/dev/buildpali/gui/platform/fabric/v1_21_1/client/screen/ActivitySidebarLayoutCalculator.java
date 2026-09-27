package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UiScale;

/**
 * Calculates responsive width constraints and budget allocation for activity bars and dock panels.
 */
public final class ActivitySidebarLayoutCalculator {

    public static final int LEFT_ACTIVITY_W = 26;
    public static final int RIGHT_ACTIVITY_W = 26;
    public static final int COLLAPSED_ACTIVITY_W = 0;
    public static final int MIN_DOCK_WIDTH = 130;
    public static final int MAX_DOCK_WIDTH = 360;
    private static final int MIN_CENTER_WIDTH = 120;

    private ActivitySidebarLayoutCalculator() {}

    public record LayoutResult(int effectiveLeftWidth, int effectiveRightWidth,
                               boolean leftSidebarCollapsed, boolean rightSidebarCollapsed,
                               boolean leftDockCollapsed, boolean rightDockCollapsed) {}

    /**
     * Computes responsive dock widths ensuring central 3D viewport preservation.
     */
    public static LayoutResult fitToScreenWidth(
            int screenWidth,
            int currentLeftWidth,
            int currentRightWidth,
            boolean isLeftSidebarCollapsed,
            boolean isRightSidebarCollapsed,
            boolean isLeftDockCollapsed,
            boolean isRightDockCollapsed
    ) {
        float uiScale = UiScale.effective();
        boolean leftOn = !(isLeftSidebarCollapsed || isLeftDockCollapsed);
        boolean rightOn = !(isRightSidebarCollapsed || isRightDockCollapsed);
        int leftAct = isLeftSidebarCollapsed ? COLLAPSED_ACTIVITY_W : LEFT_ACTIVITY_W;
        int rightAct = isRightSidebarCollapsed ? COLLAPSED_ACTIVITY_W : RIGHT_ACTIVITY_W;

        boolean leftSidebarCol = isLeftSidebarCollapsed;
        boolean rightSidebarCol = isRightSidebarCollapsed;
        boolean leftDockCol = isLeftDockCollapsed;
        boolean rightDockCol = isRightDockCollapsed;

        // Ultra-narrow display fallback (< 340 virtual width)
        if (screenWidth < 340 && !isLeftSidebarCollapsed && !isRightSidebarCollapsed) {
            leftSidebarCol = true;
            leftDockCol = true;
            rightSidebarCol = true;
            rightDockCol = true;
            leftOn = false;
            rightOn = false;
            leftAct = COLLAPSED_ACTIVITY_W;
            rightAct = COLLAPSED_ACTIVITY_W;
        }

        int prefLeft = leftOn ? Math.round(currentLeftWidth * uiScale) : 0;
        int prefRight = rightOn ? Math.round(currentRightWidth * uiScale) : 0;
        int minCenter = Math.max(60, Math.round(Math.min(MIN_CENTER_WIDTH, screenWidth * 0.15f) * uiScale));
        int budget = screenWidth - leftAct - rightAct - minCenter;
        int effLeft = prefLeft;
        int effRight = prefRight;

        if (leftOn && rightOn) {
            int maxPerDock = Math.max(MIN_DOCK_WIDTH, budget / 2);
            effLeft = Math.min(prefLeft, maxPerDock);
            effRight = Math.min(prefRight, maxPerDock);
            if (effLeft + effRight > budget) {
                int equalShare = Math.max(MIN_DOCK_WIDTH, budget / 2);
                effLeft = equalShare;
                effRight = equalShare;
            }
        } else if (leftOn) {
            effLeft = Math.max(MIN_DOCK_WIDTH, Math.min(prefLeft, budget));
            effRight = 0;
        } else if (rightOn) {
            effLeft = 0;
            effRight = Math.max(MIN_DOCK_WIDTH, Math.min(prefRight, budget));
        }

        int finalLeft = leftOn ? Math.max(0, effLeft) : 0;
        int finalRight = rightOn ? Math.max(0, effRight) : 0;

        return new LayoutResult(finalLeft, finalRight, leftSidebarCol, rightSidebarCol, leftDockCol, rightDockCol);
    }
}
