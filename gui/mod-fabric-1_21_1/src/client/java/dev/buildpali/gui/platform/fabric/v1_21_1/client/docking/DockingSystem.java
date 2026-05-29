package dev.buildpali.gui.platform.fabric.v1_21_1.client.docking;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 통합 도킹 시스템
 *
 * 책임:
 * - 도킹된 패널(LEFT, RIGHT, TOP, BOTTOM)의 레이아웃 관리
 * - 플로팅 패널의 Z-order 관리
 * - 패널 간 드래그/리사이징/분할 처리
 * - 스크린 경계 내 패널 배치
 *
 * 도킹 모드:
 * - FIXED_LEFT(0): 좌측 도킹 (고정 너비)
 * - FIXED_RIGHT(1): 우측 도킹 (고정 너비)
 * - FLOATING(2): 자유 배치 (플레이어가 이동/크기 조절 가능)
 * - SPLIT_LEFT_TOP(3): 좌측 상단 분할 도킹
 * - SPLIT_LEFT_BOTTOM(4): 좌측 하단 분할 도킹
 * - SPLIT_RIGHT_TOP(5): 우측 상단 분할 도킹
 * - SPLIT_RIGHT_BOTTOM(6): 우측 하단 분할 도킹
 */
@Environment(EnvType.CLIENT)
public class DockingSystem {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-docking");

    // 도킹 모드 상수
    public static final int DOCK_LEFT = 0;
    public static final int DOCK_RIGHT = 1;
    public static final int DOCK_FLOATING = 2;
    public static final int DOCK_SPLIT_LEFT_TOP = 3;
    public static final int DOCK_SPLIT_LEFT_BOTTOM = 4;
    public static final int DOCK_SPLIT_RIGHT_TOP = 5;
    public static final int DOCK_SPLIT_RIGHT_BOTTOM = 6;

    // 도킹 모드 이름
    private static final String[] MODE_NAMES = {
        "LEFT", "RIGHT", "FLOATING",
        "SPLIT_LEFT_TOP", "SPLIT_LEFT_BOTTOM",
        "SPLIT_RIGHT_TOP", "SPLIT_RIGHT_BOTTOM"
    };

    // 도킹 감지 거리 (픽셀)
    private static final int DOCK_SNAP_DISTANCE = 20;
    private static final int MIN_PANEL_WIDTH = 150;
    private static final int MIN_PANEL_HEIGHT = 120;

    // 도킹된 패널 (LEFT, RIGHT, SPLIT 패널들)
    private final Map<Integer, TabManager> dockedPanels = new LinkedHashMap<>();

    // 플로팅 패널 목록 (Z-order 유지)
    private final List<FloatingPanelState> floatingPanels = new ArrayList<>();

    // 현재 활성 드래그 상태
    private String draggingPanelId = null;
    private double dragStartX = 0;
    private double dragStartY = 0;
    private ResizeEdge resizingEdge = null;

    // 분할 비율
    private float splitRatio = 0.5f; // 0.2 ~ 0.8 범위

    /**
     * 플로팅 패널 상태
     */
    public static class FloatingPanelState {
        public final String panelId;
        public final TabManager tabManager;
        public int x;
        public int y;
        public int width;
        public int height;
        public long lastInteractionTime = 0;

        public FloatingPanelState(String panelId, TabManager tabManager, int x, int y, int width, int height) {
            this.panelId = panelId;
            this.tabManager = tabManager;
            this.x = x;
            this.y = y;
            this.width = Math.max(MIN_PANEL_WIDTH, width);
            this.height = Math.max(MIN_PANEL_HEIGHT, height);
        }

        public boolean isMouseOver(double mx, double my) {
            return mx >= x && mx < x + width && my >= y && my < y + height;
        }

        public void updateLastInteraction() {
            lastInteractionTime = System.currentTimeMillis();
        }
    }

