package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ModuleAvailabilityRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.PanelConfig;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;

import java.util.HashMap;
import java.util.Map;

/**
 * 탭 상태 관리자
 * 책임: 6개 탭 매니저의 생성 및 상태 관리
 */
public class TabStateManager {

    private final TabManager leftTabManager;
    private final TabManager rightTabManager;
    private final TabManager leftTopTabManager;
    private final TabManager leftBottomTabManager;
    private final TabManager rightTopTabManager;
    private final TabManager rightBottomTabManager;

    private final Map<String, TabManager> tabManagerMap = new HashMap<>();

    public TabStateManager() {
        this.leftTabManager = new TabManager();
        this.rightTabManager = new TabManager();
        this.leftTopTabManager = new TabManager();
        this.leftBottomTabManager = new TabManager();
        this.rightTopTabManager = new TabManager();
        this.rightBottomTabManager = new TabManager();

        // 맵에 등록
        tabManagerMap.put("left", leftTabManager);
        tabManagerMap.put("right", rightTabManager);
        tabManagerMap.put("leftTop", leftTopTabManager);
        tabManagerMap.put("leftBottom", leftBottomTabManager);
        tabManagerMap.put("rightTop", rightTopTabManager);
        tabManagerMap.put("rightBottom", rightBottomTabManager);

        // 개선된 크리에이티브 탭 초기화
        try {
            EnhancedCreativeTabManager.getInstance().initialize();
        } catch (Exception e) {
            System.err.println("Failed to initialize Enhanced Creative Tab: " + e.getMessage());
        }
    }

