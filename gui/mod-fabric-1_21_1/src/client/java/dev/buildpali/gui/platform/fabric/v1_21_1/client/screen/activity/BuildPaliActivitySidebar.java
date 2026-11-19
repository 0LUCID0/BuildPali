package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;

/**
 * Activity Sidebar & Dock Manager.
 * Orchestrates left/right slim activity rails (26px) and collapsible dock panel containers.
 *
 * Delegated components:
 * - {@link ActivitySidebarLayoutCalculator}: Calculates responsive dock width budgets.
 * - {@link ActivityBarButtonRenderer}: Renders custom activity bar buttons and tooltips.
 */
public class BuildPaliActivitySidebar {

    public static final int LEFT_ACTIVITY_W = ActivitySidebarLayoutCalculator.LEFT_ACTIVITY_W;
    public static final int RIGHT_ACTIVITY_W = ActivitySidebarLayoutCalculator.RIGHT_ACTIVITY_W;
    public static final int COLLAPSED_ACTIVITY_W = ActivitySidebarLayoutCalculator.COLLAPSED_ACTIVITY_W;
    public static final int MIN_DOCK_WIDTH = ActivitySidebarLayoutCalculator.MIN_DOCK_WIDTH;
    public static final int MAX_DOCK_WIDTH = ActivitySidebarLayoutCalculator.MAX_DOCK_WIDTH;

    private int currentLeftWidth = GuiLayoutConstants.LEFT_PANEL_WIDTH;
    private int currentRightWidth = GuiLayoutConstants.RIGHT_PANEL_WIDTH;
    private int effectiveLeftWidth = GuiLayoutConstants.LEFT_PANEL_WIDTH;
    private int effectiveRightWidth = GuiLayoutConstants.RIGHT_PANEL_WIDTH;
    private boolean leftWidthCustomized = false;
    private boolean rightWidthCustomized = false;
    private int lastScreenWidth = 0;

    private final BuildPaliOwoMainScreen mainScreen;
    private FlowLayout leftActivityBar;
    private FlowLayout rightActivityBar;
    private FlowLayout leftDockContainer;
    private FlowLayout rightDockContainer;
    private boolean isLeftSidebarCollapsed = false;
    private boolean isRightSidebarCollapsed = false;
    private boolean isLeftDockCollapsed = false;
    private boolean isRightDockCollapsed = false;
    /** Hidden by the layout to keep the viewport (not the user's choice): see ActivitySidebarLayoutCalculator. */
    private boolean autoLeftDock, autoRightDock, autoLeftBar, autoRightBar;
    /** Which dock stays when only one fits: the one opened last. */
    private boolean preferRight = true;

    public BuildPaliActivitySidebar(BuildPaliOwoMainScreen mainScreen) {
        this.mainScreen = mainScreen;
    }

    public FlowLayout createLeftActivityBar() {
        int initialWidth = isLeftSidebarCollapsed ? COLLAPSED_ACTIVITY_W : LEFT_ACTIVITY_W;
        leftActivityBar = Containers.verticalFlow(Sizing.fixed(initialWidth), Sizing.fill());
        leftActivityBar.surface(EditorStyle.surface(EditorStyle.Token.ACTIVITY_BAR));
        rebuildLeftActivityBar();
        return leftActivityBar;
    }

    public FlowLayout createRightActivityBar() {
        int initialWidth = isRightSidebarCollapsed ? COLLAPSED_ACTIVITY_W : RIGHT_ACTIVITY_W;
        rightActivityBar = Containers.verticalFlow(Sizing.fixed(initialWidth), Sizing.fill());
        rightActivityBar.surface(EditorStyle.surface(EditorStyle.Token.ACTIVITY_BAR));
        rebuildRightActivityBar();
        return rightActivityBar;
    }

    public FlowLayout createLeftDockContainer() {
        int initialWidth = (isLeftSidebarCollapsed || isLeftDockCollapsed) ? 0 : effectiveLeftWidth;
        leftDockContainer = Containers.verticalFlow(Sizing.fixed(initialWidth), Sizing.fill());
        leftDockContainer.surface(EditorStyle.surface(EditorStyle.Token.WINDOW_BG)).padding(Insets.of(0));
        return leftDockContainer;
    }

    public FlowLayout createRightDockContainer() {
        int initialWidth = (isRightSidebarCollapsed || isRightDockCollapsed) ? 0 : effectiveRightWidth;
        rightDockContainer = Containers.verticalFlow(Sizing.fixed(initialWidth), Sizing.fill());
        rightDockContainer.surface(EditorStyle.surface(EditorStyle.Token.WINDOW_BG)).padding(Insets.of(0));
        return rightDockContainer;
    }

