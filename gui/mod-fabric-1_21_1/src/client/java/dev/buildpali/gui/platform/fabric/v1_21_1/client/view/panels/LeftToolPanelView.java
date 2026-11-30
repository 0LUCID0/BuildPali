package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ModernUiKit;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.sectionHeader;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.ActivitySidebarLayoutCalculator;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import java.util.Set;
import net.minecraft.client.MinecraftClient;

public class LeftToolPanelView {

    /**
     * The tools dock: down its left edge the tool groups; beside them the tools of the group picked and the options of
     * the tool that is on - nothing else. With no tool on, a line saying the work on the selection is in the command
     * palette + a 2x5 quick studio launcher tile grid.
     */
    public static void buildLeftToolView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        buildLeftToolView(content, content, mainScreen, onRebuild);
    }

    private static final int COMPACT_HEIGHT_THRESHOLD = 230;

    public static void buildLeftToolView(FlowLayout pinnedHeader, FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        EditorState st = EditorState.get();

        FlowLayout col = content;
        LeftToolGlobalActionsView.toolPicker(pinnedHeader, col, mainScreen, onRebuild, st);
        if (!hasActiveTool(st)) {
            FlowLayout hint = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            hint.padding(Insets.of(6, 4, 4, 4));
            var label = Components.label(Text.translatable("gui.tools.no_tool_hint"));
            label.horizontalSizing(Sizing.fill(100));
            hint.child(w(label));
            col.child(hint);

            FlowLayout launcherWrap = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            launcherWrap.child(sectionHeader(Text.translatable("gui.tools.launcher_fold").getString()));
            launcherWrap.child(new WorldTelemetryCanvases.WorkStudioLauncherCanvas(mainScreen));
            BPViewBuilder.foldSections(
                    launcherWrap, col, "tools.launcher", Set.of(), onRebuild);
            return;
        }
        if (isCompactHeight(mainScreen) && mainScreen != null) {
            col.child(activeToolBadge(mainScreen.getLeftToolMenu()));
            var openBtn = Components.button(
                    Text.translatable("gui.tools.open_options"),
                    b -> mainScreen.modals().openSection(Text.translatable("gui.panel.tool_options_header").getString()));
            OwoCompat.size(openBtn, Sizing.fill(100), Sizing.fixed(20));
            OwoCompat.tooltip(openBtn, Text.translatable("gui.tools.open_options.tip"));
            w(openBtn).id("tools.open_options");
            col.child(w(openBtn));
            return;
        }
        buildActiveToolOptions(col, mainScreen, onRebuild);
    }

    /** Returns true when viewport height is too small to expand inline tool options in the dock. */
    public static boolean isCompactHeight(BuildPaliOwoMainScreen mainScreen) {
        var mc = MinecraftClient.getInstance();
        int scaledH = mainScreen != null && mainScreen.height > 0
            ? mainScreen.height
            : (mc != null && mc.getWindow() != null ? mc.getWindow().getScaledHeight() : 480);
        return scaledH < COMPACT_HEIGHT_THRESHOLD;
    }

    /** Returns true when viewport width or height is compact and modals are needed as space fallbacks. */
    public static boolean isCompactScreen(BuildPaliOwoMainScreen mainScreen) {
        var mc = MinecraftClient.getInstance();
        int scaledW = mainScreen != null && mainScreen.width > 0
            ? mainScreen.width
            : (mc != null && mc.getWindow() != null ? mc.getWindow().getScaledWidth() : 854);
        return isCompactHeight(mainScreen) || ActivitySidebarLayoutCalculator.isCompactViewport(scaledW);
    }

    /** Returns true when a tool or builder gizmo mode is currently armed in {@link EditorState}. */
    public static boolean hasActiveTool(EditorState st) {
        if (st == null) return false;
        return (st.activeTool != null && !st.activeTool.isBlank())
                || (st.builderTool != null && !st.builderTool.isBlank());
    }

    /**
     * Appends the active tool badge and its parameter section inside a chamfered options card in {@code col}.
     * Shared between the full Left Tools dock (Mode B) and the compact Right Dock context card (Mode A).
     */
    public static void buildActiveToolOptions(FlowLayout col, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        EditorState st = EditorState.get();
        if (!hasActiveTool(st)) return;
        BuildPaliOwoMainScreen.LeftToolMenu menu = mainScreen != null
                ? mainScreen.getLeftToolMenu()
                : BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE;
        FlowLayout outer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        var mc = MinecraftClient.getInstance();
        int pad = (mc != null && mc.getWindow() != null
            && ActivitySidebarLayoutCalculator
                .isCompactViewport(mc.getWindow().getScaledWidth())) ? 2 : 4;
        outer.padding(Insets.of(pad));
        FlowLayout card = ModernUiKit.card(Sizing.fill(100), Sizing.content());
        card.child(activeToolBadge(menu));
        card.child(sectionHeader(Text.translatable("gui.panel.tool_options_header").getString()));
        if ("line".equals(st.activeTool)) {
            LinePanelView.buildLineView(card, mainScreen, onRebuild);
        } else if ("catenary".equals(st.activeTool)) {
            LinePanelView.buildCatenaryView(card, mainScreen, onRebuild);
        } else if ("gradient".equals(st.activeTool)) {
            GradientToolView.buildOptions(card, mainScreen, onRebuild);
        } else if ("path".equals(st.activeTool)) {
            // the path is a line mode: the row back to the others, as the sweep has
            LinePanelView.buildLineModeSwitcher(card, onRebuild);
            PathToolPanelView.buildPathSection(card, onRebuild);
        } else if (FeatureToolView.isActive(st)) {
            FeatureToolView.buildOptions(card, onRebuild);
        } else if (StructureToolView.isActive(st)) {
            StructureToolView.buildOptions(card, onRebuild);
        } else if ("text_place".equals(st.activeTool)) {
            TextToolPanelView.buildTextSection(card, onRebuild);
        } else if ("maze".equals(st.activeTool)) {
            ShapePanelView.buildMazeOptions(card, onRebuild);
        } else if ("biome_paint".equals(st.activeTool)) {
            BiomePanelView.buildBiomeOptions(card, onRebuild);
        } else if ("clentaminator".equals(st.activeTool)) {
            BiomePanelView.buildClentOptions(card, onRebuild);
        } else if ("left_brush".equals(st.activeTool)) {
            if ("sweep".equals(st.brushType)) {
                LinePanelView.buildLineModeSwitcher(card, onRebuild);
            }
            BrushPanelView.buildBrushOptions(card, onRebuild);
        } else if ("shape".equals(st.activeTool)) {
            ShapePanelView.buildShapeOptions(card, onRebuild);
        } else {
            SelectionPanelView.buildSelectionToolOptions(card, onRebuild);
        }
        outer.child(card);
        col.child(outer);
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
        } else if ("shape".equals(st.activeTool)) {
            text = Text.translatable("gui.tools.shape");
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
        return ModernUiKit.activeToolChip(activeToolIcon(st), text);
    }

    private static Identifier activeToolIcon(EditorState st) {
        if (st == null) return GuiIconResources.EDIT;
        if ("line".equals(st.activeTool)) return GuiIconResources.LINE;
        if ("catenary".equals(st.activeTool)) return GuiIconResources.FREEHAND;
        if ("gradient".equals(st.activeTool)) return GuiIconResources.GRADIENT;
        if ("path".equals(st.activeTool)) return GuiIconResources.PATH;
        if (FeatureToolView.isActive(st)) return GuiIconResources.TREE;
        if (StructureToolView.isActive(st)) return GuiIconResources.PACKAGE;
        if ("text_place".equals(st.activeTool)) return GuiIconResources.TEXT;
        if ("maze".equals(st.activeTool)) return GuiIconResources.GRID;
        if ("biome_paint".equals(st.activeTool)) return GuiIconResources.BIOME;
        if ("clentaminator".equals(st.activeTool)) return GuiIconResources.SPRAY;
        if ("shape".equals(st.activeTool)) return GuiIconResources.SHAPE;
        if ("left_brush".equals(st.activeTool)) {
            return GuiIconResources.icon16(LeftToolGlobalActionsView.brushIcon(st.brushType));
        }
        return GuiIconResources.REGION;
    }
}
