package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiSessionManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.project.AiProject;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.project.AiProjectManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.project.AiSession;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.Channel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.GroupChannelInfo;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiInputTextFlags;
import imgui.flag.ImGuiKey;
import imgui.flag.ImGuiStyleVar;
import imgui.type.ImString;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;

import java.util.List;
import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.note;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.textTab;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Unified Right Dock chat panel combining AI threads and Minecraft global, whisper, group, and command channels.
 *
 * <p>Parts:</p>
 * <ul>
 *   <li>channel tabs (Agent, Global, Groups/DMs, Feed) and contextual tool strip</li>
 *   <li>auto-scrolling transcript dispatch to AI and Minecraft chat views</li>
 *   <li>context chip bar and Enter/history-enabled unified composer</li>
 * </ul>
 */
final class ImGuiAiPanel {

    private static final int INPUT_MAX = 512;

    private final ImString composerInput = new ImString("", INPUT_MAX);
    private final ImString groupPrefixInput = new ImString("", 32);
    private final ImGuiAiTranscript aiTranscript = new ImGuiAiTranscript();
    private final ImGuiMcChatView mcChatView = new ImGuiMcChatView();

    private boolean ctxBarOpen;
    private boolean forceScrollBottom;
    private int lastObservedCount = -1;
    private String lastObservedRoomKey = "";

    void draw() {
        draw(EditorState.get(), id -> {});
    }

    void draw(EditorState st, Consumer<String> openScreen) {
        AiSessionManager ai = AiSessionManager.getInstance();
        OmniChatManager chat = OmniChatManager.getInstance();

        drawChannelTabs(chat);
        drawChannelToolbar(ai, chat, openScreen);
        ImGui.separator();

        boolean showCtx = chat.getActiveChannel() == Channel.AI && ctxBarOpen;
        float footerH = showCtx ? 56f : 32f;
        float availH = Math.max(80f, ImGui.getContentRegionAvail().y - footerH);

        String roomKey = activeRoomKey(chat);
        int currentCount = currentMessageCount(ai, chat);
        boolean roomChanged = !roomKey.equals(lastObservedRoomKey);
        boolean newMessages = currentCount != lastObservedCount;

        if (ImGui.beginChild("##omni_transcript", 0f, availH, false)) {
            boolean nearBottom = ImGui.getScrollY() >= ImGui.getScrollMaxY() - 24f;
            switch (chat.getActiveChannel()) {
                case AI -> aiTranscript.drawAiSession(ai, chat);
                case GLOBAL -> mcChatView.drawMessages(chat.getGlobalMessages(), chat);
                case WHISPER -> {
                    if (chat.getSelectedGroupId() != null) {
                        mcChatView.drawMessages(chat.getGroupMessages(chat.getSelectedGroupId()), chat);
                    } else if (chat.getSelectedWhisperPlayer() != null) {
                        mcChatView.drawMessages(chat.getWhisperMessages(chat.getSelectedWhisperPlayer()), chat);
                    } else {
                        mcChatView.drawRoomsLobby(chat);
                    }
                }
                case ALL -> aiTranscript.drawUnifiedFeed(ai, chat, mcChatView);
            }
            if (forceScrollBottom || roomChanged || (newMessages && nearBottom)) {
                ImGui.setScrollHereY(1.0f);
                forceScrollBottom = false;
            }
        }
        ImGuiFit.endChild();

        lastObservedRoomKey = roomKey;
        lastObservedCount = currentCount;

        if (showCtx) {
            drawContextChips(st, chat);
        }
        drawComposer(ai, chat);
    }

    private void drawChannelTabs(OmniChatManager chat) {
        Channel active = chat.getActiveChannel();
        ImGui.pushStyleVar(ImGuiStyleVar.FramePadding, 3f, ImGui.getStyle().getFramePaddingY());
        if (textTab(tr("gui.omni_chat.tab.ai") + "##oc_tab_ai", active == Channel.AI, false, null)) {
            chat.setActiveChannel(Channel.AI);
        }
        ImGui.sameLine(0, 3f);
        if (textTab(tr("gui.omni_chat.tab.global") + "##oc_tab_gl", active == Channel.GLOBAL, false, null)) {
            chat.setActiveChannel(Channel.GLOBAL);
        }
        ImGui.sameLine(0, 3f);
        int unread = chat.getTotalUnreadWhispers();
        String groupLabel = tr("gui.omni_chat.tab.dms_groups") + (unread > 0 ? "(" + unread + ")" : "");
        if (textTab(groupLabel + "##oc_tab_dm", active == Channel.WHISPER, false, null)) {
            chat.setActiveChannel(Channel.WHISPER);
        }
        if (ImGui.isItemHovered()) {
            ImGuiWidgets.tooltip(tr("gui.omni_chat.tab.dms_groups"), tr("gui.omni_chat.tab.dms_groups_tip"));
        }
        ImGui.sameLine(0, 3f);
        if (textTab(tr("gui.omni_chat.tab.all") + "##oc_tab_all", active == Channel.ALL, false, null)) {
            chat.setActiveChannel(Channel.ALL);
        }
        ImGui.popStyleVar();
    }

