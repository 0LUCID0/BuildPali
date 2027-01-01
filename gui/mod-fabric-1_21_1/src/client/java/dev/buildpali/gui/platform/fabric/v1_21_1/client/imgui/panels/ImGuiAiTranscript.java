package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.common.ai.AiChatMessage;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiSessionManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.AiStructureGhostPreview;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiCol;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.note;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.paragraph;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.primaryButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.secondaryButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Renders AI conversation turns (bubbles, progress, approval controls, copyable/runnable commands) and the unified AI + Minecraft timeline feed.
 */
final class ImGuiAiTranscript {

    private static final int COLLAPSED_COMMAND_LIMIT = 3;

    private final Set<String> expandedCommandTurns = new HashSet<>();

    void drawAiSession(AiSessionManager ai, OmniChatManager chat) {
        List<AiChatMessage> messages = ai.getMessages();
        if (messages.isEmpty()) {
            note(tr("gui.panel.ai.welcome"));
            return;
        }
        for (int i = 0; i < messages.size(); i++) {
            drawAiMessage(messages.get(i), chat, false, i);
        }
    }

    /**
     * Merges AI turns and Minecraft chat messages chronologically so the Feed tab acts as a true unified timeline.
     */
    void drawUnifiedFeed(AiSessionManager ai, OmniChatManager chat, ImGuiMcChatView mcView) {
        List<AiChatMessage> aiMsgs = ai.getMessages();
        List<OmniChatManager.ChatMessage> mcMsgs = chat.getAllMessages();

        record Entry(long timeMs, int order, AiChatMessage aiMsg, OmniChatManager.ChatMessage mcMsg) {}

        List<Entry> merged = new ArrayList<>(aiMsgs.size() + mcMsgs.size());
        int seq = 0;
        for (AiChatMessage m : aiMsgs) {
            // Skip synthetic welcome-only system lines when Minecraft chat already has content
            if (m.role == AiChatMessage.Role.SYSTEM && aiMsgs.size() == 1 && !mcMsgs.isEmpty()) continue;
            merged.add(new Entry(m.createdAtMs, seq++, m, null));
        }
        for (OmniChatManager.ChatMessage m : mcMsgs) {
            if (!chat.isShowCommandFeedback() && m.type == OmniChatManager.MessageType.COMMAND_OUTPUT) continue;
            merged.add(new Entry(m.createdAtMs, seq++, null, m));
        }

        if (merged.isEmpty()) {
            note(tr("gui.ai.chat.empty_desc"));
            return;
        }

        merged.sort(Comparator.comparingLong(Entry::timeMs).thenComparingInt(Entry::order));
        for (int i = 0; i < merged.size(); i++) {
            Entry e = merged.get(i);
            if (e.aiMsg != null) {
                drawAiMessage(e.aiMsg, chat, true, i);
            } else {
                mcView.drawSingleMessage(e.mcMsg, chat, i);
            }
        }
    }

    void drawAiMessage(AiChatMessage msg, OmniChatManager chat, boolean showBadge, int idx) {
        String said = msg.content == null ? "" : msg.content;
        boolean asked = msg.role == AiChatMessage.Role.USER;
        String turnKey = msg.resolvedTurnKey() + "_" + idx;

        if (asked) {
            drawUserBubble(said, msg.timestamp);
        } else if (msg.isError) {
            if (showBadge) drawAiHeader(msg.timestamp);
            ImGui.pushStyleColor(ImGuiCol.Text, ImGuiThemeBridge.abgr(EditorStyle.semanticDangerText()));
            paragraph(txt(said));
            ImGui.popStyleColor();
        } else if (msg.isThinking || msg.role == AiChatMessage.Role.SYSTEM) {
            if (!said.isEmpty()) {
                if (showBadge && msg.isThinking) drawAiHeader(msg.timestamp);
                note(txt(said));
            }
        } else if (!said.isEmpty()) {
            if (showBadge) drawAiHeader(msg.timestamp);
            paragraph(txt(said));
        }

        if (msg.hasStatus()) {
            note(txt(msg.statusText));
        }

        if (msg.hasProgress()) {
            float frac = Math.max(0f, Math.min(1f, (float) msg.progressCurrent / Math.max(1, msg.progressTotal)));
            ImGui.progressBar(frac, Math.max(60f, ImGui.getContentRegionAvailX()), 12f,
                    msg.progressCurrent + "/" + msg.progressTotal);
        }

        if (msg.pendingApproval) {
            drawApprovalRow(chat, turnKey);
        }

        if (msg.hasCommands()) {
            drawCommandsBlock(msg, chat, turnKey);
        }

        ImGui.dummy(0f, 4f);
    }

