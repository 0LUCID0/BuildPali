package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ModuleAvailabilityRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.PanelConfig;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;

import java.util.HashMap;
import java.util.Map;

/**
 * 탭 상태 관리자.
 */
public class TabStateManager {
    private static final String DEV_MONITORING_PROPERTY = "buildpali.gui.debugConsole";

    private final TabManager leftTabManager;
    private final TabManager rightTabManager;
    private final Map<String, TabManager> tabManagerMap = new HashMap<>();

    public TabStateManager() {
        this.leftTabManager = new TabManager();
        this.rightTabManager = new TabManager();

        tabManagerMap.put("left", leftTabManager);
        tabManagerMap.put("right", rightTabManager);

        try {
            EnhancedCreativeTabManager.getInstance().initialize();
        } catch (Exception e) {
            System.err.println("Failed to initialize Enhanced Creative Tab: " + e.getMessage());
        }
    }

    public void setupDefaultTabs(DockablePanel creativePanel, DockablePanel inventoryPanel,
                                 int screenWidth, int screenHeight) {
        leftTabManager.getTabs().clear();
        rightTabManager.getTabs().clear();

        int panelStartY = GuiLayoutConstants.TOOLBAR_HEIGHT + GuiLayoutConstants.TAB_BAR_HEIGHT;
        int panelH = screenHeight - panelStartY;
        int leftW = GuiLayoutConstants.LEFT_PANEL_WIDTH;
        int rightW = GuiLayoutConstants.RIGHT_PANEL_WIDTH;
        int rightX = screenWidth - rightW;

        // left dock
        leftTabManager.addTab("크리에이티브", creativePanel, true);
        leftTabManager.addTab("도형 생성", new DockablePanel(leftW, panelH, 0, panelStartY,
            GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.SHAPE), true);
        addTabWithModuleCheck(leftTabManager, "지형 편집", new DockablePanel(leftW, panelH, 0, panelStartY,
            GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.TERRAIN));
        leftTabManager.addTab("편집", new DockablePanel(leftW, panelH, 0, panelStartY,
            GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.OPERATIONS), true);
        leftTabManager.addTab("브러시", new DockablePanel(leftW, panelH, 0, panelStartY,
            GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.BRUSH), true);
        leftTabManager.addTab("생성", new DockablePanel(leftW, panelH, 0, panelStartY,
            GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.GENERATE), true);

        // right dock (single inspector stack)
        rightTabManager.addTab("인벤토리", inventoryPanel, true);
        rightTabManager.addTab("클립보드", new DockablePanel(rightW, panelH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.CLIPBOARD), true);
        rightTabManager.addTab("선택 도구", new DockablePanel(rightW, panelH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.SELECTION), true);
        addTabWithModuleCheck(rightTabManager, "3D I/O", new DockablePanel(rightW, panelH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.IO));
        rightTabManager.addTab("마스크", new DockablePanel(rightW, panelH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.MASK), true);
        rightTabManager.addTab("패턴", new DockablePanel(rightW, panelH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.PATTERN), true);
        addTabWithModuleCheck(rightTabManager, "AI 어시스턴트", new DockablePanel(rightW, panelH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.AI));
        rightTabManager.addTab("속성", new DockablePanel(rightW, panelH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.PROPERTIES), true);
        rightTabManager.addTab("히스토리", new DockablePanel(rightW, panelH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.HISTORY), true);
        if (isDebugConsoleEnabled()) {
            rightTabManager.addTab("모니터링", new DockablePanel(rightW, panelH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.MONITORING), true);
        }
        rightTabManager.addTab("영역 정보", new DockablePanel(rightW, panelH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.REGION_INFO), true);
        rightTabManager.addTab("바이옴", new DockablePanel(rightW, panelH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.BIOME), true);
    }