    public void toggleLeftDock() {
        if (autoLeftDock || autoLeftBar) {   // hidden by the layout: the button opens it
            ensureLeftDockVisible();
            if (mainScreen != null) {
                mainScreen.updateBodyLayoutWidths();
                mainScreen.rebuildAllDockTabs();
            }
            return;
        }
        if (isLeftSidebarCollapsed) {
            isLeftSidebarCollapsed = false;
        }
        isLeftDockCollapsed = !isLeftDockCollapsed;
        if (!isLeftDockCollapsed) preferRight = false;
        refit();
        updateLeftDockSize();
        if (mainScreen != null) {
            mainScreen.updateBodyLayoutWidths();
            mainScreen.rebuildAllDockTabs();
        }
        rebuildLeftActivityBar();
    }

    public void toggleRightDock() {
        if (autoRightDock || autoRightBar) {
            ensureRightDockVisible();
            if (mainScreen != null) {
                mainScreen.updateBodyLayoutWidths();
                mainScreen.rebuildAllDockTabs();
            }
            return;
        }
        if (isRightSidebarCollapsed) {
            isRightSidebarCollapsed = false;
        }
        isRightDockCollapsed = !isRightDockCollapsed;
        if (!isRightDockCollapsed) preferRight = true;
        refit();
        updateRightDockSize();
        if (mainScreen != null) {
            mainScreen.updateBodyLayoutWidths();
            mainScreen.rebuildAllDockTabs();
        }
        rebuildRightActivityBar();
    }

    public void toggleLeftSidebarCollapse() {
        isLeftSidebarCollapsed = !isLeftSidebarCollapsed;
        isLeftDockCollapsed = isLeftSidebarCollapsed;
        if (!isLeftDockCollapsed) preferRight = false;
        refit();
        updateLeftDockSize();
        rebuildLeftActivityBar();
    }

    public void toggleRightSidebarCollapse() {
        isRightSidebarCollapsed = !isRightSidebarCollapsed;
        isRightDockCollapsed = isRightSidebarCollapsed;
        if (!isRightDockCollapsed) preferRight = true;
        refit();
        updateRightDockSize();
        rebuildRightActivityBar();
    }

    public void setCollapsedState(boolean leftCollapsed, boolean rightCollapsed) {
        isLeftSidebarCollapsed = leftCollapsed;
        isRightSidebarCollapsed = rightCollapsed;
        isLeftDockCollapsed = isLeftSidebarCollapsed;
        isRightDockCollapsed = isRightSidebarCollapsed;
        updateLeftDockSize();
        updateRightDockSize();
        rebuildLeftActivityBar();
        rebuildRightActivityBar();
    }

    public boolean isLeftDockCollapsed() { return isLeftSidebarCollapsed || isLeftDockCollapsed || autoLeftDock || autoLeftBar; }
    /** True only when the layout auto-hid the left dock because the viewport is too narrow for dual-dock. */
    public boolean isLeftDockAutoHidden() { return autoLeftDock || autoLeftBar; }
    public boolean isRightDockCollapsed() { return isRightSidebarCollapsed || isRightDockCollapsed || autoRightDock || autoRightBar; }
    public boolean isLeftSidebarCollapsed() { return isLeftSidebarCollapsed; }
    public boolean isRightSidebarCollapsed() { return isRightSidebarCollapsed; }

    public void ensureLeftDockVisible() {
        isLeftSidebarCollapsed = false;
        isLeftDockCollapsed = false;
        preferRight = false;
        refit();
        updateLeftDockSize();
        rebuildLeftActivityBar();
    }

    public void ensureRightDockVisible() {
        isRightSidebarCollapsed = false;
        isRightDockCollapsed = false;
        preferRight = true;
        refit();
        updateRightDockSize();
        rebuildRightActivityBar();
    }

    public int getLeftReservedWidth() { return getLeftActivityWidth() + getLeftDockWidth(); }
    public int getRightReservedWidth() { return getRightActivityWidth() + getRightDockWidth(); }

    public int getLeftActivityWidth() { return isLeftSidebarCollapsed || autoLeftBar ? COLLAPSED_ACTIVITY_W : LEFT_ACTIVITY_W; }
    public int getRightActivityWidth() { return isRightSidebarCollapsed || autoRightBar ? COLLAPSED_ACTIVITY_W : RIGHT_ACTIVITY_W; }
    public int getLeftDockWidth() { return isLeftDockCollapsed() ? 0 : effectiveLeftWidth; }
    public int getRightDockWidth() { return isRightDockCollapsed() ? 0 : effectiveRightWidth; }

