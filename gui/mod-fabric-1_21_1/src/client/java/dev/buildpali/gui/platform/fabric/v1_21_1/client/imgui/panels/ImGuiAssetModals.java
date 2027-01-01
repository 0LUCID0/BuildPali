package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardHistoryStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SchematicListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.LargeNumberFormatter;
import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.type.ImString;

import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconButtonSized;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Renders the Schematic Browser, Clipboard History, and 3D/Blueprint Export overlay modals.
 */
final class ImGuiAssetModals {

    private final ImString schemSearch = new ImString("", 128);
    private final ImString schemSaveName = new ImString("build", 64);
    private final ImString exportFileName = new ImString("build_export", 64);
    private int exportFormatIdx = 0;

    void drawSchematicBrowser(Runnable closeModal) {
        if (iconButtonSized("##sb_back", GuiIconResources.icon16("back"), 14f, tr("gui.schem_browser.parent"), null, false)) {
            SchematicListStore.setFolder(SchematicListStore.parentOf(SchematicListStore.getFolder()));
        }
        ImGui.sameLine(0, 4f);
        if (iconButtonSized("##sb_ref", GuiIconResources.icon16("refresh"), 14f, tr("gui.common.refresh"), "/bp schematic list", false)) {
            GuiEditorPackets.schemList();
        }
        ImGui.sameLine(0, 8f);
        schemSearch.set(SchematicListStore.getQuery());
        ImGui.setNextItemWidth(180f);
        if (ImGui.inputTextWithHint("##sb_q", tr("gui.schem_browser.search"), schemSearch)) {
            SchematicListStore.setQuery(schemSearch.get());
        }

        ImGui.setNextItemWidth(160f);
        ImGui.inputTextWithHint("##sb_save_n", tr("gui.schem_browser.save_hint"), schemSaveName);
        ImGui.sameLine(0, 4f);
        if (ImGuiWidgets.actionTile("##sb_save", GuiIconResources.icon16("save"), tr("gui.schem_browser.save_btn"), null, false)) {
            String n = schemSaveName.get().trim();
            if (!n.isEmpty()) GuiEditorPackets.schemSaveSelection(n);
        }

        ImGui.separator();
        List<SchematicListStore.Row> rows = SchematicListStore.rows(
            SchematicListStore.getEntries(), SchematicListStore.getFolder(), SchematicListStore.getQuery()
        );
        float availH = Math.max(80f, ImGui.getContentRegionAvail().y - 28f);
        if (ImGui.beginChild("##sb_rows", 0f, availH, false)) {
            if (rows.isEmpty()) {
                ImGuiWidgets.note(tr(SchematicListStore.getQuery().isBlank() ? "gui.panel.io.empty" : "gui.palette.no_match"));
            }
            for (var r : rows) {
                if (r.folder()) {
                    if (ImGui.selectable(txt("[Dir] " + r.label()))) {
                        SchematicListStore.setFolder(r.path());
                    }
                } else {
                    boolean sel = r.path().equals(SchematicListStore.getSelected());
                    if (ImGui.selectable(txt(r.label() + " (" + r.size() + ")"), sel)) {
                        SchematicListStore.setSelected(r.path());
                    }
                }
            }
        }
        ImGuiFit.endChild();

        String sel = SchematicListStore.getSelected();
        if (sel != null && !sel.isBlank()) {
            if (ImGuiWidgets.primaryButton(tr("gui.schem_browser.load_btn") + "##sb_load", "/bp schematic load " + sel)) {
                GuiEditorPackets.schemLoad(sel);
                closeModal.run();
            }
            ImGui.sameLine(0, 8f);
            if (ImGuiWidgets.actionTile("##sb_del", GuiIconResources.icon16("trash"), tr("gui.schem_browser.delete_btn"), null, false)) {
                GuiEditorPackets.schemDelete(sel);
            }
        }
    }

    void drawClipboardHistory(Runnable closePopup) {
        if (iconButtonSized("##ch_ref", GuiIconResources.icon16("refresh"), 14f, tr("gui.common.refresh"), null, false)) {
            ClipboardHistoryStore.request();
        }
        ImGui.separator();
        if (ClipboardHistoryStore.getEntries().isEmpty()) ImGuiWidgets.note(tr("gui.panel.clipboard.empty_hint"));
        for (var ce : ClipboardHistoryStore.getEntries()) {
            String label = "#" + ce.slot() + " " + ce.formattedTime()
                + " (" + ce.width() + "x" + ce.height() + "x" + ce.depth() + ", "
                + LargeNumberFormatter.format(ce.blockCount()) + ")";
            if (ImGui.selectable(txt(label), ce.current())) {
                GuiEditorPackets.bpCommand("history clipboard use " + ce.slot());
                closePopup.run();
                break;
            }
        }
    }

    void drawExport(Runnable closeModal) {
        String[] formats = {"schem", "litematic", "obj", "gltf"};
        for (int i = 0; i < formats.length; i++) {
            if (i > 0) ImGui.sameLine(0, 4f);
            boolean sel = i == exportFormatIdx;
            if (sel) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
            if (smallButton(formats[i] + "##ef_" + i)) exportFormatIdx = i;
            if (sel) ImGui.popStyleColor();
        }
        ImGui.setNextItemWidth(-1f);
        ImGui.inputTextWithHint("##exp_name", tr("gui.export.file_hint"), exportFileName);
        ImGui.separator();
        ImGuiWidgets.endButtons(tr("gui.export_modal.export_button"));
        if (ImGuiWidgets.primaryButton(tr("gui.export_modal.export_button") + "##exp_go")) {
            String fn = exportFileName.get().trim();
            if (!fn.isEmpty()) {
                GuiEditorPackets.bpCommand("schematic export " + fn + " " + formats[exportFormatIdx]);
                closeModal.run();
            }
        }
    }
}
