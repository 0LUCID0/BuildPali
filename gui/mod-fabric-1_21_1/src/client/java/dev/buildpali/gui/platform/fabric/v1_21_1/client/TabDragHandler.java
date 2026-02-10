package dev.buildpali.gui.platform.fabric.v1_21_1.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import java.util.List;

/**
 * 탭 드래그 처리 - 탭 이동 및 도킹 로직
 */
@Environment(EnvType.CLIENT)
public class TabDragHandler {
    private final int TOOLBAR_HEIGHT;
    private final int TAB_BAR_HEIGHT;
    private final int LEFT_PANEL_WIDTH;
    private final int RIGHT_PANEL_WIDTH;
    private final int DOCK_LEFT = 0;
    private final int DOCK_RIGHT = 1;
    private final int DOCK_LEFT_TOP = 3;
    private final int DOCK_LEFT_BOTTOM = 4;
    private final int DOCK_RIGHT_TOP = 5;
    private final int DOCK_RIGHT_BOTTOM = 6;

    private final GuiStateManager stateManager;
    private final int screenWidth;
    private final int screenHeight;

    public TabDragHandler(GuiStateManager stateManager, int screenWidth, int screenHeight,
                         int toolbarHeight, int tabBarHeight, int leftPanelWidth, int rightPanelWidth) {
        this.stateManager = stateManager;
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
        this.TOOLBAR_HEIGHT = toolbarHeight;
        this.TAB_BAR_HEIGHT = tabBarHeight;
        this.LEFT_PANEL_WIDTH = leftPanelWidth;
        this.RIGHT_PANEL_WIDTH = rightPanelWidth;
    }

    /**
     * 탭 드래그 중 패널 실시간 이동
     */
    public void updateDraggedTabPosition(double mouseX, TabManager leftTabManager, TabManager rightTabManager,
                                       TabManager leftTopTabManager, TabManager leftBottomTabManager,
                                       TabManager rightTopTabManager, TabManager rightBottomTabManager) {
        if (!stateManager.isDraggingTab || stateManager.draggedTabManager == null || stateManager.draggedTabIndex < 0) {
            return;
        }

        List<TabManager.Tab> tabs = stateManager.draggedTabManager.getTabs();
        if (stateManager.draggedTabIndex >= tabs.size()) {
            return;
        }

        TabManager.Tab draggedTab = tabs.get(stateManager.draggedTabIndex);
        DockablePanel panel = draggedTab.panel;

        if (panel != null) {
            // 마우스가 어느 쪽에 있는지에 따라 도킹 위치 결정
            if (mouseX < (screenWidth / 2.0)) {
                // 왼쪽으로 도킹
                panel.dockMode = DOCK_LEFT;
                panel.x = 0;
                panel.y = TOOLBAR_HEIGHT + TAB_BAR_HEIGHT;
                panel.width = LEFT_PANEL_WIDTH;
            } else {
                // 오른쪽으로 도킹
                panel.dockMode = DOCK_RIGHT;
                panel.x = screenWidth - RIGHT_PANEL_WIDTH;
                panel.y = TOOLBAR_HEIGHT + TAB_BAR_HEIGHT;
                panel.width = RIGHT_PANEL_WIDTH;
            }

            // 상하 분할 패널이 있으면 함께 이동
            if (stateManager.draggedTabManager == leftTabManager) {
                updateSplitPanelsPosition(leftTopTabManager, DOCK_LEFT_TOP);
                updateSplitPanelsPosition(leftBottomTabManager, DOCK_LEFT_BOTTOM);
            } else if (stateManager.draggedTabManager == rightTabManager) {
                updateSplitPanelsPosition(rightTopTabManager, DOCK_RIGHT_TOP);
                updateSplitPanelsPosition(rightBottomTabManager, DOCK_RIGHT_BOTTOM);
            }
        }
    }

    /**
     * 상하 분할 패널들의 위치 업데이트
     */
    private void updateSplitPanelsPosition(TabManager tabManager, int dockMode) {
        if (tabManager == null) {
            return;
        }

        for (TabManager.Tab tab : tabManager.getTabs()) {
            DockablePanel panel = tab.panel;
            if (panel != null) {
                panel.dockMode = dockMode;

                int panelHeight = (screenHeight - TOOLBAR_HEIGHT - TAB_BAR_HEIGHT) / 2;

                if (dockMode == DOCK_LEFT_TOP || dockMode == DOCK_LEFT_BOTTOM) {
                    panel.x = 0;
                    panel.width = LEFT_PANEL_WIDTH;
                    panel.y = TOOLBAR_HEIGHT + TAB_BAR_HEIGHT + (dockMode == DOCK_LEFT_BOTTOM ? panelHeight : 0);
                    panel.height = panelHeight;
                } else if (dockMode == DOCK_RIGHT_TOP || dockMode == DOCK_RIGHT_BOTTOM) {
                    panel.x = screenWidth - RIGHT_PANEL_WIDTH;
                    panel.width = RIGHT_PANEL_WIDTH;
                    panel.y = TOOLBAR_HEIGHT + TAB_BAR_HEIGHT + (dockMode == DOCK_RIGHT_BOTTOM ? panelHeight : 0);
                    panel.height = panelHeight;
                }
            }
        }
    }

    /**
     * 탭 드래그 종료 - 탭 이동 처리
     */
    public void endTabDrag(TabManager leftTabManager, TabManager rightTabManager, double mouseX, double mouseY) {
        if (!stateManager.isDraggingTab || stateManager.draggedTabManager == null) {
            stateManager.isDraggingTab = false;
            return;
        }

        int tabIndex = stateManager.draggedTabIndex;
        if (tabIndex >= 0) {
            // 왼쪽에서 우측으로 이동
            if (stateManager.draggedTabManager == leftTabManager && mouseX > (screenWidth / 2.0)) {
                TabManager.Tab moved = leftTabManager.removeTab(tabIndex);
                if (moved != null) {
                    moved.panel.dockMode = (mouseY < (screenHeight / 2.0)) ? DOCK_RIGHT_TOP : DOCK_RIGHT_BOTTOM;
                    rightTabManager.addTab(moved);
                    rightTabManager.setActiveTab(rightTabManager.getTabs().size() - 1);
                }
            }
            // 우측에서 좌측으로 이동
            else if (stateManager.draggedTabManager == rightTabManager && mouseX < (screenWidth / 2.0)) {
                TabManager.Tab moved = rightTabManager.removeTab(tabIndex);
                if (moved != null) {
                    moved.panel.dockMode = (mouseY < (screenHeight / 2.0)) ? DOCK_LEFT_TOP : DOCK_LEFT_BOTTOM;
                    leftTabManager.addTab(moved);
                    leftTabManager.setActiveTab(leftTabManager.getTabs().size() - 1);
                }
            }
        }

        stateManager.isDraggingTab = false;
        stateManager.draggedTabManager = null;
        stateManager.draggedTabIndex = -1;
    }
}

