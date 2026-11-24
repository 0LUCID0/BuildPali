package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPPanelView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.PanelViews;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * Helper for right-dock vertical 2-split pane construction and workspace layout preset switching.
 */
public final class BuildPaliRightSplitHelper {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-right-split");

    public static final String RIGHT_SPLIT_TOP_ID = "right.split.top_pane";
    public static final String RIGHT_SPLIT_BOTTOM_ID = "right.split.bottom_pane";

    private BuildPaliRightSplitHelper() {}

    static FlowLayout buildRightSplitBottomPane(BuildPaliOwoMainScreen mainScreen,
                                                DockablePanel.PanelType bottomType,
                                                DockablePanel.PanelType primaryRight,
                                                DockLayoutState layoutState,
                                                double restoreBottomScroll,
                                                Runnable onRebuild) {
        FlowLayout bottomPane = Containers.verticalFlow(Sizing.fill(100), Sizing.expand(layoutState.bottomPercent()));
        bottomPane.id(RIGHT_SPLIT_BOTTOM_ID);
        bottomPane.surface(Surface.BLANK);

        int dockWidth = mainScreen != null && mainScreen.getActivitySidebarManager() != null
                ? mainScreen.getActivitySidebarManager().getRightDockWidth() : 240;
        if (dockWidth <= 0) dockWidth = 240;

        FlowLayout splitHeader = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        splitHeader.surface(EditorStyle.panelHeaderSurface(() -> mainScreen != null
                && mainScreen.getActivePanelZone() == PanelZone.RIGHT_DOCK));
        splitHeader.padding(Insets.of(2, 2, 6, 4));
        splitHeader.verticalAlignment(VerticalAlignment.CENTER);
        splitHeader.gap(2);

        String titleStr = bottomType.getDisplayName();
        var mc = MinecraftClient.getInstance();
        int availTitlePx = Math.max(24, dockWidth - 54);
        if (mc != null && mc.textRenderer != null && mc.textRenderer.getWidth(titleStr) > availTitlePx) {
            int ellW = mc.textRenderer.getWidth("…");
            titleStr = mc.textRenderer.trimToWidth(titleStr, Math.max(8, availTitlePx - ellW)) + "…";
        }
        var titleLabel = Components.label(Text.literal(titleStr));
        titleLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        splitHeader.child(w(titleLabel));

        splitHeader.child(Containers.horizontalFlow(Sizing.expand(), Sizing.fill()));

        ButtonComponent cycleBtn = BuildPaliPanelDropdownHeader.subPanelIconButton(
                GuiIconResources.REFRESH,
                Text.translatable("gui.dock.split_cycle_tooltip"),
                false,
                () -> {
                    DockablePanel.PanelType pinnedLeft = mainScreen != null ? mainScreen.getActiveLeftPanelType() : null;
                    layoutState.cycleRightSplitBottom(primaryRight, pinnedLeft);
                    if (onRebuild != null) onRebuild.run();
                });
        splitHeader.child(w(cycleBtn).id("header.right.split_cycle"));

        var closeSplitBtn = GuiIconResources.styleCloseButton(
                Components.button(Text.empty(), b -> {
                    layoutState.setRightSplitBottom(null);
                    if (onRebuild != null) onRebuild.run();
                }));
        size(closeSplitBtn, Sizing.fixed(16), Sizing.fixed(16));
        tooltip(closeSplitBtn, Text.translatable("gui.dock.split_close_tooltip"));
        splitHeader.child(w(closeSplitBtn).id("header.right.split_close"));

        bottomPane.child(splitHeader);

        FlowLayout bottomContent = BuildPaliDockManager.createRightContentArea(bottomPane, bottomType, restoreBottomScroll);
        try {
            BPPanelView view = PanelViews.getPanelView(bottomType);
            if (view != null) {
                view.build(bottomContent, mainScreen, onRebuild);
            }
            UIButtonStyler.apply(bottomContent);
        } catch (Exception e) {
            LOGGER.error("Failed to render right split bottom panel {}", bottomType, e);
        }
        return bottomPane;
    }

    /**
     * Applies a workspace layout preset (BUILD / WORLD / AI / FOCUS) without disturbing
     * the top header bar symmetry.
     */
    public static void applyWorkspacePreset(BuildPaliOwoMainScreen screen, DockLayoutState.WorkspacePreset preset) {
        if (screen == null || preset == null) return;
        DockLayoutState layout = DockLayoutState.get();
        layout.setActivePreset(preset);
        var sidebar = screen.getActivitySidebarManager();

        switch (preset) {
            case BUILD -> {
                layout.setRightSplitBottom(null);
                if (sidebar != null) {
                    sidebar.ensureLeftDockVisible();
                    sidebar.ensureRightDockVisible();
                }
                screen.pinPanelToLeft(null);
                screen.activateRightPanel(DockablePanel.PanelType.PROPERTIES);
            }
            case WORLD -> {
                layout.setRightSplitBottom(DockablePanel.PanelType.MONITORING, DockablePanel.PanelType.WORLD);
                if (sidebar != null) {
                    sidebar.ensureLeftDockVisible();
                    sidebar.ensureRightDockVisible();
                }
                screen.pinPanelToLeft(null);
                screen.activateRightPanel(DockablePanel.PanelType.WORLD);
            }
            case AI -> {
                layout.setRightSplitBottom(null);
                if (sidebar != null) {
                    if (!sidebar.isLeftDockCollapsed()) sidebar.toggleLeftDock();
                    sidebar.ensureRightDockVisible();
                }
                screen.activateRightPanel(DockablePanel.PanelType.AI);
            }
            case FOCUS -> {
                layout.setRightSplitBottom(null);
                if (sidebar != null) {
                    if (!sidebar.isLeftDockCollapsed()) sidebar.toggleLeftDock();
                    if (!sidebar.isRightDockCollapsed()) sidebar.toggleRightDock();
                }
                screen.refreshLayoutAndDocks();
            }
        }
    }
}
