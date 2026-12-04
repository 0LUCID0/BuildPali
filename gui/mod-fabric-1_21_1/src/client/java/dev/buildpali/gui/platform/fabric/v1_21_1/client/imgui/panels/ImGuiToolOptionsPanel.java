package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.BlockId;
import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.GenCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.integration.ShapeCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazeSettings;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnimatedRebuild;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.RegistryIdStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerLimits;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.BrushToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.QuickToolRegistry;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiCol;
import imgui.type.ImFloat;
import imgui.type.ImInt;
import imgui.type.ImString;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.activeToolBanner;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.editableIntBox;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconButtonSized;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconDragInt;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.sectionAccentHeader;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.stepperSliderFloat;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.stepperSliderInt;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.toggleSwitchRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Draws the active tool's Basic and remembered Advanced options, plus Symmetry, Selection Operations and Global
 * Actions.
 * <p>Parts: active-tool dispatch with the Basic/Advanced toggle · per-tool sections (select, shape, line, sculpt,
 * terrain, paint, scatter, biome, text, feature, structure, maze) · brush mask editor and Symmetry · Selection
 * Operations and Global Actions · lang-key and icon lookups
 */
public final class ImGuiToolOptionsPanel {

    private final ImString brushMaskInput = new ImString("", 128);
    private final ImString textToolInput = new ImString("", 128);
    private final ImString deformExprInput = new ImString("", 128);
    private final ImString scriptExprInput = new ImString("", 128);
    private final ImString biomeIdInput = new ImString("", 96);
    private final ImString heightmapImgInput = new ImString("", 96);
    private final ImString textFontInput = new ImString("", 64);
    private final ImString featureFilterInput = new ImString("", 64);
    private final ImString structureFilterInput = new ImString("", 64);

    // Lazy maps keep SulfurFrame hotswap safe for live screen instances.
    private Map<String, Boolean> advancedByTool = new HashMap<>();
    private boolean showSelectionAdvanced = false;
    private boolean symmetryExpanded = true;
    private boolean requestedFeatureList = false;
    private boolean requestedStructureList = false;

    private boolean isAdvancedOpen(EditorState st, String toolKey) {
        if (st != null && st.alwaysShowAllOptions) return true;
        if (advancedByTool == null) advancedByTool = new HashMap<>();
        return Boolean.TRUE.equals(advancedByTool.get(toolKey));
    }

    private void toggleAdvanced(String toolKey) {
        if (advancedByTool == null) advancedByTool = new HashMap<>();
        advancedByTool.put(toolKey, !Boolean.TRUE.equals(advancedByTool.get(toolKey)));
    }

    public void drawActiveToolOptions(
        EditorState st,
        boolean horizontal,
        Set<String> visibleControlIds,
        Consumer<String> openScreen,
        Predicate<String> invokeAction
    ) {
        if (st == null) return;
        String active = st.activeTool == null ? "" : st.activeTool;
        if (active.isBlank()) {
            if (!horizontal) {
                sectionAccentHeader(tr("gui.panel.tool_options_header"));
                ImGui.textWrapped(tr("gui.tools.no_tool_hint"));
            } else {
                ImGui.textDisabled(tr("gui.tools.none_short"));
            }
            return;
        }

        String toolKey = canonicalToolKey(active, st);
        boolean advOpen = isAdvancedOpen(st, toolKey);
        if (!horizontal) {
            activeToolBanner(GuiIconResources.icon16(activeIcon(active, st)), activeDisplayName(active, st));
            float optAvail = Math.max(80f, ImGui.getContentRegionAvail().x);
            ImVec2 secPos = ImGui.getCursorScreenPos();
            sectionAccentHeader(tr("gui.panel.tool_options_header"));
            if (!st.alwaysShowAllOptions) {
                float secH = Math.max(15f, ImGui.getTextLineHeight() + 3f);
                String advShort = advOpen ? "[-]" : "[+]";
                float btnW = Math.max(20f, ImGui.calcTextSize(advShort).x + 8f);
                ImGui.setCursorScreenPos(secPos.x + optAvail - btnW, secPos.y + 1f);
                if (smallButton(advShort + "##adv_" + toolKey)) {
                    toggleAdvanced(toolKey);
                    advOpen = isAdvancedOpen(st, toolKey);
                }
                if (ImGui.isItemHovered()) {
                    ImGuiWidgets.tooltip(tr(advOpen ? "gui.tools.advanced_hide" : "gui.tools.advanced_show"),
                        tr("gui.tools.advanced_toggle"));
                }
                ImGui.setCursorScreenPos(secPos.x, secPos.y + secH + 2f);
                ImGui.dummy(optAvail, 0f);
            }
        } else if (!st.alwaysShowAllOptions) {
            if (iconTile("##adv_toggle_" + toolKey,
                GuiIconResources.icon16(advOpen ? "minus" : "plus"), 18f,
                tr("gui.tools.advanced_toggle"), null, advOpen)) {
                toggleAdvanced(toolKey);
                advOpen = isAdvancedOpen(st, toolKey);
            }
            ImGui.sameLine(0, 3f);
        }

        switch (toolKey) {
            case "select" -> drawSelectOptions(st, active, horizontal, advOpen);
            case "shape" -> drawShapeOptions(st, horizontal, advOpen);
            case "line" -> drawLineOptions(st, active, horizontal, advOpen, openScreen, invokeAction);
            case "brush.sculpt" -> drawSculptOptions(st, horizontal, advOpen, openScreen);
            case "brush.terrain" -> drawTerrainOptions(st, horizontal, advOpen, openScreen);
            case "brush.paint" -> drawPaintOptions(st, horizontal, advOpen, openScreen);
            case "brush.scatter" -> drawScatterOptions(st, horizontal, advOpen, openScreen);
            case "biome" -> drawBiomeOptions(st, active, horizontal, advOpen);
            case "text" -> drawTextOptions(st, horizontal, advOpen);
            case "feature" -> drawFeatureOptions(st, active, horizontal, advOpen);
            case "structure" -> drawStructureOptions(st, active, horizontal, advOpen);
            case "maze" -> drawMazeOptions(st, horizontal, advOpen);
            default -> drawGenericBrushFallback(st, horizontal, advOpen, visibleControlIds, openScreen);
        }
    }

    private void drawSelectOptions(
        EditorState st,
        String active,
        boolean horizontal,
        boolean showAdv
    ) {
        boolean isRuler = "ruler".equals(active);
        if (horizontal) {
            if (!isRuler) {
                drawCombineButtons(st, true);
                ImGui.sameLine(0, 4f);
            }
            if (isRuler) {
                if (smallButton(tr("gui.panel.ruler.reset") + "##rul_clr_h")) {
                    st.rulerA = null;
                    st.rulerB = null;
                }
                ImGui.sameLine(0, 4f);
            }
            if (iconTile("##sel_clr_h", GuiIconResources.icon16("deselect"), 20f,
                tr("gui.panel.actions.clear"), "/bp sel clear", false)) {
                SelectionCommandHelper.sendClearSelectionCommand();
            }
            return;
        }

        if (!isRuler) {
            drawCombineButtons(st, false);
        }

        if ("magic_select".equals(active)) {
            ImInt range = new ImInt(Math.max(1, st.magicRange));
            if (stepperSliderInt("mg_rng", tr("gui.sel.magic.range"), range, 1, 8)) st.magicRange = range.get();
            ImInt lim = new ImInt(Math.max(1, st.magicLimitK));
            if (stepperSliderInt("mg_lim", tr("gui.sel.magic.limit"), lim, 1, 100)) st.magicLimitK = lim.get();
            if (toggleSwitchRow("##mg_any", tr("gui.sel.magic.any_block"), st.magicAnyBlock)) {
                st.magicAnyBlock = !st.magicAnyBlock;
            }
            if (toggleSwitchRow("##mg_edge", tr("gui.sel.magic.edges"), st.magicEdges)) {
                st.magicEdges = !st.magicEdges;
            }
            if (toggleSwitchRow("##mg_surf", tr("gui.sel.magic.surface"), st.magicSurface)) {
                st.magicSurface = !st.magicSurface;
            }
        } else if ("freehand_select".equals(active)) {
            ImInt fr = new ImInt(Math.max(1, st.freehandRadius));
            if (stepperSliderInt("fh_rad", tr("gui.sel.free.radius"), fr, 1, 20)) st.freehandRadius = fr.get();
        } else if ("lasso_select".equals(active)) {
            ImInt lh = new ImInt(Math.max(1, st.lassoHeight));
            if (stepperSliderInt("ls_h", tr("gui.sel.lasso.height"), lh, 1, 64)) st.lassoHeight = lh.get();
            if (smallButton(tr("gui.sel.lasso.finish", st.lassoPoints.size()) + "##ls_fin") && st.lassoPoints.size() >= 3) {
                int minY = st.lassoPoints.stream().mapToInt(BlockPos::getY).min().orElse(0);
                GuiEditorPackets.lasso(new ArrayList<>(st.lassoPoints), minY, minY + st.lassoHeight - 1);
            }
        } else if (isRuler) {
            if (smallButton(tr("gui.panel.ruler.reset") + "##rul_clr")) {
                st.rulerA = null;
                st.rulerB = null;
            }
        }

        if (iconButtonSized("##sel_clr_v", GuiIconResources.icon16("deselect"), 14f,
            tr("gui.panel.actions.clear"), "/bp sel clear", false)) {
            SelectionCommandHelper.sendClearSelectionCommand();
        }

        if (!showAdv) return;

        ImGui.separator();
        ImGui.textDisabled(tr("gui.sel.bool_ops"));
        if (iconTile("##sel_u", GuiIconResources.icon16("union"), 22f, tr("gui.sel.combine.add"), "/bp sel union", false)) {
            SelectionCommandHelper.sendSelUnionCommand();
        }
        ImGui.sameLine(0, 3f);
        if (iconTile("##sel_i", GuiIconResources.icon16("intersect"), 22f, tr("gui.sel.combine.intersect"), "/bp sel intersect", false)) {
            SelectionCommandHelper.sendSelIntersectCommand();
        }
        ImGui.sameLine(0, 3f);
        if (iconTile("##sel_s", GuiIconResources.icon16("subtract"), 22f, tr("gui.sel.combine.sub"), "/bp sel subtract", false)) {
            SelectionCommandHelper.sendSelSubtractCommand();
        }
    }

