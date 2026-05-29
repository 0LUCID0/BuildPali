package dev.buildpali.gui.platform.fabric.v1_21_1.client.docking;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * 도킹 시스템 관리자
 *
 * 역할:
 * - 플로팅 패널의 위치/크기 관리
 * - 도킹 영역 감지 및 자동 정렬
 * - 패널 간 오버래핑 관리
 * - 도킹 프리셋 (좌측, 우측, 위, 아래, 중앙)
 *
 * 도킹 모드:
 * - FLOATING: 자유로운 위치 (플레이어가 임의로 배치)
 * - LEFT: 화면 왼쪽에 자동 정렬
 * - RIGHT: 화면 오른쪽에 자동 정렬
 * - TOP: 화면 위쪽에 자동 정렬
 * - BOTTOM: 화면 아래쪽에 자동 정렬
 * - CENTER: 화면 중앙에 자동 정렬
 */
@Environment(EnvType.CLIENT)
public class DockingManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-docking");

    // 도킹 모드 상수
    public static final int DOCK_FLOATING = 0;
    public static final int DOCK_LEFT = 1;
    public static final int DOCK_RIGHT = 2;
    public static final int DOCK_TOP = 3;
    public static final int DOCK_BOTTOM = 4;
    public static final int DOCK_CENTER = 5;

    // 도킹 감지 거리 (픽셀)
    private static final int DOCK_SNAP_DISTANCE = 20;

    // 플로팅 패널 목록
    private final Map<String, FloatingPanelData> floatingPanels = new LinkedHashMap<>();

    // 도킹된 패널 목록
    private final Map<Integer, List<String>> dockedPanels = new HashMap<>();

    /**
     * 플로팅 패널 데이터
     */
    public static class FloatingPanelData {
        public String panelId;
        public TabManager tabManager;
        public int x;
        public int y;
        public int width;
        public int height;
        public int dockMode = DOCK_FLOATING;
        public boolean isDragging = false;
        public double dragOffsetX = 0;
        public double dragOffsetY = 0;

        public FloatingPanelData(String panelId, TabManager tabManager, int x, int y, int width, int height) {
            this.panelId = panelId;
            this.tabManager = tabManager;
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }
    }

    public DockingManager() {
        // 도킹 모드별로 리스트 초기화
        for (int i = 0; i < 6; i++) {
            dockedPanels.put(i, new ArrayList<>());
        }
    }

    /**
     * 패널 추가
     */
    public void addPanel(String panelId, TabManager tabManager, int x, int y, int width, int height) {
        FloatingPanelData data = new FloatingPanelData(panelId, tabManager, x, y, width, height);
        floatingPanels.put(panelId, data);
        LOGGER.info("Added floating panel: {} at ({}, {})", panelId, x, y);
    }

    /**
     * 패널 제거
     */
    public void removePanel(String panelId) {
        FloatingPanelData data = floatingPanels.remove(panelId);
        if (data != null) {
            // 도킹된 목록에서도 제거
            for (List<String> panels : dockedPanels.values()) {
                panels.remove(panelId);
            }
            LOGGER.info("Removed floating panel: {}", panelId);
        }
    }

    /**
     * 패널 위치 업데이트
     */
    public void updatePanelPosition(String panelId, int x, int y) {
        FloatingPanelData data = floatingPanels.get(panelId);
        if (data != null) {
            data.x = x;
            data.y = y;
        }
    }

    /**
     * 패널 크기 업데이트
     */
    public void updatePanelSize(String panelId, int width, int height) {
        FloatingPanelData data = floatingPanels.get(panelId);
        if (data != null) {
            data.width = Math.max(200, width); // 최소 너비 200px
            data.height = Math.max(150, height); // 최소 높이 150px
        }
    }

    /**
     * 드래그 시작
     */
    public void startDrag(String panelId, double mouseX, double mouseY) {
        FloatingPanelData data = floatingPanels.get(panelId);
        if (data != null) {
            data.isDragging = true;
            data.dragOffsetX = mouseX - data.x;
            data.dragOffsetY = mouseY - data.y;
            LOGGER.info("Started dragging panel: {}", panelId);
        }
    }

    /**
     * 드래그 중 위치 업데이트
     */
    public void updateDrag(String panelId, double mouseX, double mouseY, int screenWidth, int screenHeight) {
        FloatingPanelData data = floatingPanels.get(panelId);
        if (data == null || !data.isDragging) return;

        // 새 위치 계산
        int newX = (int)(mouseX - data.dragOffsetX);
        int newY = (int)(mouseY - data.dragOffsetY);

        // 화면 경계 내에 유지
        newX = Math.max(0, Math.min(newX, screenWidth - data.width));
        newY = Math.max(0, Math.min(newY, screenHeight - data.height));

        data.x = newX;
        data.y = newY;

        // 도킹 가능 여부 확인
        checkDockingZones(panelId, screenWidth, screenHeight);
    }

    /**
     * 드래그 종료
     */
    public void endDrag(String panelId) {
        FloatingPanelData data = floatingPanels.get(panelId);
        if (data != null) {
            data.isDragging = false;
            LOGGER.info("Ended dragging panel: {}", panelId);
        }
    }

    /**
     * 도킹 영역 확인 및 자동 정렬
     */
    private void checkDockingZones(String panelId, int screenWidth, int screenHeight) {
        FloatingPanelData data = floatingPanels.get(panelId);
        if (data == null) return;

        int dockMode = DOCK_FLOATING;

        // 왼쪽 도킹
        if (data.x < DOCK_SNAP_DISTANCE) {
            dockMode = DOCK_LEFT;
            snapToLeft(data, screenHeight);
        }
        // 오른쪽 도킹
        else if (data.x + data.width > screenWidth - DOCK_SNAP_DISTANCE) {
            dockMode = DOCK_RIGHT;
            snapToRight(data, screenWidth, screenHeight);
        }
        // 위쪽 도킹
        else if (data.y < DOCK_SNAP_DISTANCE) {
            dockMode = DOCK_TOP;
            snapToTop(data, screenWidth);
        }
        // 아래쪽 도킹
        else if (data.y + data.height > screenHeight - DOCK_SNAP_DISTANCE) {
            dockMode = DOCK_BOTTOM;
            snapToBottom(data, screenWidth, screenHeight);
        }

        if (data.dockMode != dockMode) {
            data.dockMode = dockMode;
            LOGGER.info("Panel {} docked to mode: {}", panelId, dockMode);
        }
    }

    /**
     * 왼쪽 도킹
     */
    private void snapToLeft(FloatingPanelData data, int screenHeight) {
        data.x = 0;
        data.width = 250; // 고정 너비
        data.height = screenHeight;
    }

    /**
     * 오른쪽 도킹
     */
    private void snapToRight(FloatingPanelData data, int screenWidth, int screenHeight) {
        data.width = 250; // 고정 너비
        data.x = screenWidth - data.width;
        data.height = screenHeight;
    }

    /**
     * 위쪽 도킹
     */
    private void snapToTop(FloatingPanelData data, int screenWidth) {
        data.y = 0;
        data.height = 200; // 고정 높이
        data.width = screenWidth;
    }

    /**
     * 아래쪽 도킹
     */
    private void snapToBottom(FloatingPanelData data, int screenWidth, int screenHeight) {
        data.height = 200; // 고정 높이
        data.y = screenHeight - data.height;
        data.width = screenWidth;
    }

    /**
     * 패널 중앙 정렬
     */
    public void snapToCenter(String panelId, int screenWidth, int screenHeight) {
        FloatingPanelData data = floatingPanels.get(panelId);
        if (data != null) {
            data.dockMode = DOCK_CENTER;
            data.x = (screenWidth - data.width) / 2;
            data.y = (screenHeight - data.height) / 2;
            LOGGER.info("Panel {} snapped to center", panelId);
        }
    }

    /**
     * 모든 플로팅 패널 가져오기
     */
    public Collection<FloatingPanelData> getFloatingPanels() {
        return floatingPanels.values();
    }

    /**
     * 특정 패널 데이터 가져오기
     */
    public FloatingPanelData getPanel(String panelId) {
        return floatingPanels.get(panelId);
    }

    /**
     * 마우스 위치에 있는 패널 찾기
     */
    public String getPanelAt(double mouseX, double mouseY) {
        // 역순으로 검색하여 맨 위의 패널부터 찾음
        List<String> panelIds = new ArrayList<>(floatingPanels.keySet());
        for (int i = panelIds.size() - 1; i >= 0; i--) {
            String panelId = panelIds.get(i);
            FloatingPanelData data = floatingPanels.get(panelId);
            if (data != null && mouseX >= data.x && mouseX < data.x + data.width &&
                mouseY >= data.y && mouseY < data.y + data.height) {
                return panelId;
            }
        }
        return null;
    }

    /**
     * 패널을 맨 앞으로 가져오기
     */
    public void bringToFront(String panelId) {
        if (floatingPanels.containsKey(panelId)) {
            FloatingPanelData data = floatingPanels.remove(panelId);
            floatingPanels.put(panelId, data);
            LOGGER.info("Panel {} brought to front", panelId);
        }
    }
}

