package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.ViewportBounds;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface.RegionSnapshot;

import java.util.List;

/**
 * Computes responsive 5-region ImGui skeleton rectangles including the outer activity rails,
 * dock clamping, one dock at a time on a narrow screen, none at first on a small one, and viewport bounds.
 */
public final class ImGuiLayoutState {

    public static final int TOP_BAR_HEIGHT = 24;
    public static final int SAVED_VIEWS_BAR_HEIGHT = 18;
    public static final int TOP_CONTEXT_BAR_HEIGHT = 22;
    public static final int STATUS_BAR_HEIGHT = 19;
    public static final int ACTIVITY_RAIL_WIDTH = 22;
    public static final int MIN_DOCK_WIDTH = 130;
    public static final int MAX_DOCK_WIDTH = 360;
    public static final int DEFAULT_LEFT_WIDTH = 146;
    public static final int DEFAULT_RIGHT_WIDTH = 148;
    public static final int MIN_VIEWPORT_WIDTH = 160;
    public static final int SINGLE_DOCK_THRESHOLD_W = 720;
    public static final int SMALL_SCREEN_W = 640;
    public static final int SMALL_SCREEN_H = 360;

    public record Rect(int x, int y, int width, int height) {
        public boolean contains(double px, double py) {
            return px >= x && px < x + width && py >= y && py < y + height;
        }
    }

    private int requestedLeftWidth = DEFAULT_LEFT_WIDTH;
    private int requestedRightWidth = DEFAULT_RIGHT_WIDTH;
    private boolean leftCollapsed = false;
    private boolean rightCollapsed = false;
    private boolean savedViewsBarVisible = true;
    private boolean topContextBarVisible = false;
    private boolean lastFocusedRight = false;
    private boolean smallScreen = false;
    private boolean leftBeforeSmall = false;
    private boolean rightBeforeSmall = false;

    public int requestedLeftWidth() { return requestedLeftWidth; }
    public int requestedRightWidth() { return requestedRightWidth; }

    public void setRequestedLeftWidth(int w) {
        requestedLeftWidth = Math.max(MIN_DOCK_WIDTH, Math.min(MAX_DOCK_WIDTH, w));
    }

    public void setRequestedRightWidth(int w) {
        requestedRightWidth = Math.max(MIN_DOCK_WIDTH, Math.min(MAX_DOCK_WIDTH, w));
    }

    public boolean isLeftCollapsed() { return leftCollapsed; }
    public boolean isRightCollapsed() { return rightCollapsed; }
    public boolean isSavedViewsBarVisible() { return savedViewsBarVisible; }
    public boolean isTopContextBarVisible() { return topContextBarVisible; }

    public void setSavedViewsBarVisible(boolean visible) {
        savedViewsBarVisible = visible;
    }

    public void setTopContextBarVisible(boolean visible) {
        topContextBarVisible = visible;
    }

    public void setLeftCollapsed(boolean collapsed, int screenW) {
        leftCollapsed = collapsed;
        if (!collapsed) {
            lastFocusedRight = false;
            if (screenW < SINGLE_DOCK_THRESHOLD_W || smallScreen) rightCollapsed = true;
        }
    }

    public void setRightCollapsed(boolean collapsed, int screenW) {
        rightCollapsed = collapsed;
        if (!collapsed) {
            lastFocusedRight = true;
            if (screenW < SINGLE_DOCK_THRESHOLD_W || smallScreen) leftCollapsed = true;
        }
    }

    public boolean isSmallScreen(int screenW, int screenH) {
        return screenW < SMALL_SCREEN_W || screenH < SMALL_SCREEN_H;
    }

    /**
     * A small screen starts with both docks folded, so that the world is what is seen; each can still be opened, one at
     * a time. Growing out of it brings back the docks that were open before.
     */
    private void followSmallScreen(boolean small) {
        if (small == smallScreen) return;
        smallScreen = small;
        if (small) {
            leftBeforeSmall = leftCollapsed;
            rightBeforeSmall = rightCollapsed;
            leftCollapsed = true;
            rightCollapsed = true;
        } else {
            leftCollapsed = leftBeforeSmall;
            rightCollapsed = rightBeforeSmall;
        }
    }

    /** Computes outer activity rails, dock rects, viewport, top bar, and status bar. */
    public LayoutFrame compute(int screenW, int screenH) {
        return compute(screenW, screenH, null, 1f);
    }