    private void drawChannelToolbar(AiSessionManager ai, OmniChatManager chat, Consumer<String> openScreen) {
        switch (chat.getActiveChannel()) {
            case AI -> drawAiToolbar(ai, openScreen);
            case GLOBAL, ALL -> drawFeedToolbar(chat);
            case WHISPER -> drawWhisperToolbar(chat);
        }
    }

    private void drawAiToolbar(AiSessionManager ai, Consumer<String> openScreen) {
        AiProjectManager pm = AiProjectManager.getInstance();
        AiSession session = pm.getActiveSession();
        String title = session != null && session.getTitle() != null ? session.getTitle() : tr("gui.ai.session.default_title");
        if (title.length() > 16) title = title.substring(0, 15) + "..";

        if (smallButton(txt(title) + "##oc_thread")) {
            ImGui.openPopup("##oc_thread_pop");
        }
        if (ImGui.isItemHovered()) {
            ImGuiWidgets.tooltip(tr("gui.ai.session.switch_tip", session != null ? session.getTitle() : title), null);
        }
        if (ImGuiFit.beginPopup("##oc_thread_pop")) {
            AiProject project = pm.getActiveProject();
            if (project != null) {
                List<AiSession> sessions = project.getSessions();
                for (int i = 0; i < sessions.size(); i++) {
                    AiSession s = sessions.get(i);
                    boolean current = session != null && s.getId().equals(session.getId());
                    if (ImGui.menuItem(txt(s.getTitle()) + "##thr_" + i, "", current)) {
                        pm.selectSession(s.getId());
                        forceScrollBottom = true;
                    }
                }
                ImGui.separator();
            }
            if (ImGui.menuItem(tr("gui.ai.session.new_thread") + "##thr_new")) {
                pm.createSession(tr("gui.ai.session.default_title"));
                forceScrollBottom = true;
            }
            ImGuiFit.endPopup();
        }

        ImGui.sameLine(0, 4f);
        if (iconTile("##oc_new_chat", GuiIconResources.icon16("chat_new"), 18f, tr("gui.ai.chat.new_chat"), null, false)) {
            pm.createSession(tr("gui.ai.session.default_title"));
            forceScrollBottom = true;
        }
        ImGui.sameLine(0, 3f);
        if (iconTile("##oc_ctx_tog", GuiIconResources.icon16("tag"), 18f, tr("gui.ai.ctx.toggle_tip"), null, ctxBarOpen)) {
            ctxBarOpen = !ctxBarOpen;
        }
        ImGui.sameLine(0, 3f);
        if (iconTile("##oc_ai_cfg", GuiIconResources.icon16("settings"), 18f, tr("gui.menu.settings"), null, false)) {
            openScreen.accept(EditorScreenId.SETTINGS.id);
        }
        if (ai.isProcessing()) {
            ImGui.sameLine(0, 6f);
            note(tr("gui.ai.chat.thinking"));
        }
    }

    private static void drawFeedToolbar(OmniChatManager chat) {
        boolean showCmd = chat.isShowCommandFeedback();
        String tip = tr(showCmd ? "gui.omni_chat.filter.cmd_output_on" : "gui.omni_chat.filter.cmd_output_off");
        if (iconTile("##oc_cmd_fb", GuiIconResources.icon16("command"), 18f, tip, null, showCmd)) {
            chat.toggleCommandFeedback();
        }
    }

