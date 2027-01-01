package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.HistoryListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerLimits;
import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.type.ImInt;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiNumberInputs.editableIntBox;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.actionTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;

/**
 * Renders the Right Dock History panel with undo/redo actions, executed command log, and spatial rollback/rerun tools.
 */
final class ImGuiHistoryPanel {

    private int historyFindRadius = 8;
    private int historyFindMinutes = 30;
    private int historyScope = 0;
    /** When the command shown in full in the command log ran; 0 for none. */
    private long openLogEntry;
    private boolean advancedOpen = false;

    void draw(
        EditorState st,
        Consumer<String> openScreen,
        Consumer<String> openPaletteWithCommand
    ) {
        if (actionTile("##h_undo", GuiIconResources.icon16("undo"), tr("gui.panel.actions.undo"), "/bp history undo", false)) {
            ClipboardCommandHelper.sendUndoCommand();
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##h_redo", GuiIconResources.icon16("redo"), tr("gui.panel.actions.redo"), "/bp history redo", false)) {
            ClipboardCommandHelper.sendRedoCommand();
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##h_snap", GuiIconResources.icon16("save"), tr("gui.panel.history.snapshot"), "/bp history snapshot save", false)) {
            ClipboardCommandHelper.sendSnapshotCommand("");
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        ImGui.spacing();
        List<String> undo = HistoryListStore.undoRows();
        if (undo.isEmpty()) {
            ImGuiWidgets.paragraph(tr("gui.panel.history.empty"));
            if (smallButton(tr("gui.panel.history.start_select") + "##h_empty_sel")) {
                openScreen.accept("quick.tool.select");
            }
        } else {
            for (int i = 0; i < undo.size(); i++) {
                String row = undo.get(i);
                if (ImGuiWidgets.listRow(row, "##hr_" + i, false)) {
                    if (mc != null && mc.keyboard != null) {
                        mc.keyboard.setClipboard(row);
                    }
                    EditorState.get().showToast(tr("gui.toast.copied", row), false);
                }
            }
        }

        ImGui.separator();
        ImGuiWidgets.note(tr("gui.panel.history.cmd_log"));
        List<GuiEditorPackets.CommandLogEntry> cmdLog = GuiEditorPackets.commandLog();
        if (!cmdLog.isEmpty()) {
            ImGui.sameLine(0, 8f);
            if (smallButton(tr("gui.panel.history.cmd_log_copy_all") + "##hcl_all")) {
                StringBuilder all = new StringBuilder();
                for (int i = 0; i < cmdLog.size(); i++) {
                    if (i > 0) all.append('\n');
                    all.append(cmdLog.get(i).command());
                }
                if (mc != null && mc.keyboard != null) {
                    mc.keyboard.setClipboard(all.toString());
                }
                EditorState.get().showToast(tr("gui.toast.copied", cmdLog.size() + " cmds"), false);
            }
            ImGui.sameLine(0, 4f);
            if (smallButton(tr("gui.panel.history.cmd_log_clear") + "##hcl_clr")) {
                GuiEditorPackets.clearCommandLog();
                cmdLog = List.of();
            }
        }
        if (ImGui.beginChild("##h_cmd_log", 0f, 112f, true)) {
            if (cmdLog.isEmpty()) {
                ImGuiWidgets.note(tr("gui.panel.history.cmd_log_empty"));
            } else {
                var zone = java.time.ZoneId.systemDefault();
                for (int i = 0; i < cmdLog.size(); i++) {
                    GuiEditorPackets.CommandLogEntry entry = cmdLog.get(i);
                    var lt = java.time.Instant.ofEpochMilli(entry.timestampMs()).atZone(zone).toLocalTime();
                    String ts = String.format(Locale.ROOT, "%02d:%02d:%02d", lt.getHour(), lt.getMinute(), lt.getSecond());
                    if (smallButton(">##hcp_" + i)) {
                        if (openPaletteWithCommand != null) {
                            openPaletteWithCommand.accept(entry.command());
                        }
                    }
                    if (ImGui.isItemHovered()) {
                        ImGuiWidgets.tooltip(tr("gui.panel.history.cmd_to_palette"), entry.command());
                    }
                    ImGui.sameLine(0, 4f);
                    if (ImGuiWidgets.listRow(ts + "  " + entry.command(), "##hcl_" + i, entry.timestampMs() == openLogEntry)) {
                        openLogEntry = entry.timestampMs();
                        if (mc != null && mc.keyboard != null) {
                            mc.keyboard.setClipboard(entry.command());
                        }
                        EditorState.get().showToast(tr("gui.toast.copied", entry.command()), false);
                    }
                    if (ImGui.isItemHovered()) {
                        ImGuiWidgets.tooltip(entry.command(), tr("gui.status.cmd_copy_tip"));
                    }
                }
            }
        }
        ImGuiFit.endChild();

        boolean showAdvanced = st != null && st.alwaysShowAllOptions;
        if (!showAdvanced) {
            ImGui.spacing();
            if (ImGuiWidgets.disclosure("##padv_history", tr("gui.tools.advanced"), advancedOpen)) {
                advancedOpen = !advancedOpen;
            }
            showAdvanced = advancedOpen;
        }
        if (showAdvanced) {
            ImGui.separator();
            ImGuiWidgets.note(tr("gui.panel.history.world_changes"));
            String[] scopeKeys = {
                "gui.panel.history.scope.nearby",
                "gui.panel.history.scope.target",
                "gui.panel.history.scope.selection"
            };
            for (int i = 0; i < scopeKeys.length; i++) {
                if (i > 0) ImGui.sameLine(0, 4f);
                boolean act = historyScope == i;
                if (act) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                if (smallButton(tr(scopeKeys[i]) + "##hsc_" + i)) {
                    historyScope = i;
                }
                if (act) ImGui.popStyleColor();
            }

            ImGui.alignTextToFramePadding();
            ImGuiWidgets.note(tr("gui.panel.history.radius"));
            ImGui.sameLine(0, 4f);
            int maxRad = ServerLimits.searchRadius();
            historyFindRadius = Math.min(historyFindRadius, maxRad);
            ImInt rad = new ImInt(historyFindRadius);
            if (editableIntBox("h_rad", rad, 0, maxRad, 42f)) {
                historyFindRadius = rad.get();
            }
            ImGui.sameLine(0, 8f);
            ImGuiWidgets.wrapFor(ImGui.calcTextSize(tr("gui.panel.history.minutes")).x + 4f + 46f);
            ImGui.alignTextToFramePadding();
            ImGuiWidgets.note(tr("gui.panel.history.minutes"));
            ImGui.sameLine(0, 4f);
            ImInt mins = new ImInt(historyFindMinutes);
            if (editableIntBox("h_min", mins, 1, 1440, 46f)) {
                historyFindMinutes = mins.get();
            }

            BlockPos scopePos = null;
            if (historyScope == 0) {
                scopePos = mc != null && mc.player != null ? mc.player.getBlockPos() : BlockPos.ORIGIN;
            } else if (historyScope == 1) {
                BlockHitResult hit = ViewportRaycastManager.getCurrentHit();
                if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
                    scopePos = hit.getBlockPos();
                } else {
                    scopePos = mc != null && mc.player != null ? mc.player.getBlockPos() : BlockPos.ORIGIN;
                }
            }
            if (smallButton(tr("gui.history.find") + "##h_wfind")) {
                if (scopePos == null) {
                    CommandContextHelper.sendCommand("history find " + Math.max(1, historyFindMinutes) + " " + Math.max(0, historyFindRadius));
                } else {
                    ClipboardCommandHelper.sendHistoryFindCommand(historyFindRadius, historyFindMinutes, scopePos);
                }
            }
            ImGui.sameLine(0, 4f);
            if (smallButton(tr("gui.panel.history.rollback") + "##h_wroll")) {
                ClipboardCommandHelper.sendHistoryRestoreCommand(false, historyFindMinutes, historyFindRadius, scopePos);
            }
            ImGui.sameLine(0, 4f);
            if (smallButton(tr("gui.panel.history.rerun") + "##h_wrer")) {
                ClipboardCommandHelper.sendHistoryRestoreCommand(true, historyFindMinutes, historyFindRadius, scopePos);
            }
        }
    }
}