    public DockingSystem() {
        // 도킹 슬롯 초기화 (LEFT, RIGHT, 분할 패널들)
        dockedPanels.put(DOCK_LEFT, null);
        dockedPanels.put(DOCK_RIGHT, null);
        dockedPanels.put(DOCK_SPLIT_LEFT_TOP, null);
        dockedPanels.put(DOCK_SPLIT_LEFT_BOTTOM, null);
        dockedPanels.put(DOCK_SPLIT_RIGHT_TOP, null);
        dockedPanels.put(DOCK_SPLIT_RIGHT_BOTTOM, null);
    }

    // ==================== 도킹된 패널 관리 ====================

    /**
     * 패널을 도킹 위치에 설정
     */
    public void setDockedPanel(int dockMode, TabManager tabManager) {
        if (dockMode >= DOCK_LEFT && dockMode <= DOCK_SPLIT_RIGHT_BOTTOM) {
            dockedPanels.put(dockMode, tabManager);
            LOGGER.info("Panel docked to mode: {}", MODE_NAMES[dockMode]);
        }
    }

    /**
     * 도킹된 패널 제거
     */
    public void removeDockedPanel(int dockMode) {
        if (dockMode >= DOCK_LEFT && dockMode <= DOCK_SPLIT_RIGHT_BOTTOM) {
            dockedPanels.put(dockMode, null);
            LOGGER.info("Panel removed from dock mode: {}", MODE_NAMES[dockMode]);
        }
    }

    /**
     * 도킹된 패널 가져오기
     */
    public TabManager getDockedPanel(int dockMode) {
        if (dockMode >= DOCK_LEFT && dockMode <= DOCK_SPLIT_RIGHT_BOTTOM) {
            return dockedPanels.get(dockMode);
        }
        return null;
    }

    // ==================== 플로팅 패널 관리 ====================

    /**
     * 플로팅 패널 추가
     */
    public void addFloatingPanel(String panelId, TabManager tabManager, int x, int y, int width, int height) {
        // 기존 패널이 있으면 제거
        floatingPanels.removeIf(p -> p.panelId.equals(panelId));

        FloatingPanelState state = new FloatingPanelState(panelId, tabManager, x, y, width, height);
        floatingPanels.add(state);
        state.updateLastInteraction();
        LOGGER.info("Floating panel added: {} at ({}, {})", panelId, x, y);
    }

    /**
     * 플로팅 패널 제거
     */
    public void removeFloatingPanel(String panelId) {
        boolean removed = floatingPanels.removeIf(p -> p.panelId.equals(panelId));
        if (removed) {
            LOGGER.info("Floating panel removed: {}", panelId);
        }
    }

    /**
     * 플로팅 패널 가져오기
     */
    public FloatingPanelState getFloatingPanel(String panelId) {
        return floatingPanels.stream()
            .filter(p -> p.panelId.equals(panelId))
            .findFirst()
            .orElse(null);
    }

    /**
     * 마우스 위치의 패널 찾기 (Z-order 역순 - 맨 위부터)
     */
    public FloatingPanelState getPanelAtMouse(double mouseX, double mouseY) {
        for (int i = floatingPanels.size() - 1; i >= 0; i--) {
            FloatingPanelState state = floatingPanels.get(i);
            if (state.isMouseOver(mouseX, mouseY)) {
                return state;
            }
        }
        return null;
    }

    /**
     * 플로팅 패널을 맨 앞으로
     */
    public void bringToFront(String panelId) {
        FloatingPanelState state = null;
        for (int i = 0; i < floatingPanels.size(); i++) {
            if (floatingPanels.get(i).panelId.equals(panelId)) {
                state = floatingPanels.remove(i);
                break;
            }
        }
        if (state != null) {
            floatingPanels.add(state);
            state.updateLastInteraction();
        }
    }

    /**
     * 모든 플로팅 패널 가져오기
     */
    public List<FloatingPanelState> getFloatingPanels() {
        return new ArrayList<>(floatingPanels);
    }

    // ==================== 레이아웃 계산 ====================