    private void drawWhisperToolbar(OmniChatManager chat) {
        String groupId = chat.getSelectedGroupId();
        String player = chat.getSelectedWhisperPlayer();
        if (groupId == null && player == null) {
            note(tr("gui.omni_chat.tab.dms_groups_tip"));
            return;
        }
        if (smallButton(tr("gui.omni_chat.whisper.back") + "##oc_wh_back")) {
            chat.setSelectedGroupId(null);
            chat.setSelectedWhisperPlayer(null);
            return;
        }
        ImGui.sameLine(0, 6f);
        if (groupId != null) {
            GroupChannelInfo info = chat.getGroupInfo(groupId);
            String name = info != null ? tr(info.nameKey) : groupId;
            ImGui.textUnformatted(txt(name));
            ImGui.sameLine(0, 6f);
            String prefix = chat.getEffectiveGroupPrefix(groupId).trim();
            if (smallButton(tr("gui.omni_chat.group.prefix_btn", prefix) + "##oc_pref_btn")) {
                groupPrefixInput.set(chat.getEffectiveGroupPrefix(groupId));
                ImGui.openPopup("##oc_grp_prefix");
            }
            mcChatView.drawGroupPrefixPopup(chat, groupId, groupPrefixInput);
        } else {
            ImVec2 p = ImGui.getCursorScreenPos();
            float headY = p.y + (float) Math.floor((Math.max(ImGuiMcChatView.AVATAR_SIZE, ImGui.getTextLineHeight()) - ImGuiMcChatView.AVATAR_SIZE) * 0.5f);
            ImGuiMcChatView.drawPlayerHead(ImGui.getWindowDrawList(), player, p.x, headY, ImGuiMcChatView.AVATAR_SIZE);
            ImGui.setCursorPosX(ImGui.getCursorPosX() + ImGuiMcChatView.AVATAR_INDENT);
            ImGui.textUnformatted(txt(player));
        }
    }

    private void drawContextChips(EditorState st, OmniChatManager chat) {
        if (smallButton(tr("gui.ai.ctx.selection_pill") + "##ctx_sel")) {
            appendToken(formatSelectionToken(st), chat);
        }
        if (ImGui.isItemHovered()) ImGuiWidgets.tooltip(tr("gui.ai.ctx.selection_pill"), tr("gui.ai.ctx.selection_tip"));
        ImGui.sameLine(0, 3f);
        if (smallButton(tr("gui.ai.ctx.material_pill") + "##ctx_mat")) {
            appendToken(tr("gui.ai.context.material_fmt", CurrentMaterial.get()), chat);
        }
        if (ImGui.isItemHovered()) ImGuiWidgets.tooltip(tr("gui.ai.ctx.material_pill"), tr("gui.ai.ctx.material_tip"));
        ImGui.sameLine(0, 3f);
        if (smallButton(tr("gui.ai.ctx.pos_pill") + "##ctx_pos")) {
            appendToken(formatPosToken(), chat);
        }
        if (ImGui.isItemHovered()) ImGuiWidgets.tooltip(tr("gui.ai.ctx.pos_pill"), tr("gui.ai.ctx.pos_tip"));
        ImGui.sameLine(0, 3f);
        if (smallButton(tr("gui.ai.ctx.cmd_pill") + "##ctx_cmd")) {
            composerInput.set("/bp ");
            chat.requestFocus();
        }
        if (ImGui.isItemHovered()) ImGuiWidgets.tooltip(tr("gui.ai.ctx.cmd_pill"), tr("gui.ai.ctx.cmd_tip"));
    }

    private void appendToken(String token, OmniChatManager chat) {
        if (token == null || token.isBlank()) return;
        String current = composerInput.get();
        String next = current.isBlank() ? token + " " : current.trim() + " " + token + " ";
        composerInput.set(next.length() > INPUT_MAX ? next.substring(0, INPUT_MAX) : next);
        chat.requestFocus();
    }

    private static String formatSelectionToken(EditorState st) {
        if (st != null && st.selectionPos1 != null && st.selectionPos2 != null) {
            BlockPos p1 = st.selectionPos1, p2 = st.selectionPos2;
            String size = (Math.abs(p2.getX() - p1.getX()) + 1) + "x"
                    + (Math.abs(p2.getY() - p1.getY()) + 1) + "x"
                    + (Math.abs(p2.getZ() - p1.getZ()) + 1);
            return tr("gui.ai.context.selection_fmt", size,
                    p1.getX() + "," + p1.getY() + "," + p1.getZ(),
                    p2.getX() + "," + p2.getY() + "," + p2.getZ());
        }
        return "@selection";
    }

