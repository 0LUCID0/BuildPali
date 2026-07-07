package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import java.util.List;

/**
 * 탭 드래그 처리 - 탭 이동 및 도킹 로직 (좌/우 대칭 단일/분할 독 지원)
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
     * 드래그 중인 대상 영역(Zone) 판별
     * 리턴값:
     * - 0: LEFT_TOP
     * - 1: LEFT_BOTTOM
     * - 2: LEFT_SINGLE
     * - 3: RIGHT_TOP
     * - 4: RIGHT_BOTTOM
     * - 5: RIGHT_SINGLE
     * - -1: FLOATING / NONE
     */
    public int getDragTargetZone(double mouseX, double mouseY, TabManager leftTop, TabManager leftBottom,
                                 TabManager rightTop, TabManager rightBottom) {
        int panelStartY = TOOLBAR_HEIGHT;
        int availableHeight = screenHeight - panelStartY;
        int midY = panelStartY + availableHeight / 2;

        // 좌측 영역 마우스 오버
        if (mouseX >= 0 && mouseX < LEFT_PANEL_WIDTH && mouseY >= panelStartY) {
            boolean isLeftSplit = !leftTop.getTabs().isEmpty() || !leftBottom.getTabs().isEmpty();
            if (isLeftSplit) {
                // 좌측이 이미 분할 상태인 경우
                DockablePanel topPanel = leftTop.getActivePanel();
                float splitRatio = (topPanel != null) ? topPanel.splitRatio : 0.5f;
                int splitY = panelStartY + (int)(availableHeight * splitRatio);
                return (mouseY < splitY) ? 0 : 1; // 0 = LEFT_TOP, 1 = LEFT_BOTTOM
            } else {
                // 좌측이 단일 상태인 경우, 마우스 y축 위치에 따라 단일 도킹할지 분할 시작할지 선택
                if (mouseY < panelStartY + availableHeight * 0.4) {
                    return 2; // LEFT_SINGLE
                } else if (mouseY < midY) {
                    return 0; // LEFT_TOP (분할 시작)
                } else {
                    return 1; // LEFT_BOTTOM (분할 시작)
                }
            }
        }

        // 우측 영역 마우스 오버
        int rightTabX = screenWidth - RIGHT_PANEL_WIDTH;
        if (mouseX >= rightTabX && mouseX < screenWidth && mouseY >= panelStartY) {
            boolean isRightSplit = !rightTop.getTabs().isEmpty() || !rightBottom.getTabs().isEmpty();
            if (isRightSplit) {
                // 우측이 이미 분할 상태인 경우
                DockablePanel topPanel = rightTop.getActivePanel();
                float splitRatio = (topPanel != null) ? topPanel.splitRatio : 0.5f;
                int splitY = panelStartY + (int)(availableHeight * splitRatio);
                return (mouseY < splitY) ? 3 : 4; // 3 = RIGHT_TOP, 4 = RIGHT_BOTTOM
            } else {
                // 우측이 단일 상태인 경우
                if (mouseY < panelStartY + availableHeight * 0.4) {
                    return 5; // RIGHT_SINGLE
                } else if (mouseY < midY) {
                    return 3; // RIGHT_TOP (분할 시작)
                } else {
                    return 4; // RIGHT_BOTTOM (분할 시작)
                }
            }
        }

        return -1; // 중앙 또는 플로팅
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
    public void endTabDrag(TabManager left, TabManager leftTop, TabManager leftBottom,
                           TabManager right, TabManager rightTop, TabManager rightBottom,
                           double mouseX, double mouseY) {
        if (!stateManager.isDraggingTab || stateManager.draggedTabManager == null) {
            stateManager.isDraggingTab = false;
            return;
        }

        TabManager srcManager = stateManager.draggedTabManager;
        int tabIndex = stateManager.draggedTabIndex;

        if (tabIndex >= 0 && tabIndex < srcManager.getTabs().size()) {
            TabManager.Tab draggedTab = srcManager.removeTab(tabIndex);
            if (draggedTab != null && draggedTab.panel != null) {
                int targetZone = getDragTargetZone(mouseX, mouseY, leftTop, leftBottom, rightTop, rightBottom);
                TabManager destManager = null;
                int newDockMode = 2; // Default to FLOATING if central drop

                switch (targetZone) {
                    case 0: // LEFT_TOP
                        destManager = leftTop;
                        newDockMode = DOCK_LEFT_TOP;
                        // 만약 좌측이 단일 상태였다면, 기존 탭들을 leftTop으로 이관
                        if (!left.getTabs().isEmpty()) {
                            for (TabManager.Tab t : left.getTabs()) {
                                t.panel.dockMode = DOCK_LEFT_TOP;
                                leftTop.addTab(t);
                            }
                            left.getTabs().clear();
                        }
                        break;
                    case 1: // LEFT_BOTTOM
                        destManager = leftBottom;
                        newDockMode = DOCK_LEFT_BOTTOM;
                        // 만약 좌측이 단일 상태였다면, 기존 탭들을 leftTop으로 이관
                        if (!left.getTabs().isEmpty()) {
                            for (TabManager.Tab t : left.getTabs()) {
                                t.panel.dockMode = DOCK_LEFT_TOP;
                                leftTop.addTab(t);
                            }
                            left.getTabs().clear();
                        }
                        break;
                    case 2: // LEFT_SINGLE
                        destManager = left;
                        newDockMode = DOCK_LEFT;
                        break;
                    case 3: // RIGHT_TOP
                        destManager = rightTop;
                        newDockMode = DOCK_RIGHT_TOP;
                        // 만약 우측이 단일 상태였다면, 기존 탭들을 rightTop으로 이관
                        if (!right.getTabs().isEmpty()) {
                            for (TabManager.Tab t : right.getTabs()) {
                                t.panel.dockMode = DOCK_RIGHT_TOP;
                                rightTop.addTab(t);
                            }
                            right.getTabs().clear();
                        }
                        break;
                    case 4: // RIGHT_BOTTOM
                        destManager = rightBottom;
                        newDockMode = DOCK_RIGHT_BOTTOM;
                        // 만약 우측이 단일 상태였다면, 기존 탭들을 rightTop으로 이관
                        if (!right.getTabs().isEmpty()) {
                            for (TabManager.Tab t : right.getTabs()) {
                                t.panel.dockMode = DOCK_RIGHT_TOP;
                                rightTop.addTab(t);
                            }
                            right.getTabs().clear();
                        }
                        break;
                    case 5: // RIGHT_SINGLE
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
                    draggedTab.panel.dockMode = getDockModeForManager(srcManager);
                    srcManager.addTab(draggedTab);
                    srcManager.setActiveTab(srcManager.getTabs().size() - 1);
                }

                // 빈 상하분할 탭들을 단일 모드로 정리 (자가 치유)
                checkAndMergeSplits(left, leftTop, leftBottom, right, rightTop, rightBottom);
            }
        }

        stateManager.isDraggingTab = false;
        stateManager.draggedTabManager = null;
        stateManager.draggedTabIndex = -1;
    }

    private int getDockModeForManager(TabManager mgr) {
        if (mgr.toString().contains("leftTop")) return DOCK_LEFT_TOP;
        if (mgr.toString().contains("leftBottom")) return DOCK_LEFT_BOTTOM;
        if (mgr.toString().contains("rightTop")) return DOCK_RIGHT_TOP;
        if (mgr.toString().contains("rightBottom")) return DOCK_RIGHT_BOTTOM;
        if (mgr.toString().contains("right")) return DOCK_RIGHT;
        return DOCK_LEFT;
    }

    /**
     * 상하 분할 중 한 쪽이 빈 경우 단일 독으로 자동 병합
     */
    public static void checkAndMergeSplits(TabManager left, TabManager leftTop, TabManager leftBottom,
                                           TabManager right, TabManager rightTop, TabManager rightBottom) {
        // Left side check
        if (leftTop.getTabs().isEmpty() && !leftBottom.getTabs().isEmpty()) {
            for (TabManager.Tab tab : leftBottom.getTabs()) {
                tab.panel.dockMode = 0; // DOCK_LEFT
                left.addTab(tab);
            }
            leftBottom.getTabs().clear();
            left.setActiveTab(0);
        } else if (!leftTop.getTabs().isEmpty() && leftBottom.getTabs().isEmpty()) {
            for (TabManager.Tab tab : leftTop.getTabs()) {
                tab.panel.dockMode = 0; // DOCK_LEFT
                left.addTab(tab);
            }
            leftTop.getTabs().clear();
            left.setActiveTab(0);
        }

        // Right side check
        if (rightTop.getTabs().isEmpty() && !rightBottom.getTabs().isEmpty()) {
            for (TabManager.Tab tab : rightBottom.getTabs()) {
                tab.panel.dockMode = 1; // DOCK_RIGHT
                right.addTab(tab);
            }
            rightBottom.getTabs().clear();
            right.setActiveTab(0);
        } else if (!rightTop.getTabs().isEmpty() && rightBottom.getTabs().isEmpty()) {
            for (TabManager.Tab tab : rightTop.getTabs()) {
                tab.panel.dockMode = 1; // DOCK_RIGHT
                right.addTab(tab);
            }
            rightTop.getTabs().clear();
            right.setActiveTab(0);
        }
    }
}
