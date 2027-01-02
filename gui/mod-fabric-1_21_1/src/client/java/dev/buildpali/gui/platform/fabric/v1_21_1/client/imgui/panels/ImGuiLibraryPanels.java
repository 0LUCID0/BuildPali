package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardHistoryStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SchematicListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.LargeNumberFormatter;
import imgui.ImGui;
import imgui.type.ImString;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.actionTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.sectionAccentHeader;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;

/**
 * Renders the Right Dock Library panels for schematic I/O search and the stored clipboards.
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

    /** The stored clipboards: the player's own and those others sent. Copying and placing are the left dock's. */
    void drawClipboard(EditorState st, Consumer<String> openScreen) {
        if (actionTile("##cp_hist", GuiIconResources.icon16("history"), tr("gui.clipboard_history.title"), "/bp history clipboard", false)) {
            ClipboardHistoryStore.request();
            openScreen.accept(EditorScreenId.CLIPBOARD_HISTORY.id);
        }
        List<ClipboardHistoryStore.ClipboardEntry> own = ClipboardHistoryStore.getEntries();
        List<ClipboardHistoryStore.ClipboardEntry> received = ClipboardHistoryStore.getReceived();
        if (!own.isEmpty()) {
            sectionAccentHeader(tr("gui.panel.clip.own"));
            own.forEach(ImGuiLibraryPanels::storedRow);
        }
        if (!received.isEmpty()) {
            sectionAccentHeader(tr("gui.panel.clip.received"));
            received.forEach(ImGuiLibraryPanels::storedRow);
        }
        if (!own.isEmpty() || !received.isEmpty()) return;
        ImGuiWidgets.paragraph(tr("gui.panel.clipboard.empty_hint"));
        if ((st == null || !st.hasSelection) && smallButton(tr("gui.panel.history.start_select") + "##cp_empty_sel")) {
            openScreen.accept("quick.tool.select");
        }
    }

    /** One stored clipboard: a click makes it the clipboard, a double click starts placing it too. */
    private static void storedRow(ClipboardHistoryStore.ClipboardEntry e) {
        String size = e.width() + "x" + e.height() + "x" + e.depth();
        String name = e.sender().isEmpty() ? "#" + e.slot() + " " + size : e.sender() + " " + size;
        boolean clicked = ImGuiWidgets.listRow(name, LargeNumberFormatter.format(e.blockCount()),
            "##ce_" + e.sender() + e.slot(), e.current());
        if (ImGui.isItemHovered() && ImGui.isMouseDoubleClicked(0)) EditorState.get().armPastePlacement();
        else if (clicked) e.use();
    }
}