    private static String formatPosToken() {
        BlockHitResult hit = ViewportRaycastManager.previewHit();
        BlockPos pos = hit != null ? hit.getBlockPos() : null;
        if (pos == null) {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc != null && mc.player != null) pos = mc.player.getBlockPos();
        }
        if (pos != null) {
            return tr("gui.ai.context.pos_fmt", pos.getX() + ", " + pos.getY() + ", " + pos.getZ());
        }
        return "@pos";
    }

    private void drawComposer(AiSessionManager ai, OmniChatManager chat) {
        String prefill = chat.consumePrefilledText();
        if (prefill != null) {
            composerInput.set(prefill.length() > INPUT_MAX ? prefill.substring(0, INPUT_MAX) : prefill);
        }

        boolean needsTarget = chat.getActiveChannel() == Channel.WHISPER
                && chat.getSelectedGroupId() == null
                && chat.getSelectedWhisperPlayer() == null;

        if (needsTarget) ImGui.beginDisabled();
        float inputW = Math.max(60f, ImGui.getContentRegionAvail().x - 52f);
        ImGui.setNextItemWidth(inputW);
        if (chat.consumeRequestFocus() && !needsTarget) {
            ImGui.setKeyboardFocusHere();
        }
        boolean enterPressed = ImGui.inputTextWithHint("##omni_in", resolvePlaceholder(chat), composerInput,
                ImGuiInputTextFlags.EnterReturnsTrue);

        if (ImGui.isItemActive()) {
            if (ImGui.isKeyPressed(ImGuiKey.UpArrow)) {
                String prev = chat.recallPreviousInput(composerInput.get());
                if (prev != null) {
                    composerInput.set(prev);
                    ImGui.setWindowFocus();
                    chat.requestFocus();
                }
            } else if (ImGui.isKeyPressed(ImGuiKey.DownArrow)) {
                String next = chat.recallNextInput();
                if (next != null) {
                    composerInput.set(next);
                    ImGui.setWindowFocus();
                    chat.requestFocus();
                }
            }
        }

        ImGui.sameLine(0, 4f);
        boolean sendClicked = iconTile("##omni_send", GuiIconResources.icon16("play"), 20f,
                tr("gui.panel.ai.send"), null, chat.getActiveChannel() == Channel.AI && ai.isProcessing());
        if (needsTarget) ImGui.endDisabled();

        if (!needsTarget && (enterPressed || sendClicked)) {
            String text = composerInput.get().trim();
            if (!text.isEmpty()) {
                chat.sendMessage(text);
                composerInput.set("");
                forceScrollBottom = true;
                if (enterPressed) chat.requestFocus();
            }
        }

        ImGui.sameLine(0, 4f);
        if (iconTile("##omni_clr", GuiIconResources.icon16("trash"), 20f, tr("gui.panel.ai.clear_chat"), null, false)) {
            chat.clearActiveChannel();
        }
    }

    private static String resolvePlaceholder(OmniChatManager chat) {
        return switch (chat.getActiveChannel()) {
            case AI -> tr("gui.omni_chat.placeholder.ai");
            case GLOBAL, ALL -> tr("gui.omni_chat.placeholder.global");
            case WHISPER -> {
                if (chat.getSelectedGroupId() != null) {
                    GroupChannelInfo info = chat.getGroupInfo(chat.getSelectedGroupId());
                    yield tr("gui.omni_chat.placeholder.group", info != null ? tr(info.nameKey) : chat.getSelectedGroupId());
                }
                if (chat.getSelectedWhisperPlayer() != null) {
                    yield tr("gui.omni_chat.placeholder.whisper", chat.getSelectedWhisperPlayer());
                }
                yield tr("gui.omni_chat.placeholder.select_target");
            }
        };
    }

    private static String activeRoomKey(OmniChatManager chat) {
        return chat.getActiveChannel().name() + ":" + chat.getSelectedGroupId() + ":" + chat.getSelectedWhisperPlayer();
    }

    private static int currentMessageCount(AiSessionManager ai, OmniChatManager chat) {
        return switch (chat.getActiveChannel()) {
            case AI -> ai.getMessages().size();
            case GLOBAL -> chat.getGlobalMessages().size();
            case ALL -> ai.getMessages().size() + chat.getAllMessages().size();
            case WHISPER -> {
                if (chat.getSelectedGroupId() != null) yield chat.getGroupMessages(chat.getSelectedGroupId()).size();
                if (chat.getSelectedWhisperPlayer() != null) yield chat.getWhisperMessages(chat.getSelectedWhisperPlayer()).size();
                yield 0;
            }
        };
    }
}
