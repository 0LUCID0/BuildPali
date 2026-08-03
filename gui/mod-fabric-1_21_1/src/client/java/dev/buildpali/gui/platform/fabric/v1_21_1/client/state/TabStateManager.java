package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ModuleAvailabilityRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.PanelConfig;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 탭 상태 관리자.
 */
public class TabStateManager {
    private static final String DEV_MONITORING_PROPERTY = "buildpali.gui.debugConsole";
    private static final Set<DockablePanel.PanelType> LEFT_CANONICAL_TYPES = EnumSet.of(
        DockablePanel.PanelType.CREATIVE,
        DockablePanel.PanelType.SHAPE,
        DockablePanel.PanelType.TERRAIN,
        DockablePanel.PanelType.OPERATIONS,
        DockablePanel.PanelType.BRUSH,
        DockablePanel.PanelType.GENERATE,
        DockablePanel.PanelType.SELECTION,
        DockablePanel.PanelType.MASK,
        DockablePanel.PanelType.PATTERN,
        DockablePanel.PanelType.IO,
        DockablePanel.PanelType.CLIPBOARD
    );
    private static final Set<DockablePanel.PanelType> RIGHT_CANONICAL_TYPES = EnumSet.of(
        DockablePanel.PanelType.AI,
        DockablePanel.PanelType.PROPERTIES,
        DockablePanel.PanelType.HISTORY,
        DockablePanel.PanelType.REGION_INFO,
        DockablePanel.PanelType.BIOME,
        DockablePanel.PanelType.INVENTORY,
        DockablePanel.PanelType.MONITORING,
        DockablePanel.PanelType.NBT_EDITOR,
        DockablePanel.PanelType.RECIPE_VIEWER,
        DockablePanel.PanelType.ENTITY_MANAGER
    );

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
        leftTabManager.addTab("선택 도구", new DockablePanel(leftW, panelH, 0, panelStartY,
            GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.SELECTION), true);
        leftTabManager.addTab("도형 생성", new DockablePanel(leftW, panelH, 0, panelStartY,
            GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.SHAPE), true);
        addTabWithModuleCheck(leftTabManager, "지형 편집", new DockablePanel(leftW, panelH, 0, panelStartY,
            GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.TERRAIN));
        leftTabManager.addTab("편집", new DockablePanel(leftW, panelH, 0, panelStartY,
            GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.OPERATIONS), true);
        leftTabManager.addTab("브러시", new DockablePanel(leftW, panelH, 0, panelStartY,
            GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.BRUSH), true);
        leftTabManager.addTab("마스크", new DockablePanel(leftW, panelH, 0, panelStartY,
            GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.MASK), true);
        leftTabManager.addTab("패턴", new DockablePanel(leftW, panelH, 0, panelStartY,
            GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.PATTERN), true);
        addTabWithModuleCheck(leftTabManager, "3D I/O", new DockablePanel(leftW, panelH, 0, panelStartY,
            GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.IO));
        leftTabManager.addTab("생성", new DockablePanel(leftW, panelH, 0, panelStartY,
            GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.GENERATE), true);
        leftTabManager.addTab("클립보드", new DockablePanel(leftW, panelH, 0, panelStartY,
            GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.CLIPBOARD), true);

        // right dock (AI / inspector / context)
        addTabWithModuleCheck(rightTabManager, "AI 어시스턴트", new DockablePanel(rightW, panelH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.AI));
        rightTabManager.addTab("속성", new DockablePanel(rightW, panelH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.PROPERTIES), true);
        rightTabManager.addTab("히스토리", new DockablePanel(rightW, panelH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.HISTORY), true);
        rightTabManager.addTab("인벤토리", inventoryPanel, true);
        if (isDebugConsoleEnabled()) {
            rightTabManager.addTab("모니터링", new DockablePanel(rightW, panelH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.MONITORING), true);
        }
        rightTabManager.addTab("영역 정보", new DockablePanel(rightW, panelH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.REGION_INFO), true);
        rightTabManager.addTab("바이옴", new DockablePanel(rightW, panelH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.BIOME), true);