    public void ensureIntegratedEditorTabs(DockablePanel creativePanel, DockablePanel inventoryPanel,
                                           int screenWidth, int screenHeight) {
        int panelStartY = GuiLayoutConstants.TOOLBAR_HEIGHT + GuiLayoutConstants.TAB_BAR_HEIGHT;
        int panelH = screenHeight - panelStartY;
        int leftW = GuiLayoutConstants.LEFT_PANEL_WIDTH;
        int rightW = GuiLayoutConstants.RIGHT_PANEL_WIDTH;
        int rightX = screenWidth - rightW;

        if (creativePanel != null && !hasPanelType(leftTabManager, DockablePanel.PanelType.CREATIVE)) {
            leftTabManager.addTab("크리에이티브", creativePanel, true);
        }
        if (!hasPanelType(leftTabManager, DockablePanel.PanelType.SHAPE)) {
            leftTabManager.addTab("도형 생성", new DockablePanel(leftW, panelH, 0, panelStartY,
                GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.SHAPE), true);
        }
        if (!hasPanelType(leftTabManager, DockablePanel.PanelType.TERRAIN)) {
            addTabWithModuleCheck(leftTabManager, "지형 편집", new DockablePanel(leftW, panelH, 0, panelStartY,
                GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.TERRAIN));
        }

        if (inventoryPanel != null && !hasPanelType(rightTabManager, DockablePanel.PanelType.INVENTORY)) {
            rightTabManager.addTab("인벤토리", inventoryPanel, true);
        }
        if (!hasPanelType(rightTabManager, DockablePanel.PanelType.CLIPBOARD)) {
            rightTabManager.addTab("클립보드", new DockablePanel(rightW, panelH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.CLIPBOARD), true);
        }
        if (!hasPanelType(rightTabManager, DockablePanel.PanelType.SELECTION)) {
            rightTabManager.addTab("선택 도구", new DockablePanel(rightW, panelH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.SELECTION), true);
        }
        if (!hasPanelType(rightTabManager, DockablePanel.PanelType.IO)) {
            addTabWithModuleCheck(rightTabManager, "3D I/O", new DockablePanel(rightW, panelH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.IO));
        }
        if (!hasPanelType(rightTabManager, DockablePanel.PanelType.AI)) {
            addTabWithModuleCheck(rightTabManager, "AI 어시스턴트", new DockablePanel(rightW, panelH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.AI));
        }
        if (!hasPanelType(rightTabManager, DockablePanel.PanelType.PROPERTIES)) {
            rightTabManager.addTab("속성", new DockablePanel(rightW, panelH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.PROPERTIES), true);
        }
        if (!hasPanelType(rightTabManager, DockablePanel.PanelType.HISTORY)) {
            rightTabManager.addTab("히스토리", new DockablePanel(rightW, panelH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.HISTORY), true);
        }
        if (isDebugConsoleEnabled() && !hasPanelType(rightTabManager, DockablePanel.PanelType.MONITORING)) {
            rightTabManager.addTab("모니터링", new DockablePanel(rightW, panelH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.MONITORING), true);
        }
        if (!hasPanelType(rightTabManager, DockablePanel.PanelType.REGION_INFO)) {
            rightTabManager.addTab("영역 정보", new DockablePanel(rightW, panelH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.REGION_INFO), true);
        }
        if (!hasPanelType(rightTabManager, DockablePanel.PanelType.BIOME)) {
            rightTabManager.addTab("바이옴", new DockablePanel(rightW, panelH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.BIOME), true);
        }

        normalizeActiveTab(leftTabManager);
        normalizeActiveTab(rightTabManager);
    }

    private boolean hasPanelType(TabManager manager, DockablePanel.PanelType type) {
        if (manager == null) return false;
        for (TabManager.Tab tab : manager.getTabs()) {
            if (tab.panel != null && tab.panel.panelType == type) return true;
        }
        return false;
    }

    private void addTabWithModuleCheck(TabManager manager, String name, DockablePanel panel) {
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

    private boolean isDebugConsoleEnabled() {
        return Boolean.getBoolean(DEV_MONITORING_PROPERTY);
    }

    public boolean restoreTabsFromConfig(PanelConfig.Config config) {
        if (config == null) return false;

        boolean hasAnyTabs = !config.leftTabs.tabs.isEmpty() || !config.rightTabs.tabs.isEmpty();
        if (!hasAnyTabs) return false;

        leftTabManager.getTabs().clear();
        rightTabManager.getTabs().clear();

        restoreTabManagerInto(leftTabManager, config.leftTabs);
        restoreTabManagerInto(rightTabManager, config.rightTabs);

        normalizeActiveTab(leftTabManager);
        normalizeActiveTab(rightTabManager);
        return true;
    }

    private void restoreTabManagerInto(TabManager manager, PanelConfig.TabManagerData data) {
        if (manager == null || data == null || data.tabs == null) return;

        for (PanelConfig.TabData tabData : data.tabs) {
            DockablePanel.PanelType panelType = parsePanelType(tabData.panelType);
            PanelConfig.PanelData panelData = tabData.panelData;
            if (panelData == null || panelType == null) continue;

            if (hasPanelType(manager, panelType)) continue;

            int normalizedDock = panelData.dockMode == GuiLayoutConstants.DOCK_LEFT ? GuiLayoutConstants.DOCK_LEFT : GuiLayoutConstants.DOCK_RIGHT;
            DockablePanel panel = new DockablePanel(panelData.width, panelData.height,
                panelData.x, panelData.y, normalizedDock, panelType);
            panel.splitRatio = panelData.splitRatio;
            boolean canClose = tabData.canClose || panelType == DockablePanel.PanelType.PROPERTIES;
            manager.addTab(tabData.name, panel, canClose);
        }

        manager.setActiveTab(data.activeTabIndex);
    }

    private DockablePanel.PanelType parsePanelType(String raw) {
        if (raw == null || raw.isEmpty()) return null;
        try {
            return DockablePanel.PanelType.valueOf(raw);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public TabManager[] getAllTabManagers() {
        return new TabManager[]{leftTabManager, rightTabManager};
    }

    public TabManager getTabManager(String name) {
        return tabManagerMap.get(name);
    }

    public void setAllTabManagersFocused(boolean focused) {
        leftTabManager.setFocused(focused);
        rightTabManager.setFocused(focused);
    }

    public void saveTabStates(PanelConfig.Config config) {
        saveTabManagerState(config.leftTabs, leftTabManager);
        saveTabManagerState(config.rightTabs, rightTabManager);
    }

    private void saveTabManagerState(PanelConfig.TabManagerData target, TabManager manager) {
        if (target == null || manager == null) return;

        target.tabs.clear();
        for (TabManager.Tab tab : manager.getTabs()) {
            if (tab.panel == null) continue;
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
