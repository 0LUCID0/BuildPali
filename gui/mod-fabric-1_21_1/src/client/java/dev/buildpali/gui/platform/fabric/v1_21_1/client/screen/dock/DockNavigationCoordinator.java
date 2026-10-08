package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliHeaderBar;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.BuildPaliActivitySidebar;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.LeftActivity;


import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen.DockContext;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen.LeftToolMenu;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.TabStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.util.List;

/**
 * 도크 탭 패널 활성화, 툴 메뉴 선택, 탭 상태 동기화 및 툴바 컨텍스트 텍스트 생성 전담 코디네이터.
 */
@Environment(EnvType.CLIENT)
public class DockNavigationCoordinator {

    private LeftToolMenu leftToolMenu = LeftToolMenu.EDIT_CORE;
    private DockContext activeDockContext = DockContext.RIGHT_PANEL;
    private DockablePanel.PanelType activeRightPanelType = DockablePanel.PanelType.PROPERTIES;

    public LeftToolMenu getLeftToolMenu() {
        return leftToolMenu;
    }

    public void setLeftToolMenu(LeftToolMenu menu) {
        this.leftToolMenu = menu;
    }

    public DockContext getActiveDockContext() {
        return activeDockContext;
    }

    public void setActiveDockContext(DockContext context) {
        this.activeDockContext = context;
    }

    public DockablePanel.PanelType getActiveRightPanelType() {
        return activeRightPanelType;
    }

    public void setActiveRightPanelType(DockablePanel.PanelType type) {
        this.activeRightPanelType = type;
    }

    public String getTopbarContextText(TabStateManager tabStateManager) {
        String left = activeTabName(tabStateManager, "left");
        String right = activeTabName(tabStateManager, "right");
        return "L:" + left + "  |  R:" + right;
    }

    public String activeTabName(TabStateManager tabStateManager, String dockName) {
        if (tabStateManager == null) return "-";
        TabManager manager = tabStateManager.getTabManager(dockName);
        if (manager == null) return "-";
        int idx = manager.getActiveTabIndex();
        if (idx < 0 || idx >= manager.getTabs().size()) return "-";
        TabManager.Tab tab = manager.getTabs().get(idx);
        return tab != null && tab.name != null && !tab.name.isEmpty() ? tab.name : "-";
    }

    /** The panel the left dock shows (a {@link LeftActivity} panel), or null for the quick tools. */
    private DockablePanel.PanelType activeLeftPanelType;

    public DockablePanel.PanelType getActiveLeftPanelType() {
        return activeLeftPanelType;
    }

    /**
     * Shows {@code panelType} in the left dock (null: the quick tools). A right panel asked for here opens on the
     * right. The left dock's tab list keeps its single quick-tools tab; its panels are built from their type.
     */
    public void activateLeftPanel(BuildPaliOwoMainScreen screen, DockablePanel.PanelType panelType) {
        if (panelType != null && !LeftActivity.isLeft(panelType)) {
            activateRightPanel(screen, panelType);
            return;
        }
        // a panel the tools dock took in opens as the tools dock, at its menu; one that became a section of the work on
        // the selection opens that section in its small window; the palette panels open the pattern editor
        LeftToolMenu absorbed = LeftActivity.quickToolMenu(panelType);
        String section = absorbed != null ? LeftActivity.workSection(panelType) : null;
        boolean editor = absorbed != null && LeftActivity.opensPatternEditor(panelType);
        if (absorbed != null) {
            this.leftToolMenu = absorbed;
            panelType = null;
            // a tool's panel (biome, brush, shape...) puts that tool on, so the dock shows its options
            if (!editor && section == null)
                dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.LeftToolGlobalActionsView.armForMenu(absorbed, screen);
        }
        this.activeDockContext = DockContext.LEFT_TOOL;
        this.activeLeftPanelType = panelType;
        BuildPaliActivitySidebar sidebar = screen.getActivitySidebarManager();
        if (sidebar != null) sidebar.ensureLeftDockVisible();
        screen.updateBodyLayoutWidths();
        screen.rebuildAllDockTabs();
        BuildPaliHeaderBar header = screen.getHeaderBarManager();
        if (header != null) header.rebuild();
        screen.restyleButtons();
        if (editor) screen.modals().openPatternModal();
        if (section != null) screen.modals().openSection(net.minecraft.text.Text.translatable(section).getString());
    }