        enforceCanonicalDockAssignments(panelStartY, panelH, leftW, rightW, rightX);
        normalizeActiveTab(leftTabManager);
        normalizeActiveTab(rightTabManager);
    }

    public void ensureIntegratedEditorTabs(DockablePanel creativePanel, DockablePanel inventoryPanel,
                                           int screenWidth, int screenHeight) {
        int panelStartY = GuiLayoutConstants.TOOLBAR_HEIGHT + GuiLayoutConstants.TAB_BAR_HEIGHT;
        int panelH = screenHeight - panelStartY;
        int leftW = GuiLayoutConstants.LEFT_PANEL_WIDTH;
        int rightW = GuiLayoutConstants.RIGHT_PANEL_WIDTH;
        int rightX = screenWidth - rightW;

        if (creativePanel != null && !hasPanelTypeAnywhere(DockablePanel.PanelType.CREATIVE)) {
            leftTabManager.addTab("크리에이티브", creativePanel, true);
        }
        if (!hasPanelTypeAnywhere(DockablePanel.PanelType.SHAPE)) {
            leftTabManager.addTab("도형 생성", new DockablePanel(leftW, panelH, 0, panelStartY,
                GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.SHAPE), true);
        }
        if (!hasPanelTypeAnywhere(DockablePanel.PanelType.TERRAIN)) {
            addTabWithModuleCheck(leftTabManager, "지형 편집", new DockablePanel(leftW, panelH, 0, panelStartY,
                GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.TERRAIN));
        }
        if (!hasPanelTypeAnywhere(DockablePanel.PanelType.OPERATIONS)) {
            leftTabManager.addTab("편집", new DockablePanel(leftW, panelH, 0, panelStartY,
                GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.OPERATIONS), true);
        }
        if (!hasPanelTypeAnywhere(DockablePanel.PanelType.BRUSH)) {
            leftTabManager.addTab("브러시", new DockablePanel(leftW, panelH, 0, panelStartY,
                GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.BRUSH), true);
        }
        if (!hasPanelTypeAnywhere(DockablePanel.PanelType.SELECTION)) {
            leftTabManager.addTab("선택 도구", new DockablePanel(leftW, panelH, 0, panelStartY,
                GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.SELECTION), true);
        }
        if (!hasPanelTypeAnywhere(DockablePanel.PanelType.MASK)) {
            leftTabManager.addTab("마스크", new DockablePanel(leftW, panelH, 0, panelStartY,
                GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.MASK), true);
        }
        if (!hasPanelTypeAnywhere(DockablePanel.PanelType.PATTERN)) {
            leftTabManager.addTab("패턴", new DockablePanel(leftW, panelH, 0, panelStartY,
                GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.PATTERN), true);
        }
        if (!hasPanelTypeAnywhere(DockablePanel.PanelType.GENERATE)) {
            leftTabManager.addTab("생성", new DockablePanel(leftW, panelH, 0, panelStartY,
                GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.GENERATE), true);
        }
        if (!hasPanelTypeAnywhere(DockablePanel.PanelType.CLIPBOARD)) {
            leftTabManager.addTab("클립보드", new DockablePanel(leftW, panelH, 0, panelStartY,
                GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.CLIPBOARD), true);
        }
        if (!hasPanelTypeAnywhere(DockablePanel.PanelType.IO)) {
            addTabWithModuleCheck(leftTabManager, "3D I/O", new DockablePanel(leftW, panelH, 0, panelStartY,
                GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.IO));
        }

        if (inventoryPanel != null && !hasPanelTypeAnywhere(DockablePanel.PanelType.INVENTORY)) {
            rightTabManager.addTab("인벤토리", inventoryPanel, true);
        }
        if (!hasPanelTypeAnywhere(DockablePanel.PanelType.AI)) {
            addTabWithModuleCheck(rightTabManager, "AI 어시스턴트", new DockablePanel(rightW, panelH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.AI));
        }
        if (!hasPanelTypeAnywhere(DockablePanel.PanelType.PROPERTIES)) {
            rightTabManager.addTab("속성", new DockablePanel(rightW, panelH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.PROPERTIES), true);
        }
        if (!hasPanelTypeAnywhere(DockablePanel.PanelType.HISTORY)) {
            rightTabManager.addTab("히스토리", new DockablePanel(rightW, panelH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.HISTORY), true);
        }
        if (isDebugConsoleEnabled() && !hasPanelTypeAnywhere(DockablePanel.PanelType.MONITORING)) {
            rightTabManager.addTab("모니터링", new DockablePanel(rightW, panelH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.MONITORING), true);
        }
        if (!hasPanelTypeAnywhere(DockablePanel.PanelType.REGION_INFO)) {
            rightTabManager.addTab("영역 정보", new DockablePanel(rightW, panelH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.REGION_INFO), true);
        }
        if (!hasPanelTypeAnywhere(DockablePanel.PanelType.BIOME)) {
            rightTabManager.addTab("바이옴", new DockablePanel(rightW, panelH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.BIOME), true);
        }

        enforceCanonicalDockAssignments(panelStartY, panelH, leftW, rightW, rightX);
        normalizeActiveTab(leftTabManager);
        normalizeActiveTab(rightTabManager);
    }

    private boolean hasPanelTypeAnywhere(DockablePanel.PanelType type) {
        return hasPanelType(leftTabManager, type) || hasPanelType(rightTabManager, type);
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

    private void enforceCanonicalDockAssignments(int panelStartY, int panelH, int leftW, int rightW, int rightX) {
        migrateTabsToPreferredDock(leftTabManager, rightTabManager, GuiLayoutConstants.DOCK_LEFT,
            panelStartY, panelH, leftW, rightW, rightX);
        migrateTabsToPreferredDock(rightTabManager, leftTabManager, GuiLayoutConstants.DOCK_RIGHT,
            panelStartY, panelH, leftW, rightW, rightX);
    }

    private void migrateTabsToPreferredDock(TabManager source, TabManager target, int sourceDockMode,
                                            int panelStartY, int panelH, int leftW, int rightW, int rightX) {
        for (int i = source.getTabs().size() - 1; i >= 0; i--) {
            TabManager.Tab tab = source.getTabs().get(i);
            if (tab == null || tab.panel == null) continue;

            int preferredDock = preferredDockFor(tab.panel.panelType);
            if (preferredDock == sourceDockMode || preferredDock == -1) continue;

            TabManager.Tab moved = source.removeTab(i);
            if (moved == null || moved.panel == null) continue;

            retargetPanelToDock(moved.panel, preferredDock, panelStartY, panelH, leftW, rightW, rightX);
            target.addTab(moved);
        }
    }

    private int preferredDockFor(DockablePanel.PanelType type) {
        if (type == null) return -1;
        if (LEFT_CANONICAL_TYPES.contains(type)) return GuiLayoutConstants.DOCK_LEFT;
        if (RIGHT_CANONICAL_TYPES.contains(type)) return GuiLayoutConstants.DOCK_RIGHT;
        return -1;
    }

    private void retargetPanelToDock(DockablePanel panel, int dockMode,
                                     int panelStartY, int panelH, int leftW, int rightW, int rightX) {
        panel.dockMode = dockMode;
        panel.y = panelStartY;
        panel.height = panelH;

        if (dockMode == GuiLayoutConstants.DOCK_LEFT) {
            panel.x = 0;
            panel.width = leftW;
        } else if (dockMode == GuiLayoutConstants.DOCK_RIGHT) {
            panel.x = rightX;
            panel.width = rightW;
        }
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
        String normalized = raw.trim()
            .toUpperCase(Locale.ROOT)
            .replace('-', '_')
            .replace(' ', '_');
        normalized = switch (normalized) {
            case "PROPERTY", "PROPS" -> "PROPERTIES";
            case "REGIONINFO", "REGION_INFORMATION" -> "REGION_INFO";
            case "NBT" -> "NBT_EDITOR";
            case "RECIPE" -> "RECIPE_VIEWER";
            case "ENTITY" -> "ENTITY_MANAGER";
            default -> normalized;
        };
        try {
            return DockablePanel.PanelType.valueOf(normalized);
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
