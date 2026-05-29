package dev.buildpali.gui.platform.fabric.v1_21_1.client.layout;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.PanelConfig;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;

import java.util.HashMap;
import java.util.Map;

/**
 * 패널 레이아웃 관리자
 * 책임: 패널 생성, 배치, 도킹 상태 관리
 */
public class PanelLayoutManager {

    private final int screenWidth;
    private final int screenHeight;
    private final PanelConfig.Config config;
    private final GuiStateManager stateManager;

    private Map<String, DockablePanel> panels = new HashMap<>();

    public PanelLayoutManager(int screenWidth, int screenHeight,
                             PanelConfig.Config config,
                             GuiStateManager stateManager) {
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
        this.config = config;
        this.stateManager = stateManager;
    }

    /**
     * 패널 레이아웃 초기화
     */
    public void initialize() {
        createInventoryPanel();
        createCreativePanel();
    }

    /**
     * 인벤토리 패널 생성
     */
    private void createInventoryPanel() {
        int panelStartY = GuiLayoutConstants.TOOLBAR_HEIGHT + GuiLayoutConstants.TAB_BAR_HEIGHT;
        int panelHeight = screenHeight - panelStartY;

        PanelConfig.PanelData invData = config.panels.get("inventory");
        DockablePanel panel;

        if (invData != null) {
            panel = new DockablePanel(invData.width, invData.height,
                invData.x, invData.y, invData.dockMode, DockablePanel.PanelType.INVENTORY);
            panel.splitRatio = invData.splitRatio;
        } else {
            // 기본 위치: 우측 상단 (DOCK_RIGHT_TOP = 5)
            panel = new DockablePanel(GuiLayoutConstants.RIGHT_PANEL_WIDTH,
                panelHeight, screenWidth - GuiLayoutConstants.RIGHT_PANEL_WIDTH, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT_TOP, DockablePanel.PanelType.INVENTORY);
        }

        panels.put("inventory", panel);
    }

    /**
     * 크��에이티브 패널 생성
     */
    private void createCreativePanel() {
        int panelStartY = GuiLayoutConstants.TOOLBAR_HEIGHT + GuiLayoutConstants.TAB_BAR_HEIGHT;
        int panelHeight = screenHeight - panelStartY;

        PanelConfig.PanelData creativeData = config.panels.get("creative");
        DockablePanel panel;

        if (creativeData != null) {
            panel = new DockablePanel(creativeData.width, creativeData.height,
                creativeData.x, creativeData.y, creativeData.dockMode, DockablePanel.PanelType.CREATIVE);
            panel.splitRatio = creativeData.splitRatio;
        } else {
            panel = new DockablePanel(GuiLayoutConstants.LEFT_PANEL_WIDTH,
                panelHeight, 0, panelStartY, GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.CREATIVE);
        }

        panels.put("creative", panel);
    }

    /**
     * 패널 가져오기
     */
    public DockablePanel getPanel(String panelName) {
        return panels.get(panelName);
    }

    /**
     * 모든 패널 가져오기
     */
    public Map<String, DockablePanel> getAllPanels() {
        return new HashMap<>(panels);
    }

    /**
     * 패널 업데이트 (도킹 상태 변경 등)
     */
    public void updatePanelLayout(String panelName, int x, int y, int width, int height, int dockMode) {
        DockablePanel panel = panels.get(panelName);
        if (panel != null) {
            panel.x = x;
            panel.y = y;
            panel.width = width;
            panel.height = height;
            panel.dockMode = dockMode;
        }
    }

    /**
     * 패널 위치 저장 (종료 시)
     */
    public void savePanelStates() {
        for (Map.Entry<String, DockablePanel> entry : panels.entrySet()) {
            DockablePanel panel = entry.getValue();
            config.panels.put(entry.getKey(), new PanelConfig.PanelData(
                panel.x, panel.y, panel.width, panel.height,
                panel.dockMode, panel.splitRatio
            ));
        }
    }
}

