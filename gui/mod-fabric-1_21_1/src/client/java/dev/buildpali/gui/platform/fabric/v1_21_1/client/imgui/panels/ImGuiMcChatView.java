package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.ChatMessage;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.GroupChannelInfo;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.MessageType;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiCol;
import imgui.type.ImString;
import net.minecraft.client.MinecraftClient;

import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.listRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.note;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.paragraph;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Renders Minecraft chat transcripts (global, whisper, group, command input/output) and the whisper/group room lobby.
 */
final class ImGuiMcChatView {

    void drawMessages(List<ChatMessage> messages, OmniChatManager chat) {
        int shown = 0;
        for (int i = 0; i < messages.size(); i++) {
            ChatMessage msg = messages.get(i);
            if (!chat.isShowCommandFeedback() && msg.type == MessageType.COMMAND_OUTPUT) continue;
            drawSingleMessage(msg, chat, i);
            shown++;
        }
        if (shown == 0) {
            note(tr("gui.ai.chat.empty_desc"));
        }
    }

    void drawSingleMessage(ChatMessage msg, OmniChatManager chat, int idx) {
        if (msg == null) return;
        switch (msg.type) {
            case COMMAND_INPUT, COMMAND_OUTPUT -> drawCommandLine(msg, chat, idx);
            case SYSTEM_NOTICE -> drawNoticeLine(msg.content, msg.timestamp);
            case ADVANCEMENT -> drawAdvancementLine(msg);
            default -> drawPlayerLine(msg, chat, idx);
        }
        ImGui.dummy(0f, 3f);
    }

