package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.common.ai.AiChatMessage;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiSessionManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiCol;
import imgui.type.ImString;
import net.minecraft.client.MinecraftClient;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Renders the Right Dock AI chat transcript, copyable generated commands, and prompt composer.
 */
final class ImGuiAiPanel {

    private final ImString aiInput = new ImString("", 512);

    /** One turn of the talk: what the user asked on a tinted ground, answers plain, notices muted, failures in the danger colour. */
    private static void drawAiMessage(AiChatMessage msg) {
        String said = msg.content == null ? "" : msg.content;
        boolean asked = msg.role == AiChatMessage.Role.USER;
        if (asked) {
            float w = ImGui.getContentRegionAvailX();
            String shown = ImGuiWidgets.wrapped(txt(said), w - 10f);
            float h = ImGui.calcTextSize(shown).y + 6f;
            ImVec2 p = ImGui.getCursorScreenPos();
            ImGui.getWindowDrawList().addRectFilled(p.x, p.y, p.x + w, p.y + h,
                ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.PILL_BG)), 3f);
            ImGui.getWindowDrawList().addText(p.x + 5f, p.y + 3f, ImGui.getColorU32(ImGuiCol.Text), shown);
            ImGui.dummy(w, h);
        } else if (msg.isError) {
            ImGui.pushStyleColor(ImGuiCol.Text, ImGuiThemeBridge.abgr(EditorStyle.semanticDangerText()));
            ImGuiWidgets.paragraph(txt(said));
            ImGui.popStyleColor();
        } else if (msg.isThinking || msg.role == AiChatMessage.Role.SYSTEM) {
            if (!said.isEmpty()) ImGuiWidgets.note(txt(said));
        } else if (!said.isEmpty()) {
            ImGuiWidgets.paragraph(txt(said));
        }
        if (msg.hasStatus()) ImGuiWidgets.note(txt(msg.statusText));
        for (int i = 0; msg.commands != null && i < msg.commands.size(); i++) {
            String command = msg.commands.get(i);
            if (ImGuiWidgets.listRow(command, "##ai_cmd_" + msg.jobId + "_" + i, false)) {
                MinecraftClient.getInstance().keyboard.setClipboard(command);
                EditorState.get().showToast(tr("gui.toast.copied", command), false);
            }
            if (ImGui.isItemHovered()) ImGuiWidgets.tooltip(command, tr("gui.status.cmd_copy_tip"));
        }
        ImGui.dummy(0f, 4f);
    }

    void draw() {
        AiSessionManager ai = AiSessionManager.getInstance();
        float availH = Math.max(80f, ImGui.getContentRegionAvail().y - 34f);
        if (ImGui.beginChild("##ai_hist", 0f, availH, false)) {
            if (ai.getMessages().isEmpty()) ImGuiWidgets.note(tr("gui.panel.ai.welcome"));
            for (AiChatMessage msg : ai.getMessages()) drawAiMessage(msg);
        }
        ImGuiFit.endChild();

        float inputW = Math.max(60f, ImGui.getContentRegionAvail().x - 52f);
        ImGui.setNextItemWidth(inputW);
        ImGui.inputTextWithHint("##ai_in", tr("gui.ai.placeholder"), aiInput);
        ImGui.sameLine(0, 4f);
        if (iconTile("##ai_send", GuiIconResources.icon16("play"), 20f, tr("gui.panel.ai.send"), null, ai.isProcessing())) {
            String prompt = aiInput.get().trim();
            if (!prompt.isEmpty()) {
                ai.submitPrompt(prompt);
                aiInput.set("");
            }
        }
        ImGui.sameLine(0, 4f);
        if (iconTile("##ai_clr", GuiIconResources.icon16("trash"), 20f, tr("gui.panel.ai.clear_chat"), null, false)) {
            ai.clearHistory();
        }
    }
}