    private static void drawCombineButtons(EditorState st, boolean compact) {
        String[][] ops = {
            {"new", tr("gui.sel.combine.new"), "marquee"},
            {"add", tr("gui.sel.combine.add"), "plus"},
            {"sub", tr("gui.sel.combine.sub"), "minus"},
            {"intersect", tr("gui.sel.combine.intersect"), "intersect"}
        };
        for (int i = 0; i < ops.length; i++) {
            if (i > 0) ImGui.sameLine(0, 2f);
            boolean active = ops[i][0].equals(st.selToolMode);
            if (compact) {
                if (iconTile("##cmb_" + ops[i][0], GuiIconResources.icon16(ops[i][2]), 20f, ops[i][1], null, active)) {
                    st.selToolMode = ops[i][0];
                }
            } else {
                if (active) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                if (smallButton(txt(ops[i][1]) + "##cmbv_" + ops[i][0])) {
                    st.selToolMode = ops[i][0];
                }
                if (active) ImGui.popStyleColor();
            }
        }
    }

    private void drawShapeOptions(EditorState st, boolean horizontal, boolean showAdv) {
        String curRaw = st.shapePreviewType == null || st.shapePreviewType.isBlank() ? "sphere" : st.shapePreviewType;
        boolean hollow = curRaw.startsWith("h");
        String baseShape = hollow ? curRaw.substring(1) : curRaw;

        if (horizontal) {
            ImInt rad = new ImInt(Math.max(1, st.shapePreviewRadius));
            if (iconDragInt("shape_rad", GuiIconResources.icon16("ruler"), tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.shapeRadius()), 52f)) {
                st.shapePreviewRadius = rad.get();
            }
            ImGui.sameLine(0, 4f);
            if (iconTile("##sh_hol_h", GuiIconResources.icon16("hollow"), 20f, tr("gui.panel.edit.btn_hollow"), null, hollow)) {
                String nextType = hollow ? baseShape : ("h" + baseShape);
                st.shapePreviewType = nextType;
                st.activateShapeTool(nextType, CurrentMaterial.get(), st.shapePreviewRadius, st.shapePreviewHeight);
            }
            return;
        }