    /** Lays the docks out again for the last screen width (after the user opened or shut one). */
    private void refit() {
        if (lastScreenWidth > 0) fitToScreenWidth(lastScreenWidth);
    }

    public void setLeftDockWidth(int width) {
        this.leftWidthCustomized = true;
        this.currentLeftWidth = Math.max(MIN_DOCK_WIDTH, Math.min(MAX_DOCK_WIDTH, width));
        this.effectiveLeftWidth = this.currentLeftWidth;
        if (lastScreenWidth > 0) fitToScreenWidth(lastScreenWidth);
        else updateLeftDockSize();
    }

    public void setRightDockWidth(int width) {
        this.rightWidthCustomized = true;
        this.currentRightWidth = Math.max(MIN_DOCK_WIDTH, Math.min(MAX_DOCK_WIDTH, width));
        this.effectiveRightWidth = this.currentRightWidth;
        if (lastScreenWidth > 0) fitToScreenWidth(lastScreenWidth);
        else updateRightDockSize();
    }

    public void fitToScreenWidth(int screenWidth) {
        this.lastScreenWidth = screenWidth;
        boolean wide = !ActivitySidebarLayoutCalculator.isCompactViewport(screenWidth);
        int prefLeft = (!leftWidthCustomized && wide) ? Math.max(currentLeftWidth, 160) : currentLeftWidth;
        int prefRight = (!rightWidthCustomized && wide) ? Math.max(currentRightWidth, 160) : currentRightWidth;
        var result = ActivitySidebarLayoutCalculator.fitToScreenWidth(
                screenWidth, prefLeft, prefRight,
                isLeftSidebarCollapsed, isRightSidebarCollapsed,
                isLeftDockCollapsed, isRightDockCollapsed, preferRight
        );
        this.effectiveLeftWidth = result.effectiveLeftWidth();
        this.effectiveRightWidth = result.effectiveRightWidth();
        // the layout's own hiding, kept apart from the user's state (it used to overwrite it)
        boolean dockAutoChanged = autoLeftDock != result.leftDockHidden() || autoRightDock != result.rightDockHidden();
        boolean changed = dockAutoChanged
            || autoLeftBar != result.leftBarHidden() || autoRightBar != result.rightBarHidden();
        this.autoLeftDock = result.leftDockHidden();
        this.autoRightDock = result.rightDockHidden();
        this.autoLeftBar = result.leftBarHidden();
        this.autoRightBar = result.rightBarHidden();
        updateLeftDockSize();
        updateRightDockSize();
        if (changed) {   // the bars' open/shut marks follow
            if (leftActivityBar != null) rebuildLeftActivityBar();
            if (rightActivityBar != null) rebuildRightActivityBar();
        }
        if (dockAutoChanged && mainScreen != null && mainScreen.getTabStateManager() != null) {
            // Re-evaluate Mode A active-tool hosting inside the right dock when crossing the responsive breakpoint
            mainScreen.rebuildAllDockTabs();
        }
    }

    public void updateLeftDockSize() {
        if (leftDockContainer != null) {
            leftDockContainer.sizing(Sizing.fixed(getLeftDockWidth()), Sizing.fill());
        }
        if (leftActivityBar != null) {
            int newWidth = getLeftActivityWidth();
            leftActivityBar.sizing(Sizing.fixed(newWidth), Sizing.fill());
        }
    }

    public void updateRightDockSize() {
        if (rightDockContainer != null) {
            rightDockContainer.sizing(Sizing.fixed(getRightDockWidth()), Sizing.fill());
        }
        if (rightActivityBar != null) {
            int newWidth = getRightActivityWidth();
            rightActivityBar.sizing(Sizing.fixed(newWidth), Sizing.fill());
        }
    }

    public void rebuildLeftActivityBar() {
        ActivityBarButtonRenderer.rebuildLeftBar(leftActivityBar, isLeftSidebarCollapsed || autoLeftBar, isLeftDockCollapsed(), mainScreen, () -> {
            if (mainScreen != null) {
                mainScreen.toggleLeftDock();
            } else {
                toggleLeftDock();
            }
        });
    }

    public void rebuildRightActivityBar() {
        ActivityBarButtonRenderer.rebuildRightBar(
                rightActivityBar, isRightSidebarCollapsed || autoRightBar, isRightDockCollapsed(),
                mainScreen, this::toggleRightDock, this::ensureRightDockVisible, this::rebuildRightActivityBar
        );
    }

    public FlowLayout getLeftDockContainer() { return leftDockContainer; }
    public FlowLayout getRightActivityBar() { return rightActivityBar; }
    public FlowLayout getRightDockContainer() { return rightDockContainer; }
}
