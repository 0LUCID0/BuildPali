package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.ModuleAvailabilityRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.PanelConfig;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.dock.DockLayoutStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.dock.DockZoneManager;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 탭 상태 관리자.
 */
public class TabStateManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(TabStateManager.class);
    private static final String DEV_MONITORING_PROPERTY = "buildpali.gui.debugConsole";
    public static final Set<DockablePanel.PanelType> LEFT_CANONICAL_TYPES = DockZoneManager.LEFT_CANONICAL_TYPES;
    public static final Set<DockablePanel.PanelType> RIGHT_CANONICAL_TYPES = DockZoneManager.RIGHT_CANONICAL_TYPES;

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
            LOGGER.error("Failed to initialize Enhanced Creative Tab: {}", e.getMessage(), e);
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

        // left dock: AXIOM-style single tool tab (actual tool content is context-switched)
        leftTabManager.addTab(DockablePanel.PanelType.OPERATIONS.getDisplayName(), new DockablePanel(leftW, panelH, 0, panelStartY,
            GuiLayoutConstants.DOCK_LEFT, DockablePanel.PanelType.OPERATIONS), false);

        // right dock (AI / inspector / context)
        addTabWithModuleCheck(rightTabManager, DockablePanel.PanelType.AI.getDisplayName(), new DockablePanel(rightW, panelH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.AI));
        rightTabManager.addTab(DockablePanel.PanelType.PROPERTIES.getDisplayName(), new DockablePanel(rightW, panelH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.PROPERTIES), true);
        rightTabManager.addTab(DockablePanel.PanelType.HISTORY.getDisplayName(), new DockablePanel(rightW, panelH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.HISTORY), true);
        rightTabManager.addTab(DockablePanel.PanelType.INVENTORY.getDisplayName(), inventoryPanel, true);
        if (isDebugConsoleEnabled()) {
            rightTabManager.addTab(DockablePanel.PanelType.MONITORING.getDisplayName(), new DockablePanel(rightW, panelH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.MONITORING), true);
        }
        rightTabManager.addTab(DockablePanel.PanelType.REGION_INFO.getDisplayName(), new DockablePanel(rightW, panelH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.REGION_INFO), true);
        rightTabManager.addTab(DockablePanel.PanelType.BIOME.getDisplayName(), new DockablePanel(rightW, panelH, rightX, panelStartY,
            GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.BIOME), true);

        enforceCanonicalDockAssignments(panelStartY, panelH, leftW, rightW, rightX);
        enforceSingleLeftToolTab(panelStartY, panelH, leftW);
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

        enforceSingleLeftToolTab(panelStartY, panelH, leftW);

        if (inventoryPanel != null && !hasPanelTypeAnywhere(DockablePanel.PanelType.INVENTORY)) {
            rightTabManager.addTab(DockablePanel.PanelType.INVENTORY.getDisplayName(), inventoryPanel, true);
        }
        if (!hasPanelTypeAnywhere(DockablePanel.PanelType.AI)) {
            addTabWithModuleCheck(rightTabManager, DockablePanel.PanelType.AI.getDisplayName(), new DockablePanel(rightW, panelH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.AI));
        }
        if (!hasPanelTypeAnywhere(DockablePanel.PanelType.PROPERTIES)) {
            rightTabManager.addTab(DockablePanel.PanelType.PROPERTIES.getDisplayName(), new DockablePanel(rightW, panelH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.PROPERTIES), true);
        }
        if (!hasPanelTypeAnywhere(DockablePanel.PanelType.HISTORY)) {
            rightTabManager.addTab(DockablePanel.PanelType.HISTORY.getDisplayName(), new DockablePanel(rightW, panelH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.HISTORY), true);
        }
        if (isDebugConsoleEnabled() && !hasPanelTypeAnywhere(DockablePanel.PanelType.MONITORING)) {
            rightTabManager.addTab(DockablePanel.PanelType.MONITORING.getDisplayName(), new DockablePanel(rightW, panelH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.MONITORING), true);
        }
        if (!hasPanelTypeAnywhere(DockablePanel.PanelType.REGION_INFO)) {
            rightTabManager.addTab(DockablePanel.PanelType.REGION_INFO.getDisplayName(), new DockablePanel(rightW, panelH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.REGION_INFO), true);
        }
        if (!hasPanelTypeAnywhere(DockablePanel.PanelType.BIOME)) {
            rightTabManager.addTab(DockablePanel.PanelType.BIOME.getDisplayName(), new DockablePanel(rightW, panelH, rightX, panelStartY,
                GuiLayoutConstants.DOCK_RIGHT, DockablePanel.PanelType.BIOME), true);
        }

        enforceCanonicalDockAssignments(panelStartY, panelH, leftW, rightW, rightX);
        enforceSingleLeftToolTab(panelStartY, panelH, leftW);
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

    public void normalizeActiveTab(TabManager manager) {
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
        DockZoneManager.enforceCanonicalDockAssignments(leftTabManager, rightTabManager, panelStartY, panelH, leftW, rightW, rightX);
    }

    public int preferredDockFor(DockablePanel.PanelType type) {
        return DockZoneManager.preferredDockFor(type);
    }

    public void retargetPanelToDock(DockablePanel panel, int dockMode,
                                    int panelStartY, int panelH, int leftW, int rightW, int rightX) {
        DockZoneManager.retargetPanelToDock(panel, dockMode, panelStartY, panelH, leftW, rightW, rightX);
    }

    public boolean restoreTabsFromConfig(PanelConfig.Config config) {
        return DockLayoutStore.restoreLayout(config, this);
    }

    public void enforceSingleLeftToolTab(int panelStartY, int panelH, int leftW) {
        leftTabManager.getTabs().clear();
        leftTabManager.addTab(DockablePanel.PanelType.OPERATIONS.getDisplayName(), new DockablePanel(
            leftW,
            Math.max(panelH, 1),
            0,
            panelStartY,
            GuiLayoutConstants.DOCK_LEFT,
            DockablePanel.PanelType.OPERATIONS
        ), false);
        leftTabManager.setActiveTab(0);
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
        DockLayoutStore.saveLayout(config, this);
    }
}
