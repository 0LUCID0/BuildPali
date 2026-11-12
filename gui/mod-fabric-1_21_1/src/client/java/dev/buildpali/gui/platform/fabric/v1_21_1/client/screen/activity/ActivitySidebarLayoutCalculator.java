package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;

/**
 * Calculates responsive width constraints and budget allocation for activity bars and dock panels.
 */
public final class ActivitySidebarLayoutCalculator {

    public static final int LEFT_ACTIVITY_W = 26;
    public static final int RIGHT_ACTIVITY_W = 26;
    public static final int COLLAPSED_ACTIVITY_W = 0;
    public static final int MIN_DOCK_WIDTH = 130;
    public static final int MAX_DOCK_WIDTH = 360;
    /** The 3D viewport keeps at least this share of the screen's width, and at least {@link #MIN_CENTER_PX}. */
    public static final float MIN_CENTER_SHARE = 0.40f;
    public static final int MIN_CENTER_PX = 160;
    /** Minimum GUI width for dual-dock Mode B; narrower viewports switch to Mode A (single dock + active tool rail). */
    public static final int COMPACT_DUAL_DOCK_MIN_W = 720;

    private ActivitySidebarLayoutCalculator() {}

    /** Returns true when the viewport is narrower than {@link #COMPACT_DUAL_DOCK_MIN_W} and favors single-dock Mode A. */
    public static boolean isCompactViewport(int screenWidth) {
        return screenWidth > 0 && screenWidth < COMPACT_DUAL_DOCK_MIN_W;
    }

    /**
     * The docks' widths as laid out, and which parts are hidden to keep the viewport: these are the layout's own
     * choice for this screen width, not the user's (a wider window brings them back).
     */
    public record LayoutResult(int effectiveLeftWidth, int effectiveRightWidth,
                               boolean leftDockHidden, boolean rightDockHidden,
                               boolean leftBarHidden, boolean rightBarHidden) {}

    /**
     * Dock widths that leave the 3D viewport at least {@link #MIN_CENTER_SHARE} of the screen (and
     * {@link #MIN_CENTER_PX}). When both open docks can't fit at their narrowest, the one not opened last is hidden;
     * when one can't, it is too; when even the activity bars would squeeze it, they go as well. It used to keep a
     * centre of 15% (or 60px), so on a 427-wide screen the viewport was 75px between two docks, and its collapsing
     * was written into the user's own state, so the docks stayed shut after the window grew.
     *
     * @param preferRight which dock stays when only one fits (the one opened last)
     */
    public static LayoutResult fitToScreenWidth(
            int screenWidth,
            int currentLeftWidth,
            int currentRightWidth,
            boolean isLeftSidebarCollapsed,
            boolean isRightSidebarCollapsed,
            boolean isLeftDockCollapsed,
            boolean isRightDockCollapsed,
            boolean preferRight
    ) {
        boolean leftOn = !(isLeftSidebarCollapsed || isLeftDockCollapsed);
        boolean rightOn = !(isRightSidebarCollapsed || isRightDockCollapsed);
        boolean leftBar = !isLeftSidebarCollapsed, rightBar = !isRightSidebarCollapsed;
        int minCenter = Math.max(MIN_CENTER_PX, Math.round(screenWidth * MIN_CENTER_SHARE));

        int bars = (leftBar ? LEFT_ACTIVITY_W : 0) + (rightBar ? RIGHT_ACTIVITY_W : 0);
        int budget = screenWidth - bars - minCenter;
        boolean leftHidden = false, rightHidden = false;
        if (leftOn && rightOn && (isCompactViewport(screenWidth) || budget < 2 * MIN_DOCK_WIDTH)) {
            if (preferRight) { leftOn = false; leftHidden = true; } else { rightOn = false; rightHidden = true; }
        }
        if (leftOn && budget < MIN_DOCK_WIDTH) { leftOn = false; leftHidden = true; }
        if (rightOn && budget < MIN_DOCK_WIDTH) { rightOn = false; rightHidden = true; }
        boolean leftBarHidden = false, rightBarHidden = false;
        if (!leftOn && !rightOn && screenWidth - bars < minCenter) {
            leftBarHidden = leftBar;
            rightBarHidden = rightBar;
        }

        // the docks' own widths (dragged at their edge); the editor GUI scale sizes everything else
        int prefLeft = currentLeftWidth;
        int prefRight = currentRightWidth;
        int effLeft = 0, effRight = 0;
        if (leftOn && rightOn) {
            int each = budget / 2;
            effLeft = Math.max(MIN_DOCK_WIDTH, Math.min(prefLeft, each));
            effRight = Math.max(MIN_DOCK_WIDTH, Math.min(prefRight, budget - effLeft));
        } else if (leftOn) {
            effLeft = Math.max(MIN_DOCK_WIDTH, Math.min(prefLeft, budget));
        } else if (rightOn) {
            effRight = Math.max(MIN_DOCK_WIDTH, Math.min(prefRight, budget));
        }
        return new LayoutResult(effLeft, effRight, leftHidden, rightHidden, leftBarHidden, rightBarHidden);
    }
}
