package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.autocomplete.BiomeAutocomplete;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiOverlayPanels.PickerMode;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.BrushToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.QuickToolRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.ToolIcons;
import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.type.ImString;

import java.util.Locale;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconCardButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Renders the Brush and Biome searchable picker popup with category filtering.
 */
final class ImGuiPickerPopup {

    private PickerMode pickerMode = PickerMode.BRUSH;
    private final ImString pickerSearch = new ImString("", 128);
    private String pickerGroupFilter = "all";

    void setBrushMode() {
        this.pickerMode = PickerMode.BRUSH;
    }

    void setBiomeMode() {
        this.pickerMode = PickerMode.BIOME;
        this.pickerSearch.set("");
    }

    boolean isBiomeMode() {
        return this.pickerMode == PickerMode.BIOME;
    }

    void draw(EditorState st, Runnable closePopup) {
        if (pickerMode == PickerMode.BIOME) {
            drawBiomePicker(st, closePopup);
            return;
        }
        ImGui.setNextItemWidth(Math.max(120f, ImGui.getContentRegionAvail().x));
        ImGui.inputTextWithHint("##pick_s", tr("gui.picker.search_hint"), pickerSearch);
        String q = pickerSearch.get().toLowerCase(Locale.ROOT);
        ImGui.separator();

        float totalH = Math.max(90f, ImGui.getContentRegionAvail().y - 20f);
        if (ImGui.beginChild("##pick_cats", 72f, totalH, true)) {
            String[] groups = {"all", "form", "sculpt", "terrain", "paint", "scatter", "line"};
            for (String g : groups) {
                boolean sel = g.equals(pickerGroupFilter);
                if (sel) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                if (ImGui.button(tr(pickerGroupKey(g)) + "##pg_" + g, 58f, 0f)) {
                    pickerGroupFilter = g;
                }
                if (sel) ImGui.popStyleColor();
            }
        }
        ImGuiFit.endChild();
        ImGui.sameLine(0, 8f);

        if (ImGui.beginChild("##pick_grid", 0f, totalH, true)) {
            float cardW = 68f;
            float cardH = 44f;
            float availW = Math.max(cardW, ImGui.getContentRegionAvail().x);
            int cols = Math.max(1, (int) Math.floor((availW + 4f) / (cardW + 4f)));
            int idx = 0;
            for (String[][] grp : BrushToolLogic.BRUSH_GROUPS) {
                String fam = grp[0][0];
                if (!"all".equals(pickerGroupFilter) && !fam.equals(pickerGroupFilter)) continue;
                for (int j = 1; j < grp.length; j++) {
                    String b = grp[j][0];
                    String name = tr(ImGuiToolOptionsPanel.brushModeKey(b));
                    if (!q.isEmpty() && !b.contains(q) && !name.toLowerCase(Locale.ROOT).contains(q)) continue;
                    if (idx % cols != 0) ImGui.sameLine(0, 4f);
                    boolean active = st != null && b.equals(st.brushType);
                    String icName = ToolIcons.brush(b);
                    if (iconCardButton("##pc_" + b, GuiIconResources.icon16(icName), name, cardW, cardH, active)) {
                        QuickToolRegistry.armBrush(st, b);
                        closePopup.run();
                        ImGuiFit.endChild();
                        ImGuiWidgets.note(tr("gui.picker.footer_hint"));
                        return;
                    }
                    idx++;
                }
            }
        }
        ImGuiFit.endChild();
        ImGuiWidgets.note(tr("gui.picker.footer_hint"));
    }

    private void drawBiomePicker(EditorState st, Runnable closePopup) {
        ImGui.setNextItemWidth(Math.max(120f, ImGui.getContentRegionAvail().x));
        ImGui.inputTextWithHint("##pick_s", tr("gui.picker.search_hint"), pickerSearch);
        String q = pickerSearch.get().trim().toLowerCase(Locale.ROOT);
        ImGui.separator();

        float totalH = Math.max(90f, ImGui.getContentRegionAvail().y - 20f);
        if (ImGui.beginChild("##bio_pick_grid", 0f, totalH, true)) {
            float btnW = 112f;
            float btnH = 22f;
            float availW = Math.max(btnW, ImGui.getContentRegionAvail().x);
            int cols = Math.max(1, (int) Math.floor((availW + 4f) / (btnW + 4f)));
            int idx = 0;
            String curBiome = st != null && st.biomeToolId != null ? st.biomeToolId : "minecraft:plains";
            for (String biomeId : BiomeAutocomplete.getAllBiomes()) {
                String shortName = biomeId.contains(":") ? biomeId.substring(biomeId.indexOf(':') + 1) : biomeId;
                if (!q.isEmpty() && !biomeId.toLowerCase(Locale.ROOT).contains(q) && !shortName.toLowerCase(Locale.ROOT).contains(q)) {
                    continue;
                }
                if (idx % cols != 0) ImGui.sameLine(0, 4f);
                boolean active = biomeId.equals(curBiome);
                if (active) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                if (ImGui.button(txt(shortName) + "##bp_" + biomeId, btnW, btnH)) {
                    if (st != null) {
                        st.biomeToolId = biomeId;
                        st.activateBiomeTool(biomeId, false);
                    }
                    closePopup.run();
                    if (active) ImGui.popStyleColor();
                    ImGuiFit.endChild();
                    ImGuiWidgets.note(tr("gui.picker.footer_hint"));
                    return;
                }
                if (active) ImGui.popStyleColor();
                idx++;
            }
        }
        ImGuiFit.endChild();
        ImGuiWidgets.note(tr("gui.picker.footer_hint"));
    }

    private static String pickerGroupKey(String g) {
        return switch (g) {
            case "form" -> "gui.picker.group.form";
            case "sculpt" -> "gui.picker.group.sculpt";
            case "terrain" -> "gui.picker.group.terrain";
            case "paint" -> "gui.picker.group.paint";
            case "scatter" -> "gui.picker.group.scatter";
            case "line" -> "gui.picker.group.line";
            default -> "gui.picker.group.all";
        };
    }
}
