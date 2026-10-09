package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostPreviewRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;

public class LeftToolPanelView {

    /**
     * The tools dock: down its left edge the six tool groups; beside them the tools of the group picked and the options of
     * the tool that is on - nothing else. With no tool on, a line saying the work on the selection is in the command
     * palette.
     */
    public static void buildLeftToolView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        BuildPaliOwoMainScreen.LeftToolMenu menu = mainScreen != null ? mainScreen.getLeftToolMenu() : BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE;
        EditorState st = EditorState.get();

        // the 8 actions on the selection and the clipboard, then the tool picking, then the options of the tool on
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
            BrushPanelView.pathSection(col, onRebuild);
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
            // the brush's own values: the brush itself is a button in the row above
            BrushPanelView.buildBrushOptions(col, onRebuild);
        } else if ("shape".equals(st.activeTool)) {
            ShapePanelView.buildShapeOptions(col, onRebuild);
        } else {
            // a selection or builder tool, or one armed some other way (a key, a command)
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

    public static ButtonComponent squareToolButton(
            BuildPaliOwoMainScreen mainScreen,
            BuildPaliOwoMainScreen.LeftToolMenu active, Runnable onRebuild,
            BuildPaliOwoMainScreen.LeftToolMenu menu, String label,
            Identifier icon, String tooltipText) {
        boolean sel = menu == active;
        var btn = Components.button(Text.empty(), b -> {
            if (mainScreen != null) mainScreen.selectLeftToolMenu(menu);
            if (onRebuild != null) onRebuild.run();
        });
        size(btn, Sizing.fixed(26), Sizing.fixed(26));

        btn.renderer((context, button, delta) -> {
            int x = button.getX();
            int y = button.getY();
            int w = button.getWidth();
            int h = button.getHeight();

            int bg = sel ? 0xFF1D4ED8 : (button.isHovered() ? 0xFF35353C : 0xFF222226);
            int border = sel ? 0xFF60A5FA : (button.isHovered() ? 0xFF4B4B55 : 0xFF2E2E34);

            context.fill(x, y, x + w, y + h, border);
            context.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);

            if (sel) {
                context.fill(x + 2, y + h - 2, x + w - 2, y + h - 1, 0xFF93C5FD);
            }

            if (icon != null) {
                int iconX = x + (w - dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.SIZE) / 2;
                int iconY = y + (h - dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.SIZE) / 2 - (sel ? 1 : 0);
                dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.draw(context, icon, iconX, iconY, sel ? 0xFFFFFFFF : 0xFFCDD4E6);
            }
        });

        UIButtonStyler.markCustomRenderer(btn);
        tooltip(btn, Text.literal(tooltipText != null ? tooltipText : label));
        return btn;
    }

    public static ButtonComponent iconCompareButton(Identifier icon, String label) {
        var btn = Components.button(Text.empty(), b -> {});
        size(btn, Sizing.fixed(26), Sizing.fixed(26));

        btn.renderer((context, button, delta) -> {
            int x = button.getX();
            int y = button.getY();
            int w = button.getWidth();
            int h = button.getHeight();

            int bg = button.isHovered() ? 0xFF35353C : 0xFF202024;
            int border = button.isHovered() ? 0xFF555566 : 0xFF2E2E34;

            context.fill(x, y, x + w, y + h, border);
            context.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);

            if (icon != null) {
                int iconX = x + (w - 16) / 2;
                int iconY = y + (h - 16) / 2;
                context.drawTexture(icon, iconX, iconY, 0, 0, 16, 16, 32, 32);
            }
        });

        UIButtonStyler.markCustomRenderer(btn);
        tooltip(btn, Text.literal(label));
        return btn;
    }

    /** AXIOM 스타일 인터랙티브 도구 원클릭 arm 스트립 (2줄). */
    public static FlowLayout quickToolStrip(Runnable onRebuild) {
        EditorState st = EditorState.get();
        FlowLayout col = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        col.gap(3);
        FlowLayout row = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        row.gap(3);
        FlowLayout row2 = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        row2.gap(3);
        col.child(row);
        col.child(row2);
        row.child(w(armChip(Text.translatable("gui.panel.quick.shape").getString(), "shape".equals(st.activeTool), b -> {
            if ("shape".equals(st.activeTool)) st.deactivateShapeTool();
            else st.activateShapeTool(
                    st.shapePreviewType == null || st.shapePreviewType.isBlank() ? "sphere" : st.shapePreviewType,
                    st.shapePreviewMaterial == null || st.shapePreviewMaterial.isBlank() ? "stone" : st.shapePreviewMaterial,
                    Math.max(1, st.shapePreviewRadius), st.shapePreviewHeight);
            GhostPreviewRenderer.invalidateCache();
            if (onRebuild != null) onRebuild.run();
        })));
        row.child(w(armChip(Text.translatable("gui.panel.quick.brush").getString(), "left_brush".equals(st.activeTool), b -> {
            if ("left_brush".equals(st.activeTool)) {
                st.deactivateActiveTool();
            } else {
                if (!BrushPanelView.INTERACTIVE_BRUSHES.contains(st.brushType)) st.brushType = "sphere";
                BrushPanelView.armBrushPaint(st);
            }
            GhostPreviewRenderer.invalidateCache();
            if (onRebuild != null) onRebuild.run();
        })));
        row2.child(w(armChip(Text.translatable("gui.panel.quick.select").getString(),
                "box_select".equals(st.activeTool), b -> {
            if ("box_select".equals(st.activeTool)) st.deactivateActiveTool();
            else st.activateBoxSelectTool();
            if (onRebuild != null) onRebuild.run();
        })));
        row2.child(w(armChip(Text.translatable("gui.panel.quick.magic").getString(),
                "magic_select".equals(st.activeTool), b -> {
            if ("magic_select".equals(st.activeTool)) st.deactivateActiveTool();
            else st.activateMagicSelectTool();
            if (onRebuild != null) onRebuild.run();
        })));
        row2.child(w(armChip(Text.translatable("gui.panel.quick.freehand").getString(),
                "freehand_select".equals(st.activeTool), b -> {
            if ("freehand_select".equals(st.activeTool)) st.deactivateActiveTool();
            else st.activateFreehandSelectTool();
            if (onRebuild != null) onRebuild.run();
        })));
        row2.child(w(armChip(Text.translatable("gui.panel.quick.lasso").getString(),
                "lasso_select".equals(st.activeTool), b -> {
            if ("lasso_select".equals(st.activeTool)) st.deactivateActiveTool();
            else st.activateLassoTool();
            if (onRebuild != null) onRebuild.run();
        })));
        row2.child(w(armChip(Text.translatable("gui.panel.quick.path").getString(),
                "path".equals(st.activeTool), b -> {
            if ("path".equals(st.activeTool)) st.deactivateActiveTool();
            else st.activatePathTool();
            if (onRebuild != null) onRebuild.run();
        })));
        row2.child(w(armChip(Text.translatable("gui.panel.quick.ruler").getString(),
                "ruler".equals(st.activeTool), b -> {
            if ("ruler".equals(st.activeTool)) st.deactivateActiveTool();
            else st.activateRulerTool();
            if (onRebuild != null) onRebuild.run();
        })));
        row2.child(w(armChip(Text.translatable("gui.panel.quick.biome").getString(),
                "biome_paint".equals(st.activeTool), b -> {
            if ("biome_paint".equals(st.activeTool)) st.deactivateActiveTool();
            else st.activateBiomeTool(st.biomeToolId, false);
            if (onRebuild != null) onRebuild.run();
        })));
        row2.child(w(armChip(Text.translatable("gui.panel.quick.tree").getString(),
                "tree_plant".equals(st.activeTool), b -> {
            if ("tree_plant".equals(st.activeTool)) st.deactivateActiveTool();
            else st.activateTreePlantTool(st.treePlantType);
            if (onRebuild != null) onRebuild.run();
        })));
        row2.child(w(armChip(Text.translatable("gui.panel.quick.clent").getString(),
                "clentaminator".equals(st.activeTool), b -> {
            boolean was = "clentaminator".equals(st.activeTool);
            st.deactivateActiveTool();
            if (!was) st.activateClentaminator(null);
            if (onRebuild != null) onRebuild.run();
        })));
        return col;
    }
}
