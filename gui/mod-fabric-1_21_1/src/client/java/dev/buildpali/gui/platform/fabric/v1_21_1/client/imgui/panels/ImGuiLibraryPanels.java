package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardHistoryStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SchematicListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.LargeNumberFormatter;
import imgui.ImGui;
import imgui.type.ImBoolean;
import imgui.type.ImString;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.actionTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;

/**
 * Renders the Right Dock Library panels for schematic I/O search and clipboard slot/entity options.
 */
final class ImGuiLibraryPanels {

    private final ImString ioSearch = new ImString("", 64);

    void drawIo(Consumer<String> openScreen) {
        if (actionTile("##io_save", GuiIconResources.icon16("save"), tr("gui.panel.io.save"), "/bp schematic save", false)) {
            GuiEditorPackets.schemSaveSelection("quick_save");
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##io_browser", GuiIconResources.icon16("folder"), tr(EditorScreenId.SCHEMATIC_BROWSER.langKey), null, false)) {
            openScreen.accept(EditorScreenId.SCHEMATIC_BROWSER.id);
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##io_export", GuiIconResources.icon16("export"), tr("gui.export_modal.title"), null, false)) {
            openScreen.accept(EditorScreenId.EXPORT.id);
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##io_refresh", GuiIconResources.icon16("refresh"), tr("gui.common.refresh"), "/bp schematic list", false)) {
            GuiEditorPackets.schemList();
        }

        ImGui.setNextItemWidth(Math.max(80f, ImGui.getContentRegionAvail().x));
        ImGui.inputTextWithHint("##io_q", tr("gui.panel.io.search"), ioSearch);
        String q = ioSearch.get().toLowerCase(Locale.ROOT);
        int shown = 0;
        for (SchematicListStore.Entry e : SchematicListStore.getEntries()) {
            if (!q.isEmpty() && !e.name().toLowerCase(Locale.ROOT).contains(q)) continue;
            shown++;
            if (ImGuiWidgets.listRow(e.name(), e.size(), "##io_" + e.name(), e.name().equals(SchematicListStore.getSelected()))) {
                SchematicListStore.setSelected(e.name());
                GuiEditorPackets.schemLoad(e.name());
            }
        }
        if (shown == 0) ImGuiWidgets.note(tr(q.isEmpty() ? "gui.panel.io.empty" : "gui.panel.io.no_match"));
    }

    void drawClipboard(EditorState st, Consumer<String> openScreen) {
        EditorState current = EditorState.get();
        if (actionTile("##cp_copy", GuiIconResources.icon16("copy"), tr("gui.panel.actions.copy"),
            current.includesEntities() ? "/bp clipboard copy -e" : "/bp clipboard copy", false)) {
            ClipboardCommandHelper.sendCopyCommandWithTracking();
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##cp_paste", GuiIconResources.icon16("paste"), tr("gui.panel.actions.paste"),
            "/bp clipboard paste", false)) {
            current.armPastePlacement();
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##cp_rot", GuiIconResources.icon16("rotate"), tr("gui.panel.clip.rotate"), "/bp clipboard rotate 90", false)) {
            ClipboardCommandHelper.sendRotateCommand(90);
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##cp_flip", GuiIconResources.icon16("flip"), tr("gui.panel.clip.flip"), "/bp clipboard flip", false)) {
            ClipboardCommandHelper.sendFlipCommand("look");
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##cp_hist", GuiIconResources.icon16("history"), tr("gui.clipboard_history.title"), "/bp history clipboard", false)) {
            ClipboardHistoryStore.request();
            openScreen.accept(EditorScreenId.CLIPBOARD_HISTORY.id);
        }

        ImGuiWidgets.note(tr("gui.panel.clip.include_entities"));
        String pickedMode = ImGuiWidgets.choice("cp_ent_mode", new String[]{"off", "decor", "all"},
            current.effectiveEntityMode(), m -> tr("gui.panel.clip.entities_mode." + m));
        if (pickedMode != null) {
            current.setEntityMode(pickedMode);
        }
        ImBoolean rndRot = new ImBoolean(current.stampRandomRotate);
        if (ImGuiWidgets.checkbox(tr("gui.panel.clip.random_rotate"), rndRot)) {
            current.stampRandomRotate = rndRot.get();
        }
        ImBoolean rndFlip = new ImBoolean(current.stampRandomFlip);
        if (ImGuiWidgets.checkbox(tr("gui.panel.clip.random_flip"), rndFlip)) {
            current.stampRandomFlip = rndFlip.get();
        }

        ImGui.spacing();
        List<ClipboardHistoryStore.ClipboardEntry> entries = ClipboardHistoryStore.getEntries();
        if (entries.isEmpty()) {
            ImGuiWidgets.paragraph(tr("gui.panel.clipboard.empty_hint"));
            if (st != null && st.hasSelection) {
                if (smallButton(tr("gui.panel.actions.copy") + "##cp_empty_act")) {
                    ClipboardCommandHelper.sendCopyCommandWithTracking();
                }
            } else if (smallButton(tr("gui.panel.history.start_select") + "##cp_empty_sel")) {
                openScreen.accept("quick.tool.select");
            }
        } else {
            for (var ce : entries) {
                String lbl = "#" + ce.slot() + " " + ce.width() + "x" + ce.height() + "x" + ce.depth();
                if (ImGuiWidgets.listRow(lbl, LargeNumberFormatter.format(ce.blockCount()), "##ce_" + ce.slot(), ce.current())) {
                    GuiEditorPackets.bpCommand("history clipboard use " + ce.slot());
                }
            }
        }
    }
}