    /**
     * 도킹된 패널의 위치와 크기를 계산
     */
    public int[] calculatePanelBounds(int dockMode, int screenWidth, int screenHeight,
                                     int toolbarHeight, int tabBarHeight) {
        int panelStartY = toolbarHeight + tabBarHeight;
        int availableHeight = screenHeight - panelStartY;

        switch (dockMode) {
            case DOCK_LEFT:
                return new int[]{
                    0, panelStartY,
                    GuiLayoutConstants.LEFT_PANEL_WIDTH,
                    availableHeight
                };

            case DOCK_RIGHT:
                return new int[]{
                    screenWidth - GuiLayoutConstants.RIGHT_PANEL_WIDTH, panelStartY,
                    GuiLayoutConstants.RIGHT_PANEL_WIDTH,
                    availableHeight
                };

            case DOCK_SPLIT_LEFT_TOP:
                int topHeight = (int)(availableHeight * splitRatio);
                return new int[]{
                    0, panelStartY,
                    GuiLayoutConstants.LEFT_PANEL_WIDTH,
                    topHeight
                };

            case DOCK_SPLIT_LEFT_BOTTOM:
                topHeight = (int)(availableHeight * splitRatio);
                int bottomHeight = availableHeight - topHeight;
                return new int[]{
                    0, panelStartY + topHeight + tabBarHeight,
                    GuiLayoutConstants.LEFT_PANEL_WIDTH,
                    bottomHeight
                };

            case DOCK_SPLIT_RIGHT_TOP:
                topHeight = (int)(availableHeight * splitRatio);
                return new int[]{
                    screenWidth - GuiLayoutConstants.RIGHT_PANEL_WIDTH, panelStartY,
                    GuiLayoutConstants.RIGHT_PANEL_WIDTH,
                    topHeight
                };

            case DOCK_SPLIT_RIGHT_BOTTOM:
                topHeight = (int)(availableHeight * splitRatio);
                bottomHeight = availableHeight - topHeight;
                return new int[]{
                    screenWidth - GuiLayoutConstants.RIGHT_PANEL_WIDTH,
                    panelStartY + topHeight + tabBarHeight,
                    GuiLayoutConstants.RIGHT_PANEL_WIDTH,
                    bottomHeight
                };

            default:
                return null;
        }
    }

    // ==================== 드래그 및 리사이징 ====================

    /**
     * 드래그 시작
     */
    public void startDrag(String panelId, double mouseX, double mouseY) {
        FloatingPanelState state = getFloatingPanel(panelId);
        if (state != null) {
            draggingPanelId = panelId;
            dragStartX = mouseX - state.x;
            dragStartY = mouseY - state.y;
            bringToFront(panelId);
            LOGGER.debug("Started dragging panel: {}", panelId);
        }
    }

    /**
     * 드래그 업데이트
     */
    public void updateDrag(double mouseX, double mouseY, int screenWidth, int screenHeight) {
        if (draggingPanelId == null) return;

        FloatingPanelState state = getFloatingPanel(draggingPanelId);
        if (state == null) return;

        // 새 위치 계산
        int newX = (int)(mouseX - dragStartX);
        int newY = (int)(mouseY - dragStartY);

        // 화면 경계 내에 유지 (일부 패널이 보이도록)
        newX = Math.max(-state.width + 50, Math.min(newX, screenWidth - 50));
        newY = Math.max(0, Math.min(newY, screenHeight - 50));

        state.x = newX;
        state.y = newY;
        state.updateLastInteraction();

        // 도킹 가능 영역 확인
        checkAutoSnap(state, screenWidth, screenHeight);
    }

    /**
     * 드래그 종료
     */
    public void endDrag() {
        draggingPanelId = null;
    }

    /**
     * 자동 스냅 확인
     */
    private void checkAutoSnap(FloatingPanelState state, int screenWidth, int screenHeight) {
        // 화면 모서리 근처에서 도킹 영역으로 스냅
        // (향후 구현: 패널이 도킹 영역으로 이동하면 자동으로 도킹)
    }

    /**
     * 리사이징 시작
     */
    public void startResize(String panelId, ResizeEdge edge, double mouseX, double mouseY) {
        FloatingPanelState state = getFloatingPanel(panelId);
        if (state != null && edge != null) {
            this.resizingEdge = edge;
            this.draggingPanelId = panelId;
            dragStartX = mouseX;
            dragStartY = mouseY;
            bringToFront(panelId);
            LOGGER.debug("Started resizing panel: {} edge: {}", panelId, edge);
        }
    }