    /**
     * 기본 탭 설정 - 베드락 월드에디터 수준의 레이아웃
     *
     * 좌측 (DOCK_LEFT):
     *   Tab 0: 크리에이티브  (블록 팔레트)
     *   Tab 1: 도형 생성
     *   Tab 2: 지형 편집
     *   Tab 3: AI 어시스턴트
     *
     * 우측 상단 (DOCK_RIGHT_TOP):
     *   Tab 0: 인벤토리
     *   Tab 1: 클립보드
     *   Tab 2: 선택 도구
     *   Tab 3: 3D I/O
     *
     * 우측 하단 (DOCK_RIGHT_BOTTOM):
     *   Tab 0: 속성 편집기
     *   Tab 1: 히스토리
     *   Tab 2: 모니터링
     *   Tab 3: 설정
     */
    public void setupDefaultTabs(DockablePanel creativePanel, DockablePanel inventoryPanel,
                                 int screenWidth, int screenHeight) {
        int panelStartY = GuiLayoutConstants.TOOLBAR_HEIGHT + GuiLayoutConstants.TAB_BAR_HEIGHT;
        int panelH      = screenHeight - panelStartY;
        int leftW       = GuiLayoutConstants.LEFT_PANEL_WIDTH;
        int rightW      = GuiLayoutConstants.RIGHT_PANEL_WIDTH;
        int topH        = panelH * 55 / 100;
        int bottomH     = panelH - topH - GuiLayoutConstants.TAB_BAR_HEIGHT;
        int rightX      = screenWidth - rightW;
        int bottomY     = panelStartY + topH + GuiLayoutConstants.TAB_BAR_HEIGHT;

        // ── 좌측 탭 (크리에이티브 + 월드에디터 도구) ────────────
        leftTabManager.addTab("크리에이티브", creativePanel, true);

        // Core 의존 → 항상 활성
        DockablePanel shapePanel = new DockablePanel(leftW, panelH, 0, panelStartY,
            GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.SHAPE);
        leftTabManager.addTab("도형 생성", shapePanel, true);

        // 지형 편집
        DockablePanel terrainPanel = new DockablePanel(leftW, panelH, 0, panelStartY,
            GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.TERRAIN);
        addTabWithModuleCheck(leftTabManager, "지형 편집", terrainPanel);

        // Phase B 도킹 통합: 편집 / 브러시 / 생성 → 좌측 (도구/생성)
        DockablePanel opsPanel = new DockablePanel(leftW, panelH, 0, panelStartY,
            GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.OPERATIONS);
        leftTabManager.addTab("편집", opsPanel, true);
        DockablePanel brushPanel = new DockablePanel(leftW, panelH, 0, panelStartY,
            GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.BRUSH);
        leftTabManager.addTab("브러시", brushPanel, true);
        DockablePanel genPanel = new DockablePanel(leftW, panelH, 0, panelStartY,
            GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.GENERATE);
        leftTabManager.addTab("생성", genPanel, true);

        // ── 우측 상단 탭 (인벤토리 + 편집 도구) ──────────────────
        rightTopTabManager.addTab("인벤토리", inventoryPanel, true);

        // Core 의존 → 항상 활성
        DockablePanel clipPanel = new DockablePanel(rightW, topH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT_TOP, DockablePanel.PanelType.CLIPBOARD);
        rightTopTabManager.addTab("클립보드", clipPanel, true);

        DockablePanel selPanel = new DockablePanel(rightW, topH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT_TOP, DockablePanel.PanelType.SELECTION);
        rightTopTabManager.addTab("선택 도구", selPanel, true);

        // 선택적 모듈 → 모듈 없으면 disabled 탭
        DockablePanel ioPanel = new DockablePanel(rightW, topH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT_TOP, DockablePanel.PanelType.IO);
        addTabWithModuleCheck(rightTopTabManager, "3D I/O", ioPanel);

        // Phase B 도킹 통합: 마스크 / 패턴 → 우측 상단 (편집 조력)
        DockablePanel maskPanel = new DockablePanel(rightW, topH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT_TOP, DockablePanel.PanelType.MASK);
        rightTopTabManager.addTab("마스크", maskPanel, true);
        DockablePanel patPanel = new DockablePanel(rightW, topH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT_TOP, DockablePanel.PanelType.PATTERN);
        rightTopTabManager.addTab("패턴", patPanel, true);

        // AI 어시스턴트
        DockablePanel aiPanel = new DockablePanel(rightW, topH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT_TOP, DockablePanel.PanelType.AI);
        addTabWithModuleCheck(rightTopTabManager, "AI 어시스턴트", aiPanel);

        // ── 우측 하단 탭 (속성 + 히스토리 + 모니터링 + 설정) ─────
        DockablePanel propertiesPanel = new DockablePanel(rightW, bottomH, rightX, bottomY,
            GuiLayoutConstants.DOCK_RIGHT_BOTTOM, DockablePanel.PanelType.PROPERTIES);
        rightBottomTabManager.addTab("속성", propertiesPanel, true);

        // Core 의존 → 항상 활성
        DockablePanel histPanel = new DockablePanel(rightW, bottomH, rightX, bottomY,
            GuiLayoutConstants.DOCK_RIGHT_BOTTOM, DockablePanel.PanelType.HISTORY);
        rightBottomTabManager.addTab("히스토리", histPanel, true);

        DockablePanel monitorPanel = new DockablePanel(rightW, bottomH, rightX, bottomY,
            GuiLayoutConstants.DOCK_RIGHT_BOTTOM, DockablePanel.PanelType.MONITORING);
        rightBottomTabManager.addTab("모니터링", monitorPanel, true);

        DockablePanel settingsPanel = new DockablePanel(rightW, bottomH, rightX, bottomY,
            GuiLayoutConstants.DOCK_RIGHT_BOTTOM, DockablePanel.PanelType.SETTINGS);
        rightBottomTabManager.addTab("설정", settingsPanel, true);

        // Phase B 도킹 통합: 영역 정보 / 바이옴 → 우측 하단 (정보/세팅 계열)
        DockablePanel regionInfoPanel = new DockablePanel(rightW, bottomH, rightX, bottomY,
            GuiLayoutConstants.DOCK_RIGHT_BOTTOM, DockablePanel.PanelType.REGION_INFO);
        rightBottomTabManager.addTab("영역 정보", regionInfoPanel, true);
        DockablePanel biomePanel = new DockablePanel(rightW, bottomH, rightX, bottomY,
            GuiLayoutConstants.DOCK_RIGHT_BOTTOM, DockablePanel.PanelType.BIOME);
        rightBottomTabManager.addTab("바이옴", biomePanel, true);
    }

