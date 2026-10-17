package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.sectionHeader;

public class LeftToolPanelView {

    /**
     * The tools dock: down its left edge the tool groups; beside them the tools of the group picked and the options of
     * the tool that is on - nothing else. With no tool on, a line saying the work on the selection is in the command
     * palette + a 2x5 quick studio launcher tile grid.
     */
    public static void buildLeftToolView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        BuildPaliOwoMainScreen.LeftToolMenu menu = mainScreen != null ? mainScreen.getLeftToolMenu() : BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE;
        EditorState st = EditorState.get();

        FlowLayout col = content;
        FlowLayout actions = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        actions.gap(3);
        actions.padding(Insets.of(2, 2, 1, 0));
        LeftToolGlobalActionsView.actions(actions, 14);
        col.child(actions);
        LeftToolGlobalActionsView.toolPicker(col, mainScreen, onRebuild, st);
        boolean hasActiveTool = (st.activeTool != null && !st.activeTool.isBlank())
                || (st.builderTool != null && !st.builderTool.isBlank());
        if (!hasActiveTool) {
            FlowLayout hint = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            hint.padding(Insets.of(8, 4, 4, 4));
            var label = Components.label(Text.translatable("gui.tools.no_tool_hint"));
            label.horizontalSizing(Sizing.fill(100));
            hint.child(w(label));
            col.child(hint);
            col.child(new WorldTelemetryCanvases.WorkStudioLauncherCanvas(mainScreen));
            return;
        }
        col.child(activeToolBadge(menu));
        col.child(sectionHeader(Text.translatable("gui.panel.tool_options_header").getString()));
        if ("line".equals(st.activeTool)) {
            LinePanelView.buildLineView(col, mainScreen, onRebuild);
        } else if ("catenary".equals(st.activeTool)) {
            LinePanelView.buildCatenaryView(col, mainScreen, onRebuild);
        } else if ("gradient".equals(st.activeTool)) {
            GradientToolView.buildOptions(col, mainScreen, onRebuild);
        } else if ("path".equals(st.activeTool)) {
            PathToolPanelView.buildPathSection(col, onRebuild);
        } else if (FeatureToolView.isActive(st)) {
            FeatureToolView.buildOptions(col, onRebuild);
        } else if (StructureToolView.isActive(st)) {
            StructureToolView.buildOptions(col, onRebuild);
        } else if ("text_place".equals(st.activeTool)) {
            TextToolPanelView.buildTextSection(col, onRebuild);
        } else if ("maze".equals(st.activeTool)) {
            ShapePanelView.buildMazeOptions(col, onRebuild);
        } else if ("biome_paint".equals(st.activeTool)) {
            BiomePanelView.buildBiomeOptions(col, onRebuild);
        } else if ("clentaminator".equals(st.activeTool)) {
            BiomePanelView.buildClentOptions(col, onRebuild);
        } else if ("left_brush".equals(st.activeTool)) {
            BrushPanelView.buildBrushOptions(col, onRebuild);
        } else if ("shape".equals(st.activeTool)) {
            ShapePanelView.buildShapeOptions(col, onRebuild);
        } else {
            SelectionPanelView.buildSelectionToolOptions(col, onRebuild);
        }
    }

    /**
     * The work on the selection, every section under its header: the selection, fill and shape, replace, nature,
     * terrain and fixing, the generators, mask, filters, gradient, objects. The command palette opens one section at a
     * time in a small window (SectionModal); nothing shows them all at once. Palette replace is the last but one.
     */
    public static void buildWork(FlowLayout built, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        SelectionPanelView.buildSelectionWork(built, onRebuild);
        built.child(sectionHeader(Text.translatable("gui.work.fill").getString()));
        OperationsPanelView.buildOperationsView(built, mainScreen, onRebuild);
        built.child(sectionHeader(Text.translatable("gui.work.mask").getString()));
        SelectionPanelView.buildMaskView(built, mainScreen, onRebuild);
        PropertyFilterPanelView.buildPropertyFilterView(built, mainScreen, onRebuild);
        ColorFilterPanelView.buildColorFilterView(built, mainScreen, onRebuild);
        GradientPanelView.buildGradientView(built, mainScreen, onRebuild);
        built.child(sectionHeader(Text.translatable("gui.work.palette_replace").getString()));
        PaletteReplaceView.build(built, mainScreen, onRebuild);
        ShapePanelView.buildObjectView(built, mainScreen, onRebuild);
    }

    private static FlowLayout activeToolBadge(BuildPaliOwoMainScreen.LeftToolMenu menu) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.padding(Insets.of(2, 4, 3, 4));
        EditorState st = EditorState.get();
        Text text;
        if ("line".equals(st.activeTool)) {
            text = Text.translatable("gui.panel.badge.line");
        } else if ("catenary".equals(st.activeTool)) {
            text = Text.translatable("gui.panel.badge.catenary");
        } else if ("gradient".equals(st.activeTool)) {
            text = Text.translatable("gui.panel.badge.gradient");
        } else if ("path".equals(st.activeTool)) {
            text = Text.translatable("gui.panel.badge.path");
        } else if (FeatureToolView.isActive(st)) {
            text = Text.translatable("gui.panel.badge.feature_named", FeatureToolView.label(FeatureToolView.choice()));
        } else if (StructureToolView.isActive(st)) {
            text = Text.translatable("gui.panel.badge.structure_named", StructureToolView.label(StructureToolView.choice()));
        } else if ("text_place".equals(st.activeTool)) {
            text = Text.translatable("gui.panel.badge.text");
        } else if ("maze".equals(st.activeTool)) {
            text = Text.translatable("gui.panel.badge.maze");
        } else if ("biome_paint".equals(st.activeTool)) {
            text = Text.translatable("gui.panel.badge.biome_named", BiomePanelView.biomeName(st.biomeToolId));
        } else if ("clentaminator".equals(st.activeTool)) {
            text = Text.translatable("gui.panel.badge.clent");
        } else if ("left_brush".equals(st.activeTool)) {
            text = Text.translatable("gui.panel.badge.brush_named",
                    Text.translatable("gui.panel.brush.mode." + (st.brushType == null || st.brushType.isBlank() ? "sphere" : st.brushType)));
        } else if (st.builderTool != null && !st.builderTool.isBlank()) {
            text = Text.translatable("gui.panel.badge.gizmo", st.builderTool.toUpperCase());
        } else {
            text = switch (menu) {
                case EDIT_CORE -> Text.translatable("gui.panel.badge.edit");
                case BRUSH_SCULPT -> Text.translatable("gui.panel.badge.brush");
                case SHAPE_STAMP -> Text.translatable("gui.panel.badge.shape");
                case GENERATE -> Text.translatable("gui.panel.badge.generate");
                case SELECTION -> Text.translatable("gui.panel.badge.selection");
                case MATERIAL_PAINT -> Text.translatable("gui.panel.badge.pattern");
                case MASK -> Text.translatable("gui.panel.badge.mask");
                case TERRAIN -> Text.translatable("gui.panel.badge.terrain");
                case BIOME -> Text.translatable("gui.panel.badge.biome");
                case CLENT -> Text.translatable("gui.panel.badge.clent");
            };
        }
        var label = Components.label(text);
        label.shadow(false);
        row.child(w(label));
        return row;
    }
}
