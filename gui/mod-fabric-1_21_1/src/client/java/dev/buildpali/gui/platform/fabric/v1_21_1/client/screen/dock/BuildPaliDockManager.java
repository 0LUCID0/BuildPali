package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;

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
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.VerticalAlignment;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.LabelComponent;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 독 탭 관리자 (Dock Tab & Panel Manager) - AXIOM 순수 뷰 아키텍처
 * Screen 상속 객체를 생성하지 않고, PanelViews를 통해 순수 UI 컴포넌트를 직접 마운트한다.
 */
public class BuildPaliDockManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-dock-manager");

    private final BuildPaliOwoMainScreen mainScreen;
    /**
     * The right tab the right dock's content was built for. Several paths switch the active tab without a rebuild
     * (tab drags, the saved layout, the context menus), which left the old panel showing under the new tab's name.
     */
    private TabManager.Tab builtRightTab;

    public BuildPaliDockManager(BuildPaliOwoMainScreen mainScreen) {
        this.mainScreen = mainScreen;
    }

    /**
     * Drops the keyboard's focus if it's in {@code container}, before that is rebuilt: a text box focused there kept the
     * focus after it was gone, and the editor took the keyboard for typing (Ctrl+Z, R, Ctrl+C/V did nothing).
     */
    public static void dropFocusIn(io.wispforest.owo.ui.core.ParentComponent container) {
        var focus = container == null ? null : container.focusHandler();
        var focused = focus == null ? null : focus.focused();
        for (io.wispforest.owo.ui.core.Component c = focused; c != null; c = c.parent()) {
            if (c == container) {
                focus.focus(null, io.wispforest.owo.ui.core.Component.FocusSource.MOUSE_CLICK);
                return;
            }
        }
    }

    public void rebuildAllDockTabs(TabStateManager tabStateManager, FlowLayout leftDockContainer, FlowLayout rightDockContainer) {
        if (tabStateManager == null || leftDockContainer == null || rightDockContainer == null) return;

        TabManager left = tabStateManager.getTabManager("left");
        TabManager right = tabStateManager.getTabManager("right");

        // left dock: the quick tools, or a left panel (studio, selection, palette) under its group's dropdown header
        dropFocusIn(leftDockContainer);
        leftDockContainer.clearChildren();
        DockablePanel.PanelType leftType = mainScreen != null ? mainScreen.getActiveLeftPanelType() : null;
        if (leftType != null) {
            Runnable onRebuildLeft = () -> rebuildAllDockTabs(tabStateManager, leftDockContainer, rightDockContainer);
            leftDockContainer.child(BuildPaliPanelDropdownHeader.create(mainScreen, leftType, true,
                () -> {
                    if (mainScreen != null) mainScreen.toggleLeftDock();
                }, onRebuildLeft));
            FlowLayout area = Containers.verticalFlow(Sizing.fill(), Sizing.content());
            area.surface(Surface.BLANK);
            area.padding(Insets.of(4));
            area.gap(3);
            var scroll = Containers.verticalScroll(Sizing.fill(), Sizing.expand(), area);
            scroll.scrollbar(io.wispforest.owo.ui.container.ScrollContainer.Scrollbar.vanilla());
            leftDockContainer.child(scroll);
            try {
                BPPanelView view = PanelViews.getPanelView(leftType);
                if (view != null) view.build(area, mainScreen, onRebuildLeft);
                UIButtonStyler.apply(area);
            } catch (Exception e) {
                LOGGER.error("Failed to render left dock panel {}", leftType, e);
            }
            buildRightDock(tabStateManager, left, right, leftDockContainer, rightDockContainer);
            return;
        }

        // Left Header: Title + Close Button
        FlowLayout leftHeader = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        leftHeader.surface(EditorStyle.panelHeaderSurface(() -> mainScreen != null && mainScreen.getActivePanelZone() == PanelZone.LEFT_DOCK));
        leftHeader.padding(Insets.of(2, 2, 6, 4));
        leftHeader.verticalAlignment(VerticalAlignment.CENTER);

        var leftTitle = Components.label(Text.translatable("gui.tools.title"));
        leftTitle.color(Color.ofRgb(0xE0E0E0));
        leftHeader.child(leftTitle);

        FlowLayout leftSpacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        leftHeader.child(leftSpacer);

        var leftCloseBtn = Components.button(Text.literal("×"), b -> {
            if (mainScreen != null) mainScreen.toggleLeftDock();
        });
        size(leftCloseBtn, Sizing.fixed(18), Sizing.fixed(18));
        leftCloseBtn.renderer(ButtonComponent.Renderer.flat(0xFF26262C, 0xFFDC2626, 0xFF1E1E22));
        leftCloseBtn.textShadow(false);
        tooltip(leftCloseBtn, Text.translatable("gui.dropdown_header.collapse_tooltip"));
        leftHeader.child(w(leftCloseBtn));

        leftDockContainer.child(leftHeader);

        FlowLayout leftContentArea = Containers.verticalFlow(Sizing.fill(), Sizing.content());
        leftContentArea.surface(Surface.BLANK);
        leftContentArea.padding(Insets.of(4));
        leftContentArea.gap(3);
        // what the header leaves (fill() was the whole dock, so its last 24px went under the status bar)
        var leftScroll = Containers.verticalScroll(Sizing.fill(), Sizing.expand(), leftContentArea);
        leftScroll.scrollbar(io.wispforest.owo.ui.container.ScrollContainer.Scrollbar.vanilla());
        leftDockContainer.child(leftScroll);
        embedDockContent("left", leftContentArea, left, tabStateManager, leftDockContainer, rightDockContainer);
        buildRightDock(tabStateManager, left, right, leftDockContainer, rightDockContainer);
    }

    private void buildRightDock(TabStateManager tabStateManager, TabManager left, TabManager right,
                                FlowLayout leftDockContainer, FlowLayout rightDockContainer) {
        // right dock
        dropFocusIn(rightDockContainer);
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
                false,
                () -> {
                    if (mainScreen != null) mainScreen.toggleRightDock();
                },
                onRebuild
        );
        rightDockContainer.child(dropdownHeader);

        FlowLayout rightContentArea = Containers.verticalFlow(Sizing.fill(), Sizing.content());
        rightContentArea.surface(Surface.BLANK);
        rightContentArea.padding(Insets.of(4));
        rightContentArea.gap(3);
        var rightScroll = Containers.verticalScroll(Sizing.fill(), Sizing.expand(), rightContentArea);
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

        if ("right".equals(dockName)) builtRightTab = tab;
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

    /** Rebuilds the docks if the right dock's active tab isn't the one its content shows (see builtRightTab). */
    public void syncWithActiveTabs(TabStateManager tabStateManager, FlowLayout leftDockContainer, FlowLayout rightDockContainer) {
        if (tabStateManager == null || rightDockContainer == null || builtRightTab == null) return;
        TabManager right = tabStateManager.getTabManager("right");
        if (right == null) return;
        int idx = right.getActiveTabIndex();
        if (idx < 0 || idx >= right.getTabs().size()) return;
        TabManager.Tab active = right.getTabs().get(idx);
        if (active != null && active != builtRightTab && active.panel != null && !active.disabled) {
            rebuildAllDockTabs(tabStateManager, leftDockContainer, rightDockContainer);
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