    public LayoutFrame compute(int screenW, int screenH, LayoutFrame previous, float animationAlpha) {
        int sw = Math.max(1, screenW);
        int sh = Math.max(1, screenH);
        followSmallScreen(isSmallScreen(sw, sh));
        int topH = TOP_BAR_HEIGHT;
        int tcH = topContextBarVisible ? TOP_CONTEXT_BAR_HEIGHT : 0;
        int statusH = STATUS_BAR_HEIGHT;
        int bodyY = topH + tcH;
        int bodyH = Math.max(0, sh - bodyY - statusH);

        int railW = (sw >= SMALL_SCREEN_W) ? ACTIVITY_RAIL_WIDTH : 0;
        boolean effLeftCollapsed = leftCollapsed;
        boolean effRightCollapsed = rightCollapsed;
        if (sw < SINGLE_DOCK_THRESHOLD_W && !effLeftCollapsed && !effRightCollapsed) {
            if (lastFocusedRight) effLeftCollapsed = true;
            else effRightCollapsed = true;
        }

        int lw = effLeftCollapsed ? 0 : Math.max(MIN_DOCK_WIDTH, Math.min(MAX_DOCK_WIDTH, requestedLeftWidth));
        int rw = effRightCollapsed ? 0 : Math.max(MIN_DOCK_WIDTH, Math.min(MAX_DOCK_WIDTH, requestedRightWidth));

        int maxCombined = Math.max(0, sw - railW * 2 - MIN_VIEWPORT_WIDTH);
        if (lw + rw > maxCombined) {
            if (lw > 0 && rw > 0) {
                int excess = (lw + rw) - maxCombined;
                int half = (excess + 1) / 2;
                int shrinkL = Math.min(half, Math.max(0, lw - MIN_DOCK_WIDTH));
                int shrinkR = Math.min(excess - shrinkL, Math.max(0, rw - MIN_DOCK_WIDTH));
                lw -= shrinkL;
                rw -= shrinkR;
                int rem = (lw + rw) - maxCombined;
                if (rem > 0) {
                    int extraL = Math.min(rem, Math.max(0, lw - MIN_DOCK_WIDTH));
                    lw -= extraL;
                    rem -= extraL;
                    int extraR = Math.min(rem, Math.max(0, rw - MIN_DOCK_WIDTH));
                    rw -= extraR;
                }
                if (lw + rw > maxCombined) {
                    if (lastFocusedRight) lw = 0;
                    else rw = 0;
                }
            }
            if (lw > 0 && rw == 0) lw = Math.min(lw, maxCombined);
            if (rw > 0 && lw == 0) rw = Math.min(rw, maxCombined);
            if (lw > 0 && lw < 60) lw = 0;
            if (rw > 0 && rw < 60) rw = 0;
        }

        if (previous != null && previous.screenW() == sw && previous.screenH() == sh && animationAlpha < 1f) {
            lw = approachWidth(previous.leftDock().width(), lw, animationAlpha);
            rw = approachWidth(previous.rightDock().width(), rw, animationAlpha);
        }
        int vpX = railW + lw;
        int vpW = Math.max(1, sw - railW * 2 - lw - rw);
        int svH = (savedViewsBarVisible && bodyH >= 100) ? SAVED_VIEWS_BAR_HEIGHT : 0;

        Rect topBar = new Rect(0, 0, sw, topH);
        Rect topContextBar = new Rect(0, topH, sw, tcH);
        Rect savedViews = new Rect(vpX, bodyY, vpW, svH);
        Rect leftRail = new Rect(0, bodyY, railW, bodyH);
        Rect leftDock = new Rect(railW, bodyY, lw, bodyH);
        Rect rightRail = new Rect(sw - railW, bodyY, railW, bodyH);
        Rect rightDock = new Rect(sw - railW - rw, bodyY, rw, bodyH);
        Rect viewport = new Rect(vpX, bodyY + svH, vpW, Math.max(1, bodyH - svH));
        Rect statusBar = new Rect(0, sh - statusH, sw, statusH);
        return new LayoutFrame(sw, sh, topBar, savedViews, topContextBar, leftRail, leftDock, rightDock, rightRail, viewport, statusBar);
    }

    private static int approachWidth(int current, int target, float alpha) {
        int distance = target - current;
        int step = (int) Math.ceil(Math.abs(distance) * alpha);
        return current + Integer.signum(distance) * Math.min(Math.abs(distance), step);
    }

    public record LayoutFrame(
            int screenW,
            int screenH,
            Rect topBar,
            Rect savedViewsBar,
            Rect topContextBar,
            Rect leftRail,
            Rect leftDock,
            Rect rightDock,
            Rect rightRail,
            Rect viewport,
            Rect statusBar
    ) {
        public ViewportBounds viewportBounds() {
            return new ViewportBounds(viewport.x, viewport.y, viewport.width, viewport.height);
        }

        public List<RegionSnapshot> toSnapshots() {
            return List.of(
                new RegionSnapshot("topBar", topBar.x, topBar.y, topBar.width, topBar.height, false, true),
                new RegionSnapshot("savedViewsBar", savedViewsBar.x, savedViewsBar.y, savedViewsBar.width, savedViewsBar.height, false, savedViewsBar.height > 0),
                new RegionSnapshot("topContextBar", topContextBar.x, topContextBar.y, topContextBar.width, topContextBar.height, false, topContextBar.height > 0),
                new RegionSnapshot("leftRail", leftRail.x, leftRail.y, leftRail.width, leftRail.height, false, leftRail.width > 0),
                new RegionSnapshot("leftDock", leftDock.x, leftDock.y, leftDock.width, leftDock.height, false, leftDock.width > 0),
                new RegionSnapshot("rightDock", rightDock.x, rightDock.y, rightDock.width, rightDock.height, false, rightDock.width > 0),
                new RegionSnapshot("rightRail", rightRail.x, rightRail.y, rightRail.width, rightRail.height, false, rightRail.width > 0),
                new RegionSnapshot("viewport", viewport.x, viewport.y, viewport.width, viewport.height, false, true),
                new RegionSnapshot("statusBar", statusBar.x, statusBar.y, statusBar.width, statusBar.height, false, true)
            );
        }
    }
}
