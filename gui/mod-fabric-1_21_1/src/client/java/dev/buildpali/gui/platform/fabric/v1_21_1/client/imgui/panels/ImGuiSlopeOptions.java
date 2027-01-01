package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.SlopeToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.ToolIcons;
import imgui.type.ImFloat;
import imgui.type.ImInt;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiNumberInputs.iconDragInt;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiNumberInputs.stepperSliderFloat;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiNumberInputs.stepperSliderInt;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.toggleSwitchRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;

/** The slope tool's options: how wide, how its sides run out, and whether it fills, cuts, smooths and covers. */
final class ImGuiSlopeOptions {

    private ImGuiSlopeOptions() {}

    /** The one number shown in a narrow bar. */
    static void drawWidth(EditorState st, boolean horizontal) {
        ImInt width = new ImInt(st.slopeWidth);
        boolean changed = horizontal
            ? iconDragInt("slope_w_h", GuiIconResources.icon16(ToolIcons.RADIUS), tr("gui.slope.width"), width, 1, SlopeToolLogic.MAX_WIDTH, 46f)
            : stepperSliderInt("slope_w_v", tr("gui.slope.width"), width, 1, SlopeToolLogic.MAX_WIDTH);
        if (changed) st.slopeWidth = Math.clamp(width.get(), 1, SlopeToolLogic.MAX_WIDTH);
    }

    static void draw(EditorState st) {
        drawWidth(st, false);
        ImFloat sides = new ImFloat((float) st.slopeSides);
        if (stepperSliderFloat("slope_sides", tr("gui.slope.sides"), sides, 0f, SlopeToolLogic.MAX_SIDES, "%.1f")) {
            st.slopeSides = Math.round(Math.clamp(sides.get(), 0f, SlopeToolLogic.MAX_SIDES) * 10) / 10.0;
        }
        // one of the two always stays on: with both off there is nothing to do
        if (toggleSwitchRow("##slope_fill", tr("gui.slope.fill"), st.slopeFill)) {
            st.slopeFill = !st.slopeFill;
            if (!st.slopeFill) st.slopeCut = true;
        }
        if (toggleSwitchRow("##slope_cut", tr("gui.slope.cut"), st.slopeCut)) {
            st.slopeCut = !st.slopeCut;
            if (!st.slopeCut) st.slopeFill = true;
        }
        if (toggleSwitchRow("##slope_smooth", tr("gui.slope.smooth"), st.slopeSmooth)) st.slopeSmooth = !st.slopeSmooth;
        if (toggleSwitchRow("##slope_mat", tr("gui.slope.material"), st.slopeMaterial)) st.slopeMaterial = !st.slopeMaterial;
    }
}