    private static void drawPlayerLine(ChatMessage msg, OmniChatManager chat, int idx) {
        String header = buildHeader(msg);
        if (msg.isSelf) {
            float w = Math.max(40f, ImGui.getContentRegionAvailX());
            String shown = ImGuiWidgets.wrapped(txt(msg.content), w - 10f);
            float h = ImGui.calcTextSize(shown).y + 6f;
            ImVec2 p = ImGui.getCursorScreenPos();
            ImGui.getWindowDrawList().addRectFilled(p.x, p.y, p.x + w, p.y + h,
                    ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.PILL_BG)), 3f);
            ImGui.getWindowDrawList().addText(p.x + 5f, p.y + 3f, ImGui.getColorU32(ImGuiCol.Text), shown);
            ImGui.dummy(w, h);
            if (ImGui.isItemHovered()) {
                ImGuiWidgets.tooltip(header, msg.timestamp);
            }
            return;
        }

        ImGui.pushStyleColor(ImGuiCol.Text, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.ACCENT)));
        ImGui.textUnformatted(txt(header));
        ImGui.popStyleColor();
        if (ImGui.isItemHovered() && msg.senderName != null && !msg.senderName.isBlank()) {
            ImGuiWidgets.tooltip(msg.senderName, msg.timestamp);
        }
        if (msg.senderName != null && !msg.senderName.isBlank() && ImGuiFit.beginPopupContextItem("##mc_snd_" + idx)) {
            if (ImGui.menuItem(tr("gui.omni_chat.mode.whisper_to", msg.senderName))) {
                chat.setActiveChannel(OmniChatManager.Channel.WHISPER);
                chat.setSelectedWhisperPlayer(msg.senderName);
                chat.requestFocus();
            }
            if (ImGui.menuItem(tr("gui.omni_chat.cmd.copy"))) {
                MinecraftClient.getInstance().keyboard.setClipboard(msg.content);
                EditorState.get().showToast(tr("gui.omni_chat.cmd.copied_toast"), false);
            }
            ImGuiFit.endPopup();
        }
        paragraph(txt(msg.content));
    }

    private static String buildHeader(ChatMessage msg) {
        StringBuilder sb = new StringBuilder();
        if (msg.playerTitle != null && !msg.playerTitle.isBlank()) {
            sb.append(msg.playerTitle).append(' ');
        }
        sb.append(msg.senderName);
        if (msg.timestamp != null && !msg.timestamp.isBlank()) {
            sb.append("  ").append(msg.timestamp);
        }
        return sb.toString();
    }

    private static void drawCommandLine(ChatMessage msg, OmniChatManager chat, int idx) {
        boolean input = msg.type == MessageType.COMMAND_INPUT;
        String badge = tr(input ? "gui.omni_chat.badge.cmd_input" : "gui.omni_chat.badge.cmd_output");
        String line = "[" + badge + "] " + msg.content;
        if (listRow(line, msg.timestamp != null ? msg.timestamp : "", "##mc_cmd_" + idx, false)) {
            MinecraftClient.getInstance().keyboard.setClipboard(msg.content);
            EditorState.get().showToast(tr("gui.omni_chat.cmd.copied_toast"), false);
        }
        if (ImGui.isItemHovered()) {
            ImGuiWidgets.tooltip(msg.content, tr("gui.status.cmd_copy_tip"));
        }
        if (ImGuiFit.beginPopupContextItem("##mc_cmd_ctx_" + idx)) {
            if (ImGui.menuItem(tr("gui.omni_chat.cmd.copy"))) {
                MinecraftClient.getInstance().keyboard.setClipboard(msg.content);
                EditorState.get().showToast(tr("gui.omni_chat.cmd.copied_toast"), false);
            }
            if (input && ImGui.menuItem(tr("gui.omni_chat.cmd.rerun"))) {
                chat.runCommand(msg.content);
                String stripped = msg.content.startsWith("/") ? msg.content.substring(1) : msg.content;
                EditorState.get().showToast(tr("gui.omni_chat.cmd.rerun_toast", stripped), false);
            }
            ImGuiFit.endPopup();
        }
    }

    private static void drawNoticeLine(String content, String timestamp) {
        String text = (timestamp != null && !timestamp.isBlank()) ? "[" + timestamp + "] " + content : content;
        note(txt(text));
    }

    private static void drawAdvancementLine(ChatMessage msg) {
        ImGui.pushStyleColor(ImGuiCol.Text, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.ACCENT)));
        paragraph(txt(msg.senderName + " - [" + msg.content + "]"));
        ImGui.popStyleColor();
    }

    void drawRoomsLobby(OmniChatManager chat) {
        note(tr("gui.omni_chat.group.section_groups"));
        for (GroupChannelInfo group : OmniChatManager.GROUP_CHANNELS) {
            int unread = chat.getGroupUnreadCount(group.id);
            String label = group.icon + " " + tr(group.nameKey);
            String right = unread > 0 ? "(" + unread + ")" : chat.getEffectiveGroupPrefix(group.id).trim();
            if (listRow(label, right, "##grp_" + group.id, false)) {
                chat.setSelectedGroupId(group.id);
                chat.requestFocus();
            }
        }

        ImGui.separator();
        note(tr("gui.omni_chat.group.section_dms"));
        List<String> candidates = chat.getWhisperCandidates();
        if (candidates.isEmpty()) {
            note(tr("gui.omni_chat.whisper.no_players"));
            return;
        }
        for (int i = 0; i < candidates.size(); i++) {
            String player = candidates.get(i);
            int unread = chat.getUnreadCount(player);
            String right = unread > 0 ? "(" + unread + ")" : "";
            if (listRow(player, right, "##dm_" + i, false)) {
                chat.setSelectedWhisperPlayer(player);
                chat.requestFocus();
            }
        }
    }

    void drawGroupPrefixPopup(OmniChatManager chat, String groupId, ImString prefixInput) {
        if (!ImGuiFit.beginPopup("##oc_grp_prefix")) return;
        note(tr("gui.omni_chat.group.prefix_title"));
        ImGui.setNextItemWidth(130f);
        ImGui.inputTextWithHint("##oc_pref_in", tr("gui.omni_chat.group.prefix_placeholder"), prefixInput);
        ImGui.sameLine(0, 4f);
        if (smallButton(tr("gui.omni_chat.group.prefix_apply") + "##oc_pref_ok")) {
            String next = prefixInput.get().trim();
            chat.setCustomGroupPrefix(groupId, next);
            EditorState.get().showToast(tr("gui.omni_chat.group.prefix_changed", chat.getEffectiveGroupPrefix(groupId)), false);
            ImGui.closeCurrentPopup();
        }
        ImGuiFit.endPopup();
    }
}
