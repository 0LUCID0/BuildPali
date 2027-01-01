package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.QuickToolRegistry;
import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.type.ImInt;
import imgui.type.ImString;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiNumberInputs.editableIntBox;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconButtonSized;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.toggleSwitchRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;

/**
 * Renders the Scatter Studio and Multi-Gradient Builder material studio windows.
 */
final class ImGuiMaterialStudios {

    private List<String> scatterBlocks = new ArrayList<>();
    private List<Integer> scatterWeights = new ArrayList<>();
    /** The material the scatter rows show. */
    private String scatterShown;
    private ImString scatterSurfaceInput = new ImString("", 64);

    private void ensureScatterFields() {
        if (scatterBlocks == null) scatterBlocks = new ArrayList<>();
        if (scatterWeights == null) scatterWeights = new ArrayList<>();
        if (scatterSurfaceInput == null) scatterSurfaceInput = new ImString("", 64);
    }

    String scatterRowsSummary() {
        ensureScatterFields();
        return scatterBlocks + " " + scatterWeights;
    }

    void drawScatterStudio(EditorState st) {
        ensureScatterFields();
        // the rows are the current material's blocks: the palette, the brush and this window change the same one
        String material = CurrentMaterial.get();
        if (!material.equals(scatterShown)) {
            scatterShown = material;
            BlockPatternModel m = new BlockPatternModel();
            m.loadFromPatternString(material);
            if (m.isWeightedType() && m.getRawSpecialPattern() == null) {
                scatterBlocks = new ArrayList<>();
                scatterWeights = new ArrayList<>();
                for (BlockPatternModel.PatternEntry e : m.getEntries()) {
                    scatterBlocks.add(e.getBlockId());
                    scatterWeights.add((int) Math.max(1, Math.min(100, Math.round(e.getWeight()))));
                }
            }
        }
        boolean changed = false;
        if (iconButtonSized("##sc_add_mat", GuiIconResources.icon16("plus"), 14f, tr("gui.scatter.add_material"), null, false)) {
            scatterBlocks.add("stone");
            scatterWeights.add(1);
            changed = true;
        }
        ImGui.sameLine(0, 8f);
        BlockField.draw("sc_surf", tr("gui.scatter.surface_hint"), scatterSurfaceInput, 150f, "|");

        for (int i = 0; i < scatterBlocks.size(); i++) {
            ImString bIn = new ImString(scatterBlocks.get(i), 128);
            if (BlockField.draw("scb_" + i, "", bIn, 142f, null)) scatterBlocks.set(i, bIn.get().trim());
            changed |= BlockField.finished();
            ImGui.sameLine(0, 4f);
            ImInt w = new ImInt(scatterWeights.get(i));
            if (editableIntBox("scw_" + i, w, 1, 100, 56f)) {
                scatterWeights.set(i, w.get());
                changed = true;
            }
            if (scatterBlocks.size() < 2) continue;
            ImGui.sameLine(0, 4f);
            if (smallButton("x##scd_" + i)) {
                scatterBlocks.remove(i);
                scatterWeights.remove(i);
                changed = true;
                break;
            }
        }
        if (changed) {
            List<Integer> shares = Set.copyOf(scatterWeights).size() == 1 ? null : scatterWeights;
            String pattern = EditCommandHelper.weightedPattern(scatterBlocks, shares);
            if (!pattern.isEmpty()) {
                CurrentMaterial.set(pattern);
                scatterShown = CurrentMaterial.get();
            }
        }

        ImGui.separator();
        if (!scatterBlocks.isEmpty()) {
            if (ImGuiWidgets.primaryButton(tr("gui.scatter_modal.btn_scatter") + "##sc_apply", "/bp edit overlay")) {
                EditCommandHelper.sendScatterCommand(scatterBlocks, scatterWeights, scatterSurfaceInput.get());
            }
            if (st != null) {
                ImGui.sameLine(0, 8f);
                if (ImGuiWidgets.secondaryButton(tr("gui.scatter.arm_brush") + "##sc_brush")) {
                    QuickToolRegistry.armBrush(st, "scatter");
                }
            }
        }
    }

    void drawMultiGradient(EditorState st) {
        if (st == null) return;
        String[] axes = {"y", "-y", "x", "z", "radial"};
        for (int i = 0; i < axes.length; i++) {
            if (i > 0) ImGui.sameLine(0, 4f);
            boolean act = axes[i].equals(st.gradientAxis);
            if (act) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
            if (smallButton(axes[i] + "##mg_ax_" + axes[i])) st.gradientAxis = axes[i];
            if (act) ImGui.popStyleColor();
        }
        ImGui.sameLine(0, 8f);
        if (toggleSwitchRow("##mg_dit", tr("gui.panel.gradient_tool.dither"), st.gradientMultiDither)) {
            st.gradientMultiDither = !st.gradientMultiDither;
        }
        if (toggleSwitchRow("##mg_fil", tr("gui.panel.gradient_tool.fill"), st.gradientFill)) {
            st.gradientFill = !st.gradientFill;
        }

        ImGui.separator();
        List<String> stops = new ArrayList<>();
        for (int i = 0; i < st.gradientMultiStops.length; i++) {
            String blk = st.gradientMultiStops[i] == null ? "" : st.gradientMultiStops[i].trim();
            ImString sIn = new ImString(blk, 128);
            if (BlockField.draw("mgs_" + i, "", sIn, 162f, null)) st.gradientMultiStops[i] = sIn.get().trim();
            ImGui.sameLine(0, 4f);
            if (smallButton(tr("gui.gradient.set_current") + "##mgc_" + i)) {
                st.gradientMultiStops[i] = CurrentMaterial.get();
            }
            if (!blk.isEmpty()) stops.add(blk);
        }

        ImGui.separator();
        if (ImGuiWidgets.primaryButton(tr("gui.panel.gradient.apply_btn") + "##mg_apply", "/bp edit replace")) {
            EditCommandHelper.sendGradientCommand(st.gradientAxis, stops, st.gradientMultiDither, st.gradientFill);
        }
        ImGui.sameLine(0, 8f);
        if (ImGuiWidgets.secondaryButton(tr("gui.gradient.set_as_material") + "##mg_pat")) {
            String pat = EditCommandHelper.gradientPattern(st.gradientAxis, stops, st.gradientMultiDither);
            CurrentMaterial.set(pat);
            st.showToast(tr("gui.gradient.pattern_toast", pat), false);
        }
    }
}
