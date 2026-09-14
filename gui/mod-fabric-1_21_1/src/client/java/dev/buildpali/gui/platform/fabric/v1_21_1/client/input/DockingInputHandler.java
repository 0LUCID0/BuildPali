package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.docking.DockingSystem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.docking.ResizeEdge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;

/**
 * 도킹 시스템 입력 처리
 *
 * 책임:
 * - 플로팅 패널 드래그 처리
 * - 플로팅 패널 리사이징 처리
 * - 플로팅 패널 닫기 처리
 * - Z-order 관리 (클릭한 패널을 맨 앞으로)
 */
@Environment(EnvType.CLIENT)
public class DockingInputHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-docking-input");

    private final GuiStateManager stateManager;
    private final DockingSystem dockingSystem;

    // 드래그/리사이징 상태
    private String draggedPanelId = null;
    private ResizeEdge resizingEdge = null;
    private double lastMouseX = 0;
    private double lastMouseY = 0;

    // 타이틀바 높이
    private static final int TITLE_BAR_HEIGHT = 25;
    private static final int TAB_BAR_HEIGHT = 26;
    private static final int RESIZE_EDGE_SIZE = 5;

    public DockingInputHandler(GuiStateManager stateManager) {
        this.stateManager = stateManager;
        this.dockingSystem = stateManager.dockingSystem;
    }

    /**
     * 마우스 클릭 처리
     */
    public void handleMouseClick(double mouseX, double mouseY, int button) {
        lastMouseX = mouseX;
        lastMouseY = mouseY;

        // 플로팅 패널에서 마우스 위치의 패널 찾기
        DockingSystem.FloatingPanelState panelState = dockingSystem.getPanelAtMouse(mouseX, mouseY);

        if (panelState == null) {
            return; // 패널 외부 클릭
        }

        // 왼쪽 클릭
        if (button == 0) {
            int relativeY = (int)(mouseY - panelState.y);

            // 닫기 버튼 확인
            if (isCloseButtonClicked(mouseX, mouseY, panelState)) {
                dockingSystem.removeFloatingPanel(panelState.panelId);
                return;
            }

            // 타이틀 바 드래그
            if (relativeY >= 0 && relativeY < TITLE_BAR_HEIGHT) {
                dockingSystem.startDrag(panelState.panelId, mouseX, mouseY);
                draggedPanelId = panelState.panelId;
                return;
            }

            // 탭 바 클릭 (25 ~ 51 픽셀)
            if (relativeY >= TITLE_BAR_HEIGHT && relativeY < TITLE_BAR_HEIGHT + TAB_BAR_HEIGHT) {
                // 탭 클릭 처리는 TabManager에서 함
                dockingSystem.bringToFront(panelState.panelId);
                return;
            }

            // 리사이징 엣지 확인
            resizingEdge = getResizeEdgeAt(mouseX, mouseY, panelState);
            if (resizingEdge != null) {
                dockingSystem.startResize(panelState.panelId, resizingEdge, mouseX, mouseY);
                draggedPanelId = panelState.panelId;
                return;
            }

            // 패널 콘텐츠 클릭 - 맨 앞으로
            dockingSystem.bringToFront(panelState.panelId);
        }
    }

    /**
     * 마우스 움직임 처리
     */
    public void handleMouseMove(double mouseX, double mouseY, int screenWidth, int screenHeight) {
        if (draggedPanelId != null) {
            if (resizingEdge != null) {
                dockingSystem.updateResize(mouseX, mouseY);
            } else {
                dockingSystem.updateDrag(mouseX, mouseY, screenWidth, screenHeight);
            }
        }

        lastMouseX = mouseX;
        lastMouseY = mouseY;
    }

    /**
     * 마우스 버튼 놓기 처리
     */
    public void handleMouseRelease(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (draggedPanelId != null) {
                if (resizingEdge != null) {
                    dockingSystem.endResize();
                    resizingEdge = null;
                } else {
                    dockingSystem.endDrag();
                }
                draggedPanelId = null;
            }
        }
    }

    /**
     * 스크롤 처리
     */
    public void handleScroll(double mouseX, double mouseY, double scrollDelta) {
        DockingSystem.FloatingPanelState panelState = dockingSystem.getPanelAtMouse(mouseX, mouseY);
        if (panelState != null) {
            // 패널 내부에서 스크롤 처리
            // (실제 스크롤 처리는 패널의 콘텐츠에서 함)
        }
    }

    /**
     * 닫기 버튼 클릭 확인
     */
    private boolean isCloseButtonClicked(double mouseX, double mouseY, DockingSystem.FloatingPanelState panelState) {
        int closeX = panelState.x + panelState.width - 18;
        int closeY = panelState.y + 3;
        return mouseX >= closeX && mouseX < closeX + 16 &&
               mouseY >= closeY && mouseY < closeY + 16;
    }

    /**
     * 마우스 위치의 리사이징 엣지 확인
     */
    private ResizeEdge getResizeEdgeAt(double mouseX, double mouseY, DockingSystem.FloatingPanelState panelState) {
        int px = panelState.x;
        int py = panelState.y;
        int pw = panelState.width;
        int ph = panelState.height;

        boolean onLeft = mouseX >= px - RESIZE_EDGE_SIZE && mouseX <= px + RESIZE_EDGE_SIZE;
        boolean onRight = mouseX >= px + pw - RESIZE_EDGE_SIZE && mouseX <= px + pw + RESIZE_EDGE_SIZE;
        boolean onTop = mouseY >= py - RESIZE_EDGE_SIZE && mouseY <= py + RESIZE_EDGE_SIZE;
        boolean onBottom = mouseY >= py + ph - RESIZE_EDGE_SIZE && mouseY <= py + ph + RESIZE_EDGE_SIZE;

        if (onLeft && onTop) return ResizeEdge.TOP_LEFT;
        if (onRight && onTop) return ResizeEdge.TOP_RIGHT;
        if (onLeft && onBottom) return ResizeEdge.BOTTOM_LEFT;
        if (onRight && onBottom) return ResizeEdge.BOTTOM_RIGHT;
        if (onLeft && mouseY >= py && mouseY <= py + ph) return ResizeEdge.LEFT;
        if (onRight && mouseY >= py && mouseY <= py + ph) return ResizeEdge.RIGHT;
        if (onTop && mouseX >= px && mouseX <= px + pw) return ResizeEdge.TOP;
        if (onBottom && mouseX >= px && mouseX <= px + pw) return ResizeEdge.BOTTOM;

        return null;
    }

    /**
     * 플로팅 패널 추가
     */
    public void createFloatingPanel(String panelId, TabManager tabManager,
                                   int x, int y, int width, int height) {
        dockingSystem.addFloatingPanel(panelId, tabManager, x, y, width, height);
        LOGGER.info("Created floating panel: {}", panelId);
    }

    /**
     * 플로팅 패널 제거
     */
    public void removeFloatingPanel(String panelId) {
        dockingSystem.removeFloatingPanel(panelId);
        LOGGER.info("Removed floating panel: {}", panelId);
    }

    /**
     * 마우스가 도킹 가능한 영역에 있는지 확인
     */
    public boolean isMouseOverFloatingPanel(double mouseX, double mouseY) {
        return dockingSystem.getPanelAtMouse(mouseX, mouseY) != null;
    }

    /**
     * 커서 스타일 계산 (리사이징 시 커서 변경용)
     */
    public int calculateCursorStyle(double mouseX, double mouseY) {
        DockingSystem.FloatingPanelState panelState = dockingSystem.getPanelAtMouse(mouseX, mouseY);
        if (panelState == null) {
            return 0; // 기본 커서
        }

        ResizeEdge edge = getResizeEdgeAt(mouseX, mouseY, panelState);
        if (edge == null) {
            return 0; // 기본 커서
        }

        // 커서 스타일 (실제 구현은 Minecraft의 커서 시스템에 따름)
        // 여기서는 간단히 엣지 타입만 반환
        return switch (edge) {
            case LEFT, RIGHT -> 1; // 좌우 리사이징
            case TOP, BOTTOM -> 2; // 상하 리사이징
            case TOP_LEFT, BOTTOM_RIGHT -> 3; // 대각선 리사이징
            case TOP_RIGHT, BOTTOM_LEFT -> 4; // 역대각선 리사이징
        };
    }
}