    /**
     * 저장된 탭 복원 후에도 월드에디터 핵심 탭 구성이 누락되지 않도록 보정한다.
     */
    public void ensureIntegratedEditorTabs(DockablePanel creativePanel, DockablePanel inventoryPanel,
                                           int screenWidth, int screenHeight) {
        int panelStartY = GuiLayoutConstants.TOOLBAR_HEIGHT + GuiLayoutConstants.TAB_BAR_HEIGHT;
        int panelH      = screenHeight - panelStartY;
        int leftW       = GuiLayoutConstants.LEFT_PANEL_WIDTH;
        int rightW      = GuiLayoutConstants.RIGHT_PANEL_WIDTH;
        int topH        = panelH * 55 / 100;
        int bottomH     = panelH - topH - GuiLayoutConstants.TAB_BAR_HEIGHT;
        int rightX      = screenWidth - rightW;
        int bottomY     = panelStartY + topH + GuiLayoutConstants.TAB_BAR_HEIGHT;

        if (creativePanel != null && !hasPanelType(leftTabManager, DockablePanel.PanelType.CREATIVE)) {
            leftTabManager.addTab("크리에이티브", creativePanel, true);
        }
        // Core 의존 → 항상 활성
        if (!hasPanelType(leftTabManager, DockablePanel.PanelType.SHAPE)) {
            leftTabManager.addTab("도형 생성", new DockablePanel(leftW, panelH, 0, panelStartY,
                GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.SHAPE), true);
        }
        // 지형 편집
        if (!hasPanelType(leftTabManager, DockablePanel.PanelType.TERRAIN)) {
            addTabWithModuleCheck(leftTabManager, "지형 편집", new DockablePanel(leftW, panelH, 0, panelStartY,
                GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.TERRAIN));
        }

        if (inventoryPanel != null && !hasPanelType(rightTopTabManager, DockablePanel.PanelType.INVENTORY)) {
            rightTopTabManager.addTab("인벤토리", inventoryPanel, true);
        }
        // Core 의존 → 항상 활성
        if (!hasPanelType(rightTopTabManager, DockablePanel.PanelType.CLIPBOARD)) {
            rightTopTabManager.addTab("클립보드", new DockablePanel(rightW, topH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT_TOP, DockablePanel.PanelType.CLIPBOARD), true);
        }
        if (!hasPanelType(rightTopTabManager, DockablePanel.PanelType.SELECTION)) {
            rightTopTabManager.addTab("선택 도구", new DockablePanel(rightW, topH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT_TOP, DockablePanel.PanelType.SELECTION), true);
        }
        // 선택적 모듈
        if (!hasPanelType(rightTopTabManager, DockablePanel.PanelType.IO)) {
            addTabWithModuleCheck(rightTopTabManager, "3D I/O", new DockablePanel(rightW, topH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT_TOP, DockablePanel.PanelType.IO));
        }
        if (!hasPanelType(rightTopTabManager, DockablePanel.PanelType.AI)) {
            addTabWithModuleCheck(rightTopTabManager, "AI 어시스턴트", new DockablePanel(rightW, topH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT_TOP, DockablePanel.PanelType.AI));
        }

        if (!hasPanelType(rightBottomTabManager, DockablePanel.PanelType.PROPERTIES)) {
            rightBottomTabManager.addTab("속성", new DockablePanel(rightW, bottomH, rightX, bottomY,
                GuiLayoutConstants.DOCK_RIGHT_BOTTOM, DockablePanel.PanelType.PROPERTIES), true);
        }
        // Core 의존 → 항상 활성
        if (!hasPanelType(rightBottomTabManager, DockablePanel.PanelType.HISTORY)) {
            rightBottomTabManager.addTab("히스토리", new DockablePanel(rightW, bottomH, rightX, bottomY,
                GuiLayoutConstants.DOCK_RIGHT_BOTTOM, DockablePanel.PanelType.HISTORY), true);
        }
        if (!hasPanelType(rightBottomTabManager, DockablePanel.PanelType.MONITORING)) {
            rightBottomTabManager.addTab("모니터링", new DockablePanel(rightW, bottomH, rightX, bottomY,
                GuiLayoutConstants.DOCK_RIGHT_BOTTOM, DockablePanel.PanelType.MONITORING), true);
        }
        if (!hasPanelType(rightBottomTabManager, DockablePanel.PanelType.SETTINGS)) {
            rightBottomTabManager.addTab("설정", new DockablePanel(rightW, bottomH, rightX, bottomY,
                GuiLayoutConstants.DOCK_RIGHT_BOTTOM, DockablePanel.PanelType.SETTINGS), true);
        }

        normalizeActiveTab(leftTabManager);
        normalizeActiveTab(rightTopTabManager);
        normalizeActiveTab(rightBottomTabManager);
    }

    private boolean hasPanelType(TabManager manager, DockablePanel.PanelType type) {
        if (manager == null) return false;
        for (TabManager.Tab tab : manager.getTabs()) {
            if (tab.panel != null && tab.panel.panelType == type) return true;
        }
        return false;
    }

    /**
     * 탭을 추가한다. 필수 모듈이 없으면 자동으로 disabled 상태로 추가.
     */
    private void addTabWithModuleCheck(TabManager manager, String name,
                                       DockablePanel panel) {
        DockablePanel.PanelType type = panel.panelType;
        if (!ModuleAvailabilityRegistry.isPanelAvailable(type)) {
            String reqMod = ModuleAvailabilityRegistry.getRequiredModuleName(type);
            manager.getTabs().add(TabManager.Tab.disabled(name, panel, reqMod));
        } else {
            manager.addTab(name, panel, true);
        }
    }

