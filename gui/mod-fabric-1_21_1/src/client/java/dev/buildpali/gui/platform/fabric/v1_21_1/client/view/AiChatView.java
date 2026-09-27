package dev.buildpali.gui.platform.fabric.v1_21_1.client.view;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiSessionManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.Channel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.GroupChannelInfo;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.*;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 현대적 LLM + 마인크래프트 통합 옴니채팅 UI (1:1 귓속말 및 길드/파티/마을 그룹 채널 완벽 지원)
 */
public final class AiChatView {

    private static boolean listenerAttached = false;
    private static Runnable currentOnRebuild = null;

    private AiChatView() {}

    public static void build(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.clearChildren();
        content.gap(4);

        currentOnRebuild = onRebuild;
        OmniChatManager chatMgr = OmniChatManager.getInstance();
        AiSessionManager sessionMgr = AiSessionManager.getInstance();

        if (!listenerAttached) {
            chatMgr.addListener(() -> {
                if (currentOnRebuild != null) {
                    currentOnRebuild.run();
                }
            });
            listenerAttached = true;
        }

        Channel activeChannel = chatMgr.getActiveChannel();

        // ── 1. 상단 채널 탭 바 ──────────────────────────────────────
        FlowLayout tabBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        tabBar.surface(Surface.flat(0xFF1E1E24));
        tabBar.padding(Insets.of(2, 3, 2, 3));
        tabBar.gap(2);
        tabBar.verticalAlignment(VerticalAlignment.CENTER);

        // [ 🤖 AI ]
        tabBar.child(createChannelTab(Text.translatable("gui.omni_chat.tab.ai"), Channel.AI, activeChannel, chatMgr, onRebuild));
        // [ 💬 전체 ]
        tabBar.child(createChannelTab(Text.translatable("gui.omni_chat.tab.global"), Channel.GLOBAL, activeChannel, chatMgr, onRebuild));
        // [ 👥 그룹/귓말 ]
        int unreadWhispers = chatMgr.getTotalUnreadWhispers();
        Text whisperText = unreadWhispers > 0
                ? Text.translatable("gui.omni_chat.tab.dms_groups").append(Text.literal(" (" + unreadWhispers + ")"))
                : Text.translatable("gui.omni_chat.tab.dms_groups");
        tabBar.child(createChannelTab(whisperText, Channel.WHISPER, activeChannel, chatMgr, onRebuild));
        // [ 🌐 피드 ]
        tabBar.child(createChannelTab(Text.translatable("gui.omni_chat.tab.all"), Channel.ALL, activeChannel, chatMgr, onRebuild));

        FlowLayout tabSpacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        tabBar.child(tabSpacer);

        // 채널별 우측 액션 버튼
        if (activeChannel == Channel.AI) {
            var newChatBtn = Components.button(Text.translatable("gui.ai.chat.new_chat"), b -> {
                sessionMgr.clearHistory();
                if (onRebuild != null) onRebuild.run();
            });
            size(newChatBtn, Sizing.content(), Sizing.fixed(18));
            newChatBtn.renderer(ButtonComponent.Renderer.flat(0xFF2B2B36, 0xFF3B82F6, 0xFF1E1E24));
            newChatBtn.textShadow(false);
            tooltip(newChatBtn, Text.translatable("gui.ai.chat.new_chat"));
            tabBar.child(w(newChatBtn));

            var aiSetBtn = Components.button(Text.literal("⚙"), b -> {
                BuildPaliOwoMainScreen.openSettings(BuildPaliSettingsModal.CAT_AI);
            });
            size(aiSetBtn, Sizing.fixed(18), Sizing.fixed(18));
            aiSetBtn.renderer(ButtonComponent.Renderer.flat(0xFF2B2B36, 0xFFA855F7, 0xFF1E1E24));
            aiSetBtn.textShadow(false);
            tooltip(aiSetBtn, Text.translatable("gui.settings.cat.ai"));
            tabBar.child(w(aiSetBtn));
        } else if (activeChannel == Channel.WHISPER && (chatMgr.getSelectedWhisperPlayer() != null || chatMgr.getSelectedGroupId() != null)) {
            var backBtn = Components.button(Text.translatable("gui.omni_chat.whisper.back"), b -> {
                chatMgr.setSelectedWhisperPlayer(null);
                chatMgr.setSelectedGroupId(null);
                OmniChatChannelView.setEditingPrefix(false);
                if (onRebuild != null) onRebuild.run();
            });
            size(backBtn, Sizing.content(), Sizing.fixed(18));
            backBtn.renderer(ButtonComponent.Renderer.flat(0xFF2B2B36, 0xFF3B82F6, 0xFF1E1E24));
            backBtn.textShadow(false);
            tabBar.child(w(backBtn));

            if (chatMgr.getSelectedGroupId() != null) {
                String curPrefix = chatMgr.getEffectiveGroupPrefix(chatMgr.getSelectedGroupId()).trim();
                var prefixBtn = Components.button(Text.translatable("gui.omni_chat.group.prefix_btn", curPrefix), b -> {
                    OmniChatChannelView.toggleEditingPrefix();
                    if (onRebuild != null) onRebuild.run();
                });
                size(prefixBtn, Sizing.content(), Sizing.fixed(18));
                prefixBtn.renderer(ButtonComponent.Renderer.flat(0xFF065F46, 0xFF047857, 0xFF064E3B));
                prefixBtn.textShadow(false);
                tooltip(prefixBtn, Text.translatable("gui.omni_chat.group.prefix_title"));
                tabBar.child(w(prefixBtn));
            }
        } else if (activeChannel == Channel.GLOBAL || activeChannel == Channel.ALL) {
            boolean showFeedback = chatMgr.isShowCommandFeedback();
            Text filterText = showFeedback
                    ? Text.translatable("gui.omni_chat.filter.cmd_output_on")
                    : Text.translatable("gui.omni_chat.filter.cmd_output_off");
            var filterBtn = Components.button(filterText, b -> {
                chatMgr.toggleCommandFeedback();
                if (onRebuild != null) onRebuild.run();
            });
            size(filterBtn, Sizing.content(), Sizing.fixed(18));
            int fBg = showFeedback ? 0xFF065F46 : 0xFF374151;
            int fHover = showFeedback ? 0xFF047857 : 0xFF4B5563;
            filterBtn.renderer(ButtonComponent.Renderer.flat(fBg, fHover, 0xFF1F2937));
            filterBtn.textShadow(false);
            tabBar.child(w(filterBtn));
        }

        content.child(tabBar);

        if (activeChannel == Channel.WHISPER && chatMgr.getSelectedGroupId() != null && OmniChatChannelView.isEditingPrefix()) {
            content.child(OmniChatChannelView.buildGroupPrefixEditor(chatMgr, onRebuild));
        }

        // ── 2. 메시지 스트림 컨테이너 ──────────────────────────────
        FlowLayout messageStream = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        messageStream.surface(Surface.BLANK);
        messageStream.padding(Insets.of(2));
        messageStream.gap(5);

        switch (activeChannel) {
            case AI -> AiChatMessageStreamBuilder.buildAiStream(messageStream, sessionMgr);
            case GLOBAL -> AiChatMessageStreamBuilder.buildGlobalStream(messageStream, chatMgr);
            case WHISPER -> OmniChatChannelView.buildWhisperAndGroupStream(messageStream, chatMgr, onRebuild);
            case ALL -> AiChatMessageStreamBuilder.buildAllStream(messageStream, chatMgr);
        }

        ScrollContainer<FlowLayout> scrollContainer = Containers.verticalScroll(
                Sizing.fill(100),
                Sizing.fixed(180),
                messageStream
        );
        scrollContainer.surface(Surface.flat(0xFF141416));
        scrollContainer.padding(Insets.of(4));
        content.child(scrollContainer);

        // ── 3. AI 전용 빠른 추천 칩 (AI 채널일 때만 표시) ────────────
        if (activeChannel == Channel.AI) {
            FlowLayout quickChips = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
            quickChips.gap(3);
            AiChatMessageStreamBuilder.addQuickChip(quickChips, Text.translatable("gui.ai.chat.quick_prompt1").getString(), sessionMgr, onRebuild);
            AiChatMessageStreamBuilder.addQuickChip(quickChips, Text.translatable("gui.ai.chat.quick_prompt2").getString(), sessionMgr, onRebuild);
            content.child(quickChips);

            FlowLayout quickChips2 = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
            quickChips2.gap(3);
            AiChatMessageStreamBuilder.addQuickChip(quickChips2, Text.translatable("gui.ai.chat.quick_prompt3").getString(), sessionMgr, onRebuild);
            AiChatMessageStreamBuilder.addQuickChip(quickChips2, Text.translatable("gui.ai.chat.quick_prompt4").getString(), sessionMgr, onRebuild);
            content.child(quickChips2);
        }

        // ── 4. 자동완성 제안 팝오버 바 ───────────────────────────────
        FlowLayout suggestionsBox = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        suggestionsBox.gap(2);
        suggestionsBox.padding(Insets.of(1, 2, 1, 2));
        content.child(suggestionsBox);

        // ── 5. 하단 입력 바 (모드 배지 + 입력창 + 전송 버튼) ──────────
        FlowLayout inputBox = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        inputBox.surface(Surface.flat(0xFF1E1E24));
        inputBox.padding(Insets.of(2));
        inputBox.gap(3);
        inputBox.verticalAlignment(VerticalAlignment.CENTER);

        String modeBadgeText;
        int modeBadgeColor;
        String placeholder;

        if (activeChannel == Channel.AI) {
            modeBadgeText = Text.translatable("gui.omni_chat.mode.ai").getString();
            modeBadgeColor = 0xFF3B82F6;
            placeholder = Text.translatable("gui.omni_chat.placeholder.ai").getString();
        } else if (activeChannel == Channel.WHISPER) {
            if (chatMgr.getSelectedGroupId() != null) {
                GroupChannelInfo group = chatMgr.getGroupInfo(chatMgr.getSelectedGroupId());
                String gName = group != null ? Text.translatable(group.nameKey).getString() : chatMgr.getSelectedGroupId();
                String effectivePrefix = chatMgr.getEffectiveGroupPrefix(chatMgr.getSelectedGroupId()).trim();
                modeBadgeText = gName + " (" + effectivePrefix + ")";
                modeBadgeColor = 0xFF10B981;
                placeholder = Text.translatable("gui.omni_chat.placeholder.group", gName).getString();
            } else if (chatMgr.getSelectedWhisperPlayer() != null) {
                modeBadgeText = Text.translatable("gui.omni_chat.mode.whisper_to", chatMgr.getSelectedWhisperPlayer()).getString();
                modeBadgeColor = 0xFFF59E0B;
                placeholder = Text.translatable("gui.omni_chat.placeholder.whisper", chatMgr.getSelectedWhisperPlayer()).getString();
            } else {
                modeBadgeText = Text.translatable("gui.omni_chat.mode.select_target").getString();
                modeBadgeColor = 0xFF9CA3AF;
                placeholder = Text.translatable("gui.omni_chat.placeholder.select_target").getString();
            }
        } else {
            modeBadgeText = Text.translatable("gui.omni_chat.mode.global").getString();
            modeBadgeColor = 0xFF10B981;
            placeholder = Text.translatable("gui.omni_chat.placeholder.global").getString();
        }

        var modeBadge = Components.label(Text.literal("[" + modeBadgeText + "]"));
        modeBadge.color(Color.ofArgb(modeBadgeColor));
        inputBox.child(w(modeBadge));

        TextBoxComponent promptField = Components.textBox(Sizing.expand(), "");
        promptField.setPlaceholder(Text.literal(placeholder));
        size(promptField, Sizing.expand(), Sizing.fixed(20));

        final String capturedModeText = modeBadgeText;
        final int capturedModeColor = modeBadgeColor;

        promptField.onChanged().subscribe(val -> {
            AiChatInputController.updateAutoCompleteSuggestions(val, promptField.getCursor());
            if (val.startsWith("/")) {
                modeBadge.text(Text.literal("[" + Text.translatable("gui.omni_chat.mode.command").getString() + "]"));
                modeBadge.color(Color.ofArgb(0xFFA855F7));
            } else {
                modeBadge.text(Text.literal("[" + capturedModeText + "]"));
                modeBadge.color(Color.ofArgb(capturedModeColor));
            }
        });

        String prefilled = chatMgr.consumePrefilledText();
        if (prefilled != null) {
            promptField.setText(prefilled);
            promptField.setCursorToEnd(false);
        }
        if (chatMgr.consumeRequestFocus()) {
            promptField.setFocused(true);
        }

        AiChatInputController.bindInput(promptField, suggestionsBox, onRebuild);
        inputBox.child(w(promptField));

        var sendBtn = Components.button(Text.literal("➤"), b -> AiChatInputController.executeSendMessage(onRebuild));
        size(sendBtn, Sizing.fixed(22), Sizing.fixed(20));
        sendBtn.renderer(ButtonComponent.Renderer.flat(0xFF2563EB, 0xFF3B82F6, 0xFF1D4ED8));
        tooltip(sendBtn, Text.translatable("gui.ai.section.send"));
        inputBox.child(w(sendBtn));

        content.child(inputBox);
    }

    private static Component createChannelTab(Text label, Channel channel, Channel active, OmniChatManager mgr, Runnable onRebuild) {
        boolean isSelected = channel == active;
        var btn = Components.button(label, b -> {
            mgr.setActiveChannel(channel);
            if (onRebuild != null) onRebuild.run();
        });
        size(btn, Sizing.content(), Sizing.fixed(18));
        int bg = isSelected ? 0xFF3B82F6 : 0xFF24242C;
        int hover = isSelected ? 0xFF2563EB : 0xFF383844;
        btn.renderer(ButtonComponent.Renderer.flat(bg, hover, 0xFF18181E));
        btn.textShadow(false);
        return w(btn);
    }

    public static boolean isChatInputFocused() {
        return AiChatInputController.isChatInputFocused();
    }

    public static boolean handleChatInputKey(int keyCode, int scanCode, int modifiers) {
        return AiChatInputController.handleChatInputKey(keyCode, scanCode, modifiers);
    }
}
