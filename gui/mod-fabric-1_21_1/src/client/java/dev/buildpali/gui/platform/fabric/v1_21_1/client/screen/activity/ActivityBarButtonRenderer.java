package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostPreviewRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.BrushPanelView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.ShapePanelView;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * Builds and renders buttons, tooltips, and active indicators for left and right activity rails.
 */
public final class ActivityBarButtonRenderer {

    private ActivityBarButtonRenderer() {}

    private record RailToolShortcut(String id, Identifier icon, String titleKey,
                                    BooleanSupplier active, Consumer<EditorState> arm,
                                    BuildPaliOwoMainScreen.LeftToolMenu menu) {}

    private static final List<RailToolShortcut> RAIL_TOOL_SHORTCUTS = List.of(
        new RailToolShortcut("rail.tool.select", GuiIconResources.icon16("selection"), "gui.tools.group.select",
            () -> {
                String t = EditorState.get().activeTool;
                return "box_select".equals(t) || "magic_select".equals(t) || "freehand_select".equals(t)
                    || "lasso_select".equals(t) || "ruler".equals(t);
            },
            EditorState::activateBoxSelectTool, BuildPaliOwoMainScreen.LeftToolMenu.SELECTION),
        new RailToolShortcut("rail.tool.brush", GuiIconResources.BRUSH, "gui.dropdown_header.brush.title",
            () -> "left_brush".equals(EditorState.get().activeTool),
            st -> BrushPanelView.pickBrush(
                st.brushType != null && !st.brushType.isBlank() ? st.brushType : "smooth", null),
            BuildPaliOwoMainScreen.LeftToolMenu.BRUSH_SCULPT),
        new RailToolShortcut("rail.tool.shape", GuiIconResources.CUBE, "gui.tools.group.shape",
            () -> "shape".equals(EditorState.get().activeTool),
            st -> {
                if (st.shapePreviewType == null || st.shapePreviewType.isBlank()) st.shapePreviewType = "sphere";
                ShapePanelView.armShapeTool();
            },
            BuildPaliOwoMainScreen.LeftToolMenu.SHAPE_STAMP),
        new RailToolShortcut("rail.tool.line", GuiIconResources.LINE, "gui.tools.group.line",
            () -> {
                String t = EditorState.get().activeTool;
                return "line".equals(t) || "catenary".equals(t) || "path".equals(t) || "gradient".equals(t);
            },
            EditorState::activateLineTool, BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE),
        new RailToolShortcut("rail.tool.world", GuiIconResources.BIOME, "gui.tools.group.world",
            () -> {
                String t = EditorState.get().activeTool;
                return "biome_paint".equals(t) || "clentaminator".equals(t);
            },
            st -> st.activateBiomeTool(st.biomeToolId, false), BuildPaliOwoMainScreen.LeftToolMenu.BIOME)
    );

