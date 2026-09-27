package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.ViewportBounds;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;

/**
 * Handles sidebar toggling, dock layout queries, reserved width calculations,
 * and navigation event delegation for BuildPaliOwoMainScreen.
 */
public class MainScreenNavigationBridge {

    private static final int LEFT_W = GuiLayoutConstants.LEFT_PANEL_WIDTH;
    private static final int RIGHT_W = GuiLayoutConstants.RIGHT_PANEL_WIDTH;
    public static final int TOOLBAR_H = GuiLayoutConstants.TOOLBAR_HEIGHT;

    private final BuildPaliOwoMainScreen screen;
    private final DockNavigationCoordinator navigationCoordinator;
    private final DockSplitterHandler splitterHandler;

    public MainScreenNavigationBridge(
            BuildPaliOwoMainScreen screen,
            DockNavigationCoordinator navigationCoordinator,
            DockSplitterHandler splitterHandler
    ) {
        this.screen = screen;
        this.navigationCoordinator = navigationCoordinator;
        this.splitterHandler = splitterHandler;
    }

    public DockNavigationCoordinator getNavigationCoordinator() {
        return navigationCoordinator;
    }

    public DockSplitterHandler getSplitterHandler() {
        return splitterHandler;
    }

    public void toggleLeftSidebarCollapse() {
        MainScreenSidebarLayoutController.toggleLeftSidebar(screen);
    }

    public void toggleRightSidebarCollapse() {
        MainScreenSidebarLayoutController.toggleRightSidebar(screen);
    }

    public void toggleLeftDock() {
        MainScreenSidebarLayoutController.toggleLeftDock(screen);
    }

    public void toggleRightDock() {
        MainScreenSidebarLayoutController.toggleRightDock(screen);
    }

    public void refreshLayoutAndDocks() {
        MainScreenSidebarLayoutController.refreshLayoutAndDocks(screen);
    }

    public boolean isLeftSidebarCollapsed() {
        return screen.getActivitySidebarManager() != null && screen.getActivitySidebarManager().isLeftSidebarCollapsed();
    }

    public boolean isRightSidebarCollapsed() {
        return screen.getActivitySidebarManager() != null && screen.getActivitySidebarManager().isRightSidebarCollapsed();
    }

    public String getTopbarContextText() {
        return navigationCoordinator.getTopbarContextText(screen.getTabStateManager());
    }

    public void activateLeftPanel(DockablePanel.PanelType panelType) {
        navigationCoordinator.activateLeftPanel(screen, panelType);
    }

    public void activateRightPanel(DockablePanel.PanelType panelType) {
        navigationCoordinator.activateRightPanel(screen, panelType);
    }

    public BuildPaliOwoMainScreen.LeftToolMenu getLeftToolMenu() {
        return navigationCoordinator.getLeftToolMenu();
    }

    public BuildPaliOwoMainScreen.DockContext getActiveDockContext() {
        return navigationCoordinator.getActiveDockContext();
    }

    public DockablePanel.PanelType getActiveRightPanelType() {
        return navigationCoordinator.getActiveRightPanelType();
    }

    public int getLeftReservedWidth() {
        return screen.getActivitySidebarManager() != null
                ? screen.getActivitySidebarManager().getLeftReservedWidth()
                : LEFT_W;
    }

    public int getRightReservedWidth() {
        return screen.getActivitySidebarManager() != null
                ? screen.getActivitySidebarManager().getRightReservedWidth()
                : RIGHT_W;
    }

    public ViewportBounds getViewportBounds() {
        return ViewportBounds.fromReserved(
                screen.width,
                screen.height,
                TOOLBAR_H,
                getLeftReservedWidth(),
                getRightReservedWidth()
        );
    }

    public void selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu menu) {
        navigationCoordinator.selectLeftToolMenu(screen, menu);
    }

    public void updateBodyLayoutWidths() {
        splitterHandler.updateBodyLayoutWidths(
                screen.getCenterViewportContainer(),
                screen.getActivitySidebarManager(),
                screen.width
        );
    }

    public void onStyleChanged() {
        MainScreenSidebarLayoutController.handleStyleChanged(screen);
    }

    public void onUiScaleChanged() {
        refreshLayoutAndDocks();
    }

    public void openOwoPanelScreen(String panelKey) {
        BuildPaliSubScreenRouter.routeToPanel(screen, panelKey);
    }
}
