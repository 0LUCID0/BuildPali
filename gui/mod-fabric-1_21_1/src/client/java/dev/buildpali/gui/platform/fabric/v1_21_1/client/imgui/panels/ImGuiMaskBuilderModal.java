package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.MaskRecipe;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.RegistryIdStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.BrushToolLogic;
import imgui.ImGui;
import imgui.type.ImBoolean;
import imgui.type.ImInt;
import imgui.type.ImString;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiNumberInputs.editableIntBox;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Renders the visual mask builder modal for composing grouped brush or global mask recipes.
 */
final class ImGuiMaskBuilderModal {

    private MaskRecipe maskRecipe = new MaskRecipe();
    private boolean maskForBrush;
    private List<String> maskHeard = List.of();

    void open(boolean forBrush) {
        maskForBrush = forBrush;
        if (forBrush) {
            maskRecipe = MaskRecipe.parse(EditorState.get().brushMask);
        } else {
            maskHeard = RegistryIdStore.get("global_mask");
            maskRecipe = MaskRecipe.parse(maskHeard.isEmpty() ? "" : maskHeard.get(0));
            RegistryIdStore.request("global_mask");
        }
    }

    String text() {
        return maskRecipe.text();
    }

    void apply() {
        if (maskForBrush) {
            EditorState st = EditorState.get();
            st.brushMask = maskRecipe.text();
            BrushToolLogic.reconfigureBrush(st);
        } else {
            EditCommandHelper.sendGlobalMaskCommand(maskRecipe.text());
        }
    }

    void draw(Runnable closeModal, Runnable applyAction) {
        List<String> now = RegistryIdStore.get("global_mask");
        if (!maskForBrush && !now.equals(maskHeard)) {
            maskHeard = now;
            maskRecipe = MaskRecipe.parse(now.isEmpty() ? "" : now.get(0));
        }
        List<List<MaskRecipe.Cond>> groups = maskRecipe.groups;
        if (groups.isEmpty()) ImGuiWidgets.note(tr("gui.mask_builder.empty_group"));
        for (int gi = 0; gi < groups.size(); gi++) {
            List<MaskRecipe.Cond> g = groups.get(gi);
            if (gi > 0) ImGui.separator();
            if (groups.size() > 1) ImGuiWidgets.note(tr("gui.mask_builder.group", gi + 1));
            for (int i = 0; i < g.size(); i++) {
                if (!drawMaskCondition(g, i, gi + "_" + i)) {
                    g.remove(i);
                    if (g.isEmpty()) groups.remove(gi);
                    break;
                }
            }
            if (gi < groups.size() && groups.get(gi) == g
                    && smallButton("+ " + tr("gui.mask_builder.add_condition") + "##mb_add_" + gi)) {
                g.add(new MaskRecipe.Cond(MaskRecipe.Kind.BLOCK));
            }
        }
        ImGui.separator();
        if (smallButton("+ " + tr(groups.isEmpty() ? "gui.mask_builder.add_condition" : "gui.mask_builder.add_group") + "##mb_add_group")) {
            groups.add(new ArrayList<>(List.of(new MaskRecipe.Cond(MaskRecipe.Kind.BLOCK))));
        }
        String preview = maskRecipe.text();
        ImGuiWidgets.paragraph(txt((preview.isEmpty() ? tr("gui.mask_builder.everything") : preview)));
        String apply = tr(maskForBrush ? "gui.mask_builder.apply_brush" : "gui.mask_builder.apply_global");
        ImGuiWidgets.endButtons(apply);
        if (ImGuiWidgets.primaryButton(apply + "##mb_apply")) {
            applyAction.run();
            closeModal.run();
        }
    }

    /** One condition's row; false when its x was pressed. */
    private static boolean drawMaskCondition(List<MaskRecipe.Cond> g, int i, String id) {
        MaskRecipe.Cond c = g.get(i);
        ImBoolean not = new ImBoolean(c.not);
        if (ImGuiWidgets.checkbox(tr("gui.mask_builder.not_short") + "##not_" + id, not)) c.not = not.get();
        ImGui.sameLine(0, 4f);
        String kindKey = "gui.mask_builder.kind." + c.kind.name().toLowerCase(Locale.ROOT);
        boolean next = smallButton(tr(kindKey) + "##mk_" + id);
        if (ImGui.isItemHovered()) ImGuiWidgets.tooltip(tr(kindKey), tr(kindKey + ".tip"));
        if (next) {
            MaskRecipe.Kind[] kinds = MaskRecipe.Kind.values();
            MaskRecipe.Cond to = new MaskRecipe.Cond(kinds[(c.kind.ordinal() + 1) % kinds.length]);
            to.not = c.not;
            g.set(i, to);
            return true;
        }
        if (c.hasWhat()) {
            ImGui.sameLine(0, 4f);
            ImString w = new ImString(c.what == null ? "" : c.what, 256);
            if (c.kind == MaskRecipe.Kind.BIOME || c.kind == MaskRecipe.Kind.TEXT) {
                ImGui.setNextItemWidth(140f);
                if (ImGui.inputText("##mw_" + id, w)) c.what = w.get();
            } else if (BlockField.draw("mw_" + id, "", w, 140f, "|")) {
                c.what = w.get();
            }
        }
        int min = c.kind == MaskRecipe.Kind.HEIGHT ? -2048 : 0;
        int max = switch (c.kind) {
            case HEIGHT -> 2048;
            case ANGLE -> 90;
            case RANDOM -> 100;
            case BESIDE -> 4;
            default -> 6;
        };
        if (c.numbers() > 0) {
            ImGui.sameLine(0, 4f);
            ImInt a = new ImInt(c.a);
            if (editableIntBox("mb_a_" + id, a, min, max, 48f)) c.a = a.get();
        }
        if (c.numbers() > 1) {
            ImGui.sameLine(0, 4f);
            ImInt b = new ImInt(c.b);
            if (editableIntBox("mb_b_" + id, b, min, max, 48f)) c.b = b.get();
        }
        ImGui.sameLine(0, 4f);
        return !smallButton("x##md_" + id);
    }
}
