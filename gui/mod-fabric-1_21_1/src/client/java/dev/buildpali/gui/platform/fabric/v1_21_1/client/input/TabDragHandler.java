package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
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
     * dockMode는 변경하지 않고, 패널의 위치만 직접 제어합니다.
     * 이렇게 하면 render() 호출 시 위치가 고정된 좌표로 되돌아가지 않습니다.
     */
    public void updateDraggedTabPosition(double mouseX, double mouseY, TabManager leftTabManager, TabManager rightTabManager,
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
            // 드래그 중: 패널을 FLOATING 모드로 설정하여 위치를 고정하고
            // 직접 x, y를 제어합니다 (render에서 위치를 변경하지 않도록)
            if (panel.dockMode != 2) { // 2 = FLOATING
                panel.dockMode = 2; // FLOATING 모드로 변경
            }

            // 마우스 위치에 따라 패널 위치만 업데이트
            // (dockMode가 FLOATING이면 render에서 x, y를 변경하지 않음)
            panel.x = (int) mouseX - LEFT_PANEL_WIDTH / 2;
            panel.y = (int) Math.max(TOOLBAR_HEIGHT + TAB_BAR_HEIGHT, mouseY - 15);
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
        if (tabIndex >= 0 && stateManager.draggedTabManager != null) {
            TabManager.Tab draggedTab = stateManager.draggedTabManager.getTabs().get(tabIndex);
            if (draggedTab != null && draggedTab.panel != null) {
                // 드래그 종료 시 마우스 위치에 따라 dockMode 결정
                if (mouseX < (screenWidth / 2.0)) {
                    // 왼쪽으로 도킹
                    draggedTab.panel.dockMode = DOCK_LEFT;
                    draggedTab.panel.x = 0;
                } else {
                    // 오른쪽으로 도킹
                    draggedTab.panel.dockMode = DOCK_RIGHT;
                    draggedTab.panel.x = screenWidth - RIGHT_PANEL_WIDTH;
                }
            }
        }

        stateManager.isDraggingTab = false;
        stateManager.draggedTabManager = null;
        stateManager.draggedTabIndex = -1;
    }
}