    /** Builds a themed activity rail button with an edge indicator bar using {@link EditorStyle} tokens. */
    private static ButtonComponent railButton(int sizePx, Identifier icon, Text tooltipText,
                                              boolean isActive, boolean indicatorOnRight, Runnable onClick) {
        ButtonComponent btn = Components.button(Text.empty(), b -> onClick.run());
        size(btn, Sizing.fixed(sizePx), Sizing.fixed(sizePx));
        btn.textShadow(false);
        btn.renderer((context, button, delta) -> {
            int x = button.getX(), y = button.getY(), w = button.getWidth(), h = button.getHeight();
            int bg;
            if (isActive) {
                bg = EditorStyle.get(button.isHovered()
                        ? EditorStyle.Token.CHIP_ARMED_HOVERED : EditorStyle.Token.CHIP_ARMED);
            } else {
                bg = button.isHovered() ? EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED) : 0;
            }
            if (bg != 0) context.fill(x, y, x + w, y + h, bg);
            if (isActive) {
                int ix = indicatorOnRight ? x + w - 2 : x;
                context.fill(ix, y + 2, ix + 2, y + h - 2, EditorStyle.get(EditorStyle.Token.ACCENT));
            }
            int iconColor = isActive ? 0xFFFFFFFF : EditorStyle.get(EditorStyle.Token.TEXT);
            GuiIconResources.drawCentered(context, icon, x, y, w, h, iconColor);
        });
        UIButtonStyler.markCustomRenderer(btn);
        if (tooltipText != null) tooltip(btn, tooltipText);
        return btn;
    }

    /**
     * The left bar: the quick tools toggle, any {@link LeftActivity} groups, and quick tool-group shortcuts
     * so compact Mode A keeps 1-click tool access even when the left dock is hidden.
     */
    public static void rebuildLeftBar(FlowLayout leftActivityBar, boolean isCollapsed, boolean isDockCollapsed,
                                      BuildPaliOwoMainScreen mainScreen, Runnable onToggleLeftDock) {
        if (leftActivityBar == null) return;
        leftActivityBar.clearChildren();
        leftActivityBar.padding(isCollapsed ? Insets.of(2) : Insets.of(4, 4, 1, 1));
        leftActivityBar.gap(2);

        if (isCollapsed) {
            return;
        }

        DockablePanel.PanelType leftType = mainScreen != null ? mainScreen.getActiveLeftPanelType() : null;
        boolean isLeftActive = !isDockCollapsed && leftType == null;
        ButtonComponent btn = railButton(24, GuiIconResources.TOOLS, Text.translatable("gui.activity.tools"),
            isLeftActive, true, () -> {
                if (isLeftActive || mainScreen == null) onToggleLeftDock.run();
                else mainScreen.activateLeftPanel(null);
            });
        leftActivityBar.child(w(btn));

        for (LeftActivity activity : LeftActivity.values()) {
            boolean isActive = !isDockCollapsed && activity.matches(leftType);
            ButtonComponent ab = railButton(24, activity.icon, Text.translatable(activity.titleKey),
                isActive, true, () -> {
                    if (isActive || mainScreen == null) onToggleLeftDock.run();
                    else mainScreen.activateLeftPanel(activity.primaryPanel);
                });
            leftActivityBar.child(w(ab));
        }

        // Guard against vertical overflow on tiny screens (e.g. 427x240)
        MinecraftClient mc = MinecraftClient.getInstance();
        int scaledH = (mc != null && mc.getWindow() != null) ? mc.getWindow().getScaledHeight() : 360;
        int remainingH = scaledH - 86;
        int maxShortcuts = Math.max(0, remainingH / 24);
        int shown = Math.min(RAIL_TOOL_SHORTCUTS.size(), maxShortcuts);
        if (shown > 0) {
            FlowLayout sep = Containers.horizontalFlow(Sizing.fixed(18), Sizing.fixed(1));
            sep.surface((ctx, c) -> ctx.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(),
                    EditorStyle.get(EditorStyle.Token.SEPARATOR)));
            sep.margins(Insets.vertical(2));
            leftActivityBar.child(sep);

            for (int i = 0; i < shown; i++) {
                RailToolShortcut sc = RAIL_TOOL_SHORTCUTS.get(i);
                boolean active = sc.active().getAsBoolean();
                ButtonComponent qb = railButton(22, sc.icon(), Text.translatable(sc.titleKey()), active, true, () -> {
                    EditorState st = EditorState.get();
                    if (sc.active().getAsBoolean()) {
                        st.deactivateActiveTool();
                        GhostPreviewRenderer.invalidateCache();
                    } else {
                        st.deactivateActiveTool();
                        sc.arm().accept(st);
                        if (mainScreen != null) mainScreen.selectLeftToolMenu(sc.menu());
                    }
                    if (mainScreen != null) {
                        if (!isDockCollapsed && mainScreen.getActiveLeftPanelType() != null) {
                            mainScreen.activateLeftPanel(null);
                        } else {
                            mainScreen.rebuildAllDockTabs();
                        }
                    }
                    rebuildLeftBar(leftActivityBar, false, isDockCollapsed, mainScreen, onToggleLeftDock);
                });
                leftActivityBar.child(w(qb).id(sc.id()));
            }
        }
    }

    public static void rebuildRightBar(
            FlowLayout rightActivityBar,
            boolean isCollapsed,
            boolean isDockCollapsed,
            BuildPaliOwoMainScreen mainScreen,
            Runnable onToggleRightDock,
            Runnable onEnsureRightDockVisible,
            Runnable onRebuildRequest
    ) {
        if (rightActivityBar == null) return;
        rightActivityBar.clearChildren();
        rightActivityBar.padding(isCollapsed ? Insets.of(0) : Insets.of(4, 4, 1, 1));
        rightActivityBar.gap(2);

        if (isCollapsed) {
            return;
        }

        DockablePanel.PanelType currentRightType = mainScreen != null ? mainScreen.getActiveRightPanelType() : null;

        for (RightActivity activity : RightActivity.values()) {
            boolean isActive = !isDockCollapsed && activity.matches(currentRightType);
            ButtonComponent btn = railButton(24, activity.icon, Text.translatable(activity.titleKey),
                isActive, false, () -> {
                    boolean isThisActive = !isDockCollapsed && activity.matches(mainScreen != null ? mainScreen.getActiveRightPanelType() : null);
                    if (isThisActive) {
                        onToggleRightDock.run();
                    } else {
                        if (isDockCollapsed) {
                            onEnsureRightDockVisible.run();
                        }
                        if (mainScreen != null) {
                            mainScreen.activateRightPanel(activity.primaryPanel);
                        }
                        onRebuildRequest.run();
                    }
                });
            rightActivityBar.child(w(btn));
        }

        // settings: the header's gear (a second one here opened the same modal)
    }
}
