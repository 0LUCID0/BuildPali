package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import java.util.List;

/**
 * 탭 드래그 처리 - 탭 이동 및 도킹 로직 (좌/우 단일 독)
 */
@Environment(EnvType.CLIENT)
public class TabDragHandler {
    private final int TOOLBAR_HEIGHT;
    private final int TAB_BAR_HEIGHT;
    private final int LEFT_PANEL_WIDTH;
    private final int RIGHT_PANEL_WIDTH;
    
    private final int DOCK_LEFT = 0;
    private final int DOCK_RIGHT = 1;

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
     * 드래그 중인 대상 영역(Zone) 판별
     * 리턴값:
     * - 0: LEFT
     * - 1: RIGHT
     * - -1: FLOATING / NONE
     */
    public int getDragTargetZone(double mouseX, double mouseY) {
        int panelStartY = TOOLBAR_HEIGHT;

        if (mouseX >= 0 && mouseX < LEFT_PANEL_WIDTH && mouseY >= panelStartY) {
            return 0;
        }

        int rightTabX = screenWidth - RIGHT_PANEL_WIDTH;
        if (mouseX >= rightTabX && mouseX < screenWidth && mouseY >= panelStartY) {
            return 1;
        }

        return -1;
    }

    /**
     * 탭 드래그 중 패널 실시간 이동
     */
    public void updateDraggedTabPosition(double mouseX, double mouseY) {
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
            if (panel.dockMode != 2) { // 2 = FLOATING
                panel.dockMode = 2; // FLOATING 모드로 변경
            }
            panel.x = (int) mouseX - panel.width / 2;
            panel.y = (int) Math.max(TOOLBAR_HEIGHT + TAB_BAR_HEIGHT, mouseY - 15);
        }
    }

    /**
     * 탭 드래그 종료 및 도킹 re-parenting 처리
     */
    public void endTabDrag(TabManager left, TabManager right,
                           double mouseX, double mouseY) {
        if (!stateManager.isDraggingTab || stateManager.draggedTabManager == null) {
            stateManager.isDraggingTab = false;
            return;
        }

        TabManager srcManager = stateManager.draggedTabManager;
        int tabIndex = stateManager.draggedTabIndex;

        if (tabIndex >= 0 && tabIndex < srcManager.getTabs().size()) {
            int originalDockMode = srcManager.getTabs().get(tabIndex).panel != null
                ? srcManager.getTabs().get(tabIndex).panel.dockMode
                : DOCK_LEFT;
            TabManager.Tab draggedTab = srcManager.removeTab(tabIndex);
            if (draggedTab != null && draggedTab.panel != null) {
                int targetZone = getDragTargetZone(mouseX, mouseY);
                TabManager destManager = null;
                int newDockMode = 2; // Default to FLOATING if central drop

                switch (targetZone) {
                    case 0: // LEFT
                        destManager = left;
                        newDockMode = DOCK_LEFT;
                        break;
                    case 1: // RIGHT
                        destManager = right;
                        newDockMode = DOCK_RIGHT;
                        break;
                    default:
                        // Floating: Keep it floating, create floating panel data if necessary
                        newDockMode = 2; // FLOATING
                        break;
                }

                draggedTab.panel.dockMode = newDockMode;
                if (newDockMode == DOCK_LEFT) {
                    draggedTab.panel.x = 0;
                } else if (newDockMode == DOCK_RIGHT) {
                    draggedTab.panel.x = screenWidth - RIGHT_PANEL_WIDTH;
                }

                if (destManager != null) {
                    destManager.addTab(draggedTab);
                    destManager.setActiveTab(destManager.getTabs().size() - 1);
                } else {
                    // Floating으로 해제되었을 때, 소스 매니저에 다시 복귀시키거나 floating 윈도우 생성 가능.
                    // 복귀 처리가 사용자 친화적이므로 원래 매니저로 복구
                    draggedTab.panel.dockMode = originalDockMode == DOCK_RIGHT ? DOCK_RIGHT : DOCK_LEFT;
                    srcManager.addTab(draggedTab);
                    srcManager.setActiveTab(srcManager.getTabs().size() - 1);
                }
            }
        }

        stateManager.isDraggingTab = false;
        stateManager.draggedTabManager = null;
        stateManager.draggedTabIndex = -1;
    }

}