        ImInt rad = new ImInt(Math.max(1, st.shapePreviewRadius));
        if (stepperSliderInt("shape_rad", tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.shapeRadius()))) {
            st.shapePreviewRadius = rad.get();
        }
        if (toggleSwitchRow("##sh_hol_v", tr("gui.panel.edit.btn_hollow"), hollow)) {
            String nextType = hollow ? baseShape : ("h" + baseShape);
            st.shapePreviewType = nextType;
            st.activateShapeTool(nextType, CurrentMaterial.get(), st.shapePreviewRadius, st.shapePreviewHeight);
        }

        if (showAdv) {
            ImInt h = new ImInt(Math.max(1, (int) Math.round(st.shapePreviewHeight)));
            if (stepperSliderInt("shape_h", tr("gui.panel.gen.maze_height"), h, 1, 128)) {
                st.shapePreviewHeight = h.get();
            }
            if (iconButtonSized("##sh_place", GuiIconResources.icon16("place"), 14f, tr("gui.shape.place_crosshair"), "/bp shape " + st.shapePreviewType, false)) {
                ShapeCommandHelper.sendShapeCommand(st.shapePreviewType, CurrentMaterial.get(), st.shapePreviewRadius, st.shapePreviewHeight);
            }
            drawSymmetrySection(st);
        }
    }

    private void drawLineOptions(
        EditorState st,
        String active,
        boolean horizontal,
        boolean showAdv,
        Consumer<String> openScreen,
        Predicate<String> invokeAction
    ) {
        String activeMode = ("left_brush".equals(active) && "sweep".equals(st.brushType)) ? "sweep" : active;

        if (horizontal) {
            if ("gradient".equals(activeMode)) {
                ImInt steps = new ImInt(Math.max(2, st.gradientSteps));
                if (iconDragInt("ln_grd_h", GuiIconResources.icon16("ruler"), tr("gui.panel.gradient.steps"), steps, 2, 16, 46f)) {
                    st.gradientSteps = steps.get();
                }
            } else {
                ImInt th = new ImInt("catenary".equals(activeMode) ? st.catenaryThickness
                    : ("sweep".equals(activeMode) ? Math.max(1, st.brushRadius) : Math.max(0, st.pathThickness)));
                int minTh = "sweep".equals(activeMode) ? 1 : 0;
                int maxTh = "sweep".equals(activeMode) ? 32 : 16;
                if (iconDragInt("ln_thk_h", GuiIconResources.icon16("ruler"), tr("gui.line.thickness"), th, minTh, maxTh, 46f)) {
                    if ("catenary".equals(activeMode)) st.catenaryThickness = th.get();
                    else if ("sweep".equals(activeMode)) {
                        st.brushRadius = Math.max(1, th.get());
                        BrushToolLogic.reconfigureBrush(st);
                    } else st.pathThickness = th.get();
                }
            }
            ImGui.sameLine(0, 4f);
            if (iconTile("##ln_rst_h", GuiIconResources.icon16("deselect"), 20f, tr("gui.line.reset_points"), null, false)) {
                resetLinePoints(st);
            }
            if ("path".equals(activeMode)) {
                ImGui.sameLine(0, 3f);
                if (iconTile("##path_build_h", GuiIconResources.icon16("play"), 20f,
                    tr("gui.panel.path.build"), "/bp brush spline", false)) {
                    invokeAction.test("panel.path.build");
                }
            }
            return;
        }

        if ("catenary".equals(activeMode)) {
            ImInt th = new ImInt(Math.max(0, st.catenaryThickness));
            if (stepperSliderInt("ln_thk_c", tr("gui.line.thickness"), th, 0, 12)) st.catenaryThickness = th.get();
        } else if ("sweep".equals(activeMode)) {
            ImInt rad = new ImInt(Math.max(1, st.brushRadius));
            if (stepperSliderInt("ln_thk_s", tr("gui.line.thickness_radius"), rad, 1, 32)) {
                st.brushRadius = rad.get();
                BrushToolLogic.reconfigureBrush(st);
            }
        } else if ("gradient".equals(activeMode)) {
            ImInt steps = new ImInt(Math.max(2, st.gradientSteps));
            if (stepperSliderInt("ln_grad_steps", tr("gui.panel.gradient.steps"), steps, 2, 16)) st.gradientSteps = steps.get();
        } else {
            ImInt th = new ImInt(Math.max(0, st.pathThickness));
            if (stepperSliderInt("ln_thk_p", tr("gui.line.thickness"), th, 0, 16)) st.pathThickness = th.get();
        }

        if (smallButton(tr("gui.line.reset_points") + "##ln_rst_v")) {
            resetLinePoints(st);
        }
        if ("path".equals(activeMode)) {
            ImGui.sameLine(0, 4f);
            if (iconButtonSized("##path_build_v", GuiIconResources.icon16("play"), 14f,
                tr("gui.panel.path.build"), "/bp brush spline", false)) {
                invokeAction.test("panel.path.build");
            }
        }

        if (!showAdv) return;
        ImGui.separator();
        if ("gradient".equals(activeMode)) {
            if (smallButton(tr("gui.line.multi_gradient_btn") + "##open_mg")) {
                openScreen.accept(EditorScreenId.MULTI_GRADIENT.id);
            }
            if (toggleSwitchRow("##gr_sph", tr("gui.line.gradient_sphere"), st.gradientSphere)) st.gradientSphere = !st.gradientSphere;
            if (toggleSwitchRow("##gr_dit", tr("gui.panel.gradient_tool.dither"), st.gradientDither)) st.gradientDither = !st.gradientDither;
            if (toggleSwitchRow("##gr_fil", tr("gui.panel.gradient_tool.fill"), st.gradientFill)) st.gradientFill = !st.gradientFill;
        } else if ("catenary".equals(activeMode)) {
            ImFloat slack = new ImFloat((float) st.catenarySlack);
            if (stepperSliderFloat("cat_slack", tr("gui.line.catenary_slack"), slack, 0.1f, 8.0f, "%.1f")) {
                st.catenarySlack = slack.get();
            }
        } else if ("path".equals(activeMode)) {
            ImFloat ten = new ImFloat((float) st.pathTension);
            if (stepperSliderFloat("path_ten", tr("gui.panel.path.tension"), ten, 0.0f, 1.0f, "%.2f")) {
                st.pathTension = ten.get();
            }
            ImGui.textDisabled(tr("gui.line.surface_make", st.pathPoints.size()));
            String[] surfs = {"smart", "flat", "bezier", "catmull"};
            for (int i = 0; i < surfs.length; i++) {
                if (i > 0) ImGui.sameLine(0, 3f);
                boolean activeS = surfs[i].equals(st.surfaceType);
                if (activeS) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                if (smallButton(surfs[i] + "##st_" + surfs[i])) st.surfaceType = surfs[i];
                if (activeS) ImGui.popStyleColor();
            }
            if (!st.pathPoints.isEmpty() && smallButton(tr("gui.line.surface_fill") + "##surf_go")) {
                GuiEditorPackets.surface(new ArrayList<>(st.pathPoints), CurrentMaterial.get(),
                    Math.max(1, st.pathThickness), st.surfaceType);
            }
        }
        drawSymmetrySection(st);
    }

    private static void resetLinePoints(EditorState st) {
        st.lineStart = null;
        st.catenaryStart = null;
        st.gradientA = null;
        st.pathPoints.clear();
    }

    private void drawSculptOptions(
        EditorState st,
        boolean horizontal,
        boolean showAdv,
        Consumer<String> openScreen
    ) {
        if (horizontal) {
            ImInt rad = new ImInt(Math.max(1, st.brushRadius));
            if (iconDragInt("bs_rad_h", GuiIconResources.icon16("ruler"), tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.brushRadius()), 48f)) {
                st.brushRadius = rad.get();
                BrushToolLogic.reconfigureBrush(st);
            }
            ImGui.sameLine(0, 4f);
            ImInt amt = new ImInt(Math.max(1, st.brushAmount));
            if (iconDragInt("bs_amt_h", GuiIconResources.icon16("equalize"), tr("gui.brush.amount_iter"), amt, 1, 64, 42f)) {
                st.brushAmount = amt.get();
                BrushToolLogic.reconfigureBrush(st);
            }
            return;
        }

        ImInt rad = new ImInt(Math.max(1, st.brushRadius));
        if (stepperSliderInt("bs_rad_v", tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.brushRadius()))) {
            st.brushRadius = rad.get();
            BrushToolLogic.reconfigureBrush(st);
        }
        ImInt amt = new ImInt(Math.max(1, st.brushAmount));
        if (stepperSliderInt("bs_amt_v", tr("gui.brush.amount_iter"), amt, 1, 64)) {
            st.brushAmount = amt.get();
            BrushToolLogic.reconfigureBrush(st);
        }

        if (!showAdv) return;

        ImGui.separator();
        drawBrushMaskEditor(st, openScreen);
        if ("deform".equals(st.brushType)) {
            String curExpr = st.deformExpression == null ? "" : st.deformExpression;
            if (!deformExprInput.get().equals(curExpr)) deformExprInput.set(curExpr);
            ImGui.textDisabled(tr("gui.deform.title"));
            ImGui.setNextItemWidth(Math.max(100f, ImGui.getContentRegionAvail().x));
            if (ImGui.inputText("##df_expr", deformExprInput)) {
                st.deformExpression = deformExprInput.get();
                BrushToolLogic.reconfigureBrush(st);
            }
        }
        if (smallButton(tr("gui.brush.deform_studio_btn") + "##open_deform")) {
            openScreen.accept(EditorScreenId.DEFORM_STUDIO.id);
        }
        if ("roughen".equals(st.brushType)) {
            if (toggleSwitchRow("##rg_add", tr("gui.brush.roughen.fill"), st.roughenAdd)) {
                st.roughenAdd = !st.roughenAdd;
                BrushToolLogic.reconfigureBrush(st);
            }
            ImInt mf = new ImInt(Math.max(1, st.roughenMinFaces));
            if (stepperSliderInt("rg_mf", tr("gui.panel.brush.roughen.min_faces"), mf, 1, 6)) {
                st.roughenMinFaces = mf.get();
                BrushToolLogic.reconfigureBrush(st);
            }
            ImInt rt = new ImInt(Math.max(1, st.roughenRatio));
            if (stepperSliderInt("rg_rt", tr("gui.panel.brush.roughen.ratio"), rt, 1, 100)) {
                st.roughenRatio = rt.get();
                BrushToolLogic.reconfigureBrush(st);
            }
        } else if ("fluid".equals(st.brushType)) {
            String[] kinds = {"water", "lava", "drain"};
            for (int i = 0; i < kinds.length; i++) {
                if (i > 0) ImGui.sameLine(0, 3f);
                boolean act = kinds[i].equals(st.fluidKind);
                if (act) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                if (smallButton(kinds[i] + "##fl_" + kinds[i])) {
                    st.fluidKind = kinds[i];
                    BrushToolLogic.reconfigureBrush(st);
                }
                if (act) ImGui.popStyleColor();
            }
        } else if ("script".equals(st.brushType)) {
            String curSc = st.brushScript == null ? "" : st.brushScript;
            if (!scriptExprInput.get().equals(curSc)) scriptExprInput.set(curSc);
            ImGui.setNextItemWidth(Math.max(100f, ImGui.getContentRegionAvail().x));
            if (ImGui.inputText("##bscript", scriptExprInput)) {
                st.brushScript = scriptExprInput.get();
                BrushToolLogic.reconfigureBrush(st);
            }
        }
        drawSymmetrySection(st);
    }

    private void drawTerrainOptions(
        EditorState st,
        boolean horizontal,
        boolean showAdv,
        Consumer<String> openScreen
    ) {
        if (horizontal) {
            ImInt rad = new ImInt(Math.max(1, st.brushRadius));
            if (iconDragInt("bt_rad_h", GuiIconResources.icon16("ruler"), tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.brushRadius()), 48f)) {
                st.brushRadius = rad.get();
                BrushToolLogic.reconfigureBrush(st);
            }
            ImGui.sameLine(0, 4f);
            ImInt amt = new ImInt(Math.max(1, st.brushAmount));
            if (iconDragInt("bt_h_h", GuiIconResources.icon16("arrow_up"), tr("gui.brush.terrain_depth"), amt, 1, 64, 42f)) {
                st.brushAmount = amt.get();
                BrushToolLogic.reconfigureBrush(st);
            }
            return;
        }

        ImInt rad = new ImInt(Math.max(1, st.brushRadius));
        if (stepperSliderInt("bt_rad_v", tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.brushRadius()))) {
            st.brushRadius = rad.get();
            BrushToolLogic.reconfigureBrush(st);
        }
        ImInt amt = new ImInt(Math.max(1, st.brushAmount));
        if (stepperSliderInt("bt_h_v", tr("gui.brush.terrain_depth"), amt, 1, 64)) {
            st.brushAmount = amt.get();
            BrushToolLogic.reconfigureBrush(st);
        }

        if (!showAdv) return;
        ImGui.separator();
        if ("heightmap".equals(st.brushType) || "image".equals(st.brushType)) {
            String curImg = st.heightmapImage == null ? "" : st.heightmapImage;
            if (!heightmapImgInput.get().equals(curImg)) heightmapImgInput.set(curImg);
            ImGui.textDisabled(tr("gui.brush.heightmap.img"));
            ImGui.setNextItemWidth(Math.max(100f, ImGui.getContentRegionAvail().x));
            if (ImGui.inputTextWithHint("##hm_img", txt("height.png"), heightmapImgInput)) {
                st.heightmapImage = heightmapImgInput.get();
                BrushToolLogic.reconfigureBrush(st);
            }
            String[] hmModes = {"raise", "erase", "flatten"};
            for (int i = 0; i < hmModes.length; i++) {
                if (i > 0) ImGui.sameLine(0, 3f);
                boolean act = hmModes[i].equals(st.heightmapMode);
                if (act) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                if (smallButton(hmModes[i] + "##hm_m_" + hmModes[i])) {
                    st.heightmapMode = hmModes[i];
                    BrushToolLogic.reconfigureBrush(st);
                }
                if (act) ImGui.popStyleColor();
            }
            if (toggleSwitchRow("##hm_rot", tr("gui.brush.heightmap.rot"), st.heightmapRotate)) {
                st.heightmapRotate = !st.heightmapRotate;
                BrushToolLogic.reconfigureBrush(st);
            }
        }
        drawBrushMaskEditor(st, openScreen);
        drawSymmetrySection(st);
    }

    private void drawPaintOptions(
        EditorState st,
        boolean horizontal,
        boolean showAdv,
        Consumer<String> openScreen
    ) {
        if (horizontal) {
            ImInt rad = new ImInt(Math.max(1, st.brushRadius));
            if (iconDragInt("bp_rad_h", GuiIconResources.icon16("ruler"), tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.brushRadius()), 48f)) {
                st.brushRadius = rad.get();
                BrushToolLogic.reconfigureBrush(st);
            }
            ImGui.sameLine(0, 4f);
            String curMask = st.brushMask == null ? "" : st.brushMask;
            if (!brushMaskInput.get().equals(curMask)) brushMaskInput.set(curMask);
            ImGui.setNextItemWidth(76f);
            if (ImGui.inputTextWithHint("##bmask_h", tr("gui.work.mask_hint"), brushMaskInput)) {
                st.brushMask = brushMaskInput.get();
                BrushToolLogic.reconfigureBrush(st);
            }
            ImGui.sameLine(0, 2f);
            if (iconTile("##bmask_bld_h", GuiIconResources.icon16("filter"), 20f,
                tr("gui.panel.mask.btn_set"), "/bp util mask", false)) {
                openScreen.accept(EditorScreenId.MASK_BUILDER.id);
            }
            return;
        }
        ImInt rad = new ImInt(Math.max(1, st.brushRadius));
        if (stepperSliderInt("bp_rad_v", tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.brushRadius()))) {
            st.brushRadius = rad.get();
            BrushToolLogic.reconfigureBrush(st);
        }
        drawBrushMaskEditor(st, showAdv, openScreen);

        if (showAdv) {
            ImInt amt = new ImInt(Math.max(1, st.brushAmount));
            if (stepperSliderInt("bp_amt_v", tr("gui.brush.paint_depth"), amt, 1, 16)) {
                st.brushAmount = amt.get();
                BrushToolLogic.reconfigureBrush(st);
            }
            drawSymmetrySection(st);
        }
    }

    private void drawScatterOptions(
        EditorState st,
        boolean horizontal,
        boolean showAdv,
        Consumer<String> openScreen
    ) {
        if (horizontal) {
            ImInt rad = new ImInt(Math.max(1, st.brushRadius));
            if (iconDragInt("bsc_rad_h", GuiIconResources.icon16("ruler"), tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.brushRadius()), 48f)) {
                st.brushRadius = rad.get();
                BrushToolLogic.reconfigureBrush(st);
            }
            ImGui.sameLine(0, 4f);
            ImInt dens = new ImInt(Math.max(1, st.brushAmount));
            if (iconDragInt("bsc_d_h", GuiIconResources.icon16("particle_spray"), tr("gui.brush.scatter_density"), dens, 1, 100, 42f)) {
                st.brushAmount = dens.get();
                BrushToolLogic.reconfigureBrush(st);
            }
            return;
        }
        ImInt rad = new ImInt(Math.max(1, st.brushRadius));
        if (stepperSliderInt("bsc_rad_v", tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.brushRadius()))) {
            st.brushRadius = rad.get();
            BrushToolLogic.reconfigureBrush(st);
        }
        ImInt dens = new ImInt(Math.max(1, st.brushAmount));
        if (stepperSliderInt("bsc_d_v", tr("gui.brush.scatter_density"), dens, 1, 100)) {
            st.brushAmount = dens.get();
            BrushToolLogic.reconfigureBrush(st);
        }

        if (showAdv) {
            ImGui.separator();
            if (smallButton(tr("gui.brush.scatter_studio_btn") + "##open_sc_st")) {
                openScreen.accept(EditorScreenId.SCATTER_STUDIO.id);
            }
            drawBrushMaskEditor(st, openScreen);
            drawSymmetrySection(st);
        }
    }

    private void drawBiomeOptions(EditorState st, String active, boolean horizontal, boolean showAdv) {
        boolean isClent = "clentaminator".equals(active);

        if (horizontal) {
            if (!isClent) {
                String[] quickBiomes = {"plains", "forest", "cherry_grove", "desert", "taiga", "badlands"};
                String curShort = st.biomeToolId == null ? "plains" : st.biomeToolId.replace("minecraft:", "");
                int curIdx = 0;
                for (int i = 0; i < quickBiomes.length; i++) {
                    if (quickBiomes[i].equals(curShort)) { curIdx = i; break; }
                }
                if (smallButton(tr(quickBiomeKey(quickBiomes[curIdx])) + "##bio_cy_h")) {
                    st.biomeToolId = "minecraft:" + quickBiomes[(curIdx + 1) % quickBiomes.length];
                }
            } else {
                String[] cmodes = {"decorations", "terrain", "crops", "clear"};
                int curIdx = 0;
                for (int i = 0; i < cmodes.length; i++) {
                    if (cmodes[i].equals(st.clentMode)) { curIdx = i; break; }
                }
                if (smallButton(tr(clentModeKey(cmodes[curIdx])) + "##cm_cy_h")) {
                    st.clentMode = cmodes[(curIdx + 1) % cmodes.length];
                }
            }
            ImGui.sameLine(0, 4f);
            ImInt rad = new ImInt(Math.max(1, isClent ? st.clentRadius : st.biomeToolRadius));
            if (iconDragInt("bio_rad_h", GuiIconResources.icon16("ruler"), tr("gui.panel.clent.radius"), rad, 1, 32, 46f)) {
                if (isClent) st.clentRadius = rad.get();
                else st.biomeToolRadius = rad.get();
            }
            return;
        }

        if (!isClent) {
            String curBiome = st.biomeToolId == null ? "minecraft:plains" : st.biomeToolId;
            if (!biomeIdInput.get().equals(curBiome)) biomeIdInput.set(curBiome);
            ImGui.textDisabled(tr("gui.biome.select"));
            ImGui.setNextItemWidth(Math.max(100f, ImGui.getContentRegionAvail().x));
            if (ImGui.inputText("##bio_id", biomeIdInput)) {
                st.biomeToolId = biomeIdInput.get();
            }
            String[] quickBiomes = {"plains", "forest", "cherry_grove", "desert", "taiga", "badlands"};
            for (int i = 0; i < quickBiomes.length; i++) {
                if (i > 0 && i != 3) ImGui.sameLine(0, 3f);
                String b = quickBiomes[i];
                String bid = "minecraft:" + b;
                boolean act = bid.equals(st.biomeToolId);
                if (act) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                if (smallButton(tr(quickBiomeKey(b)) + "##qb_" + b)) st.biomeToolId = bid;
                if (act) ImGui.popStyleColor();
            }
        } else {
            String[] cmodes = {"decorations", "terrain", "crops", "clear"};
            for (int i = 0; i < cmodes.length; i++) {
                if (i > 0) ImGui.sameLine(0, 3f);
                String cm = cmodes[i];
                boolean act = cm.equals(st.clentMode);
                if (act) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                if (smallButton(tr(clentModeKey(cm)) + "##cm_" + cm)) st.clentMode = cm;
                if (act) ImGui.popStyleColor();
            }
        }

        ImInt rad = new ImInt(Math.max(1, isClent ? st.clentRadius : st.biomeToolRadius));
        if (stepperSliderInt("bio_rad_v", tr("gui.panel.clent.radius"), rad, 1, 32)) {
            if (isClent) st.clentRadius = rad.get();
            else st.biomeToolRadius = rad.get();
        }

        if (!showAdv) return;
        ImGui.separator();
        if (!isClent) {
            if (smallButton(tr("gui.biome.apply") + "##bio_apply")) {
                GenCommandHelper.sendBiomeSetCommand(st.biomeToolId);
            }
        } else {
            ImInt dens = new ImInt(Math.max(1, Math.min(100, st.clentDensity)));
            if (stepperSliderInt("cl_dens", tr("gui.panel.clent.density"), dens, 1, 100)) st.clentDensity = dens.get();
            if (toggleSwitchRow("##cl_tall", tr("gui.panel.clent.tall"), st.clentTall)) st.clentTall = !st.clentTall;
            if (toggleSwitchRow("##cl_grown", tr("gui.panel.clent.grown"), st.clentGrown)) st.clentGrown = !st.clentGrown;
        }
        drawSymmetrySection(st);
    }

    private void drawTextOptions(EditorState st, boolean horizontal, boolean showAdv) {
        if (!horizontal) {
            if (toggleSwitchRow("##txt_floor", tr("gui.panel.text.floor"), st.textToolFloor)) {
                st.textToolFloor = !st.textToolFloor;
            }
        } else {
            if (iconTile("##txt_fl_h", GuiIconResources.icon16("facing_dir"), 20f,
                tr(st.textToolFloor ? "gui.panel.text.floor" : "gui.panel.text.wall"), null, st.textToolFloor)) {
                st.textToolFloor = !st.textToolFloor;
            }
            ImGui.sameLine(0, 4f);
        }
        String cur = st.textToolText == null ? "" : st.textToolText;
        if (!textToolInput.get().equals(cur)) textToolInput.set(cur);
        ImGui.setNextItemWidth(horizontal ? 84f : Math.max(100f, ImGui.getContentRegionAvail().x));
        if (ImGui.inputText("##text_in", textToolInput)) {
            st.textToolText = textToolInput.get();
        }
        if (horizontal) {
            ImGui.sameLine(0, 4f);
            ImInt scl = new ImInt(Math.max(1, st.textToolScale));
            if (iconDragInt("txt_scl_h", GuiIconResources.icon16("ruler"), tr("gui.panel.text.scale"), scl, 1, 16, 42f)) {
                st.textToolScale = scl.get();
            }
            return;
        }
        ImInt scl = new ImInt(Math.max(1, st.textToolScale));
        if (stepperSliderInt("txt_scl_v", tr("gui.panel.text.scale"), scl, 1, 16)) {
            st.textToolScale = scl.get();
        }

        if (!showAdv) return;
        ImGui.separator();
        ImInt dp = new ImInt(Math.max(1, st.textToolDepth));
        if (stepperSliderInt("txt_dep", tr("gui.panel.text.depth"), dp, 1, 16)) {
            st.textToolDepth = dp.get();
        }
        String curFont = st.textToolFont == null ? "pixel" : st.textToolFont;
        if (!textFontInput.get().equals(curFont)) textFontInput.set(curFont);
        ImGui.textDisabled(tr("gui.text.font_label"));
        if (smallButton(tr("gui.panel.text.font_pixel") + "##tf_px")) st.textToolFont = "pixel";
        ImGui.sameLine(0, 3f);
        if (smallButton("SUIT##tf_su")) st.textToolFont = "suit";
        ImGui.setNextItemWidth(Math.max(100f, ImGui.getContentRegionAvail().x));
        if (ImGui.inputText("##tf_in", textFontInput)) st.textToolFont = textFontInput.get();
        drawSymmetrySection(st);
    }

    private void drawFeatureOptions(EditorState st, String active, boolean horizontal, boolean showAdv) {
        if (!requestedFeatureList && !RegistryIdStore.has("feature")) {
            requestedFeatureList = true;
            RegistryIdStore.request("feature");
        }
        boolean isPaint = "left_brush".equals(active) && "feature".equals(st.brushType);
        boolean isTree = "tree_plant".equals(active);
        String[] trees = {"oak", "birch", "spruce", "jungle", "acacia", "dark_oak", "cherry", "mangrove"};

        if (horizontal) {
            String curTree = st.treePlantType == null ? "oak" : st.treePlantType;
            int curIdx = 0;
            for (int i = 0; i < trees.length; i++) {
                if (trees[i].equals(curTree)) { curIdx = i; break; }
            }
            if (smallButton(tr(treeKindKey(trees[curIdx])) + "##ft_cy_h")) {
                String next = trees[(curIdx + 1) % trees.length];
                st.treePlantType = next;
                st.featureId = "minecraft:" + next;
                if (isPaint) BrushToolLogic.reconfigureBrush(st);
                else st.activateTreePlantTool(next);
            }
            ImGui.sameLine(0, 4f);
            if (iconTile("##ft_stamp_h", GuiIconResources.icon16("place"), 20f, tr("gui.feature.mode.place"), null, !isPaint)) {
                if (isPaint) st.activateTreePlantTool(st.treePlantType == null ? "oak" : st.treePlantType);
            }
            ImGui.sameLine(0, 3f);
            if (iconTile("##ft_paint_h", GuiIconResources.icon16("brush"), 20f, tr("gui.feature.mode.paint"), null, isPaint)) {
                st.brushType = "feature";
                BrushToolLogic.armBrushPaint(st);
            }
            ImGui.sameLine(0, 4f);
            ImGui.beginDisabled(!isPaint);
            ImInt rad = new ImInt(Math.max(1, st.brushRadius));
            if (iconDragInt("ft_rad_h", GuiIconResources.icon16("ruler"), tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.brushRadius()), 46f)) {
                st.brushRadius = rad.get();
                BrushToolLogic.reconfigureBrush(st);
            }
            ImGui.endDisabled();
            return;
        }

        // Basic 1: Kind selector
        ImGui.textDisabled(tr("gui.feature.kind_header"));
        for (int i = 0; i < trees.length; i++) {
            if (i % 4 != 0) ImGui.sameLine(0, 3f);
            String t = trees[i];
            boolean sel = (isTree && t.equals(st.treePlantType))
                || (!isTree && ("minecraft:" + t).equals(st.featureId));
            if (sel) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
            if (smallButton(tr(treeKindKey(t)) + "##tr_" + t)) {
                st.treePlantType = t;
                st.featureId = "minecraft:" + t;
                if (isPaint) BrushToolLogic.reconfigureBrush(st);
                else st.activateTreePlantTool(t);
            }
            if (sel) ImGui.popStyleColor();
        }

        // Basic 2: Mode (Stamp / Paint)
        if (iconTile("##ft_stamp", GuiIconResources.icon16("place"), 24f, tr("gui.feature.mode.place"), null, !isPaint)) {
            if (isPaint) st.activateTreePlantTool(st.treePlantType == null ? "oak" : st.treePlantType);
        }
        ImGui.sameLine(0, 3f);
        if (iconTile("##ft_paint", GuiIconResources.icon16("brush"), 24f, tr("gui.feature.mode.paint"), null, isPaint)) {
            st.brushType = "feature";
            BrushToolLogic.armBrushPaint(st);
        }

        // Basic 3: Radius (disabled when Stamp)
        ImGui.beginDisabled(!isPaint);
        ImInt rad = new ImInt(Math.max(1, st.brushRadius));
        if (stepperSliderInt("ft_rad_v", tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.brushRadius()))) {
            st.brushRadius = rad.get();
            BrushToolLogic.reconfigureBrush(st);
        }
        ImGui.endDisabled();

        if (!showAdv) return;
        ImGui.separator();
        List<String> serverFeatures = RegistryIdStore.get("feature");
        if (!serverFeatures.isEmpty()) {
            ImGui.setNextItemWidth(Math.max(100f, ImGui.getContentRegionAvail().x));
            ImGui.inputTextWithHint("##ft_flt", tr("gui.feature.search_hint"), featureFilterInput);
            String q = featureFilterInput.get().toLowerCase(Locale.ROOT);
            if (ImGui.beginChild("##ft_list", 0f, 84f, true)) {
                int shown = 0;
                for (String fid : serverFeatures) {
                    if (!q.isEmpty() && !fid.toLowerCase(Locale.ROOT).contains(q)) continue;
                    boolean sel = !isTree && fid.equals(st.featureId);
                    if (ImGui.selectable(txt(fid), sel)) {
                        st.featureId = fid;
                        if (isPaint) BrushToolLogic.reconfigureBrush(st);
                        else st.activateFeaturePlaceTool(fid);
                    }
                    if (++shown >= 40) break;
                }
            }
            ImGui.endChild();
        }
        if (!isPaint && smallButton(tr("gui.feature.reroll_seed") + "##ft_reroll")) {
            st.rerollTreeSalt();
        }
        ImInt dens = new ImInt(Math.max(1, st.brushAmount));
        if (stepperSliderInt("ft_dens", tr("gui.feature.density"), dens, 1, 64)) {
            st.brushAmount = dens.get();
            if (isPaint) BrushToolLogic.reconfigureBrush(st);
        }
        if (smallButton(tr("gui.feature.plant_aim") + "##ft_go")) {
            GenCommandHelper.sendGenTreeCommand(st.treePlantType == null ? "oak" : st.treePlantType, st.treePlantSalt);
        }
        drawSymmetrySection(st);
    }

    private void drawStructureOptions(EditorState st, String active, boolean horizontal, boolean showAdv) {
        if (!requestedStructureList && !RegistryIdStore.has("structure")) {
            requestedStructureList = true;
            RegistryIdStore.request("structure");
        }
        boolean isPaint = "left_brush".equals(active) && "structure".equals(st.brushType);
        List<String> structs = RegistryIdStore.get("structure");

        if (horizontal) {
            String curLabel = (st.structureId == null || st.structureId.isBlank()) ? "-" : st.structureId;
            if (smallButton(txt(curLabel) + "##st_cy_h")) {
                if (!structs.isEmpty()) {
                    int idx = structs.indexOf(st.structureId);
                    String next = structs.get((idx + 1) % structs.size());
                    st.structureId = next;
                    if (isPaint) BrushToolLogic.reconfigureBrush(st);
                    else st.activateStructurePlaceTool(next);
                } else {
                    RegistryIdStore.request("structure");
                }
            }
            ImGui.sameLine(0, 4f);
            if (iconTile("##st_stamp_h", GuiIconResources.icon16("place"), 20f, tr("gui.feature.mode.place"), null, !isPaint)) {
                st.activateStructurePlaceTool(st.structureId);
            }
            ImGui.sameLine(0, 3f);
            if (iconTile("##st_paint_h", GuiIconResources.icon16("brush"), 20f, tr("gui.feature.mode.paint"), null, isPaint)) {
                st.brushType = "structure";
                BrushToolLogic.armBrushPaint(st);
            }
            ImGui.sameLine(0, 4f);
            ImGui.beginDisabled(!isPaint);
            ImInt rad = new ImInt(Math.max(1, st.brushRadius));
            if (iconDragInt("st_rad_h", GuiIconResources.icon16("ruler"), tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.brushRadius()), 46f)) {
                st.brushRadius = rad.get();
                BrushToolLogic.reconfigureBrush(st);
            }
            ImGui.endDisabled();
            return;
        }

        // Basic 1: Structure selector
        if (smallButton(tr("gui.structure.label", st.structureId == null || st.structureId.isBlank() ? "-" : st.structureId) + "##st_cy_v")) {
            if (!structs.isEmpty()) {
                int idx = structs.indexOf(st.structureId);
                String next = structs.get((idx + 1) % structs.size());
                st.structureId = next;
                if (isPaint) BrushToolLogic.reconfigureBrush(st);
                else st.activateStructurePlaceTool(next);
            } else {
                RegistryIdStore.request("structure");
            }
        }

        // Basic 2: Mode (Stamp / Paint)
        if (iconTile("##st_stamp", GuiIconResources.icon16("place"), 24f, tr("gui.feature.mode.place"), null, !isPaint)) {
            st.activateStructurePlaceTool(st.structureId);
        }
        ImGui.sameLine(0, 3f);
        if (iconTile("##st_paint", GuiIconResources.icon16("brush"), 24f, tr("gui.feature.mode.paint"), null, isPaint)) {
            st.brushType = "structure";
            BrushToolLogic.armBrushPaint(st);
        }

        // Basic 3: Radius (disabled when Stamp)
        ImGui.beginDisabled(!isPaint);
        ImInt rad = new ImInt(Math.max(1, st.brushRadius));
        if (stepperSliderInt("st_rad_v", tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.brushRadius()))) {
            st.brushRadius = rad.get();
            BrushToolLogic.reconfigureBrush(st);
        }
        ImGui.endDisabled();

        if (!showAdv) return;
        ImGui.separator();
        if (!structs.isEmpty()) {
            ImGui.setNextItemWidth(Math.max(100f, ImGui.getContentRegionAvail().x));
            ImGui.inputTextWithHint("##st_flt", tr("gui.structure.search_hint"), structureFilterInput);
            String q = structureFilterInput.get().toLowerCase(Locale.ROOT);
            if (ImGui.beginChild("##st_list", 0f, 92f, true)) {
                int shown = 0;
                for (String sid : structs) {
                    if (!q.isEmpty() && !sid.toLowerCase(Locale.ROOT).contains(q)) continue;
                    if (ImGui.selectable(txt(sid), sid.equals(st.structureId))) {
                        st.structureId = sid;
                        if (isPaint) BrushToolLogic.reconfigureBrush(st);
                        else st.activateStructurePlaceTool(sid);
                    }
                    if (++shown >= 40) break;
                }
            }
            ImGui.endChild();
        } else if (smallButton(tr("gui.structure.load_list") + "##st_ref")) {
            RegistryIdStore.request("structure");
        }
        drawSymmetrySection(st);
    }

    private void drawMazeOptions(EditorState st, boolean horizontal, boolean showAdv) {
        MazeSettings ms = MazePreview.settings;
        String[] shapes = {"rect", "hex", "circ", "tri"};
        for (int i = 0; i < shapes.length; i++) {
            if (i > 0) ImGui.sameLine(0, 3f);
            boolean act = shapes[i].equals(ms.shape);
            if (act) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
            if (smallButton(shapes[i] + "##mz_sh_" + shapes[i])) {
                ms.shape = shapes[i];
            }
            if (act) ImGui.popStyleColor();
        }
        if (horizontal) {
            ImGui.sameLine(0, 4f);
            ImInt cols = new ImInt(ms.cols);
            if (editableIntBox("mz_c_h", cols, 2, 40, 36f)) ms.cols = cols.get();
            ImGui.sameLine(0, 2f);
            ImGui.textDisabled("x");
            ImGui.sameLine(0, 2f);
            ImInt rows = new ImInt(ms.rows);
            if (editableIntBox("mz_r_h", rows, 2, 40, 36f)) ms.rows = rows.get();
            ImGui.sameLine(0, 4f);
            ImInt lv = new ImInt(ms.levels);
            if (iconDragInt("mz_l_h", GuiIconResources.icon16("layers"), tr("gui.maze.levels_short"), lv, 1, 8, 36f)) ms.levels = lv.get();
            ImGui.sameLine(0, 4f);
            if (iconTile("##mz_go_h", GuiIconResources.icon16("play"), 20f, tr("gui.maze.generate"), "/bp gen maze", false)) {
                GenCommandHelper.sendGenMazeCommand(MazePreview.material(), ms.room, ms.wall, ms.options());
            }
            return;
        }

        // Basic 2: Width x Depth combined on one row
        ImGui.textDisabled(tr("gui.maze.size_wx_d"));
        float boxW = Math.max(40f, (ImGui.getContentRegionAvail().x - 20f) * 0.5f);
        ImInt cols = new ImInt(ms.cols);
        if (editableIntBox("mz_cols", cols, 2, 40, boxW)) ms.cols = cols.get();
        ImGui.sameLine(0, 4f);
        ImGui.textDisabled("x");
        ImGui.sameLine(0, 4f);
        ImInt rows = new ImInt(ms.rows);
        if (editableIntBox("mz_rows", rows, 2, 40, boxW)) ms.rows = rows.get();

        // Basic 3: Levels
        ImInt lv = new ImInt(ms.levels);
        if (stepperSliderInt("mz_lvl", tr("gui.maze.levels_short"), lv, 1, 8)) ms.levels = lv.get();

        ImGui.separator();
        if (iconButtonSized("##mz_go_v", GuiIconResources.icon16("play"), 14f, tr("gui.maze.generate"), "/bp gen maze", false)) {
            GenCommandHelper.sendGenMazeCommand(MazePreview.material(), ms.room, ms.wall, ms.options());
        }

        if (!showAdv) return;
        ImGui.separator();
        ImInt rm = new ImInt(ms.room);
        if (stepperSliderInt("mz_rm", tr("gui.panel.gen.maze_corridor"), rm, 1, 12)) ms.room = rm.get();
        ImInt wl = new ImInt(ms.wall);
        if (stepperSliderInt("mz_wl", tr("gui.maze.wall_thickness"), wl, 1, 6)) ms.wall = wl.get();
        ImInt wh = new ImInt(ms.height);
        if (stepperSliderInt("mz_wh", tr("gui.panel.gen.maze_height"), wh, 2, 16)) ms.height = wh.get();
        ImInt dr = new ImInt(ms.door);
        if (stepperSliderInt("mz_dr", tr("gui.panel.gen.maze_door"), dr, 1, 6)) ms.door = dr.get();
        ImInt br = new ImInt(ms.braid);
        if (stepperSliderInt("mz_br", tr("gui.panel.gen.maze_braid"), br, 0, 100)) ms.braid = br.get();
        ImInt up = new ImInt(ms.up);
        if (stepperSliderInt("mz_up", tr("gui.maze.up_mode"), up, 0, 8)) ms.up = up.get();
        if (smallButton(tr("gui.maze.new_seed", ms.seed == null ? "" : ms.seed) + "##mz_seed")) {
            ms.seed = String.valueOf(Math.abs(ThreadLocalRandom.current().nextInt(1_000_000)));
        }
        drawSymmetrySection(st);
    }

    private void drawGenericBrushFallback(
        EditorState st,
        boolean horizontal,
        boolean showAdv,
        Set<String> visibleControlIds,
        Consumer<String> openScreen
    ) {
        if (horizontal) {
            ImInt rad = new ImInt(Math.max(1, st.brushRadius));
            if (iconDragInt("brush_rad", GuiIconResources.icon16("ruler"), tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.brushRadius()), 48f)) {
                st.brushRadius = rad.get();
                BrushToolLogic.reconfigureBrush(st);
            }
            ImGui.sameLine(0, 4f);
            ImInt amt = new ImInt(Math.max(1, st.brushAmount));
            if (iconDragInt("brush_amt_h", GuiIconResources.icon16("equalize"), tr("gui.brush.amount_iter"), amt, 1, 256, 44f)) {
                st.brushAmount = amt.get();
                BrushToolLogic.reconfigureBrush(st);
            }
            return;
        }
        ImInt rad = new ImInt(Math.max(1, st.brushRadius));
        if (stepperSliderInt("brush_rad", tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.brushRadius()))) {
            st.brushRadius = rad.get();
            BrushToolLogic.reconfigureBrush(st);
        }
        ImInt amt = new ImInt(Math.max(1, st.brushAmount));
        if (stepperSliderInt("brush_amt", tr("gui.brush.amount_iter"), amt, 1, 256)) {
            st.brushAmount = amt.get();
            BrushToolLogic.reconfigureBrush(st);
        }
        if (showAdv) {
            drawBrushMaskEditor(st, openScreen);
            drawSymmetrySection(st);
        }
    }

    private void drawBrushMaskEditor(EditorState st, Consumer<String> openScreen) {
        drawBrushMaskEditor(st, true, openScreen);
    }

    private void drawBrushMaskEditor(EditorState st, boolean showAdv, Consumer<String> openScreen) {
        String curMask = st.brushMask == null ? "" : st.brushMask;
        var parsed = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.BasicMaskChipCodec.parse(curMask);
        ImGui.textDisabled(tr("gui.work.mask"));
        if (!showAdv) {
            if (parsed.simple()) {
                String modeKey = parsed.exclude() ? "gui.mask.chip.exclude" : "gui.mask.chip.include";
                if (smallButton(tr(modeKey) + "##bm_mode")) {
                    st.brushMask = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.BasicMaskChipCodec.toggleExclude(parsed);
                    BrushToolLogic.reconfigureBrush(st);
                }
                ImGui.sameLine(0, 4f);
                String addBlk = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.BasicMaskChipCodec.primaryBlockFromMaterial(CurrentMaterial.get());
                if (addBlk != null && smallButton(tr("gui.mask.chip.add_current") + "##bm_add")) {
                    st.brushMask = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.BasicMaskChipCodec.addBlock(parsed, addBlk);
                    BrushToolLogic.reconfigureBrush(st);
                }
                if (!parsed.blocks().isEmpty()) {
                    float availW = Math.max(80f, ImGui.getContentRegionAvail().x);
                    float lineW = 0f;
                    List<String> chips = parsed.blocks();
                    for (int i = 0; i < chips.size(); i++) {
                        String blk = chips.get(i);
                        float est = ImGui.calcTextSize(blk + " x").x + 12f;
                        if (i > 0 && lineW + est < availW) {
                            ImGui.sameLine(0, 3f);
                            lineW += est + 3f;
                        } else {
                            lineW = est;
                        }
                        if (smallButton(txt(blk + " x") + "##bmc_" + i)) {
                            st.brushMask = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.BasicMaskChipCodec.removeBlock(parsed, blk);
                            BrushToolLogic.reconfigureBrush(st);
                            break;
                        }
                    }
                    if (smallButton(tr("gui.button.clear") + "##bm_clr")) {
                        st.brushMask = "";
                        BrushToolLogic.reconfigureBrush(st);
                    }
                }
            } else {
                ImGui.textDisabled(txt(curMask));
                if (smallButton(tr("gui.mask.chip.edit_in_advanced") + "##bm_adv")) {
                    openScreen.accept(EditorScreenId.MASK_BUILDER.id);
                }
            }
            return;
        }
        if (!brushMaskInput.get().equals(curMask)) brushMaskInput.set(curMask);
        float availW = Math.max(90f, ImGui.getContentRegionAvail().x - 28f);
        ImGui.setNextItemWidth(availW);
        if (ImGui.inputTextWithHint("##bmask", tr("gui.work.mask_hint"), brushMaskInput)) {
            st.brushMask = brushMaskInput.get();
            BrushToolLogic.reconfigureBrush(st);
        }
        ImGui.sameLine(0, 3f);
        if (iconTile("##bmask_bld", GuiIconResources.icon16("filter"), 22f,
            tr("gui.panel.mask.btn_set"), "/bp util mask", false)) {
            openScreen.accept(EditorScreenId.MASK_BUILDER.id);
        }
    }

    private void drawSymmetrySection(EditorState st) {
        String prefix = (symmetryExpanded ? "[-] " : "[+] ") + tr("gui.symmetry.header")
            + (st.anyMirror() ? " (" + st.mirrorSummary() + ")" : "");
        if (smallButton(prefix + "##sym_hdr")) {
            symmetryExpanded = !symmetryExpanded;
        }
        if (!symmetryExpanded) return;
        if (toggleSwitchRow("##sym_x", "X", st.mirrorX)) {
            st.toggleMirrorX();
            GuiEditorPackets.symmetry(st.mirrorX, st.mirrorY, st.mirrorZ, st.symmetryRotation, BlockPos.ORIGIN);
        }
        if (toggleSwitchRow("##sym_y", "Y", st.mirrorY)) {
            st.toggleMirrorY();
            GuiEditorPackets.symmetry(st.mirrorX, st.mirrorY, st.mirrorZ, st.symmetryRotation, BlockPos.ORIGIN);
        }
        if (toggleSwitchRow("##sym_z", "Z", st.mirrorZ)) {
            st.toggleMirrorZ();
            GuiEditorPackets.symmetry(st.mirrorX, st.mirrorY, st.mirrorZ, st.symmetryRotation, BlockPos.ORIGIN);
        }
        int[] rots = {1, 2, 4};
        String[] rotLabels = {"X", "x2", "x4"};
        for (int i = 0; i < rots.length; i++) {
            if (i > 0) ImGui.sameLine(0, 3f);
            boolean active = st.symmetryRotation == rots[i];
            if (active) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
            if (smallButton(rotLabels[i] + "##rot_" + rots[i])) {
                st.symmetryRotation = rots[i];
                GuiEditorPackets.symmetry(st.mirrorX, st.mirrorY, st.mirrorZ, st.symmetryRotation, BlockPos.ORIGIN);
            }
            if (active) ImGui.popStyleColor();
        }
    }

    public void drawSelectionOperations(
        EditorState st,
        boolean horizontal,
        Consumer<EditorScreenId> openSection,
        Runnable drawActions
    ) {
        boolean hasSel = st != null && st.selectionPos1 != null && st.selectionPos2 != null;
        if (!horizontal) {
            sectionAccentHeader(tr("gui.work.selection"));
        }
        if (!hasSel) {
            if (iconTile("##need_sel", GuiIconResources.icon16("marquee"), 22f,
                tr("gui.work.select_first"), "/bp sel cuboid", false)) {
                QuickToolRegistry.toggle("quick.tool.select", st);
            }
            if (!horizontal) {
                ImGui.sameLine(0, 6f);
                ImGui.textDisabled(tr("gui.work.no_selection_short"));
            }
            return;
        }
        drawActions.run();
        if (!horizontal) {
            boolean showAdv = st.alwaysShowAllOptions || showSelectionAdvanced;
            String advBtn = tr(showSelectionAdvanced ? "gui.tools.advanced_hide" : "gui.tools.advanced_show");
            if (!st.alwaysShowAllOptions && smallButton(advBtn + "##sel_adv_btn")) {
                showSelectionAdvanced = !showSelectionAdvanced;
            }
            if (showAdv) {
                sectionAccentHeader(tr("gui.panel.rebuild.header"));
                ImInt speed = new ImInt(Math.max(1, Math.min(200, AnimatedRebuild.speed)));
                if (stepperSliderInt("reb_speed", tr("gui.panel.rebuild.speed"), speed, 1, 200)) {
                    AnimatedRebuild.speed = speed.get();
                }
                String[] orderIcons = {"arrow_up", "center", "noise"};
                String[] orderKeys = {
                    "gui.panel.rebuild.order.bottom_up",
                    "gui.panel.rebuild.order.center_out",
                    "gui.panel.rebuild.order.random"
                };
                for (int i = 0; i < orderKeys.length; i++) {
                    if (i > 0) ImGui.sameLine(0, 3f);
                    int idx = i;
                    if (iconTile("##reb_" + i, GuiIconResources.icon16(orderIcons[i]), 20f,
                        tr(orderKeys[i]), null, false)) {
                        var order = AnimatedRebuild.Order.values()[Math.min(idx, AnimatedRebuild.Order.values().length - 1)];
                        int n = AnimatedRebuild.start(st.selectionPos1, st.selectionPos2, order, AnimatedRebuild.speed);
                        EditorState.get().showToast(n < 0 ? tr("gui.panel.rebuild.too_big") : tr("gui.panel.rebuild.started", n), n < 0);
                    }
                }
                ImGui.sameLine(0, 3f);
                if (iconTile("##reb_stop", GuiIconResources.icon16("stop"), 20f,
                    tr("gui.panel.rebuild.stop"), null, false)) {
                    AnimatedRebuild.stop();
                }

                sectionAccentHeader(tr("gui.sel.entities_header"));
                if (smallButton(tr("gui.sel.entities_count") + "##sel_ent_cnt")) {
                    GuiEditorPackets.entityCount("all", 0, BlockPos.ORIGIN, true);
                }
                ImGui.sameLine(0, 4f);
                if (smallButton(tr("gui.sel.entities_remove") + "##sel_ent_rm")) {
                    GuiEditorPackets.entityRemove("all", 0, BlockPos.ORIGIN, true);
                }
                ImGui.sameLine(0, 4f);
                if (smallButton(tr("gui.sel.entities_remove_items") + "##sel_ent_rmi")) {
                    GuiEditorPackets.entityRemove("items", 0, BlockPos.ORIGIN, true);
                }
            }
        }
    }

    public void drawAction(BlockId id, float tile, EditorState st, Consumer<EditorScreenId> openSection,
                           Consumer<String> openScreen) {
        boolean needsSelection = id.parent == BlockId.SELECTION_ACTIONS || id == BlockId.COPY || id == BlockId.CUT;
        boolean unavailable = needsSelection && (st == null || st.selectionPos1 == null || st.selectionPos2 == null);
        if (unavailable) ImGui.beginDisabled();
        switch (id) {
            case FILL -> {
                if (iconTile("##sel_fill", GuiIconResources.icon16("fill"), tile,
                    tr("gui.panel.actions.fill"), "/bp edit set " + CurrentMaterial.get(), false)) {
                    GuiEditorPackets.op("set", CurrentMaterial.get());
                }
            }
            case REPLACE -> {
                if (iconTile("##sel_repl", GuiIconResources.icon16("replace"), tile,
                    tr("gui.panel.edit.btn_replace"), "/bp edit replace", false)) {
                    openSection.accept(EditorScreenId.OPERATIONS);
                }
            }
            case HOLLOW -> {
                if (iconTile("##sel_hol", GuiIconResources.icon16("hollow"), tile,
                    tr("gui.panel.edit.btn_hollow"), "/bp edit hollow", false)) {
                    EditCommandHelper.sendHollowCommand(1);
                }
            }
            case WALLS -> {
                if (iconTile("##sel_wall", GuiIconResources.icon16("wall"), tile,
                    tr("gui.panel.edit.btn_walls"), "/bp edit walls", false)) {
                    EditCommandHelper.sendWallsCommand(CurrentMaterial.get());
                }
            }
            case EXPAND -> {
                if (iconTile("##sel_exp", GuiIconResources.icon16("expand"), tile,
                    tr("gui.sel.expand"), "/bp sel expand 1", false)) {
                    SelectionCommandHelper.sendExpandCommand(1);
                }
            }
            case CLEAR_SELECTION -> {
                if (iconTile("##sel_clr", GuiIconResources.icon16("deselect"), tile,
                    tr("gui.panel.actions.clear"), "/bp sel clear", false)) {
                    SelectionCommandHelper.sendClearSelectionCommand();
                }
            }
            case COPY -> {
                if (iconTile("##ga_copy", GuiIconResources.icon16("copy"), tile,
                    tr("gui.panel.actions.copy"), "Ctrl+C", false)) {
                    GuiEditorPackets.op("copy");
                }
            }
            case CUT -> {
                if (iconTile("##ga_cut", GuiIconResources.icon16("cut"), tile,
                    tr("gui.panel.actions.cut"), "Ctrl+X", false)) {
                    GuiEditorPackets.op("cut");
                }
            }
            case PASTE -> {
                if (iconTile("##ga_paste", GuiIconResources.icon16("paste"), tile,
                    tr("gui.panel.actions.paste"), "Ctrl+V", false)) {
                    EditorState.get().armPastePlacement();
                }
            }
            case ROTATE -> {
                if (iconTile("##ga_rot", GuiIconResources.icon16("rotate"), tile,
                    tr("gui.panel.clip.rotate"), "R", false)) {
                    GuiEditorPackets.op("rotate", 90);
                }
            }
            case FLIP -> {
                if (iconTile("##ga_flip", GuiIconResources.icon16("flip"), tile,
                    tr("gui.panel.clip.flip"), "Ctrl+F", false)) {
                    GuiEditorPackets.op("flip");
                }
            }
            case GLOBAL_MASK -> {
                if (iconTile("##ga_mask", GuiIconResources.icon16("filter"), tile,
                    tr("gui.panel.mask.btn_set"), "/bp util gmask", false)) {
                    openScreen.accept(EditorScreenId.MASK_BUILDER.id);
                }
            }
            default -> throw new IllegalArgumentException(id.name());
        }
        if (unavailable) ImGui.endDisabled();
    }

    private static String selModeKey(String m) {
        return switch (m) {
            case "magic" -> "gui.sel.mode.magic";
            case "free" -> "gui.sel.mode.free";
            case "lasso" -> "gui.sel.mode.lasso";
            case "ruler" -> "gui.sel.mode.ruler";
            default -> "gui.sel.mode.box";
        };
    }

    private static String lineModeKey(String m) {
        return switch (m) {
            case "catenary" -> "gui.line.mode.catenary";
            case "gradient" -> "gui.line.mode.gradient";
            case "sweep" -> "gui.line.mode.sweep";
            case "path" -> "gui.line.mode.path";
            default -> "gui.line.mode.line";
        };
    }

    private static String brushModeKey(String b) {
        return switch (b == null ? "" : b) {
            case "smooth" -> "gui.panel.brush.mode.smooth";
            case "raise" -> "gui.panel.brush.mode.raise";
            case "lower" -> "gui.panel.brush.mode.lower";
            case "flatten" -> "gui.panel.brush.mode.flatten";
            case "erosion" -> "gui.panel.brush.mode.erosion";
            case "noise" -> "gui.panel.brush.mode.noise";
            case "heightmap" -> "gui.panel.brush.mode.heightmap";
            case "surface" -> "gui.panel.brush.mode.surface";
            case "snow" -> "gui.panel.brush.mode.snow";
            case "image" -> "gui.panel.brush.mode.image";
            case "paint" -> "gui.panel.brush.mode.paint";
            case "replace" -> "gui.panel.brush.mode.replace";
            case "draw" -> "gui.panel.brush.mode.draw";
            case "scatter" -> "gui.panel.brush.mode.scatter";
            case "splatter" -> "gui.panel.brush.mode.splatter";
            default -> "gui.tools.brush.sculpt";
        };
    }

    private static String quickBiomeKey(String b) {
        return switch (b) {
            case "forest" -> "gui.biome.forest";
            case "cherry_grove" -> "gui.biome.cherry_grove";
            case "desert" -> "gui.biome.desert";
            case "taiga" -> "gui.biome.taiga";
            case "badlands" -> "gui.biome.badlands";
            default -> "gui.biome.plains";
        };
    }

    private static String clentModeKey(String m) {
        return switch (m) {
            case "terrain" -> "gui.panel.clent.mode.terrain";
            case "crops" -> "gui.panel.clent.mode.crops";
            case "clear" -> "gui.panel.clent.mode.clear";
            default -> "gui.panel.clent.mode.decorations";
        };
    }

    private static String treeKindKey(String t) {
        return switch (t) {
            case "birch" -> "gui.feature.tree.birch";
            case "spruce" -> "gui.feature.tree.spruce";
            case "jungle" -> "gui.feature.tree.jungle";
            case "acacia" -> "gui.feature.tree.acacia";
            case "dark_oak" -> "gui.feature.tree.dark_oak";
            case "cherry" -> "gui.feature.tree.cherry";
            case "mangrove" -> "gui.feature.tree.mangrove";
            default -> "gui.feature.tree.oak";
        };
    }

    private static String canonicalToolKey(String active, EditorState st) {
        if (QuickToolRegistry.isSelectionTool(active)) return "select";
        if ("shape".equals(active)) return "shape";
        if ("line".equals(active) || "catenary".equals(active) || "gradient".equals(active)
            || "path".equals(active) || ("left_brush".equals(active) && "sweep".equals(st.brushType))) {
            return "line";
        }
        if ("biome_paint".equals(active) || "clentaminator".equals(active)) return "biome";
        if ("text_place".equals(active)) return "text";
        if ("tree_plant".equals(active) || "feature_place".equals(active)
            || ("left_brush".equals(active) && "feature".equals(st.brushType))) {
            return "feature";
        }
        if ("structure_place".equals(active)
            || ("left_brush".equals(active) && "structure".equals(st.brushType))) {
            return "structure";
        }
        if ("maze".equals(active)) return "maze";
        if ("left_brush".equals(active)) {
            String fam = BrushToolLogic.familyOf(st.brushType);
            if ("terrain".equals(fam)) return "brush.terrain";
            if ("paint".equals(fam)) return "brush.paint";
            if ("scatter".equals(fam)) return "brush.scatter";
            return "brush.sculpt";
        }
        return active;
    }

    private static String activeIcon(String active, EditorState st) {
        return switch (canonicalToolKey(active, st)) {
            case "select" -> switch (active) {
                case "magic_select" -> "magic";
                case "freehand_select" -> "freehand";
                case "lasso_select" -> "lasso";
                case "ruler" -> "ruler";
                default -> "marquee";
            };
            case "shape" -> {
                String raw = st.shapePreviewType == null || st.shapePreviewType.isBlank() ? "sphere" : st.shapePreviewType;
                String base = (raw.startsWith("h") && raw.length() > 1) ? raw.substring(1) : raw;
                yield switch (base) {
                    case "cuboid" -> "cube";
                    case "sphere", "dome", "cylinder", "torus" -> base;
                    default -> "shapes";
                };
            }
            case "line" -> {
                String m = ("left_brush".equals(active) && "sweep".equals(st.brushType)) ? "sweep" : active;
                yield switch (m) {
                    case "catenary", "gradient", "sweep", "path" -> m;
                    default -> "line";
                };
            }
            case "brush.sculpt", "brush.terrain", "brush.paint", "brush.scatter" ->
                switch (st.brushType == null ? "" : st.brushType) {
                    case "smooth" -> "wave_smooth";
                    case "raise", "lower", "flatten", "erosion", "heightmap", "surface", "image", "scatter", "splatter" -> st.brushType;
                    case "noise" -> "terrain_noise";
                    case "snow" -> "snowflake";
                    case "paint" -> "roller";
                    case "replace" -> "roller_swap";
                    case "draw" -> "pencil";
                    default -> switch (canonicalToolKey(active, st)) {
                        case "brush.terrain" -> "mountain";
                        case "brush.paint" -> "strokes";
                        case "brush.scatter" -> "particle_spray";
                        default -> "sculpt";
                    };
                };
            case "biome" -> "clentaminator".equals(active) ? "flower" : "biome";
            case "text" -> "text";
            case "feature" -> "tree";
            case "structure" -> "house";
            case "maze" -> "maze";
            default -> "tools";
        };
    }

    private static String activeDisplayName(String active, EditorState st) {
        return switch (canonicalToolKey(active, st)) {
            case "select" -> tr(selModeKey(switch (active) {
                case "magic_select" -> "magic";
                case "freehand_select" -> "free";
                case "lasso_select" -> "lasso";
                case "ruler" -> "ruler";
                default -> "box";
            }));
            case "shape" -> {
                String raw = st.shapePreviewType == null || st.shapePreviewType.isBlank() ? "sphere" : st.shapePreviewType;
                String base = (raw.startsWith("h") && raw.length() > 1) ? raw.substring(1) : raw;
                yield switch (base) {
                    case "sphere", "dome", "cylinder", "cuboid", "torus" -> tr("gui.panel.shape." + base);
                    default -> tr("gui.banner.shape", st.shapePreviewType);
                };
            }
            case "line" -> tr(lineModeKey(("left_brush".equals(active) && "sweep".equals(st.brushType)) ? "sweep" : active));
            case "brush.sculpt", "brush.terrain", "brush.paint", "brush.scatter" -> {
                String b = st.brushType == null ? "" : st.brushType;
                yield switch (b) {
                    case "smooth", "raise", "lower", "flatten", "erosion",
                        "noise", "heightmap", "surface", "snow", "image",
                        "paint", "replace", "draw", "scatter", "splatter" -> tr(brushModeKey(b));
                    default -> tr("gui.banner.sculpt", b);
                };
            }
            case "biome" -> tr("clentaminator".equals(active) ? "gui.tools.clent" : "gui.tools.biome");
            case "text" -> tr("gui.panel.display.text");
            case "feature" -> tr("gui.panel.tools.tree");
            case "structure" -> tr("gui.panel.brush.mode.structure");
            case "maze" -> tr("gui.panel.tools.maze");
            default -> active;
        };
    }
}
