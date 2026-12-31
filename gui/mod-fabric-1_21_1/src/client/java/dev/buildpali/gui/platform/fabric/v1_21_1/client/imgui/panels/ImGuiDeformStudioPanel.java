package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.BrushToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.QuickToolRegistry;
import imgui.ImGui;
import imgui.type.ImString;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconButtonSized;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;

/**
 * Renders the deform studio window with per-axis or raw expression fields, brush arming, and saved formula slots.
 */
final class ImGuiDeformStudioPanel {

    private static final Pattern DEFORM_PART = Pattern.compile("([xyz])\\s*([-+*/]?)=\\s*(.+)");

    private final ImString deformXInput = new ImString("x", 96);
    private final ImString deformYInput = new ImString("y", 96);
    private final ImString deformZInput = new ImString("z", 96);
    private final ImString deformSaveName = new ImString("", 48);
    /** The formula the boxes show; the brush's options change the same one. */
    private String deformShown;
    /** The formula has a part the x, y and z boxes cannot show: one box with its text. */
    private boolean deformRaw;

    /** The current value of the deform Y / raw formula field. */
    String deformY() {
        return deformYInput.get();
    }

    void draw(EditorState st) {
        ImGuiWidgets.note(tr("gui.deform.vars_hint"));
        EditorState shared = EditorState.get();
        showDeform(shared.deformExpression);
        boolean typed;
        if (deformRaw) {
            ImGui.setNextItemWidth(-1f);
            typed = ImGui.inputText("##df_raw", deformYInput);
        } else {
            typed = deformField("x", deformXInput) | deformField("y", deformYInput) | deformField("z", deformZInput);
        }
        if (typed) setDeform(shared, deformRaw ? deformYInput.get() : buildDeformExpr());

        String combined = shared.deformExpression;
        if (ImGuiWidgets.primaryButton(tr("gui.deform.apply") + "##df_apply_sel", "/bp edit deform")) {
            if (!combined.isBlank()) {
                EditCommandHelper.sendDeformCommand(combined);
            }
        }
        if (st != null) {
            ImGui.sameLine(0, 8f);
            if (ImGuiWidgets.secondaryButton(tr("gui.deform.arm_brush") + "##df_arm_brush")) {
                QuickToolRegistry.armBrush(st, "deform");
            }
        }

        ImGui.separator();
        ImGuiWidgets.note(tr("gui.slots.user_saved"));
        ImGui.setNextItemWidth(140f);
        ImGui.inputTextWithHint("##df_sname", tr("gui.slots.save_name_hint"), deformSaveName);
        ImGui.sameLine(0, 4f);
        if (iconButtonSized("##df_save", GuiIconResources.icon16("plus"), 14f, tr("gui.deform.presets.save.tooltip"), null, false)) {
            String n = deformSaveName.get().trim();
            shared.deformSlots.put(ImGuiOverlayPanels.slotName(n, "gui.deform.default_slot_name", shared.deformSlots.keySet()), combined);
            EditorConfigPersistenceManager.saveSettings();
            deformSaveName.set("");
        }
        if (shared.deformSlots.isEmpty()) ImGuiWidgets.note(tr("gui.deform.empty_slots"));
        String picked = ImGuiOverlayPanels.drawSlots("dfs", shared.deformSlots);
        if (picked != null) setDeform(shared, shared.deformSlots.get(picked));
    }

    private void setDeform(EditorState st, String expr) {
        st.deformExpression = expr;
        if (deformRaw || !expr.equals(buildDeformExpr())) showDeform(expr);
        deformShown = expr;
        if ("left_brush".equals(st.activeTool) && "deform".equals(st.brushType)) BrushToolLogic.reconfigureBrush(st);
    }

    /** One axis: its name, and a box that starts where the boxes of the other axes do. */
    private static boolean deformField(String axis, ImString value) {
        float boxX = ImGui.getCursorPosX() + ImGui.calcTextSize("x =").x + 8f;
        ImGui.alignTextToFramePadding();
        ImGui.textUnformatted(axis + " =");
        ImGui.sameLine();
        ImGui.setCursorPosX(boxX);
        ImGui.setNextItemWidth(-1f);
        return ImGui.inputText("##df_" + axis, value);
    }

    private String buildDeformExpr() {
        List<String> parts = new ArrayList<>();
        String x = deformXInput.get().trim();
        String y = deformYInput.get().trim();
        String z = deformZInput.get().trim();
        if (!x.isEmpty() && !"x".equals(x)) parts.add("x=" + x);
        if (!y.isEmpty() && !"y".equals(y)) parts.add("y=" + y);
        if (!z.isEmpty() && !"z".equals(z)) parts.add("z=" + z);
        if (parts.isEmpty()) return "y=y";
        return String.join(";", parts);
    }

    /** Puts the formula in the boxes when it is not the one they show: {@code y-=0.2} is y's box with {@code y-0.2}. */
    private void showDeform(String expr) {
        if (expr == null || expr.equals(deformShown)) return;
        deformShown = expr;
        Map<String, String> axes = new HashMap<>();
        deformRaw = false;
        for (String part : expr.split(";")) {
            Matcher m = DEFORM_PART.matcher(part.trim());
            if (!m.matches() || axes.containsKey(m.group(1)) || m.group(3).startsWith("=")) {
                deformRaw = true;
                break;
            }
            String value = m.group(3).trim();
            if (!m.group(2).isEmpty()) value = m.group(1) + m.group(2) + (value.matches("[\\w.]+") ? value : "(" + value + ")");
            axes.put(m.group(1), value);
        }
        deformXInput.set(axes.getOrDefault("x", "x"));
        deformYInput.set(deformRaw ? expr : axes.getOrDefault("y", "y"));
        deformZInput.set(axes.getOrDefault("z", "z"));
    }
}
