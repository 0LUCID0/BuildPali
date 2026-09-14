package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.TabStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPPanelView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.PanelViews;

import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 독 탭 관리자 (Dock Tab & Panel Manager) - AXIOM 순수 뷰 아키텍처
 * Screen 상속 객체를 생성하지 않고, PanelViews를 통해 순수 UI 컴포넌트를 직접 마운트한다.
 */
public class BuildPaliDockManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-dock-manager");

    private final BuildPaliOwoMainScreen mainScreen;

    public BuildPaliDockManager(BuildPaliOwoMainScreen mainScreen) {
        this.mainScreen = mainScreen;
    }

    public void rebuildAllDockTabs(TabStateManager tabStateManager, FlowLayout leftDockContainer, FlowLayout rightDockContainer) {
        if (tabStateManager == null || leftDockContainer == null || rightDockContainer == null) return;

        TabManager left = tabStateManager.getTabManager("left");
        TabManager right = tabStateManager.getTabManager("right");

        // left dock
        leftDockContainer.clearChildren();
        FlowLayout leftContentArea = Containers.verticalFlow(Sizing.fill(), Sizing.content());
        leftContentArea.surface(Surface.BLANK);
        leftContentArea.padding(Insets.of(4));
        leftContentArea.gap(3);
        var leftScroll = Containers.verticalScroll(Sizing.fill(), Sizing.fill(), leftContentArea);
        leftScroll.scrollbar(io.wispforest.owo.ui.container.ScrollContainer.Scrollbar.vanilla());
        leftDockContainer.child(leftScroll);
        embedDockContent("left", leftContentArea, left, tabStateManager, leftDockContainer, rightDockContainer);

        // right dock
        rightDockContainer.clearChildren();

        DockablePanel.PanelType currentRightType = DockablePanel.PanelType.AI;
        if (right != null) {
            int rIdx = right.getActiveTabIndex();
            if (rIdx >= 0 && rIdx < right.getTabs().size()) {
                TabManager.Tab rTab = right.getTabs().get(rIdx);
                if (rTab != null && rTab.panel != null) {
                    currentRightType = rTab.panel.panelType;
                }
            }
        }

        Runnable onRebuild = () -> rebuildAllDockTabs(tabStateManager, leftDockContainer, rightDockContainer);
        FlowLayout dropdownHeader = BuildPaliPanelDropdownHeader.create(
                mainScreen,
                currentRightType,
                () -> {
                    if (mainScreen != null) mainScreen.toggleRightSidebarCollapse();
                },
                onRebuild
        );
        rightDockContainer.child(dropdownHeader);

        FlowLayout rightContentArea = Containers.verticalFlow(Sizing.fill(), Sizing.content());
        rightContentArea.surface(Surface.BLANK);
        rightContentArea.padding(Insets.of(4));
        rightContentArea.gap(3);
        var rightScroll = Containers.verticalScroll(Sizing.fill(), Sizing.fill(), rightContentArea);
        rightScroll.scrollbar(io.wispforest.owo.ui.container.ScrollContainer.Scrollbar.vanilla());
        rightDockContainer.child(rightScroll);
        embedDockContent("right", rightContentArea, right, tabStateManager, leftDockContainer, rightDockContainer);
    }

    private void embedDockContent(String dockName, FlowLayout contentArea, TabManager manager, TabStateManager tabStateManager, FlowLayout leftDockContainer, FlowLayout rightDockContainer) {
        if (contentArea == null || manager == null) return;
        contentArea.clearChildren();

        int idx = manager.getActiveTabIndex();
        if (idx < 0 || idx >= manager.getTabs().size()) return;
        TabManager.Tab tab = manager.getTabs().get(idx);
        if (tab == null || tab.panel == null || tab.disabled) {
            int fallbackIndex = findFirstEnabledTab(manager);
            if (fallbackIndex < 0) return;
            manager.setActiveTab(fallbackIndex);
            tab = manager.getTabs().get(fallbackIndex);
            if (tab == null || tab.panel == null) return;
        }

        tab.panel.skipWorldEditorContent = true;
        try {
            Runnable onRebuild = () -> rebuildAllDockTabs(tabStateManager, leftDockContainer, rightDockContainer);
            if ("left".equals(dockName)) {
                PanelViews.buildLeftToolView(contentArea, mainScreen, onRebuild);
            } else {
                BPPanelView view = PanelViews.getPanelView(tab.panel.panelType);
                if (view != null) {
                    view.build(contentArea, mainScreen, onRebuild);
                }
            }
            UIButtonStyler.apply(contentArea);
        } catch (Exception e) {
            LOGGER.error("Failed to render {} dock view", dockName, e);
        }
    }

    private int findFirstEnabledTab(TabManager manager) {
        if (manager == null) return -1;
        for (int i = 0; i < manager.getTabs().size(); i++) {
            TabManager.Tab tab = manager.getTabs().get(i);
            if (tab != null && tab.panel != null && !tab.disabled) {
                return i;
            }
        }
        return -1;
    }

    public boolean switchLeftToolContext(BuildPaliOwoMainScreen.LeftToolMenu menu) {
        return true;
    }
}