    private static void drawUserBubble(String said, String timestamp) {
        float w = Math.max(40f, ImGui.getContentRegionAvailX());
        String shown = ImGuiWidgets.wrapped(txt(said), w - 10f);
        float h = ImGui.calcTextSize(shown).y + 6f;
        ImVec2 p = ImGui.getCursorScreenPos();
        ImGui.getWindowDrawList().addRectFilled(p.x, p.y, p.x + w, p.y + h,
                ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.PILL_BG)), 3f);
        ImGui.getWindowDrawList().addText(p.x + 5f, p.y + 3f, ImGui.getColorU32(ImGuiCol.Text), shown);
        ImGui.dummy(w, h);
        if (ImGui.isItemHovered() && timestamp != null && !timestamp.isBlank()) {
            ImGuiWidgets.tooltip(tr("gui.panel.ai.user_prefix").replace(":", "").trim(), timestamp);
        }
    }

    private static void drawAiHeader(String timestamp) {
        String header = tr("gui.ai.chat.ai_badge") + (timestamp != null && !timestamp.isBlank() ? "  " + timestamp : "");
        ImGui.pushStyleColor(ImGuiCol.Text, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.ACCENT)));
        ImGui.textUnformatted(txt(header));
        ImGui.popStyleColor();
    }

    private static void drawApprovalRow(OmniChatManager chat, String turnKey) {
        note(tr("gui.ai.chat.awaiting_approval"));
        if (primaryButton(tr("gui.ai.chat.approve") + "##ai_app_" + turnKey, "/bp ai approve")) {
            chat.runCommand("/bp ai approve");
        }
        ImGui.sameLine(0, 6f);
        if (secondaryButton(tr("gui.ai.chat.reject") + "##ai_rej_" + turnKey)) {
            chat.runCommand("/bp ai reject");
        }
    }

    private void drawCommandsBlock(AiChatMessage msg, OmniChatManager chat, String turnKey) {
        List<String> cmds = msg.commands;
        note(tr("gui.ai.chat.commands_count", cmds.size()));

        if (iconTile("##ai_prev_" + turnKey, GuiIconResources.icon16("ghost"), 18f,
                tr("gui.ai.chat.preview_3d"), null, AiStructureGhostPreview.isActive())) {
            int blocks = AiStructureGhostPreview.previewCommands(cmds, null);
            EditorState.get().showToast(tr("gui.ai.chat.preview_toast", String.valueOf(blocks)), false);
        }
        ImGui.sameLine(0, 3f);
        if (iconTile("##ai_copy_all_" + turnKey, GuiIconResources.icon16("copy"), 18f,
                tr("gui.ai.chat.copy_commands"), null, false)) {
            MinecraftClient.getInstance().keyboard.setClipboard(String.join("\n", cmds));
            EditorState.get().showToast(tr("gui.ai.chat.copied"), false);
        }
        ImGui.sameLine(0, 3f);
        if (iconTile("##ai_run_all_" + turnKey, GuiIconResources.icon16("play"), 18f,
                tr("gui.ai.chat.run_commands"), null, false)) {
            for (String cmd : cmds) {
                chat.runCommand(cmd);
            }
            EditorState.get().showToast(tr("gui.ai.chat.executed_toast"), false);
        }

        boolean expanded = expandedCommandTurns.contains(turnKey);
        int limit = expanded ? cmds.size() : Math.min(cmds.size(), COLLAPSED_COMMAND_LIMIT);
        for (int i = 0; i < limit; i++) {
            String command = cmds.get(i);
            if (ImGuiWidgets.listRow(command, "##ai_cmd_" + turnKey + "_" + i, false)) {
                MinecraftClient.getInstance().keyboard.setClipboard(command);
                EditorState.get().showToast(tr("gui.toast.copied", command), false);
            }
            if (ImGui.isItemHovered()) {
                ImGuiWidgets.tooltip(command, tr("gui.status.cmd_copy_tip"));
            }
            if (ImGuiFit.beginPopupContextItem("##ai_cmd_ctx_" + turnKey + "_" + i)) {
                if (ImGui.menuItem(tr("gui.omni_chat.cmd.copy"))) {
                    MinecraftClient.getInstance().keyboard.setClipboard(command);
                    EditorState.get().showToast(tr("gui.omni_chat.cmd.copied_toast"), false);
                }
                if (ImGui.menuItem(tr("gui.omni_chat.cmd.rerun"))) {
                    chat.runCommand(command);
                    String stripped = command.startsWith("/") ? command.substring(1) : command;
                    EditorState.get().showToast(tr("gui.omni_chat.cmd.rerun_toast", stripped), false);
                }
                ImGuiFit.endPopup();
            }
        }

        if (cmds.size() > COLLAPSED_COMMAND_LIMIT) {
            String label = expanded
                    ? tr("gui.ai.chat.commands_collapse")
                    : tr("gui.ai.chat.commands_show_more", cmds.size() - COLLAPSED_COMMAND_LIMIT);
            if (smallButton(label + "##ai_cmd_more_" + turnKey)) {
                if (expanded) expandedCommandTurns.remove(turnKey);
                else expandedCommandTurns.add(turnKey);
            }
        }
    }
}