    /** Shows {@code panelType} in the right dock; a left panel (brush, palette...) opens on the left instead. */
    public void activateRightPanel(BuildPaliOwoMainScreen screen, DockablePanel.PanelType panelType) {
        if (LeftActivity.isLeft(panelType)) {
            activateLeftPanel(screen, panelType);
            return;
        }
        if (panelType != null) {
            this.activeRightPanelType = panelType;
        }
        activateDockPanel(screen, "right", panelType);
    }

    public void selectLeftToolMenu(BuildPaliOwoMainScreen screen, LeftToolMenu menu) {
        if (menu == null) return;
        this.leftToolMenu = menu;
        this.activeDockContext = DockContext.LEFT_TOOL;
        BuildPaliActivitySidebar sidebar = screen.getActivitySidebarManager();
        if (sidebar != null) {
            sidebar.ensureLeftDockVisible();
        }
        screen.updateBodyLayoutWidths();

        BuildPaliDockManager dockManager = screen.getDockManager();
        if (dockManager != null && dockManager.switchLeftToolContext(menu)) {
            BuildPaliHeaderBar headerBar = screen.getHeaderBarManager();
            if (headerBar != null) headerBar.rebuild();
            screen.rebuildAllDockTabs();
            screen.restyleButtons();
            return;
        }

        activateDockPanel(screen, "left", DockablePanel.PanelType.OPERATIONS);
    }

    public void activateDockPanel(BuildPaliOwoMainScreen screen, String dockName, DockablePanel.PanelType panelType) {
        TabStateManager tabStateManager = screen.getTabStateManager();
        if (tabStateManager == null || panelType == null) return;

        BuildPaliActivitySidebar sidebar = screen.getActivitySidebarManager();
        if ("left".equals(dockName) && sidebar != null) {
            sidebar.ensureLeftDockVisible();
        } else if ("right".equals(dockName) && sidebar != null) {
            sidebar.ensureRightDockVisible();
        }
        screen.updateBodyLayoutWidths();

        TabManager manager = tabStateManager.getTabManager(dockName);
        if (manager == null) return;

        List<TabManager.Tab> tabs = manager.getTabs();
        for (int i = 0; i < tabs.size(); i++) {
            TabManager.Tab tab = tabs.get(i);
            if (tab == null || tab.panel == null || tab.panel.panelType != panelType) continue;

            if (tab.disabled) {
                String mod = tab.requiredModule != null ? tab.requiredModule : Text.translatable("gui.module.unknown").getString();
                MinecraftClient mc = MinecraftClient.getInstance();
                if (mc != null && mc.player != null) {
                    mc.player.sendMessage(Text.translatable("gui.module.required", mod), true);
                }
                return;
            }

            manager.setActiveTab(i);
            if ("right".equals(dockName)) {
                activeRightPanelType = panelType;
            } else if ("left".equals(dockName)) {
                activeDockContext = DockContext.LEFT_TOOL;
            }
            screen.rebuildAllDockTabs();
            BuildPaliHeaderBar header = screen.getHeaderBarManager();
            if (header != null) header.rebuild();
            screen.restyleButtons();
            return;
        }

        if ("right".equals(dockName)) {
            DockablePanel newPanel = new DockablePanel(panelType, 300, 400);
            manager.addTab(panelType.getDisplayName(), newPanel, true);
            manager.setActiveTab(manager.getTabs().size() - 1);
            activeRightPanelType = panelType;
            screen.rebuildAllDockTabs();
            BuildPaliHeaderBar header = screen.getHeaderBarManager();
            if (header != null) header.rebuild();
            screen.restyleButtons();
            return;
        }

        if ("left".equals(dockName) && !tabs.isEmpty()) {
            manager.setActiveTab(0);
            activeDockContext = DockContext.LEFT_TOOL;
            screen.rebuildAllDockTabs();
            BuildPaliHeaderBar header = screen.getHeaderBarManager();
            if (header != null) header.rebuild();
            screen.restyleButtons();
        }
    }

    public void syncActiveRightPanelTypeFromTabState(TabStateManager tabStateManager) {
        if (tabStateManager == null) return;
        TabManager rightManager = tabStateManager.getTabManager("right");
        if (rightManager == null) return;

        int activeIndex = rightManager.getActiveTabIndex();
        if (activeIndex < 0 || activeIndex >= rightManager.getTabs().size()) return;
        TabManager.Tab activeTab = rightManager.getTabs().get(activeIndex);
        if (activeTab == null || activeTab.panel == null) return;
        activeRightPanelType = activeTab.panel.panelType;
    }
}
