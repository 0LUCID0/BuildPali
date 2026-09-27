package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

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
        if (isLeftSidebarCollapsed) {
            isLeftSidebarCollapsed = false;
        }
        isLeftDockCollapsed = !isLeftDockCollapsed;
        updateLeftDockSize();
        if (mainScreen != null) {
            mainScreen.updateBodyLayoutWidths();
            mainScreen.rebuildAllDockTabs();
        }
        rebuildLeftActivityBar();
    }

    public void toggleRightDock() {
        if (isRightSidebarCollapsed) {
            isRightSidebarCollapsed = false;
        }
        isRightDockCollapsed = !isRightDockCollapsed;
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
        updateLeftDockSize();
        rebuildLeftActivityBar();
    }

    public void toggleRightSidebarCollapse() {
        isRightSidebarCollapsed = !isRightSidebarCollapsed;
        isRightDockCollapsed = isRightSidebarCollapsed;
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

    public boolean isLeftDockCollapsed() { return isLeftSidebarCollapsed || isLeftDockCollapsed; }
    public boolean isRightDockCollapsed() { return isRightSidebarCollapsed || isRightDockCollapsed; }
    public boolean isLeftSidebarCollapsed() { return isLeftSidebarCollapsed; }
    public boolean isRightSidebarCollapsed() { return isRightSidebarCollapsed; }

    public void ensureLeftDockVisible() {
        isLeftSidebarCollapsed = false;
        isLeftDockCollapsed = false;
        updateLeftDockSize();
        rebuildLeftActivityBar();
    }

    public void ensureRightDockVisible() {
        isRightSidebarCollapsed = false;
        isRightDockCollapsed = false;
        updateRightDockSize();
        rebuildRightActivityBar();
    }

    public int getLeftReservedWidth() {
        int actW = isLeftSidebarCollapsed ? COLLAPSED_ACTIVITY_W : LEFT_ACTIVITY_W;
        int dockW = (isLeftSidebarCollapsed || isLeftDockCollapsed) ? 0 : effectiveLeftWidth;
        return actW + dockW;
    }

    public int getRightReservedWidth() {
        int actW = isRightSidebarCollapsed ? COLLAPSED_ACTIVITY_W : RIGHT_ACTIVITY_W;
        int dockW = (isRightSidebarCollapsed || isRightDockCollapsed) ? 0 : effectiveRightWidth;
        return actW + dockW;
    }

    public int getLeftActivityWidth() { return isLeftSidebarCollapsed ? COLLAPSED_ACTIVITY_W : LEFT_ACTIVITY_W; }
    public int getRightActivityWidth() { return isRightSidebarCollapsed ? COLLAPSED_ACTIVITY_W : RIGHT_ACTIVITY_W; }
    public int getLeftDockWidth() { return (isLeftSidebarCollapsed || isLeftDockCollapsed) ? 0 : effectiveLeftWidth; }
    public int getRightDockWidth() { return (isRightSidebarCollapsed || isRightDockCollapsed) ? 0 : effectiveRightWidth; }

    public void setLeftDockWidth(int width) {
        this.currentLeftWidth = Math.max(MIN_DOCK_WIDTH, Math.min(MAX_DOCK_WIDTH, width));
        this.effectiveLeftWidth = this.currentLeftWidth;
        if (lastScreenWidth > 0) fitToScreenWidth(lastScreenWidth);
        else updateLeftDockSize();
    }

    public void setRightDockWidth(int width) {
        this.currentRightWidth = Math.max(MIN_DOCK_WIDTH, Math.min(MAX_DOCK_WIDTH, width));
        this.effectiveRightWidth = this.currentRightWidth;
        if (lastScreenWidth > 0) fitToScreenWidth(lastScreenWidth);
        else updateRightDockSize();
    }

    public void fitToScreenWidth(int screenWidth) {
        this.lastScreenWidth = screenWidth;
        var result = ActivitySidebarLayoutCalculator.fitToScreenWidth(
                screenWidth, currentLeftWidth, currentRightWidth,
                isLeftSidebarCollapsed, isRightSidebarCollapsed,
                isLeftDockCollapsed, isRightDockCollapsed
        );
        this.effectiveLeftWidth = result.effectiveLeftWidth();
        this.effectiveRightWidth = result.effectiveRightWidth();
        this.isLeftSidebarCollapsed = result.leftSidebarCollapsed();
        this.isRightSidebarCollapsed = result.rightSidebarCollapsed();
        this.isLeftDockCollapsed = result.leftDockCollapsed();
        this.isRightDockCollapsed = result.rightDockCollapsed();
        updateLeftDockSize();
        updateRightDockSize();
    }

    public void updateLeftDockSize() {
        if (leftDockContainer != null) {
            int newWidth = (isLeftSidebarCollapsed || isLeftDockCollapsed) ? 0 : effectiveLeftWidth;
            leftDockContainer.sizing(Sizing.fixed(newWidth), Sizing.fill());
        }
        if (leftActivityBar != null) {
            int newWidth = isLeftSidebarCollapsed ? COLLAPSED_ACTIVITY_W : LEFT_ACTIVITY_W;
            leftActivityBar.sizing(Sizing.fixed(newWidth), Sizing.fill());
        }
    }

    public void updateRightDockSize() {
        if (rightDockContainer != null) {
            int newWidth = (isRightSidebarCollapsed || isRightDockCollapsed) ? 0 : effectiveRightWidth;
            rightDockContainer.sizing(Sizing.fixed(newWidth), Sizing.fill());
        }
        if (rightActivityBar != null) {
            int newWidth = isRightSidebarCollapsed ? COLLAPSED_ACTIVITY_W : RIGHT_ACTIVITY_W;
            rightActivityBar.sizing(Sizing.fixed(newWidth), Sizing.fill());
        }
    }

    public void rebuildLeftActivityBar() {
        ActivityBarButtonRenderer.rebuildLeftBar(leftActivityBar, isLeftSidebarCollapsed, isLeftDockCollapsed, () -> {
            if (mainScreen != null) {
                mainScreen.toggleLeftDock();
            } else {
                toggleLeftDock();
            }
        });
    }

    public void rebuildRightActivityBar() {
        ActivityBarButtonRenderer.rebuildRightBar(
                rightActivityBar, isRightSidebarCollapsed, isRightDockCollapsed,
                mainScreen, this::toggleRightDock, this::ensureRightDockVisible, this::rebuildRightActivityBar
        );
    }

    public FlowLayout getLeftDockContainer() { return leftDockContainer; }
    public FlowLayout getRightDockContainer() { return rightDockContainer; }
}