    private void normalizeActiveTab(TabManager manager) {
        if (manager == null || manager.getTabs().isEmpty()) return;
        int idx = manager.getActiveTabIndex();
        if (idx < 0 || idx >= manager.getTabs().size()) {
            manager.setActiveTab(0);
        }
    }

    /**
     * 저장된 탭 상태 복원
     */
    public boolean restoreTabsFromConfig(PanelConfig.Config config) {
        if (config == null) {
            return false;
        }

        boolean hasAnyTabs = !config.leftTabs.tabs.isEmpty() || !config.rightTabs.tabs.isEmpty() ||
            !config.leftTopTabs.tabs.isEmpty() || !config.leftBottomTabs.tabs.isEmpty() ||
            !config.rightTopTabs.tabs.isEmpty() || !config.rightBottomTabs.tabs.isEmpty();

        if (!hasAnyTabs) {
            return false;
        }

        restoreTabManager(leftTabManager, config.leftTabs);
        restoreTabManager(rightTabManager, config.rightTabs);
        restoreTabManager(leftTopTabManager, config.leftTopTabs);
        restoreTabManager(leftBottomTabManager, config.leftBottomTabs);
        restoreTabManager(rightTopTabManager, config.rightTopTabs);
        restoreTabManager(rightBottomTabManager, config.rightBottomTabs);

        return true;
    }

    /**
     * 특정 탭 매니저 복원
     */
    private void restoreTabManager(TabManager manager, PanelConfig.TabManagerData data) {
        if (manager == null || data == null || data.tabs == null) {
            return;
        }

        for (PanelConfig.TabData tabData : data.tabs) {
            DockablePanel.PanelType panelType = parsePanelType(tabData.panelType);
            PanelConfig.PanelData panelData = tabData.panelData;
            if (panelData == null || panelType == null) {
                continue;
            }

            DockablePanel panel = new DockablePanel(panelData.width, panelData.height,
                panelData.x, panelData.y, panelData.dockMode, panelType);
            panel.splitRatio = panelData.splitRatio;
            boolean canClose = tabData.canClose || panelType == DockablePanel.PanelType.PROPERTIES;
            manager.addTab(tabData.name, panel, canClose);
        }

        manager.setActiveTab(data.activeTabIndex);
    }

    /**
     * 패널 타입 파싱
     */
    private DockablePanel.PanelType parsePanelType(String raw) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        try {
            return DockablePanel.PanelType.valueOf(raw);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    /**
     * 모든 탭 매니저 가져오기 (배열)
     */
    public TabManager[] getAllTabManagers() {
        return new TabManager[]{
            leftTabManager, leftTopTabManager, leftBottomTabManager,
            rightTabManager, rightTopTabManager, rightBottomTabManager
        };
    }

    /**
     * 특정 탭 매니저 가져오기
     */
    public TabManager getTabManager(String name) {
        return tabManagerMap.get(name);
    }

    /**
     * 모든 탭 포커싱 상태 설정
     */
    public void setAllTabManagersFocused(boolean focused) {
        for (TabManager manager : tabManagerMap.values()) {
            if (manager != null) {
                manager.setFocused(focused);
            }
        }
    }

    /**
     * 탭 상태 저장
     */
    public void saveTabStates(PanelConfig.Config config) {
        saveTabManagerState(config.leftTabs, leftTabManager);
        saveTabManagerState(config.rightTabs, rightTabManager);
        saveTabManagerState(config.leftTopTabs, leftTopTabManager);
        saveTabManagerState(config.leftBottomTabs, leftBottomTabManager);
        saveTabManagerState(config.rightTopTabs, rightTopTabManager);
        saveTabManagerState(config.rightBottomTabs, rightBottomTabManager);
    }

    /**
     * 특정 탭 매니저 상태 저장
     */
    private void saveTabManagerState(PanelConfig.TabManagerData target, TabManager manager) {
        if (target == null || manager == null) {
            return;
        }

        target.tabs.clear();
        for (TabManager.Tab tab : manager.getTabs()) {
            if (tab.panel == null) {
                continue;
            }
            PanelConfig.PanelData panelData = new PanelConfig.PanelData(
                tab.panel.x, tab.panel.y,
                tab.panel.width, tab.panel.height,
                tab.panel.dockMode, tab.panel.splitRatio
            );
            panelData.panelType = tab.panel.panelType.name();
            PanelConfig.TabData tabData = new PanelConfig.TabData(tab.name, tab.panel.panelType.name(), tab.canClose, panelData);
            target.tabs.add(tabData);
        }
        target.activeTabIndex = manager.getActiveTabIndex();
    }
}

