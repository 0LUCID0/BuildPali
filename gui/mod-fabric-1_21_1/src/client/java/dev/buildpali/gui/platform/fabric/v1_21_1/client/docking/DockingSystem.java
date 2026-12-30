package dev.buildpali.gui.platform.fabric.v1_21_1.client.docking;

import dev.buildpali.gui.common.layout.ResizeEdge;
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

    public static final int MIN_PANEL_WIDTH = FloatingPanelResizeHandler.MIN_PANEL_WIDTH;
    public static final int MIN_PANEL_HEIGHT = FloatingPanelResizeHandler.MIN_PANEL_HEIGHT;

    // 도킹된 패널 (LEFT, RIGHT, SPLIT 패널들)
    private final Map<Integer, TabManager> dockedPanels = new LinkedHashMap<>();

    // 플로팅 패널 목록 (Z-order 유지)
    private final List<FloatingPanelState> floatingPanels = new ArrayList<>();

    // 리사이징 핸들러
    private final FloatingPanelResizeHandler resizeHandler = new FloatingPanelResizeHandler();

    // 현재 활성 드래그 상태
    private String draggingPanelId = null;
    private double dragStartX = 0;
    private double dragStartY = 0;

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
        dockedPanels.put(DOCK_LEFT, null);
        dockedPanels.put(DOCK_RIGHT, null);
        dockedPanels.put(DOCK_SPLIT_LEFT_TOP, null);
        dockedPanels.put(DOCK_SPLIT_LEFT_BOTTOM, null);
        dockedPanels.put(DOCK_SPLIT_RIGHT_TOP, null);
        dockedPanels.put(DOCK_SPLIT_RIGHT_BOTTOM, null);
    }

    // ==================== 도킹된 패널 관리 ====================

    public void setDockedPanel(int dockMode, TabManager tabManager) {
        if (dockMode >= DOCK_LEFT && dockMode <= DOCK_SPLIT_RIGHT_BOTTOM) {
            dockedPanels.put(dockMode, tabManager);
            LOGGER.debug("Panel docked to mode: {}", MODE_NAMES[dockMode]);
        }
    }

    public void removeDockedPanel(int dockMode) {
        if (dockMode >= DOCK_LEFT && dockMode <= DOCK_SPLIT_RIGHT_BOTTOM) {
            dockedPanels.put(dockMode, null);
            LOGGER.debug("Panel removed from dock mode: {}", MODE_NAMES[dockMode]);
        }
    }

    public TabManager getDockedPanel(int dockMode) {
        if (dockMode >= DOCK_LEFT && dockMode <= DOCK_SPLIT_RIGHT_BOTTOM) {
            return dockedPanels.get(dockMode);
        }
        return null;
    }

    // ==================== 플로팅 패널 관리 ====================

    public void addFloatingPanel(String panelId, TabManager tabManager, int x, int y, int width, int height) {
        floatingPanels.removeIf(p -> p.panelId.equals(panelId));

        FloatingPanelState state = new FloatingPanelState(panelId, tabManager, x, y, width, height);
        floatingPanels.add(state);
        state.updateLastInteraction();
        LOGGER.debug("Floating panel added: {} at ({}, {})", panelId, x, y);
    }

    public void removeFloatingPanel(String panelId) {
        boolean removed = floatingPanels.removeIf(p -> p.panelId.equals(panelId));
        if (removed) {
            LOGGER.debug("Floating panel removed: {}", panelId);
        }
    }

    public FloatingPanelState getFloatingPanel(String panelId) {
        return floatingPanels.stream()
            .filter(p -> p.panelId.equals(panelId))
            .findFirst()
            .orElse(null);
    }

    public FloatingPanelState getPanelAtMouse(double mouseX, double mouseY) {
        for (int i = floatingPanels.size() - 1; i >= 0; i--) {
            FloatingPanelState state = floatingPanels.get(i);
            if (state.isMouseOver(mouseX, mouseY)) {
                return state;
            }
        }
        return null;
    }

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

    public List<FloatingPanelState> getFloatingPanels() {
        return new ArrayList<>(floatingPanels);
    }

    // ==================== 레이아웃 계산 ====================

    public int[] calculatePanelBounds(int dockMode, int screenWidth, int screenHeight,
                                     int toolbarHeight, int tabBarHeight) {
        return DockedPanelLayoutCalculator.calculatePanelBounds(
                dockMode, screenWidth, screenHeight, toolbarHeight, tabBarHeight, splitRatio
        );
    }

    // ==================== 드래그 및 리사이징 ====================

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

    public void updateDrag(double mouseX, double mouseY, int screenWidth, int screenHeight) {
        if (draggingPanelId == null) return;

        FloatingPanelState state = getFloatingPanel(draggingPanelId);
        if (state == null) return;

        int newX = (int) (mouseX - dragStartX);
        int newY = (int) (mouseY - dragStartY);

        newX = Math.max(-state.width + 50, Math.min(newX, screenWidth - 50));
        newY = Math.max(0, Math.min(newY, screenHeight - 50));

        state.x = newX;
        state.y = newY;
        state.updateLastInteraction();
    }

    public void endDrag() {
        draggingPanelId = null;
    }

    public void startResize(String panelId, ResizeEdge edge, double mouseX, double mouseY) {
        FloatingPanelState state = getFloatingPanel(panelId);
        if (state != null) {
            bringToFront(panelId);
            resizeHandler.startResize(state, edge, mouseX, mouseY);
        }
    }

    public void updateResize(double mouseX, double mouseY) {
        if (!resizeHandler.isResizing()) return;
        FloatingPanelState state = getFloatingPanel(resizeHandler.getResizingPanelId());
        if (state != null) {
            resizeHandler.updateResize(state, mouseX, mouseY);
        }
    }

    public void endResize() {
        resizeHandler.endResize();
    }

    public void setSplitRatio(float ratio) {
        this.splitRatio = Math.max(0.2f, Math.min(0.8f, ratio));
    }

    public float getSplitRatio() {
        return splitRatio;
    }

    public boolean isDragging() {
        return draggingPanelId != null;
    }

    public String getDraggingPanelId() {
        return draggingPanelId;
    }
}
