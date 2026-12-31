package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.core.platform.fabric.v1_21_1.network.VersionPayload;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.UpdateNotice;
import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImVec2;

import java.util.Set;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Renders the top-bar "NEW" version badge, its shimmer timer, and the update details popup.
 */
final class VersionNoticeBadge {

    private static final double SHIMMER_SECONDS = 1.4;
    private static final int SHIMMERS = 3;

    private double noticeSince = -1;

    void draw(UpdateNotice.Notice notice, float w, Set<String> visibleControlIds) {
        visibleControlIds.add("header.new_version");
        ImVec2 at = ImGui.getCursorScreenPos();
        if (ImGui.invisibleButton("##tb_new", w, 18f)) ImGui.openPopup("##BPNewVersion");
        String title = tr(notice.forServer() ? "gui.version.server_runs" : "gui.version.available", notice.version());
        boolean hovered = ImGui.isItemHovered();
        if (hovered) ImGuiWidgets.tooltip(title, null);
        ImDrawList dl = ImGui.getWindowDrawList();
        int accent = ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.ACCENT));
        dl.addRectFilled(at.x, at.y + 2f, at.x + w, at.y + 16f,
            ImGuiThemeBridge.abgr(EditorStyle.get(hovered ? EditorStyle.Token.BUTTON_HOVERED : EditorStyle.Token.ACTIVITY_BAR)), 3f);
        double now = ImGui.getTime();
        if (noticeSince < 0 || noticeSince > now) noticeSince = now;
        double turn = (now - noticeSince) / SHIMMER_SECONDS;
        if (turn < SHIMMERS && EditorState.get().uiAnimationSpeed > 0f) {
            float x = at.x + (float) (turn - Math.floor(turn)) * (w + 16f) - 8f;
            int clear = accent & 0x00FFFFFF;
            int lit = clear | 0x99000000;
            dl.pushClipRect(at.x, at.y + 2f, at.x + w, at.y + 16f, true);
            dl.addRectFilledMultiColor(x - 8f, at.y + 2f, x, at.y + 16f, clear, lit, lit, clear);
            dl.addRectFilledMultiColor(x, at.y + 2f, x + 8f, at.y + 16f, lit, clear, clear, lit);
            dl.popClipRect();
        }
        dl.addRect(at.x, at.y + 2f, at.x + w, at.y + 16f, accent, 3f);
        dl.addText(at.x + 5f, at.y + (float) Math.floor((18f - ImGui.getTextLineHeight()) * 0.5f),
            ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT)), tr("gui.version.new"));
        if (!ImGuiFit.beginPopup("##BPNewVersion")) return;
        visibleControlIds.add("header.new_version.page");
        ImGui.textUnformatted(txt(title));
        ImGuiWidgets.note(txt(tr("gui.version.yours", VersionPayload.installed())));
        if (!notice.notes().isEmpty()) {
            ImGui.separator();
            ImGui.pushTextWrapPos(ImGui.getCursorPosX() + 260f);
            ImGui.textUnformatted(txt(notice.notes()));
            ImGui.popTextWrapPos();
        }
        ImGui.separator();
        if (ImGuiWidgets.primaryButton(tr("gui.version.open_page"))) {
            UpdateNotice.openPage(notice.version());
            ImGui.closeCurrentPopup();
        }
        ImGui.sameLine(0, 4f);
        if (smallButton(tr("gui.version.skip"))) {
            EditorState.get().skippedVersion = notice.version();
            ImGui.closeCurrentPopup();
        }
        ImGuiFit.endPopup();
    }
}