    /**
     * 리사이징 업데이트
     */
    public void updateResize(double mouseX, double mouseY) {
        if (resizingEdge == null || draggingPanelId == null) return;

        FloatingPanelState state = getFloatingPanel(draggingPanelId);
        if (state == null) return;

        int deltaX = (int)(mouseX - dragStartX);
        int deltaY = (int)(mouseY - dragStartY);

        switch (resizingEdge) {
            case LEFT:
                if (state.width - deltaX >= MIN_PANEL_WIDTH) {
                    state.x += deltaX;
                    state.width -= deltaX;
                    dragStartX = mouseX;
                }
                break;
            case RIGHT:
                if (state.width + deltaX >= MIN_PANEL_WIDTH) {
                    state.width += deltaX;
                    dragStartX = mouseX;
                }
                break;
            case TOP:
                if (state.height - deltaY >= MIN_PANEL_HEIGHT) {
                    state.y += deltaY;
                    state.height -= deltaY;
                    dragStartY = mouseY;
                }
                break;
            case BOTTOM:
                if (state.height + deltaY >= MIN_PANEL_HEIGHT) {
                    state.height += deltaY;
                    dragStartY = mouseY;
                }
                break;
            case TOP_LEFT:
                boolean canResizeX = state.width - deltaX >= MIN_PANEL_WIDTH;
                boolean canResizeY = state.height - deltaY >= MIN_PANEL_HEIGHT;
                if (canResizeX) {
                    state.x += deltaX;
                    state.width -= deltaX;
                }
                if (canResizeY) {
                    state.y += deltaY;
                    state.height -= deltaY;
                }
                if (canResizeX) dragStartX = mouseX;
                if (canResizeY) dragStartY = mouseY;
                break;
            case TOP_RIGHT:
                canResizeX = state.width + deltaX >= MIN_PANEL_WIDTH;
                canResizeY = state.height - deltaY >= MIN_PANEL_HEIGHT;
                if (canResizeX) {
                    state.width += deltaX;
                }
                if (canResizeY) {
                    state.y += deltaY;
                    state.height -= deltaY;
                }
                if (canResizeX) dragStartX = mouseX;
                if (canResizeY) dragStartY = mouseY;
                break;
            case BOTTOM_LEFT:
                canResizeX = state.width - deltaX >= MIN_PANEL_WIDTH;
                canResizeY = state.height + deltaY >= MIN_PANEL_HEIGHT;
                if (canResizeX) {
                    state.x += deltaX;
                    state.width -= deltaX;
                }
                if (canResizeY) {
                    state.height += deltaY;
                }
                if (canResizeX) dragStartX = mouseX;
                if (canResizeY) dragStartY = mouseY;
                break;
            case BOTTOM_RIGHT:
                if (state.width + deltaX >= MIN_PANEL_WIDTH) {
                    state.width += deltaX;
                    dragStartX = mouseX;
                }
                if (state.height + deltaY >= MIN_PANEL_HEIGHT) {
                    state.height += deltaY;
                    dragStartY = mouseY;
                }
                break;
        }

        state.updateLastInteraction();
    }

    /**
     * 리사이징 종료
     */
    public void endResize() {
        resizingEdge = null;
        draggingPanelId = null;
    }

    /**
     * 분할 비율 설정 (0.2 ~ 0.8)
     */
    public void setSplitRatio(float ratio) {
        this.splitRatio = Math.max(0.2f, Math.min(0.8f, ratio));
    }

    /**
     * 분할 비율 가져오기
     */
    public float getSplitRatio() {
        return splitRatio;
    }

    /**
     * 현재 드래깅 여부
     */
    public boolean isDragging() {
        return draggingPanelId != null;
    }

    /**
     * 현재 드래깅 중인 패널 ID
     */
    public String getDraggingPanelId() {
        return draggingPanelId;
    }
}

