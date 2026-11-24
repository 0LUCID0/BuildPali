package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.TabStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPPanelView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.PanelViews;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.LeftToolPanelView;

import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.VerticalAlignment;
import io.wispforest.owo.ui.component.Components;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.UiFrameCache;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.ParentComponent;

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
    private DockablePanel.PanelType lastBuiltLeftType;
    private DockablePanel.PanelType lastBuiltRightType;
    private DockablePanel.PanelType lastBuiltRightBottomType;

    public BuildPaliDockManager(BuildPaliOwoMainScreen mainScreen) {
        this.mainScreen = mainScreen;
    }

    /** Snapshot of a focused component inside a container so rebuilds/resizes can restore typing focus. */
    public record SavedFocus(String id, int cursor) {}

    public static SavedFocus captureFocusIn(ParentComponent container) {
        var focus = container == null ? null : container.focusHandler();
        var focused = focus == null ? null : focus.focused();
        if (focused == null || focused.id() == null || focused.id().isEmpty()) return null;
        for (Component c = focused; c != null; c = c.parent()) {
            if (c == container) {
                int cursor = focused instanceof net.minecraft.client.gui.widget.TextFieldWidget tf ? tf.getCursor() : -1;
                return new SavedFocus(focused.id(), cursor);
            }
        }
        return null;
    }

    public static void restoreFocusIn(ParentComponent container, SavedFocus saved) {
        if (container == null || saved == null || saved.id() == null || saved.id().isEmpty()) return;
        var focus = container.focusHandler();
        if (focus == null) return;
        Component target = container.childById(Component.class, saved.id());
        if (target == null) return;
        focus.focus(target, Component.FocusSource.MOUSE_CLICK);
        if (saved.cursor() >= 0 && target instanceof net.minecraft.client.gui.widget.TextFieldWidget tf) {
            tf.setCursor(Math.min(saved.cursor(), tf.getText().length()), false);
        }
    }

    /**
     * Drops the keyboard's focus if it's in {@code container}, before that is rebuilt: a text box focused there kept the
     * focus after it was gone, and the editor took the keyboard for typing (Ctrl+Z, R, Ctrl+C/V did nothing).
     */
    public static void dropFocusIn(ParentComponent container) {
        var focus = container == null ? null : container.focusHandler();
        var focused = focus == null ? null : focus.focused();
        for (Component c = focused; c != null; c = c.parent()) {
            if (c == container) {
                focus.focus(null, Component.FocusSource.MOUSE_CLICK);
                return;
            }
        }
    }

    private static BPViewBuilder.DockScrollContainer findScrollContainer(ParentComponent container) {
        if (container == null) return null;
        for (var child : container.children()) {
            if (child instanceof BPViewBuilder.DockScrollContainer dsc) {
                return dsc;
            }
            if (child instanceof ParentComponent parent) {
                var found = findScrollContainer(parent);
                if (found != null) return found;
            }
        }
        return null;
    }

    static double findScrollOffset(ParentComponent container) {
        var sc = findScrollContainer(container);
        return sc != null ? sc.getScrollOffset() : 0.0;
    }

    private static FlowLayout attachDockScrollArea(FlowLayout dockContainer, double restoreScrollOffset) {
        FlowLayout area = Containers.verticalFlow(Sizing.fill(), Sizing.content());
        area.surface(Surface.BLANK);
        area.padding(Insets.of(4));
        area.gap(3);
        var scroll = new BPViewBuilder.DockScrollContainer(
                Sizing.fill(), Sizing.expand(), area);
        scroll.scrollbar(ScrollContainer.Scrollbar.vanilla());
        if (restoreScrollOffset > 0) {
            scroll.restoreScrollOffset(restoreScrollOffset);
        }
        dockContainer.child(scroll);
        return area;
    }

    private static FlowLayout attachDockScrollArea(FlowLayout dockContainer) {
        return attachDockScrollArea(dockContainer, 0.0);
    }

    public void rebuildAllDockTabs(TabStateManager tabStateManager, FlowLayout leftDockContainer, FlowLayout rightDockContainer) {
        if (tabStateManager == null || leftDockContainer == null || rightDockContainer == null) return;
        UiFrameCache.markDirty();

        double prevLeftScroll = findScrollOffset(leftDockContainer);
        ParentComponent existingRightTop = rightDockContainer.childById(
                ParentComponent.class, BuildPaliRightSplitHelper.RIGHT_SPLIT_TOP_ID);
        ParentComponent existingRightBottom = rightDockContainer.childById(
                ParentComponent.class, BuildPaliRightSplitHelper.RIGHT_SPLIT_BOTTOM_ID);
        double prevRightTopScroll = existingRightTop != null
                ? findScrollOffset(existingRightTop)
                : (existingRightBottom != null ? 0.0 : findScrollOffset(rightDockContainer));
        double prevRightBottomScroll = existingRightBottom != null
                ? findScrollOffset(existingRightBottom)
                : 0.0;

        SavedFocus savedLeftFocus = captureFocusIn(leftDockContainer);
        SavedFocus savedRightTopFocus = existingRightTop != null
                ? captureFocusIn(existingRightTop)
                : captureFocusIn(rightDockContainer);
        SavedFocus savedRightBottomFocus = existingRightBottom != null
                ? captureFocusIn(existingRightBottom)
                : null;

        TabManager left = tabStateManager.getTabManager("left");
        TabManager right = tabStateManager.getTabManager("right");

        // left dock: the quick tools, or a left panel (studio, selection, palette) under its group's dropdown header
        dropFocusIn(leftDockContainer);
        leftDockContainer.clearChildren();
        DockablePanel.PanelType leftType = mainScreen != null ? mainScreen.getActiveLeftPanelType() : null;
        double restoreLeftScroll = (leftType == lastBuiltLeftType) ? prevLeftScroll : 0.0;
        lastBuiltLeftType = leftType;

        if (leftType != null) {
            Runnable onRebuildLeft = () -> rebuildAllDockTabs(tabStateManager, leftDockContainer, rightDockContainer);
            leftDockContainer.child(BuildPaliPanelDropdownHeader.create(mainScreen, leftType, true,
                () -> {
                    if (mainScreen != null) mainScreen.toggleLeftDock();
                }, onRebuildLeft));
            FlowLayout area;
            if (leftType == DockablePanel.PanelType.AI) {
                area = Containers.verticalFlow(Sizing.fill(100), Sizing.expand());
                area.padding(Insets.of(4, 4, 4, 4));
                leftDockContainer.child(area);
            } else {
                area = attachDockScrollArea(leftDockContainer, restoreLeftScroll);
            }
            try {
                BPPanelView view = PanelViews.getPanelView(leftType);
                if (view != null) view.build(area, mainScreen, onRebuildLeft);
                UIButtonStyler.apply(area);
            } catch (Exception e) {
                LOGGER.error("Failed to render left dock panel {}", leftType, e);
            }
            buildRightDock(tabStateManager, left, right, leftDockContainer, rightDockContainer,
                    prevRightTopScroll, prevRightBottomScroll);
            restoreFocusIn(leftDockContainer, savedLeftFocus);
            restoreRightFocus(rightDockContainer, savedRightTopFocus, savedRightBottomFocus);
            return;
        }

        // Left Header: Title + Quick Settings + Close Button (aligned with BuildPaliPanelDropdownHeader)
        FlowLayout leftHeader = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        leftHeader.surface(EditorStyle.panelHeaderSurface(() -> mainScreen != null && mainScreen.getActivePanelZone() == PanelZone.LEFT_DOCK));
        leftHeader.padding(Insets.of(2, 2, 6, 4));
        leftHeader.verticalAlignment(VerticalAlignment.CENTER);
        leftHeader.gap(2);

        var leftTitle = Components.label(Text.translatable("gui.tools.title"));
        leftTitle.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        leftHeader.child(leftTitle);

        FlowLayout leftSpacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        leftHeader.child(leftSpacer);

        var leftSettingsBtn = BuildPaliPanelDropdownHeader.subPanelIconButton(
                GuiIconResources.SETTINGS,
                Text.translatable("gui.panel.edit.settings_btn"),
                false,
                () -> BuildPaliOwoMainScreen.openSettings(
                        BuildPaliSettingsModal.CAT_BUILD));
        leftHeader.child(w(leftSettingsBtn).id("header.left.settings"));

        var leftCloseBtn = GuiIconResources.styleCloseButton(
            Components.button(Text.empty(), b -> {
                if (mainScreen != null) mainScreen.toggleLeftDock();
            })
        );
        size(leftCloseBtn, Sizing.fixed(18), Sizing.fixed(18));
        tooltip(leftCloseBtn, Text.translatable("gui.dropdown_header.collapse_tooltip"));
        leftHeader.child(w(leftCloseBtn));

        leftDockContainer.child(leftHeader);

        FlowLayout pinnedLeftControls = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        pinnedLeftControls.padding(Insets.of(2, 3, 4, 4));
        pinnedLeftControls.surface((ctx, c) -> {
            ctx.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(),
                    EditorStyle.get(EditorStyle.Token.ACTIVITY_BAR));
            ctx.fill(c.x(), c.y() + c.height() - 1, c.x() + c.width(), c.y() + c.height(),
                    EditorStyle.get(EditorStyle.Token.SEPARATOR));
        });
        leftDockContainer.child(pinnedLeftControls);

        FlowLayout leftContentArea = attachDockScrollArea(leftDockContainer, restoreLeftScroll);
        LeftToolPanelView.buildLeftToolView(pinnedLeftControls, leftContentArea, mainScreen,
                () -> rebuildAllDockTabs(tabStateManager, leftDockContainer, rightDockContainer));
        UIButtonStyler.apply(pinnedLeftControls);
        UIButtonStyler.apply(leftContentArea);
        buildRightDock(tabStateManager, left, right, leftDockContainer, rightDockContainer,
                prevRightTopScroll, prevRightBottomScroll);
        restoreFocusIn(leftDockContainer, savedLeftFocus);
        restoreRightFocus(rightDockContainer, savedRightTopFocus, savedRightBottomFocus);
    }

    private static void restoreRightFocus(FlowLayout rightDockContainer,
                                          SavedFocus savedTopFocus,
                                          SavedFocus savedBottomFocus) {
        if (rightDockContainer == null) return;
        ParentComponent newTop = rightDockContainer.childById(
                ParentComponent.class, BuildPaliRightSplitHelper.RIGHT_SPLIT_TOP_ID);
        ParentComponent newBottom = rightDockContainer.childById(
                ParentComponent.class, BuildPaliRightSplitHelper.RIGHT_SPLIT_BOTTOM_ID);
        if (newTop != null) {
            restoreFocusIn(newTop, savedTopFocus);
            if (newBottom != null) {
                restoreFocusIn(newBottom, savedBottomFocus);
            }
        } else {
            restoreFocusIn(rightDockContainer, savedTopFocus);
        }
    }

    private void buildRightDock(TabStateManager tabStateManager, TabManager left, TabManager right,
                                FlowLayout leftDockContainer, FlowLayout rightDockContainer,
                                double prevRightTopScroll, double prevRightBottomScroll) {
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
        double restoreRightScroll = (currentRightType == lastBuiltRightType) ? prevRightTopScroll : 0.0;
        lastBuiltRightType = currentRightType;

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

        DockLayoutState layoutState = DockLayoutState.get();
        DockablePanel.PanelType pinnedLeft = mainScreen != null ? mainScreen.getActiveLeftPanelType() : null;
        boolean splitActive = mainScreen != null
                && layoutState.isRightSplitEffective(mainScreen.height, currentRightType, pinnedLeft);
        if (splitActive) {
            FlowLayout topPane = Containers.verticalFlow(Sizing.fill(100), Sizing.expand(layoutState.topPercent()));
            topPane.id(BuildPaliRightSplitHelper.RIGHT_SPLIT_TOP_ID);
            topPane.surface(Surface.BLANK);
            topPane.child(dropdownHeader);
            FlowLayout topContent = createRightContentArea(topPane, currentRightType, restoreRightScroll);
            embedDockContent("right", topContent, right, tabStateManager, leftDockContainer, rightDockContainer);
            rightDockContainer.child(topPane);

            FlowLayout separator = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
            separator.surface(Surface.flat(EditorStyle.get(EditorStyle.Token.SEPARATOR)));
            rightDockContainer.child(separator);

            DockablePanel.PanelType bottomType = layoutState.getRightSplitBottom();
            double restoreRightBottomScroll = (bottomType == lastBuiltRightBottomType) ? prevRightBottomScroll : 0.0;
            lastBuiltRightBottomType = bottomType;
            FlowLayout bottomPane = BuildPaliRightSplitHelper.buildRightSplitBottomPane(
                    mainScreen, bottomType, currentRightType, layoutState, restoreRightBottomScroll, onRebuild);
            rightDockContainer.child(bottomPane);
        } else {
            lastBuiltRightBottomType = null;
            rightDockContainer.child(dropdownHeader);
            FlowLayout rightContentArea = createRightContentArea(rightDockContainer, currentRightType, restoreRightScroll);
            embedDockContent("right", rightContentArea, right, tabStateManager, leftDockContainer, rightDockContainer);
        }

        if (mainScreen != null && mainScreen.getActivitySidebarManager() != null) {
            mainScreen.getActivitySidebarManager().rebuildLeftActivityBar();
        }
    }

    static FlowLayout createRightContentArea(FlowLayout host, DockablePanel.PanelType type, double restoreScroll) {
        if (type == DockablePanel.PanelType.AI) {
            // Self-scrolling stream + sticky composer (Sizing.expand() without outer DockScrollContainer lock)
            FlowLayout area = Containers.verticalFlow(Sizing.fill(100), Sizing.expand());
            area.padding(Insets.of(4, 4, 4, 4));
            host.child(area);
            return area;
        }
        return attachDockScrollArea(host, restoreScroll);
    }

    /**
     * Applies a workspace layout preset (BUILD / WORLD / AI / FOCUS) without disturbing
     * the top header bar symmetry.
     */
    public static void applyWorkspacePreset(BuildPaliOwoMainScreen screen, DockLayoutState.WorkspacePreset preset) {
        BuildPaliRightSplitHelper.applyWorkspacePreset(screen, preset);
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
                LeftToolPanelView.buildLeftToolView(contentArea, mainScreen, onRebuild);
            } else {
                // Mode A fallback: ONLY when the left dock is auto-hidden by a narrow viewport (< 720px),
                // NOT when the user deliberately closed the left dock on a dual-dock resolution
                boolean leftAutoHidden = mainScreen != null && mainScreen.getActivitySidebarManager() != null
                        && mainScreen.getActivitySidebarManager().isLeftDockAutoHidden();
                if (leftAutoHidden && LeftToolPanelView.hasActiveTool(EditorState.get())) {
                    FlowLayout toolContextCard = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
                    toolContextCard.surface((ctx, c) -> {
                        ctx.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(),
                                EditorStyle.get(EditorStyle.Token.SECTION_BG));
                        ctx.fill(c.x(), c.y() + c.height() - 1, c.x() + c.width(), c.y() + c.height(),
                                EditorStyle.get(EditorStyle.Token.SEPARATOR));
                    });
                    toolContextCard.padding(Insets.of(4, 5, 4, 4));
                    toolContextCard.gap(3);
                    LeftToolPanelView.buildActiveToolOptions(toolContextCard, mainScreen, onRebuild);
                    contentArea.child(toolContextCard.id("right.compact_tool_options"));
                }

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
}
