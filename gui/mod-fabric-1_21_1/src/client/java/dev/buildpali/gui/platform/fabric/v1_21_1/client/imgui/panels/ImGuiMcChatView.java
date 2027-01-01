package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.ChatMessage;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.GroupChannelInfo;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.MessageType;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiCol;
import imgui.type.ImString;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.util.Identifier;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.listRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.note;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.paragraph;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Renders Minecraft chat transcripts with player skin-head avatars, matching AI badge avatars, and the whisper/group room lobby.
 */
final class ImGuiMcChatView {

    static final float AVATAR_SIZE = 14f;
    static final float AVATAR_GAP = 5f;
    static final float AVATAR_INDENT = AVATAR_SIZE + AVATAR_GAP;

    private static final float SKIN_FACE_U0 = 8f / 64f;
    private static final float SKIN_FACE_V0 = 8f / 64f;
    private static final float SKIN_FACE_U1 = 16f / 64f;
    private static final float SKIN_FACE_V1 = 16f / 64f;
    private static final float SKIN_HAT_U0 = 40f / 64f;
    private static final float SKIN_HAT_V0 = 8f / 64f;
    private static final float SKIN_HAT_U1 = 48f / 64f;
    private static final float SKIN_HAT_V1 = 16f / 64f;

    /** Draws a Minecraft player's 8x8 skin face + hat overlay at {@code (x, y)}. */
    static void drawPlayerHead(ImDrawList dl, String playerName, float x, float y, float size) {
        Identifier skin = resolvePlayerSkin(playerName);
        long glId = ImGuiWidgets.iconGlId(skin);
        if (glId > 0L) {
            dl.addImage(glId, x, y, x + size, y + size, SKIN_FACE_U0, SKIN_FACE_V0, SKIN_FACE_U1, SKIN_FACE_V1);
            dl.addImage(glId, x - 0.5f, y - 0.5f, x + size + 0.5f, y + size + 0.5f, SKIN_HAT_U0, SKIN_HAT_V0, SKIN_HAT_U1, SKIN_HAT_V1);
            dl.addRect(x, y, x + size, y + size, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.BORDER)), 1.5f);
        } else {
            dl.addRectFilled(x, y, x + size, y + size, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.PILL_BG)), 2f);
            ImGuiWidgets.drawIcon(dl, GuiIconResources.icon16("person"), x, y, size, size, EditorStyle.get(EditorStyle.Token.TEXT_MUTED));
        }
    }

    /** Draws the matching square AI avatar badge so AI turns visually align with player head avatars. */
    static void drawAiAvatar(ImDrawList dl, float x, float y, float size) {
        dl.addRectFilled(x, y, x + size, y + size, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.PILL_BG)), 2.5f);
        dl.addRect(x, y, x + size, y + size, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.BORDER)), 2.5f);
        ImGuiWidgets.drawIcon(dl, GuiIconResources.icon16("sparkles"), x, y, size, size, EditorStyle.get(EditorStyle.Token.ACCENT));
    }

    static Identifier resolvePlayerSkin(String playerName) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null) {
            if (playerName != null && !playerName.isBlank() && mc.getNetworkHandler() != null) {
                for (PlayerListEntry entry : mc.getNetworkHandler().getPlayerList()) {
                    if (entry.getProfile() != null && playerName.equalsIgnoreCase(entry.getProfile().getName())) {
                        return entry.getSkinTextures().texture();
                    }
                }
            }
            if (mc.player != null && (playerName == null || playerName.isBlank()
                    || playerName.equalsIgnoreCase(mc.player.getName().getString()))) {
                return mc.player.getSkinTextures().texture();
            }
        }
        String key = (playerName != null && !playerName.isBlank()) ? playerName : "Player";
        UUID offlineId = UUID.nameUUIDFromBytes(("OfflinePlayer:" + key).getBytes(StandardCharsets.UTF_8));
        return DefaultSkinHelper.getSkinTextures(offlineId).texture();
    }

    /** Renders a self-authored bubble with the local player's skin head aligned on the left. */
    static void drawSelfBubble(String playerName, String text, String tooltipTitle, String timestamp) {
        float availW = Math.max(48f, ImGui.getContentRegionAvailX());
        float bubbleW = Math.max(32f, availW - AVATAR_INDENT);
        String shown = ImGuiWidgets.wrapped(txt(text), bubbleW - 10f);
        float textH = ImGui.calcTextSize(shown).y;
        float bubbleH = Math.max(AVATAR_SIZE + 4f, textH + 6f);
        ImVec2 p = ImGui.getCursorScreenPos();
        ImDrawList dl = ImGui.getWindowDrawList();

        float headY = p.y + (float) Math.floor((Math.min(bubbleH, ImGui.getTextLineHeight() + 6f) - AVATAR_SIZE) * 0.5f);
        drawPlayerHead(dl, playerName, p.x, headY, AVATAR_SIZE);

        float bx = p.x + AVATAR_INDENT;
        dl.addRectFilled(bx, p.y, bx + bubbleW, p.y + bubbleH,
                ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.PILL_BG)), 3f);
        dl.addText(bx + 5f, p.y + 3f, ImGui.getColorU32(ImGuiCol.Text), shown);
        ImGui.dummy(availW, bubbleH);
        if (ImGui.isItemHovered() && timestamp != null && !timestamp.isBlank()) {
            ImGuiWidgets.tooltip(tooltipTitle, timestamp);
        }
    }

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
            drawSelfBubble(msg.senderName, msg.content, header, msg.timestamp);
            return;
        }

        ImVec2 p = ImGui.getCursorScreenPos();
        float lineH = Math.max(AVATAR_SIZE, ImGui.getTextLineHeight());
        float headY = p.y + (float) Math.floor((lineH - AVATAR_SIZE) * 0.5f);
        drawPlayerHead(ImGui.getWindowDrawList(), msg.senderName, p.x, headY, AVATAR_SIZE);

        ImGui.setCursorPosX(ImGui.getCursorPosX() + AVATAR_INDENT);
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
        ImGui.indent(AVATAR_INDENT);
        paragraph(txt(msg.content));
        ImGui.unindent(AVATAR_INDENT);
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
        ImVec2 p = ImGui.getCursorScreenPos();
        float headY = p.y + (float) Math.floor((Math.max(AVATAR_SIZE, ImGui.getTextLineHeight()) - AVATAR_SIZE) * 0.5f);
        drawPlayerHead(ImGui.getWindowDrawList(), msg.senderName, p.x, headY, AVATAR_SIZE);
        ImGui.indent(AVATAR_INDENT);
        ImGui.pushStyleColor(ImGuiCol.Text, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.ACCENT)));
        paragraph(txt(msg.senderName + " - [" + msg.content + "]"));
        ImGui.popStyleColor();
        ImGui.unindent(AVATAR_INDENT);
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
            ImVec2 p = ImGui.getCursorScreenPos();
            float headY = p.y + (float) Math.floor((Math.max(AVATAR_SIZE, ImGui.getTextLineHeight()) - AVATAR_SIZE) * 0.5f);
            drawPlayerHead(ImGui.getWindowDrawList(), player, p.x, headY, AVATAR_SIZE);
            ImGui.setCursorPosX(ImGui.getCursorPosX() + AVATAR_INDENT);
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
