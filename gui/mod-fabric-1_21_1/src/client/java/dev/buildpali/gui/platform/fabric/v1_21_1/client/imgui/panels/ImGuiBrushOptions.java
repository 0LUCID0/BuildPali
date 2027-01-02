package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.BasicMaskChipCodec;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerLimits;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.BrushToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.ToolIcons;
import imgui.ImGui;
import imgui.type.ImInt;
import imgui.type.ImString;

import java.util.List;
import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.actionTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiNumberInputs.iconDragInt;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiNumberInputs.stepperSliderInt;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.toggleSwitchRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Renders brush tool options (sculpt, terrain, paint, scatter, fallback) and the inline brush mask editor.
 */
final class ImGuiBrushOptions {

    private final ImString brushMaskInput = new ImString("", 128);
    private final ImString deformExprInput = new ImString("", 128);
    private final ImString scriptExprInput = new ImString("", 128);

    void drawSculpt(
        EditorState st,
        boolean horizontal,
        boolean showAdv,
        Consumer<String> openScreen,
        Runnable drawSymmetry
    ) {
        if (horizontal) {
            ImInt rad = new ImInt(Math.max(1, st.brushRadius));
            if (iconDragInt("bs_rad_h", GuiIconResources.icon16(ToolIcons.RADIUS), tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.brushRadius()), 48f)) {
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
        drawBrushMaskEditor(st, true, openScreen);
        if ("deform".equals(st.brushType)) {
            String curExpr = st.deformExpression == null ? "" : st.deformExpression;
            if (!deformExprInput.get().equals(curExpr)) deformExprInput.set(curExpr);
            ImGuiWidgets.note(tr("gui.deform.title"));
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
            String fluid = ImGuiWidgets.choice("fl", new String[]{"water", "lava", "drain"}, st.fluidKind, v -> tr("gui.brush.fluid." + v));
            if (fluid != null) {
                st.fluidKind = fluid;
                BrushToolLogic.reconfigureBrush(st);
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
        drawSymmetry.run();
    }

    void drawTerrain(
        EditorState st,
        boolean horizontal,
        boolean showAdv,
        ImGuiSelectionToolOptions selectionOptions,
        Consumer<String> openScreen,
        Runnable drawSymmetry
    ) {
        if (horizontal) {
            ImInt rad = new ImInt(Math.max(1, st.brushRadius));
            if (iconDragInt("bt_rad_h", GuiIconResources.icon16(ToolIcons.RADIUS), tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.brushRadius()), 48f)) {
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

        if ("image".equals(st.brushType)) selectionOptions.drawImageOptions(st); // always open: without a picture the brush paints nothing
        if (!showAdv) return;
        ImGui.separator();
        if ("heightmap".equals(st.brushType)) {
            selectionOptions.drawPictureFile(st);
            String mode = ImGuiWidgets.choice("hm_m", new String[]{"raise", "erase", "flatten"}, st.heightmapMode, v -> tr("gui.brush.heightmap.mode." + v));
            if (mode != null) {
                st.heightmapMode = mode;
                BrushToolLogic.reconfigureBrush(st);
            }
            if (toggleSwitchRow("##hm_rot", tr("gui.brush.heightmap.rot"), st.heightmapRotate)) {
                st.heightmapRotate = !st.heightmapRotate;
                BrushToolLogic.reconfigureBrush(st);
            }
        }
        drawBrushMaskEditor(st, true, openScreen);
        drawSymmetry.run();
    }

    void drawPaint(
        EditorState st,
        boolean horizontal,
        boolean showAdv,
        Consumer<String> openScreen,
        Runnable drawSymmetry
    ) {
        if (horizontal) {
            ImInt rad = new ImInt(Math.max(1, st.brushRadius));
            if (iconDragInt("bp_rad_h", GuiIconResources.icon16(ToolIcons.RADIUS), tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.brushRadius()), 48f)) {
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
                tr("gui.panel.mask.btn_set"), "/bp mask set", false)) {
                openScreen.accept("mask_builder.brush");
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
            drawSymmetry.run();
        }
    }

    void drawScatter(
        EditorState st,
        boolean horizontal,
        boolean showAdv,
        Consumer<String> openScreen,
        Runnable drawSymmetry
    ) {
        if (horizontal) {
            ImInt rad = new ImInt(Math.max(1, st.brushRadius));
            if (iconDragInt("bsc_rad_h", GuiIconResources.icon16(ToolIcons.RADIUS), tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.brushRadius()), 48f)) {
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
        String cells = ImGuiWidgets.choice("bsc_c", new String[]{"ground", "all"}, st.scatterAllCells ? "all" : "ground", v -> tr("gui.brush.scatter_cells." + v));
        if (cells != null) {
            st.scatterAllCells = "all".equals(cells);
            BrushToolLogic.reconfigureBrush(st);
        }
        ImInt edge = new ImInt(Math.min(st.scatterEdge, Math.max(1, st.brushRadius)));
        if (stepperSliderInt("bsc_e_v", tr("gui.brush.scatter_edge"), edge, 0, Math.max(1, st.brushRadius))) {
            st.scatterEdge = edge.get();
            BrushToolLogic.reconfigureBrush(st);
        }

        if (showAdv) {
            ImGui.separator();
            if (smallButton(tr("gui.brush.scatter_studio_btn") + "##open_sc_st")) {
                openScreen.accept(EditorScreenId.SCATTER_STUDIO.id);
            }
            drawBrushMaskEditor(st, true, openScreen);
            drawSymmetry.run();
        }
    }

    void drawGenericFallback(
        EditorState st,
        boolean horizontal,
        boolean showAdv,
        Consumer<String> openScreen,
        Runnable drawSymmetry
    ) {
        if (horizontal) {
            ImInt rad = new ImInt(Math.max(1, st.brushRadius));
            if (iconDragInt("brush_rad", GuiIconResources.icon16(ToolIcons.RADIUS), tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.brushRadius()), 48f)) {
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
            drawBrushMaskEditor(st, true, openScreen);
            drawSymmetry.run();
        }
    }

    private void drawBrushMaskEditor(EditorState st, boolean showAdv, Consumer<String> openScreen) {
        String curMask = st.brushMask == null ? "" : st.brushMask;
        var parsed = BasicMaskChipCodec.parse(curMask);
        ImGuiWidgets.note(tr("gui.work.mask"));
        if (!showAdv) {
            if (parsed.simple()) {
                String modeKey = parsed.exclude() ? "gui.mask.chip.exclude" : "gui.mask.chip.include";
                if (smallButton(tr(modeKey) + "##bm_mode")) {
                    st.brushMask = BasicMaskChipCodec.toggleExclude(parsed);
                    BrushToolLogic.reconfigureBrush(st);
                }
                ImGui.sameLine(0, 4f);
                String addBlk = BasicMaskChipCodec.primaryBlockFromMaterial(CurrentMaterial.get());
                if (addBlk != null && smallButton(tr("gui.mask.chip.add_current") + "##bm_add")) {
                    st.brushMask = BasicMaskChipCodec.addBlock(parsed, addBlk);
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
                            ImGui.sameLine(0, 4f);
                            lineW += est + 3f;
                        } else {
                            lineW = est;
                        }
                        if (smallButton(txt(blk + " x") + "##bmc_" + i)) {
                            st.brushMask = BasicMaskChipCodec.removeBlock(parsed, blk);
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
                ImGuiWidgets.note(txt(curMask));
                if (smallButton(tr("gui.mask.chip.edit_in_advanced") + "##bm_adv")) {
                    openScreen.accept("mask_builder.brush");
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
        ImGui.sameLine(0, 4f);
        if (actionTile("##bmask_bld", GuiIconResources.icon16("filter"),
            tr("gui.panel.mask.btn_set"), "/bp mask set", false)) {
            openScreen.accept("mask_builder.brush");
        }
    }
}
