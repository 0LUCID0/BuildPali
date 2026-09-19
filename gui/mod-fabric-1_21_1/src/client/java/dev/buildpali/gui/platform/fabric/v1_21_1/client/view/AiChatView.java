package dev.buildpali.gui.platform.fabric.v1_21_1.client.view;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiChatMessage;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiSessionManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.CommandAutoCompleteHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.CommandAutoCompleteHelper.SuggestionItem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.Channel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.ChatMessage;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.GroupChannelInfo;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.MessageType;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

/**
 * 현대적 LLM + 마인크래프트 통합 옴니채팅 UI (1:1 귓속말 및 길드/파티/마을 그룹 채널 완벽 지원)
 */
public final class AiChatView {

    private static TextBoxComponent currentPromptField = null;
    private static FlowLayout currentSuggestionsBox = null;
    private static boolean isEditingPrefix = false;
    private static Runnable currentOnRebuild = null;
    private static List<SuggestionItem> activeSuggestions = new ArrayList<>();
    private static boolean listenerAttached = false;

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
                BuildPaliOwoMainScreen.openSettings(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal.CAT_AI);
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
                isEditingPrefix = false;
                if (onRebuild != null) onRebuild.run();
            });
            size(backBtn, Sizing.content(), Sizing.fixed(18));
            backBtn.renderer(ButtonComponent.Renderer.flat(0xFF2B2B36, 0xFF3B82F6, 0xFF1E1E24));
            backBtn.textShadow(false);
            tabBar.child(w(backBtn));

            if (chatMgr.getSelectedGroupId() != null) {
                String curPrefix = chatMgr.getEffectiveGroupPrefix(chatMgr.getSelectedGroupId()).trim();
                var prefixBtn = Components.button(Text.translatable("gui.omni_chat.group.prefix_btn", curPrefix), b -> {
                    isEditingPrefix = !isEditingPrefix;
                    if (onRebuild != null) onRebuild.run();
                });
                size(prefixBtn, Sizing.content(), Sizing.fixed(18));
                prefixBtn.renderer(ButtonComponent.Renderer.flat(0xFF065F46, 0xFF047857, 0xFF064E3B));
                prefixBtn.textShadow(false);
                tooltip(prefixBtn, Text.translatable("gui.omni_chat.group.prefix_title"));
                tabBar.child(w(prefixBtn));
            }
        } else if (activeChannel == Channel.GLOBAL || activeChannel == Channel.ALL) {
            // 명령어 피드백 표시/숨김 토글 버튼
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

        if (activeChannel == Channel.WHISPER && chatMgr.getSelectedGroupId() != null && isEditingPrefix) {
            content.child(buildGroupPrefixEditor(chatMgr, onRebuild));
        }

        // ── 2. 메시지 스트림 컨테이너 ──────────────────────────────
        FlowLayout messageStream = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        messageStream.surface(Surface.BLANK);
        messageStream.padding(Insets.of(2));
        messageStream.gap(5);

        switch (activeChannel) {
            case AI -> buildAiStream(messageStream, sessionMgr);
            case GLOBAL -> buildGlobalStream(messageStream, chatMgr);
            case WHISPER -> buildWhisperAndGroupStream(messageStream, chatMgr, onRebuild);
            case ALL -> buildAllStream(messageStream, chatMgr, sessionMgr);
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
            addQuickChip(quickChips, Text.translatable("gui.ai.chat.quick_prompt1").getString(), sessionMgr, onRebuild);
            addQuickChip(quickChips, Text.translatable("gui.ai.chat.quick_prompt2").getString(), sessionMgr, onRebuild);
            content.child(quickChips);

            FlowLayout quickChips2 = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
            quickChips2.gap(3);
            addQuickChip(quickChips2, Text.translatable("gui.ai.chat.quick_prompt3").getString(), sessionMgr, onRebuild);
            addQuickChip(quickChips2, Text.translatable("gui.ai.chat.quick_prompt4").getString(), sessionMgr, onRebuild);
            content.child(quickChips2);
        }

        // ── 4. 자동완성 제안 팝오버 바 ───────────────────────────────
        currentSuggestionsBox = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        currentSuggestionsBox.gap(2);
        currentSuggestionsBox.padding(Insets.of(1, 2, 1, 2));
        content.child(currentSuggestionsBox);

        // ── 5. 하단 입력 바 (모드 배지 + 입력창 + 전송 버튼) ──────────
        FlowLayout inputBox = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        inputBox.surface(Surface.flat(0xFF1E1E24));
        inputBox.padding(Insets.of(2));
        inputBox.gap(3);
        inputBox.verticalAlignment(VerticalAlignment.CENTER);

        // 모드 배지 라벨 및 색상 계산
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
                modeBadgeColor = 0xFF10B981; // Green for group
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

        // 입력 텍스트박스
        currentPromptField = Components.textBox(Sizing.expand(), "");
        currentPromptField.setPlaceholder(Text.literal(placeholder));
        size(currentPromptField, Sizing.expand(), Sizing.fixed(20));

        final String capturedModeText = modeBadgeText;
        final int capturedModeColor = modeBadgeColor;

        currentPromptField.onChanged().subscribe(val -> {
            updateAutoCompleteSuggestions(val, currentPromptField.getCursor());
            if (val.startsWith("/")) {
                modeBadge.text(Text.literal("[" + Text.translatable("gui.omni_chat.mode.command").getString() + "]"));
                modeBadge.color(Color.ofArgb(0xFFA855F7));
            } else {
                modeBadge.text(Text.literal("[" + capturedModeText + "]"));
                modeBadge.color(Color.ofArgb(capturedModeColor));
            }
        });

        // prefilled 텍스트 및 포커스 요청 반영
        String prefilled = chatMgr.consumePrefilledText();
        if (prefilled != null) {
            currentPromptField.setText(prefilled);
            currentPromptField.setCursorToEnd(false);
        }
        if (chatMgr.consumeRequestFocus()) {
            currentPromptField.setFocused(true);
        }

        inputBox.child(w(currentPromptField));

        // 전송 버튼
        var sendBtn = Components.button(Text.literal("➤"), b -> executeSendMessage(onRebuild));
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

    private static void executeSendMessage(Runnable onRebuild) {
        if (currentPromptField == null) return;
        String text = currentPromptField.getText();
        if (text != null && !text.isBlank()) {
            OmniChatManager.getInstance().sendMessage(text.trim());
            currentPromptField.setText("");
            activeSuggestions.clear();
            if (currentSuggestionsBox != null) currentSuggestionsBox.clearChildren();
            if (onRebuild != null) onRebuild.run();
        }
    }

    public static boolean isChatInputFocused() {
        return currentPromptField != null && currentPromptField.isFocused();
    }

    /**
     * 키 입력 시 Enter, Tab 자동완성 처리
     */
    public static boolean handleChatInputKey(int keyCode, int scanCode, int modifiers) {
        if (!isChatInputFocused()) {
            return false;
        }

        // Enter: 전송
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            executeSendMessage(currentOnRebuild);
            return true;
        }

        // Tab: 자동완성 적용
        if (keyCode == GLFW.GLFW_KEY_TAB) {
            if (!activeSuggestions.isEmpty()) {
                applySuggestion(activeSuggestions.get(0));
                return true;
            }
        }

        return false;
    }

    private static void updateAutoCompleteSuggestions(String input, int cursor) {
        if (currentSuggestionsBox == null) return;
        if (input == null || input.isBlank() || (!input.startsWith("/") && !input.contains("@"))) {
            activeSuggestions.clear();
            currentSuggestionsBox.clearChildren();
            return;
        }

        CommandAutoCompleteHelper.getSuggestions(input, cursor).thenAccept(list -> {
            MinecraftClient.getInstance().execute(() -> {
                activeSuggestions = list;
                currentSuggestionsBox.clearChildren();
                if (list.isEmpty()) return;

                int limit = Math.min(list.size(), 6);
                for (int i = 0; i < limit; i++) {
                    SuggestionItem item = list.get(i);
                    var chip = Components.button(Text.literal(item.displayText), b -> applySuggestion(item));
                    size(chip, Sizing.content(), Sizing.fixed(15));
                    chip.renderer(ButtonComponent.Renderer.flat(0xFF1E293B, 0xFF334155, 0xFF0F172A));
                    chip.textShadow(false);
                    if (item.tooltip != null && !item.tooltip.isBlank()) {
                        tooltip(chip, Text.literal(item.tooltip));
                    }
                    currentSuggestionsBox.child(w(chip));
                }
            });
        });
    }

    private static void applySuggestion(SuggestionItem item) {
        if (currentPromptField == null || item == null) return;
        String cur = currentPromptField.getText();
        int s = Math.min(item.start, cur.length());
        int e = Math.min(item.end, cur.length());
        String before = cur.substring(0, s);
        String after = cur.substring(e);
        String newText = before + item.insertText + after;
        currentPromptField.setText(newText);
        currentPromptField.setCursor(before.length() + item.insertText.length(), false);
        activeSuggestions.clear();
        if (currentSuggestionsBox != null) currentSuggestionsBox.clearChildren();
    }

    // ── 스트림 렌더링 서브루틴들 ───────────────────────────────────

    private static void buildAiStream(FlowLayout stream, AiSessionManager sessionMgr) {
        List<AiChatMessage> messages = sessionMgr.getMessages();
        for (AiChatMessage msg : messages) {
            stream.child(buildAiMessageCard(msg));
        }
    }

    private static void buildGlobalStream(FlowLayout stream, OmniChatManager chatMgr) {
        List<ChatMessage> list = chatMgr.getGlobalMessages();
        boolean showFeedback = chatMgr.isShowCommandFeedback();
        for (ChatMessage msg : list) {
            if (!showFeedback && msg.type == MessageType.COMMAND_OUTPUT) {
                continue;
            }
            stream.child(buildGenericChatCard(msg));
        }
    }

    private static void buildWhisperAndGroupStream(FlowLayout stream, OmniChatManager chatMgr, Runnable onRebuild) {
        String selectedGroup = chatMgr.getSelectedGroupId();
        String selectedPlayer = chatMgr.getSelectedWhisperPlayer();

        // 1. 특정 그룹 대화방에 진입한 경우
        if (selectedGroup != null) {
            List<ChatMessage> list = chatMgr.getGroupMessages(selectedGroup);
            for (ChatMessage msg : list) {
                stream.child(buildGenericChatCard(msg));
            }
            return;
        }

        // 2. 특정 플레이어 1:1 대화방에 진입한 경우
        if (selectedPlayer != null) {
            List<ChatMessage> list = chatMgr.getWhisperMessages(selectedPlayer);
            for (ChatMessage msg : list) {
                stream.child(buildGenericChatCard(msg));
            }
            return;
        }

        // 3. 목록 화면 (그룹 채널 목록 + 1:1 대화 상대 목록)
        // A. 그룹 채널 섹션 헤더
        var groupHeader = Components.label(Text.translatable("gui.omni_chat.group.section_groups"));
        groupHeader.color(Color.ofArgb(0xFF34D399)); // Emerald
        stream.child(w(groupHeader));

        for (GroupChannelInfo group : OmniChatManager.GROUP_CHANNELS) {
            stream.child(buildGroupCard(group, chatMgr, onRebuild));
        }

        // 구분선 / 간격
        FlowLayout div = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        div.surface(Surface.flat(0xFF27272A));
        stream.child(div);

        // B. 1:1 귓속말 상대 섹션 헤더
        var dmHeader = Components.label(Text.translatable("gui.omni_chat.group.section_dms"));
        dmHeader.color(Color.ofArgb(0xFF60A5FA)); // Blue
        stream.child(w(dmHeader));

        List<String> candidates = chatMgr.getWhisperCandidates();
        if (candidates.isEmpty()) {
            var emptyLabel = Components.label(Text.translatable("gui.omni_chat.whisper.no_players"));
            emptyLabel.color(Color.ofArgb(0xFF6B7280));
            stream.child(w(emptyLabel));
        } else {
            for (String player : candidates) {
                stream.child(buildWhisperPlayerCard(player, chatMgr, onRebuild));
            }
        }
    }

    private static Component buildGroupPrefixEditor(OmniChatManager chatMgr, Runnable onRebuild) {
        String groupId = chatMgr.getSelectedGroupId();
        String curPrefix = chatMgr.getEffectiveGroupPrefix(groupId).trim();

        FlowLayout editor = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        editor.surface(Surface.flat(0xFF18181B));
        editor.padding(Insets.of(4));
        editor.gap(3);

        FlowLayout presetRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        presetRow.gap(3);
        presetRow.verticalAlignment(VerticalAlignment.CENTER);

        var titleLabel = Components.label(Text.translatable("gui.omni_chat.group.prefix_title"));
        titleLabel.color(Color.ofArgb(0xFF34D399));
        presetRow.child(w(titleLabel));

        List<String> presets = getPresetsForGroup(groupId);
        for (String p : presets) {
            var pBtn = Components.button(Text.literal(p), b -> {
                chatMgr.setCustomGroupPrefix(groupId, p);
                isEditingPrefix = false;
                MinecraftClient client = MinecraftClient.getInstance();
                if (client != null && client.player != null) {
                    client.player.sendMessage(Text.translatable("gui.omni_chat.group.prefix_changed", p), true);
                }
                if (onRebuild != null) onRebuild.run();
            });
            size(pBtn, Sizing.content(), Sizing.fixed(16));
            pBtn.renderer(ButtonComponent.Renderer.flat(0xFF27272A, 0xFF3F3F46, 0xFF18181B));
            pBtn.textShadow(false);
            presetRow.child(w(pBtn));
        }
        editor.child(presetRow);

        FlowLayout inputRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        inputRow.gap(3);

        var customBox = Components.textBox(Sizing.expand(), curPrefix);
        customBox.setPlaceholder(Text.translatable("gui.omni_chat.group.prefix_placeholder"));
        size(customBox, Sizing.expand(), Sizing.fixed(18));
        inputRow.child(w(customBox));

        var applyBtn = Components.button(Text.translatable("gui.omni_chat.group.prefix_apply"), b -> {
            String typed = customBox.getText().trim();
            if (!typed.isBlank()) {
                chatMgr.setCustomGroupPrefix(groupId, typed);
                isEditingPrefix = false;
                MinecraftClient client = MinecraftClient.getInstance();
                if (client != null && client.player != null) {
                    client.player.sendMessage(Text.translatable("gui.omni_chat.group.prefix_changed", typed), true);
                }
                if (onRebuild != null) onRebuild.run();
            }
        });
        size(applyBtn, Sizing.content(), Sizing.fixed(18));
        applyBtn.renderer(ButtonComponent.Renderer.flat(0xFF059669, 0xFF10B981, 0xFF047857));
        applyBtn.textShadow(false);
        inputRow.child(w(applyBtn));

        editor.child(inputRow);
        return editor;
    }

    private static List<String> getPresetsForGroup(String groupId) {
        if ("guild".equalsIgnoreCase(groupId)) {
            return List.of("/g", "/gc", "/guild chat", "#");
        } else if ("party".equalsIgnoreCase(groupId)) {
            return List.of("/p", "/pc", "/party msg", "@");
        } else if ("town".equalsIgnoreCase(groupId)) {
            return List.of("/tc", "/t c", "/town chat", "%");
        }
        return List.of("/g", "#");
    }

    private static Component buildGroupCard(GroupChannelInfo group, OmniChatManager chatMgr, Runnable onRebuild) {
        FlowLayout card = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        card.surface(Surface.flat(0xFF1E1E24));
        card.padding(Insets.of(2, 4, 2, 4));
        card.gap(4);
        card.verticalAlignment(VerticalAlignment.CENTER);

        var iconLabel = Components.label(Text.literal(group.icon + " "));
        card.child(w(iconLabel));

        var nameLabel = Components.label(Text.translatable(group.nameKey));
        nameLabel.color(Color.ofArgb(0xFFF3F4F6));
        card.child(w(nameLabel));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        card.child(spacer);

        int unread = chatMgr.getGroupUnreadCount(group.id);
        if (unread > 0) {
            var badge = Components.label(Text.literal(String.valueOf(unread)));
            badge.color(Color.ofArgb(0xFFEF4444));
            card.child(w(badge));
        }

        var openBtn = Components.button(Text.literal("💬"), b -> {
            chatMgr.setSelectedGroupId(group.id);
            if (onRebuild != null) onRebuild.run();
        });
        size(openBtn, Sizing.fixed(20), Sizing.fixed(18));
        openBtn.renderer(ButtonComponent.Renderer.flat(0xFF059669, 0xFF10B981, 0xFF047857));
        tooltip(openBtn, Text.literal(group.commandPrefix));
        card.child(w(openBtn));

        return card;
    }

    private static void buildAllStream(FlowLayout stream, OmniChatManager chatMgr, AiSessionManager sessionMgr) {
        List<ChatMessage> list = chatMgr.getAllMessages();
        boolean showFeedback = chatMgr.isShowCommandFeedback();
        for (ChatMessage msg : list) {
            if (!showFeedback && msg.type == MessageType.COMMAND_OUTPUT) {
                continue;
            }
            stream.child(buildGenericChatCard(msg));
        }
    }

    private static Component buildWhisperPlayerCard(String playerName, OmniChatManager chatMgr, Runnable onRebuild) {
        FlowLayout card = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        card.surface(Surface.flat(0xFF1E1E24));
        card.padding(Insets.of(2, 4, 2, 4));
        card.gap(4);
        card.verticalAlignment(VerticalAlignment.CENTER);

        // 플레이어 스킨 머리 아바타
        var avatar = Components.button(Text.empty(), b -> {});
        size(avatar, Sizing.fixed(14), Sizing.fixed(14));
        avatar.renderer((context, button, delta) -> renderHeadAvatar(context, button.getX(), button.getY(), 14, playerName));
        UIButtonStyler.markCustomRenderer(avatar);
        card.child(w(avatar));

        // 플레이어 닉네임
        var nameLabel = Components.label(Text.literal(playerName));
        nameLabel.color(Color.ofArgb(0xFFF3F4F6));
        card.child(w(nameLabel));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        card.child(spacer);

        // 안 읽은 배지
        int unread = chatMgr.getUnreadCount(playerName);
        if (unread > 0) {
            var badge = Components.label(Text.literal(String.valueOf(unread)));
            badge.color(Color.ofArgb(0xFFEF4444));
            card.child(w(badge));
        }

        // 진입 버튼
        var openBtn = Components.button(Text.literal("💬"), b -> {
            chatMgr.setSelectedWhisperPlayer(playerName);
            if (onRebuild != null) onRebuild.run();
        });
        size(openBtn, Sizing.fixed(20), Sizing.fixed(18));
        openBtn.renderer(ButtonComponent.Renderer.flat(0xFF2563EB, 0xFF3B82F6, 0xFF1D4ED8));
        tooltip(openBtn, Text.translatable("gui.omni_chat.whisper.start_chat"));
        card.child(w(openBtn));

        return card;
    }

    private static Component buildGenericChatCard(ChatMessage msg) {
        // 1. 내가 실행한 명령어 카드 (터미널 스타일)
        if (msg.type == MessageType.COMMAND_INPUT) {
            return buildCommandInputCard(msg);
        }

        // 2. 명령어 출력 및 피드백 카드 (터미널 아웃풋 스타일)
        if (msg.type == MessageType.COMMAND_OUTPUT) {
            return buildCommandOutputCard(msg);
        }

        // 3. 발전과제 / 도전과제 카드 (황금 트로피 스타일)
        if (msg.type == MessageType.ADVANCEMENT) {
            return buildAdvancementCard(msg);
        }

        // 4. 시스템 공지 카드
        if (msg.type == MessageType.SYSTEM_NOTICE) {
            return buildSystemNoticeCard(msg);
        }

        // 5. 일반 유저 및 그룹/팀/귓속말 채팅 카드
        return buildPlayerChatCard(msg);
    }

    private static Component buildPlayerChatCard(ChatMessage msg) {
        FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        card.gap(2);

        FlowLayout metaRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(12));
        metaRow.verticalAlignment(VerticalAlignment.CENTER);

        // 아바타
        var avatar = Components.button(Text.empty(), b -> {});
        size(avatar, Sizing.fixed(12), Sizing.fixed(12));
        avatar.renderer((context, button, delta) -> renderHeadAvatar(context, button.getX(), button.getY(), 12, msg.senderName));
        UIButtonStyler.markCustomRenderer(avatar);
        metaRow.child(w(avatar));

        // 칭호 / 플러그인 랭크 뱃지 (Title / Rank Badge)
        if (msg.playerTitle != null && !msg.playerTitle.isBlank()) {
            var titleBadge = Components.label(Text.literal(msg.playerTitle + " "));
            titleBadge.color(Color.ofArgb(0xFFF59E0B)); // Amber/Gold Rank Badge
            metaRow.child(w(titleBadge));
        }

        // 그룹 배지 또는 팀 배지
        if (msg.type == MessageType.GROUP_CHAT && msg.whisperTarget != null) {
            var groupBadge = Components.label(Text.literal("[" + msg.whisperTarget.toUpperCase() + "] "));
            groupBadge.color(Color.ofArgb(0xFF10B981));
            metaRow.child(w(groupBadge));
        } else if (msg.type == MessageType.TEAM_CHAT) {
            var teamBadge = Components.label(Text.literal("[").append(Text.translatable("gui.omni_chat.badge.team")).append(Text.literal("] ")));
            teamBadge.color(Color.ofArgb(0xFF14B8A6));
            metaRow.child(w(teamBadge));
        } else if (msg.channel == Channel.WHISPER) {
            var whisperBadge = Components.label(Text.literal("🤫 "));
            metaRow.child(w(whisperBadge));
        }

        var senderLabel = Components.label(Text.literal(msg.senderName));
        senderLabel.color(Color.ofArgb(msg.isSelf ? 0xFF60A5FA : 0xFF34D399));
        metaRow.child(w(senderLabel));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        metaRow.child(spacer);

        var timeLabel = Components.label(Text.literal(msg.timestamp));
        timeLabel.color(Color.ofArgb(0xFF6B7280));
        metaRow.child(w(timeLabel));

        card.child(metaRow);

        // 말풍선
        FlowLayout bubble = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        int bubbleBg = msg.isSelf ? 0xFF1E3A8A : (msg.type == MessageType.GROUP_CHAT ? 0xFF064E3B : (msg.type == MessageType.TEAM_CHAT ? 0xFF134E4A : 0xFF222228));
        bubble.surface(Surface.flat(bubbleBg));
        bubble.padding(Insets.of(3, 4, 3, 4));

        var textLabel = Components.label(Text.literal(msg.content));
        textLabel.color(Color.ofArgb(msg.isSelf ? 0xFFEFF6FF : 0xFFF3F4F6));
        bubble.child(w(textLabel));

        card.child(bubble);
        return card;
    }

    private static Component buildAdvancementCard(ChatMessage msg) {
        FlowLayout card = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        card.surface(Surface.flat(0xFF292510)); // Muted Gold Dark
        card.padding(Insets.of(3, 4, 3, 4));
        card.verticalAlignment(VerticalAlignment.CENTER);
        card.gap(3);

        var iconLabel = Components.label(Text.literal("🏆 "));
        card.child(w(iconLabel));

        var textLabel = Components.label(Text.literal(msg.senderName + " → [" + msg.content + "]"));
        textLabel.color(Color.ofArgb(0xFFFDE047));
        card.child(w(textLabel));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        card.child(spacer);

        var timeLabel = Components.label(Text.literal(msg.timestamp));
        timeLabel.color(Color.ofArgb(0xFFB45309));
        card.child(w(timeLabel));

        return card;
    }

    private static Component buildCommandInputCard(ChatMessage msg) {
        FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        card.surface(Surface.flat(0xFF0F172A)); // Dark Slate
        card.padding(Insets.of(3, 4, 3, 4));
        card.gap(2);

        FlowLayout metaRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(14));
        metaRow.verticalAlignment(VerticalAlignment.CENTER);

        var cmdBadge = Components.label(Text.translatable("gui.omni_chat.badge.cmd_input"));
        cmdBadge.color(Color.ofArgb(0xFFA855F7));
        metaRow.child(w(cmdBadge));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        metaRow.child(spacer);

        // 재실행 버튼
        var rerunBtn = Components.button(Text.translatable("gui.omni_chat.cmd.rerun"), b -> {
            OmniChatManager.getInstance().sendMessage(msg.content);
            String rawCmd = msg.content.startsWith("/") ? msg.content.substring(1) : msg.content;
            EditorState.get().showToast(Text.translatable("gui.omni_chat.cmd.rerun_toast", rawCmd).getString(), false);
        });
        size(rerunBtn, Sizing.content(), Sizing.fixed(12));
        rerunBtn.renderer(ButtonComponent.Renderer.flat(0xFF475569, 0xFF64748B, 0xFF334155));
        rerunBtn.textShadow(false);
        metaRow.child(w(rerunBtn));

        // 복사 버튼
        var copyBtn = Components.button(Text.translatable("gui.omni_chat.cmd.copy"), b -> {
            if (MinecraftClient.getInstance() != null) {
                MinecraftClient.getInstance().keyboard.setClipboard(msg.content);
                EditorState.get().showToast(Text.translatable("gui.omni_chat.cmd.copied_toast").getString(), false);
            }
        });
        size(copyBtn, Sizing.content(), Sizing.fixed(12));
        copyBtn.renderer(ButtonComponent.Renderer.flat(0xFF334155, 0xFF475569, 0xFF1E293B));
        copyBtn.textShadow(false);
        metaRow.child(w(copyBtn));

        var timeLabel = Components.label(Text.literal(" " + msg.timestamp));
        timeLabel.color(Color.ofArgb(0xFF64748B));
        metaRow.child(w(timeLabel));

        card.child(metaRow);

        var cmdText = Components.label(Text.literal("> " + msg.content));
        cmdText.color(Color.ofArgb(0xFFC084FC));
        card.child(w(cmdText));

        return card;
    }

    private static Component buildCommandOutputCard(ChatMessage msg) {
        FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        card.surface(Surface.flat(0xFF0B132B)); // Deep Navy / Console
        card.padding(Insets.of(2, 4, 2, 4));
        card.gap(1);

        FlowLayout metaRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(12));
        metaRow.verticalAlignment(VerticalAlignment.CENTER);

        var outBadge = Components.label(Text.translatable("gui.omni_chat.badge.cmd_output"));
        outBadge.color(Color.ofArgb(0xFF38BDF8));
        metaRow.child(w(outBadge));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        metaRow.child(spacer);

        var timeLabel = Components.label(Text.literal(msg.timestamp));
        timeLabel.color(Color.ofArgb(0xFF475569));
        metaRow.child(w(timeLabel));

        card.child(metaRow);

        var contentLabel = Components.label(Text.literal(msg.content));
        contentLabel.color(Color.ofArgb(0xFFE2E8F0));
        card.child(w(contentLabel));

        return card;
    }

    private static Component buildSystemNoticeCard(ChatMessage msg) {
        FlowLayout card = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        card.surface(Surface.flat(0xFF18181B));
        card.padding(Insets.of(2, 4, 2, 4));
        card.verticalAlignment(VerticalAlignment.CENTER);
        card.gap(3);

        var iconLabel = Components.label(Text.literal("📢"));
        card.child(w(iconLabel));

        var contentLabel = Components.label(Text.literal(msg.content));
        contentLabel.color(Color.ofArgb(0xFF9CA3AF));
        card.child(w(contentLabel));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        card.child(spacer);

        var timeLabel = Components.label(Text.literal(msg.timestamp));
        timeLabel.color(Color.ofArgb(0xFF52525B));
        card.child(w(timeLabel));

        return card;
    }

    private static Component buildAiMessageCard(AiChatMessage msg) {
        FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        card.gap(2);

        boolean isUser = msg.role == AiChatMessage.Role.USER;
        boolean isSystem = msg.role == AiChatMessage.Role.SYSTEM;

        FlowLayout metaRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(12));
        metaRow.verticalAlignment(VerticalAlignment.CENTER);

        var avatar = Components.button(Text.empty(), b -> {});
        size(avatar, Sizing.fixed(12), Sizing.fixed(12));
        avatar.renderer((context, button, delta) -> {
            int ax = button.getX();
            int ay = button.getY();
            if (isUser) {
                renderHeadAvatar(context, ax, ay, 12, getSelfPlayerName());
            } else if (!isSystem) {
                context.drawTexture(GuiIconResources.AI, ax, ay, 0, 0, 12, 12, 16, 16);
            }
        });
        UIButtonStyler.markCustomRenderer(avatar);
        metaRow.child(w(avatar));

        String badgeName = isUser
                ? Text.translatable("gui.ai.chat.user_badge").getString()
                : (isSystem ? Text.translatable("gui.ai.chat.system_badge").getString() : Text.translatable("gui.ai.chat.ai_badge").getString());

        int badgeColor = isUser ? 0xFF60A5FA : (isSystem ? 0xFF9CA3AF : 0xFF34D399);
        var badge = Components.label(Text.literal(badgeName));
        badge.color(Color.ofArgb(badgeColor));
        metaRow.child(w(badge));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
        metaRow.child(spacer);

        var timeLabel = Components.label(Text.literal(msg.timestamp));
        timeLabel.color(Color.ofArgb(0xFF6B7280));
        metaRow.child(w(timeLabel));

        card.child(metaRow);

        FlowLayout bubble = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        int bubbleBg = isUser ? 0xFF1E3A8A : (isSystem ? 0xFF262626 : 0xFF222228);
        bubble.surface(Surface.flat(bubbleBg));
        bubble.padding(Insets.of(4, 5, 4, 5));
        bubble.gap(3);

        if (msg.isThinking) {
            var thinkLabel = Components.label(Text.literal("⏳ ").append(Text.translatable("gui.ai.chat.thinking")));
            thinkLabel.color(Color.ofArgb(0xFFFBBF24));
            bubble.child(w(thinkLabel));
        } else {
            var contentLabel = Components.label(Text.literal(msg.content));
            contentLabel.color(Color.ofArgb(isUser ? 0xFFEFF6FF : 0xFFF3F4F6));
            bubble.child(w(contentLabel));
        }

        if (msg.hasCommands()) {
            FlowLayout codeBox = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            codeBox.surface(Surface.flat(0xFF0F172A));
            codeBox.padding(Insets.of(3, 4, 3, 4));
            codeBox.gap(2);

            FlowLayout codeHeader = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
            codeHeader.verticalAlignment(VerticalAlignment.CENTER);

            var codeTitle = Components.label(GuiText.tr("gui.ai.chat.commands_count", msg.commands.size()));
            codeTitle.color(Color.ofArgb(0xFF94A3B8));
            codeHeader.child(w(codeTitle));

            FlowLayout codeSpacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fill());
            codeHeader.child(codeSpacer);

            var runBtn = Components.button(Text.translatable("gui.ai.chat.run_commands"), b -> {
                for (String cmd : msg.commands) {
                    CommandBuilder.sendCommand(cmd);
                }
                EditorState.get().showToast(Text.translatable("gui.ai.chat.executed_toast").getString(), false);
            });
            size(runBtn, Sizing.content(), Sizing.fixed(14));
            runBtn.renderer(ButtonComponent.Renderer.flat(0xFF10B981, 0xFF059669, 0xFF047857));
            runBtn.textShadow(false);
            codeHeader.child(w(runBtn));

            var copyBtn = Components.button(Text.translatable("gui.ai.chat.copy_commands"), b -> {
                String fullCommands = String.join("\n", msg.commands);
                if (MinecraftClient.getInstance() != null) {
                    MinecraftClient.getInstance().keyboard.setClipboard(fullCommands);
                    EditorState.get().showToast(Text.translatable("gui.ai.chat.copied").getString(), false);
                }
            });
            size(copyBtn, Sizing.content(), Sizing.fixed(14));
            copyBtn.renderer(ButtonComponent.Renderer.flat(0xFF475569, 0xFF64748B, 0xFF334155));
            copyBtn.textShadow(false);
            codeHeader.child(w(copyBtn));

            codeBox.child(codeHeader);

            for (String cmd : msg.commands) {
                var cmdLabel = Components.label(Text.literal("/" + cmd));
                cmdLabel.color(Color.ofArgb(0xFF38BDF8));
                codeBox.child(w(cmdLabel));
            }

            bubble.child(codeBox);
        }

        card.child(bubble);
        return card;
    }

    private static void addQuickChip(FlowLayout container, String text, AiSessionManager sessionMgr, Runnable onRebuild) {
        var chip = Components.button(Text.literal(text), b -> {
            sessionMgr.submitPrompt(text);
            if (onRebuild != null) onRebuild.run();
        });
        size(chip, Sizing.expand(50), Sizing.fixed(16));   // two per row; expand() was 100% each
        chip.renderer(ButtonComponent.Renderer.flat(0xFF24242C, 0xFF383844, 0xFF18181E));
        chip.textShadow(false);
        container.child(w(chip));
    }

    // ── 아바타 스킨 렌더링 헬퍼 ────────────────────────────────────

    private static void renderHeadAvatar(DrawContext context, int x, int y, int size, String playerName) {
        Identifier skin = getPlayerSkin(playerName);
        if (skin != null) {
            // 기본 얼굴 레이어
            context.drawTexture(skin, x, y, 8, 8, size, size, 8, 8, 64, 64);
            // 모자/헤어 오버레이 레이어
            context.drawTexture(skin, x, y, 40, 8, size, size, 8, 8, 64, 64);
        } else {
            context.fill(x, y, x + size, y + size, 0xFF3B82F6);
        }
    }

    private static Identifier getPlayerSkin(String playerName) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || playerName == null) return null;
        if (client.player != null && client.player.getName().getString().equalsIgnoreCase(playerName)) {
            return client.player.getSkinTextures().texture();
        }
        if (client.getNetworkHandler() != null) {
            PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(playerName);
            if (entry != null) {
                return entry.getSkinTextures().texture();
            }
        }
        return null;
    }

    private static String getSelfPlayerName() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null) {
            return client.player.getName().getString();
        }
        return "Player";
    }
}
