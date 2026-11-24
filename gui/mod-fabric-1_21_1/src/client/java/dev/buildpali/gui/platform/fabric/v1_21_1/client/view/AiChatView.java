package dev.buildpali.gui.platform.fabric.v1_21_1.client.view;

import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiModelDiscoveryClient;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiSessionManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.Channel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager.GroupChannelInfo;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorBackendSyncManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Semantic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.vlm.VlmImageAttachmentManager;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.List;
import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.project.AiProject;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.project.AiProjectManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.project.AiSession;

/**
 * 매직 챗(Magic Chat) 우측 독 뷰: 마인크래프트 통합 옴니채팅과 자율 건축 에이전트를 하나의 UI로 통합합니다.
 *
 * <p>하드코딩된 스타일/모델 프리셋 없이 실시간 프로바이더·모델 탐색기({@link AiModelDiscoveryClient}),
 * 접이식 {@code @Context} 워크스페이스 드로어, CoT/자동실행 토글, 가변 메시지 스트림을 제공합니다.</p>
 */
public final class AiChatView {

    private static boolean listenerAttached = false;
    private static Runnable currentOnRebuild = null;
    private static boolean contextDrawerOpen = false;
    private static boolean modelDrawerOpen = false;

    private AiChatView() {}

    public static void build(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.clearChildren();
        content.gap(3);

        currentOnRebuild = onRebuild;
        OmniChatManager chatMgr = OmniChatManager.getInstance();
        AiSessionManager sessionMgr = AiSessionManager.getInstance();
        attachListeners(chatMgr, sessionMgr);

        if (!sessionMgr.getSelectedStyleId().isEmpty()) {
            sessionMgr.setSelectedStyleId("");
        }

        Channel activeChannel = chatMgr.getActiveChannel();
        int dockW = resolveDockWidth(mainScreen);
        boolean narrow = dockW < 210;

        // 1. Minimal channel switcher bar (2x2 on narrow <200px docks so labels never trim)
        content.child(buildChannelTabs(chatMgr, activeChannel, dockW, onRebuild));

        // 1.1 AI Channel active: Modern Project & Session Switcher Bar
        if (activeChannel == Channel.AI) {
            content.child(buildProjectSessionBar(onRebuild));
        }

        // Conditional whisper/group sub-header & prefix editor
        if (activeChannel == Channel.WHISPER
                && (chatMgr.getSelectedWhisperPlayer() != null || chatMgr.getSelectedGroupId() != null)) {
            content.child(buildWhisperHeaderBar(chatMgr, onRebuild));
            if (chatMgr.getSelectedGroupId() != null && OmniChatChannelView.isEditingPrefix()) {
                content.child(OmniChatChannelView.buildGroupPrefixEditor(chatMgr, onRebuild));
            }
        }

        // 2. Flexible expandable message stream
        FlowLayout messageStream = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        messageStream.surface(Surface.BLANK);
        messageStream.padding(Insets.of(2));
        messageStream.gap(4);

        switch (activeChannel) {
            case AI -> AiChatMessageStreamBuilder.buildAiStream(messageStream, sessionMgr, narrow, onRebuild);
            case GLOBAL -> AiChatMessageStreamBuilder.buildGlobalStream(messageStream, chatMgr);
            case WHISPER -> OmniChatChannelView.buildWhisperAndGroupStream(messageStream, chatMgr, onRebuild);
            case ALL -> AiChatMessageStreamBuilder.buildAllStream(messageStream, chatMgr);
        }

        ScrollContainer<FlowLayout> scrollContainer = Containers.verticalScroll(
                Sizing.fill(100),
                Sizing.expand(),
                messageStream
        );
        scrollContainer.surface(EditorStyle.surface(Token.WINDOW_BG));
        scrollContainer.padding(Insets.of(3));
        content.child(scrollContainer);

        // 3. Autocomplete suggestion strip (above composer)
        FlowLayout suggestionsBox = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        suggestionsBox.gap(2);
        suggestionsBox.padding(Insets.of(1, 2, 1, 2));
        content.child(suggestionsBox);

        // 4. Sticky bottom composer card
        content.child(buildComposerCard(chatMgr, sessionMgr, activeChannel, dockW, suggestionsBox, onRebuild));
    }

    private static void attachListeners(OmniChatManager chatMgr, AiSessionManager sessionMgr) {
        if (listenerAttached) return;
        Runnable triggerRebuild = () -> {
            if (currentOnRebuild == null) return;
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc != null) {
                mc.execute(() -> {
                    if (currentOnRebuild != null) currentOnRebuild.run();
                });
            } else {
                currentOnRebuild.run();
            }
        };
        chatMgr.addListener(triggerRebuild);
        sessionMgr.addChangeListener(triggerRebuild);
        listenerAttached = true;
    }

    private static int resolveDockWidth(BuildPaliOwoMainScreen mainScreen) {
        var layoutState = dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.DockLayoutState.get();
        if (layoutState.getFloatingPanel() == dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel.PanelType.AI) {
            return layoutState.getFloatingWidth();
        }
        if (mainScreen != null && mainScreen.getActiveLeftPanelType() == dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel.PanelType.AI
                && mainScreen.getActivitySidebarManager() != null
                && mainScreen.getActivitySidebarManager().getLeftDockWidth() > 0) {
            return mainScreen.getActivitySidebarManager().getLeftDockWidth();
        }
        int dockW = GuiLayoutConstants.RIGHT_PANEL_WIDTH;
        if (mainScreen != null && mainScreen.getActivitySidebarManager() != null
                && mainScreen.getActivitySidebarManager().getRightDockWidth() > 0) {
            dockW = mainScreen.getActivitySidebarManager().getRightDockWidth();
        }
        return dockW;
    }

    private static FlowLayout buildChannelTabs(OmniChatManager chatMgr, Channel activeChannel, int dockW, Runnable onRebuild) {
        int unreadWhispers = chatMgr.getTotalUnreadWhispers();
        Text whisperText = unreadWhispers > 0
                ? Text.translatable("gui.omni_chat.tab.dms_groups").append(Text.literal("(" + unreadWhispers + ")"))
                : Text.translatable("gui.omni_chat.tab.dms_groups");

        if (dockW < 200) {
            FlowLayout tabBar = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            tabBar.surface(EditorStyle.surface(Token.TOOLBAR_BG));
            tabBar.padding(Insets.of(2));
            tabBar.gap(2);

            FlowLayout row1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
            row1.gap(2);
            row1.verticalAlignment(VerticalAlignment.CENTER);
            row1.child(createChannelTab(Text.translatable("gui.omni_chat.tab.ai"), Channel.AI, activeChannel, 50, null, chatMgr, onRebuild));
            row1.child(createChannelTab(Text.translatable("gui.omni_chat.tab.global"), Channel.GLOBAL, activeChannel, 50, null, chatMgr, onRebuild));

            FlowLayout row2 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
            row2.gap(2);
            row2.verticalAlignment(VerticalAlignment.CENTER);
            row2.child(createChannelTab(whisperText, Channel.WHISPER, activeChannel, 50,
                    Text.translatable("gui.omni_chat.tab.dms_groups_tip"), chatMgr, onRebuild));
            row2.child(createChannelTab(Text.translatable("gui.omni_chat.tab.all"), Channel.ALL, activeChannel, 50, null, chatMgr, onRebuild));

            tabBar.child(row1);
            tabBar.child(row2);
            return tabBar;
        }

        FlowLayout tabBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
        tabBar.surface(EditorStyle.surface(Token.TOOLBAR_BG));
        tabBar.padding(Insets.of(1, 2, 1, 2));
        tabBar.gap(2);
        tabBar.verticalAlignment(VerticalAlignment.CENTER);

        tabBar.child(createChannelTab(Text.translatable("gui.omni_chat.tab.ai"), Channel.AI, activeChannel, 25, null, chatMgr, onRebuild));
        tabBar.child(createChannelTab(Text.translatable("gui.omni_chat.tab.global"), Channel.GLOBAL, activeChannel, 25, null, chatMgr, onRebuild));
        tabBar.child(createChannelTab(whisperText, Channel.WHISPER, activeChannel, 28,
                Text.translatable("gui.omni_chat.tab.dms_groups_tip"), chatMgr, onRebuild));
        tabBar.child(createChannelTab(Text.translatable("gui.omni_chat.tab.all"), Channel.ALL, activeChannel, 22, null, chatMgr, onRebuild));
        return tabBar;
    }

    private static Component createChannelTab(Text label, Channel channel, Channel active, int weightPct,
                                              Text tipText, OmniChatManager mgr, Runnable onRebuild) {
        boolean isSelected = channel == active;
        var btn = Components.button(label, b -> {
            mgr.setActiveChannel(channel);
            if (onRebuild != null) onRebuild.run();
        });
        size(btn, Sizing.expand(weightPct), Sizing.fixed(16));
        applyChipStyle(btn, label, isSelected);
        tooltip(btn, tipText != null ? tipText : label);
        return w(btn);
    }

    private static FlowLayout buildProjectSessionBar(Runnable onRebuild) {
        // Two-row stack so project and thread names never trim on 130px default docks
        FlowLayout bar = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        bar.surface(EditorStyle.surface(Token.TOOLBAR_BG));
        bar.padding(Insets.of(2, 2, 2, 2));
        bar.gap(2);

        AiProjectManager pMgr =
                AiProjectManager.getInstance();
        AiProject activeProject = pMgr.getActiveProject();
        AiSession activeSession = pMgr.getActiveSession();

        // 1. Project Selector Button (full width row)
        String projName = activeProject != null ? activeProject.getName() : "Project";
        var projBtn = compactChip(Text.literal(projName), false, 16, b -> {
            List<AiProject> all = pMgr.getProjects();
            if (all.size() > 1) {
                int curIdx = all.indexOf(activeProject);
                int nextIdx = (curIdx + 1) % all.size();
                pMgr.selectProject(all.get(nextIdx).getId());
            } else {
                pMgr.createProject("Project " + (all.size() + 1));
            }
            if (onRebuild != null) onRebuild.run();
        });
        tooltip(projBtn, Text.translatable("gui.ai.project.switch_tip", projName));
        size(projBtn, Sizing.fill(100), Sizing.fixed(16));
        bar.child(w(projBtn));

        // 2. Session / Thread Selector + New Thread (+) row
        FlowLayout sessRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
        sessRow.gap(2);
        sessRow.verticalAlignment(VerticalAlignment.CENTER);
        String sessTitle = activeSession != null ? activeSession.getTitle() : "Thread";
        var sessBtn = compactChip(Text.literal(sessTitle), false, 16, b -> {
            if (activeProject != null) {
                List<AiSession> sessions = activeProject.getSessions();
                if (sessions.size() > 1) {
                    int curIdx = sessions.indexOf(activeSession);
                    int nextIdx = (curIdx + 1) % sessions.size();
                    pMgr.selectSession(sessions.get(nextIdx).getId());
                } else {
                    pMgr.createSession("Thread " + (sessions.size() + 1));
                }
                if (onRebuild != null) onRebuild.run();
            }
        });
        tooltip(sessBtn, Text.translatable("gui.ai.session.switch_tip", sessTitle));
        size(sessBtn, Sizing.expand(), Sizing.fixed(16));
        sessRow.child(w(sessBtn));

        // 3. New Thread Quick Button (+)
        var newThreadBtn = BPViewBuilder.squareIconBtn(GuiIconResources.PLUS, 16, "ai.new_thread",
                Text.translatable("gui.ai.session.new_thread"), b -> {
            pMgr.createSession("Thread");
            if (onRebuild != null) onRebuild.run();
        });
        sessRow.child(w(newThreadBtn));
        bar.child(sessRow);

        return bar;
    }

    private static FlowLayout buildWhisperHeaderBar(OmniChatManager chatMgr, Runnable onRebuild) {
        FlowLayout bar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
        bar.gap(3);
        bar.verticalAlignment(VerticalAlignment.CENTER);

        var backBtn = BPViewBuilder.squareIconBtn(GuiIconResources.BACK, 16, "chat.back",
                Text.translatable("gui.omni_chat.whisper.back"), b -> {
            chatMgr.setSelectedWhisperPlayer(null);
            chatMgr.setSelectedGroupId(null);
            OmniChatChannelView.setEditingPrefix(false);
            if (onRebuild != null) onRebuild.run();
        });
        bar.child(w(backBtn));

        if (chatMgr.getSelectedGroupId() != null) {
            String curPrefix = chatMgr.getEffectiveGroupPrefix(chatMgr.getSelectedGroupId()).trim();
            Text prefixText = Text.translatable("gui.omni_chat.group.prefix_btn", curPrefix);
            var prefixBtn = compactChip(prefixText, OmniChatChannelView.isEditingPrefix(), 16, b -> {
                OmniChatChannelView.toggleEditingPrefix();
                if (onRebuild != null) onRebuild.run();
            });
            tooltip(prefixBtn, Text.translatable("gui.omni_chat.group.prefix_title"));
            bar.child(w(prefixBtn));
        }
        return bar;
    }

    private static FlowLayout buildComposerCard(OmniChatManager chatMgr, AiSessionManager sessionMgr,
                                                Channel activeChannel, int dockW, FlowLayout suggestionsBox,
                                                Runnable onRebuild) {
        boolean isAi = activeChannel == Channel.AI;
        FlowLayout composer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        composer.surface(EditorStyle.accentStripeSurface(
                () -> EditorStyle.get(Token.SECTION_BG),
                () -> EditorStyle.get(isAi ? Token.ACCENT : Token.BORDER),
                () -> EditorStyle.get(Token.BORDER)
        ));
        composer.padding(Insets.of(3));
        composer.gap(2);

        var vlmMgr = VlmImageAttachmentManager.getInstance();
        List<AiChatInputController.ContextTag> attachedTags = AiChatInputController.getAttachedContextTags();
        if (isAi && (vlmMgr.hasAttachment() || !attachedTags.isEmpty())) {
            composer.child(buildAttachmentPillStrip(vlmMgr, attachedTags, onRebuild));
        }

        if (isAi && modelDrawerOpen) {
            composer.child(buildModelPickerDrawer(onRebuild));
        } else if (isAi && contextDrawerOpen) {
            composer.child(buildContextDrawer(onRebuild));
        }

        // Row 1: full-width prompt TextBoxComponent
        ComposerModeInfo modeInfo = resolveComposerMode(chatMgr, activeChannel);
        TextBoxComponent promptField = Components.textBox(Sizing.fill(100), "");
        promptField.setPlaceholder(Text.literal(modeInfo.placeholder));
        size(promptField, Sizing.fill(100), Sizing.fixed(18));

        String prefilled = chatMgr.consumePrefilledText();
        if (prefilled != null) {
            promptField.setText(prefilled);
            promptField.setCursorToEnd(false);
            AiChatInputController.setPreservedDraft(prefilled);
        } else if (!AiChatInputController.getPreservedDraft().isEmpty()) {
            promptField.setText(AiChatInputController.getPreservedDraft());
            promptField.setCursorToEnd(false);
        }
        if (chatMgr.consumeRequestFocus()) {
            promptField.setFocused(true);
        }

        AiChatInputController.bindInput(promptField, suggestionsBox, onRebuild);
        composer.child(w(promptField));

        if (isAi) {
            promptField.onChanged().subscribe(val -> {
                AiChatInputController.setPreservedDraft(val);
                AiChatInputController.updateAutoCompleteSuggestions(val, promptField.getCursor());
            });
            appendAiComposerToolbars(composer, sessionMgr, dockW, vlmMgr, attachedTags, onRebuild);
        } else {
            appendChatComposerToolbar(composer, chatMgr, activeChannel, promptField, modeInfo, onRebuild);
        }
        return composer;
    }

    private static void appendAiComposerToolbars(FlowLayout composer, AiSessionManager sessionMgr, int dockW,
                                                 VlmImageAttachmentManager vlmMgr,
                                                 List<AiChatInputController.ContextTag> attachedTags,
                                                 Runnable onRebuild) {
        EditorState state = EditorState.get();

        // Compact model/provider trigger: short provider label on 130px dock, compacted model name when widened
        int innerW = Math.max(80, dockW - 14);
        boolean wide = innerW >= 185;
        String providerName = resolveProviderLabel(state);
        String fullModel = resolveActiveModelId(state);
        Text modelLabel = wide && !fullModel.isEmpty()
                ? formatModelPillLabel(shortenModelDisplay(fullModel), Math.max(48, innerW - 145))
                : Text.literal(providerName);

        var modelBtn = compactChip(modelLabel, modelDrawerOpen, 16, b -> {
            modelDrawerOpen = !modelDrawerOpen;
            if (modelDrawerOpen) {
                contextDrawerOpen = false;
                AiModelDiscoveryClient.ensureFresh(state, onRebuild);
            }
            playClickSound();
            if (onRebuild != null) onRebuild.run();
        });
        w(modelBtn).id("ai.model_picker");
        String tempLabel = GuiText.tr("gui.ai.agent.temp_fmt", state.aiTemperature).getString();
        String modelTipName = fullModel.isEmpty()
                ? Text.translatable("gui.ai.model.select_fallback").getString()
                : fullModel;
        tooltip(modelBtn, Text.literal(providerName + " · " + modelTipName + " " + tempLabel + "\n")
                .append(Text.translatable("gui.ai.composer.model_tip")));

        var newChatBtn = BPViewBuilder.squareIconBtn(GuiIconResources.CHAT_NEW, 16, "ai.new_chat",
                Text.translatable("gui.ai.chat.new_chat"), b -> {
            AiChatInputController.clearComposerState();
            AiProjectManager.getInstance().createSession("Thread");
            if (onRebuild != null) onRebuild.run();
        });

        var aiSetBtn = BPViewBuilder.squareIconBtn(GuiIconResources.SETTINGS, 16, "ai.settings",
                Text.translatable("gui.settings.cat.ai"),
                b -> BuildPaliOwoMainScreen.openSettings(BuildPaliSettingsModal.CAT_AI));

        var cotBtn = compactChip(Text.translatable("gui.ai.agent.cot_short"), state.aiEnableChainOfThought, 16, b -> {
            state.aiEnableChainOfThought = !state.aiEnableChainOfThought;
            EditorConfigPersistenceManager.syncWithAiBackend(state);
            playClickSound();
            if (onRebuild != null) onRebuild.run();
        });
        tooltip(cotBtn, Text.translatable(state.aiEnableChainOfThought ? "gui.ai.agent.cot_on" : "gui.ai.agent.cot_off"));

        var autoBtn = compactChip(
                Text.translatable(state.aiAutoExecute ? "gui.ai.agent.auto_short_on" : "gui.ai.agent.auto_short_off"),
                state.aiAutoExecute, 16, b -> {
            state.aiAutoExecute = !state.aiAutoExecute;
            EditorConfigPersistenceManager.syncWithAiBackend(state);
            playClickSound();
            if (onRebuild != null) onRebuild.run();
        });
        tooltip(autoBtn, Text.translatable(state.aiAutoExecute ? "gui.ai.agent.auto_on" : "gui.ai.agent.auto_off"));

        boolean hasCtx = contextDrawerOpen || !attachedTags.isEmpty();
        var ctxToggle = compactChip(Text.literal("@"), hasCtx, 16, b -> {
            contextDrawerOpen = !contextDrawerOpen;
            if (contextDrawerOpen) modelDrawerOpen = false;
            if (onRebuild != null) onRebuild.run();
        });
        w(ctxToggle).id("ai.ctx_toggle");
        tooltip(ctxToggle, Text.translatable("gui.ai.ctx.toggle_tip"));

        var camBtn = Components.button(Text.empty(), b -> {
            vlmMgr.captureAndAttachViewport();
            if (onRebuild != null) onRebuild.run();
        });
        size(camBtn, Sizing.fixed(16), Sizing.fixed(16));
        GuiIconResources.styleSquareToggleButton(camBtn, GuiIconResources.CAMERA, vlmMgr::hasAttachment);
        w(camBtn).id("ai.vlm_cam");
        tooltip(camBtn, Text.translatable("gui.vlm.capture_camera"));

        var sendBtn = Components.button(Text.empty(), b -> AiChatInputController.executeSendMessage(onRebuild));
        size(sendBtn, Sizing.fixed(16), Sizing.fixed(16));
        GuiIconResources.styleSquareToggleButton(sendBtn, GuiIconResources.PLAY, () -> true);
        w(sendBtn).id("chat.send");
        tooltip(sendBtn, Text.translatable("gui.ai.section.send"));

        if (wide) {
            FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
            row.gap(2).verticalAlignment(VerticalAlignment.CENTER);
            row.child(w(modelBtn)).child(w(cotBtn)).child(w(autoBtn))
               .child(w(newChatBtn)).child(w(aiSetBtn))
               .child(w(ctxToggle)).child(w(camBtn)).child(w(sendBtn));
            composer.child(row);
        } else {
            FlowLayout rowA = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
            rowA.gap(2).verticalAlignment(VerticalAlignment.CENTER);
            rowA.child(w(modelBtn)).child(w(cotBtn)).child(w(autoBtn));

            FlowLayout rowB = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
            rowB.gap(2).verticalAlignment(VerticalAlignment.CENTER);
            FlowLayout secActions = Containers.horizontalFlow(Sizing.expand(), Sizing.fixed(16));
            secActions.gap(2).verticalAlignment(VerticalAlignment.CENTER);
            secActions.child(w(newChatBtn)).child(w(aiSetBtn));
            rowB.child(secActions).child(w(ctxToggle)).child(w(camBtn)).child(w(sendBtn));

            composer.child(rowA).child(rowB);
        }
    }

    private static void appendChatComposerToolbar(FlowLayout composer, OmniChatManager chatMgr,
                                                  Channel activeChannel, TextBoxComponent promptField,
                                                  ComposerModeInfo modeInfo, Runnable onRebuild) {
        FlowLayout toolbar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
        toolbar.gap(2);
        toolbar.verticalAlignment(VerticalAlignment.CENTER);

        FlowLayout leftCluster = Containers.horizontalFlow(Sizing.expand(), Sizing.fixed(16));
        leftCluster.gap(3);
        leftCluster.verticalAlignment(VerticalAlignment.CENTER);

        var modeLbl = Components.label(Text.literal("[" + modeInfo.badgeText + "]"));
        modeLbl.color(Color.ofArgb(modeInfo.badgeColor));
        leftCluster.child(w(modeLbl));

        promptField.onChanged().subscribe(val -> {
            AiChatInputController.setPreservedDraft(val);
            AiChatInputController.updateAutoCompleteSuggestions(val, promptField.getCursor());
            if (val.startsWith("/")) {
                modeLbl.text(Text.literal("[" + Text.translatable("gui.omni_chat.mode.command").getString() + "]"));
                modeLbl.color(Color.ofArgb(EditorStyle.get(Token.ACCENT)));
            } else {
                modeLbl.text(Text.literal("[" + modeInfo.badgeText + "]"));
                modeLbl.color(Color.ofArgb(modeInfo.badgeColor));
            }
        });

        if (activeChannel == Channel.GLOBAL || activeChannel == Channel.ALL) {
            boolean showFeedback = chatMgr.isShowCommandFeedback();
            Text filterTip = showFeedback
                    ? Text.translatable("gui.omni_chat.filter.cmd_output_on")
                    : Text.translatable("gui.omni_chat.filter.cmd_output_off");
            var filterBtn = BPViewBuilder.squareToggleBtn(GuiIconResources.COMMAND, 16, "chat.cmd_filter",
                    filterTip, chatMgr::isShowCommandFeedback, b -> {
                chatMgr.toggleCommandFeedback();
                if (onRebuild != null) onRebuild.run();
            });
            leftCluster.child(w(filterBtn));
        }

        var sendBtn = Components.button(Text.empty(), b -> AiChatInputController.executeSendMessage(onRebuild));
        size(sendBtn, Sizing.fixed(16), Sizing.fixed(16));
        GuiIconResources.styleSquareToggleButton(sendBtn, GuiIconResources.PLAY, () -> false);
        w(sendBtn).id("chat.send");
        tooltip(sendBtn, Text.translatable("gui.ai.section.send"));

        toolbar.child(leftCluster).child(w(sendBtn));
        composer.child(toolbar);
    }

    private static FlowLayout buildModelPickerDrawer(Runnable onRebuild) {
        EditorState state = EditorState.get();
        boolean isLocal = state.useLocalLlm || state.selectedAiModel == 3;
        String activeModel = resolveActiveModelId(state);

        FlowLayout drawer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        drawer.surface(EditorStyle.borderedSurface(Token.WINDOW_BG, Token.BORDER));
        drawer.padding(Insets.of(2));
        drawer.gap(2);

        // 1. Provider switcher row
        FlowLayout providerRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(15));
        providerRow.gap(1).verticalAlignment(VerticalAlignment.CENTER);
        for (int idx = 0; idx < 4; idx++) {
            final int providerIdx = idx;
            boolean selected = state.selectedAiModel == idx || (idx == 3 && state.useLocalLlm);
            Text shortLbl = Text.translatable("gui.ai.provider_short.opt" + (idx + 1));
            var pBtn = Components.button(shortLbl, b -> {
                state.selectedAiModel = providerIdx;
                state.useLocalLlm = providerIdx == 3;
                if (providerIdx < 3) {
                    state.aiBaseUrl = EditorBackendSyncManager.PROVIDER_URLS[providerIdx];
                }
                EditorConfigPersistenceManager.syncWithAiBackend(state);
                sendServerConfigCommandIfConnected("ai config useLocal " + state.useLocalLlm);
                AiModelDiscoveryClient.refresh(state, onRebuild);
                playClickSound();
                if (onRebuild != null) onRebuild.run();
            });
            size(pBtn, Sizing.expand(25), Sizing.fixed(15));
            applyChipStyle(pBtn, shortLbl, selected);
            tooltip(pBtn, Text.translatable("gui.settings.ai.model.opt" + (idx + 1)));
            providerRow.child(w(pBtn));
        }
        drawer.child(providerRow);

        // 2. Discovered models list (runtime query, zero hardcoded presets) + refresh icon
        FlowLayout modelsHeader = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        modelsHeader.gap(2).verticalAlignment(VerticalAlignment.CENTER);

        FlowLayout modelsList = Containers.ltrTextFlow(Sizing.expand(), Sizing.content());
        modelsList.gap(2);
        modelsList.verticalAlignment(VerticalAlignment.CENTER);

        List<String> discovered = AiModelDiscoveryClient.getCachedModels(state);
        boolean discovering = AiModelDiscoveryClient.isLoading(state);
        if (discovering && discovered.isEmpty()) {
            var loadLbl = Components.label(Text.translatable("gui.ai.model.loading"));
            loadLbl.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
            loadLbl.horizontalSizing(Sizing.fill(100));
            modelsList.child(w(loadLbl));
        } else if (discovered.isEmpty()) {
            var emptyLbl = Components.label(Text.translatable("gui.ai.model.none_found"));
            emptyLbl.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
            emptyLbl.horizontalSizing(Sizing.fill(100));
            modelsList.child(w(emptyLbl));
        } else {
            int maxShow = Math.min(discovered.size(), 8);
            for (int i = 0; i < maxShow; i++) {
                String modelId = discovered.get(i);
                boolean isActive = modelId.equals(activeModel);
                Text chipText = trimMiddleToMaxPx(shortenModelDisplay(modelId), 96);
                var mChip = compactChip(chipText, isActive, 14, b -> {
                    applySelectedModelId(state, isLocal, modelId);
                    modelDrawerOpen = false;
                    playClickSound();
                    if (onRebuild != null) onRebuild.run();
                });
                tooltip(mChip, Text.literal(modelId));
                modelsList.child(w(mChip));
            }
        }

        var refreshBtn = BPViewBuilder.squareIconBtn(GuiIconResources.REFRESH, 14, "ai.model_refresh",
                Text.translatable("gui.ai.model.refresh_tip"), b -> {
            AiModelDiscoveryClient.refresh(state, onRebuild);
            if (onRebuild != null) onRebuild.run();
        });
        modelsHeader.child(modelsList).child(w(refreshBtn));
        drawer.child(modelsHeader);

        // 3. Direct custom model ID input row
        FlowLayout customRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
        customRow.gap(2).verticalAlignment(VerticalAlignment.CENTER);
        var modelInput = Components.textBox(Sizing.expand(), activeModel);
        modelInput.setMaxLength(96);
        modelInput.setPlaceholder(Text.translatable("gui.ai.model.custom_placeholder"));
        size(modelInput, Sizing.expand(), Sizing.fixed(16));

        var applyBtn = BPViewBuilder.squareIconBtn(GuiIconResources.CHECK, 16, "ai.model_apply",
                Text.translatable("gui.ai.model.apply_tip"), b -> {
            String typed = modelInput.getText() != null ? modelInput.getText().trim() : "";
            applySelectedModelId(state, isLocal, typed);
            modelDrawerOpen = false;
            playClickSound();
            if (onRebuild != null) onRebuild.run();
        });
        customRow.child(w(modelInput)).child(w(applyBtn));
        drawer.child(customRow);

        return drawer;
    }

    private static void applySelectedModelId(EditorState state, boolean isLocal, String modelId) {
        if (isLocal) {
            state.localLlmModel = modelId;
            if (!modelId.isEmpty()) {
                sendServerConfigCommandIfConnected("ai config localModel " + modelId);
            }
        } else {
            state.aiModel = modelId;
            if (!modelId.isEmpty()) {
                sendServerConfigCommandIfConnected("ai config model " + modelId);
            }
        }
        EditorConfigPersistenceManager.syncWithAiBackend(state);
    }

    private static void sendServerConfigCommandIfConnected(String command) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.player != null && mc.getNetworkHandler() != null) {
            CommandContextHelper.sendCommand(command);
        }
    }

    private static FlowLayout buildAttachmentPillStrip(VlmImageAttachmentManager vlmMgr,
                                                       List<AiChatInputController.ContextTag> tags,
                                                       Runnable onRebuild) {
        FlowLayout strip = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        strip.gap(2);
        strip.verticalAlignment(VerticalAlignment.CENTER);

        if (vlmMgr.hasAttachment()) {
            String badge = vlmMgr.isViewportSnapshot()
                    ? Text.translatable("gui.vlm.badge.snapshot").getString()
                    : vlmMgr.getAttachmentName();
            var vlmPill = compactChip(Text.literal(badge + " ×"), true, 14, b -> {
                vlmMgr.clearAttachment();
                if (onRebuild != null) onRebuild.run();
            });
            tooltip(vlmPill, Text.translatable("gui.vlm.remove"));
            strip.child(w(vlmPill));
        }

        for (AiChatInputController.ContextTag tag : tags) {
            var tagPill = compactChip(Text.literal(tag.displayLabel() + " ×"), true, 14, b -> {
                AiChatInputController.removeContextTag(tag.id());
                if (onRebuild != null) onRebuild.run();
            });
            tooltip(tagPill, Text.literal(tag.wireToken()));
            strip.child(w(tagPill));
        }
        return strip;
    }

    private static FlowLayout buildContextDrawer(Runnable onRebuild) {
        EditorState state = EditorState.get();
        FlowLayout drawer = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        drawer.surface(EditorStyle.borderedSurface(Token.WINDOW_BG, Token.BORDER));
        drawer.padding(Insets.of(2));
        drawer.gap(2);
        drawer.verticalAlignment(VerticalAlignment.CENTER);

        String selLabel = Text.translatable("gui.ai.ctx.selection_pill").getString();
        String selWire = (state.hasSelection && !state.selectionSize.isBlank())
                ? GuiText.tr("gui.ai.context.selection_fmt", state.selectionSize, state.pos1, state.pos2).getString()
                : "@selection";
        var selBtn = compactChip(Text.literal(selLabel), AiChatInputController.hasContextTag("sel"), 14, b -> {
            AiChatInputController.toggleContextTag("sel", selLabel, selWire);
            if (onRebuild != null) onRebuild.run();
        });
        tooltip(selBtn, Text.translatable("gui.ai.ctx.selection_tip"));
        drawer.child(w(selBtn));

        String matLabel = Text.translatable("gui.ai.ctx.material_pill").getString();
        String rawMat = (state.brushBlock == null || state.brushBlock.isBlank())
                ? "stone" : state.brushBlock.replace("minecraft:", "");
        String matWire = GuiText.tr("gui.ai.context.material_fmt", rawMat).getString();
        var matBtn = compactChip(Text.literal(matLabel), AiChatInputController.hasContextTag("mat"), 14, b -> {
            AiChatInputController.toggleContextTag("mat", matLabel, matWire);
            if (onRebuild != null) onRebuild.run();
        });
        tooltip(matBtn, Text.translatable("gui.ai.ctx.material_tip"));
        drawer.child(w(matBtn));

        String posLabel = Text.translatable("gui.ai.ctx.pos_pill").getString();
        String posWire = GuiText.tr("gui.ai.context.pos_fmt", resolveCoords()).getString();
        var posBtn = compactChip(Text.literal(posLabel), AiChatInputController.hasContextTag("pos"), 14, b -> {
            AiChatInputController.toggleContextTag("pos", posLabel, posWire);
            if (onRebuild != null) onRebuild.run();
        });
        tooltip(posBtn, Text.translatable("gui.ai.ctx.pos_tip"));
        drawer.child(w(posBtn));

        var cmdBtn = compactChip(Text.translatable("gui.ai.ctx.cmd_pill"), false, 14, b -> {
            AiChatInputController.appendContextToken("/bp ");
        });
        tooltip(cmdBtn, Text.translatable("gui.ai.ctx.cmd_tip"));
        drawer.child(w(cmdBtn));

        return drawer;
    }

    private static ButtonComponent compactChip(Text label, boolean armed, int heightPx, Consumer<ButtonComponent> onPress) {
        var btn = Components.button(label, onPress::accept);
        MinecraftClient mc = MinecraftClient.getInstance();
        int wPx = (mc != null && mc.textRenderer != null)
                ? mc.textRenderer.getWidth(label) + 8
                : Math.max(18, label.getString().length() * 6 + 8);
        size(btn, Sizing.fixed(Math.max(16, wPx)), Sizing.fixed(heightPx));
        applyChipStyle(btn, label, armed);
        return btn;
    }

    private static void applyChipStyle(ButtonComponent btn, Text rawLabel, boolean armed) {
        int fg = armed
                ? EditorStyle.contrastTextOn(EditorStyle.get(Token.CHIP_ARMED))
                : EditorStyle.get(Token.TEXT);
        btn.setMessage(rawLabel.copy().styled(s -> s.withColor(fg)));
        btn.textShadow(false);
        btn.renderer((ctx, b, delta) -> {
            int bx = b.getX(), by = b.getY(), bw = b.getWidth(), bh = b.getHeight();
            int bg;
            if (!b.active()) {
                bg = EditorStyle.get(armed ? Token.CHIP_ARMED_DISABLED : Token.BUTTON_DISABLED);
            } else if (armed) {
                bg = b.isHovered() ? EditorStyle.get(Token.CHIP_ARMED_HOVERED) : EditorStyle.get(Token.CHIP_ARMED);
            } else {
                bg = b.isHovered() ? EditorStyle.get(Token.BUTTON_HOVERED) : EditorStyle.get(Token.BUTTON);
            }
            int bd = armed ? EditorStyle.get(Token.ACCENT)
                    : (b.isHovered() ? EditorStyle.get(Token.ACCENT) : EditorStyle.get(Token.BORDER));
            ctx.fill(bx, by, bx + bw, by + bh, bg);
            ctx.drawBorder(bx, by, bw, bh, bd);
        });
        UIButtonStyler.markCustomRenderer(btn);
    }

    private static Text formatModelPillLabel(String modelText, int maxTextPx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        String suffix = " ▼";
        if (mc == null || mc.textRenderer == null) {
            return Text.literal(modelText + suffix);
        }
        int suffixW = mc.textRenderer.getWidth(suffix);
        String body = trimMiddleToMaxPx(modelText, Math.max(16, maxTextPx - suffixW)).getString();
        return Text.literal(body + suffix);
    }

    private static String shortenModelDisplay(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        int slash = s.lastIndexOf('/');
        if (slash >= 0 && slash + 1 < s.length()) s = s.substring(slash + 1);
        if (s.endsWith(":latest")) s = s.substring(0, s.length() - ":latest".length());
        return s;
    }

    private static Text trimMiddleToMaxPx(String text, int maxPx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.textRenderer == null || text == null) return Text.literal(text == null ? "" : text);
        TextRenderer font = mc.textRenderer;
        if (font.getWidth(text) <= maxPx || text.length() <= 6) return Text.literal(text);
        String ell = "…";
        int ellW = font.getWidth(ell);
        int avail = Math.max(8, maxPx - ellW);
        int tailPx = Math.max(12, avail * 2 / 5);
        String head = font.trimToWidth(text, avail - tailPx);
        String rev = new StringBuilder(text).reverse().toString();
        String tailRev = font.trimToWidth(rev, tailPx);
        String tail = new StringBuilder(tailRev).reverse().toString();
        if (head.isEmpty() || tail.isEmpty()) {
            return Text.literal(font.trimToWidth(text, avail) + ell);
        }
        return Text.literal(head + ell + tail);
    }

    private static String resolveActiveModelId(EditorState state) {
        if (state.useLocalLlm || state.selectedAiModel == 3) {
            return state.localLlmModel != null ? state.localLlmModel.trim() : "";
        }
        return state.aiModel != null ? state.aiModel.trim() : "";
    }

    private static String resolveProviderLabel(EditorState state) {
        int idx = (state.useLocalLlm || state.selectedAiModel == 3)
                ? 3
                : Math.max(0, Math.min(2, state.selectedAiModel));
        return Text.translatable("gui.ai.provider_short.opt" + (idx + 1)).getString();
    }

    private static ComposerModeInfo resolveComposerMode(OmniChatManager chatMgr, Channel activeChannel) {
        if (activeChannel == Channel.AI) {
            return new ComposerModeInfo(
                    Text.translatable("gui.omni_chat.mode.ai").getString(),
                    EditorStyle.get(Token.ACCENT),
                    Text.translatable("gui.omni_chat.placeholder.ai").getString()
            );
        }
        if (activeChannel == Channel.WHISPER) {
            if (chatMgr.getSelectedGroupId() != null) {
                GroupChannelInfo group = chatMgr.getGroupInfo(chatMgr.getSelectedGroupId());
                String gName = group != null ? Text.translatable(group.nameKey).getString() : chatMgr.getSelectedGroupId();
                String prefix = chatMgr.getEffectiveGroupPrefix(chatMgr.getSelectedGroupId()).trim();
                int groupBadgeCol = EditorStyle.isLightTheme() ? Semantic.SUCCESS_PRESSED : Semantic.SUCCESS_HOVER;
                return new ComposerModeInfo(
                        gName + " (" + prefix + ")",
                        groupBadgeCol,
                        Text.translatable("gui.omni_chat.placeholder.group", gName).getString()
                );
            }
            if (chatMgr.getSelectedWhisperPlayer() != null) {
                int whisperCol = EditorStyle.blend(Semantic.WARNING, EditorStyle.get(Token.TEXT), 0.35f);
                return new ComposerModeInfo(
                        Text.translatable("gui.omni_chat.mode.whisper_to", chatMgr.getSelectedWhisperPlayer()).getString(),
                        whisperCol,
                        Text.translatable("gui.omni_chat.placeholder.whisper", chatMgr.getSelectedWhisperPlayer()).getString()
                );
            }
            return new ComposerModeInfo(
                    Text.translatable("gui.omni_chat.mode.select_target").getString(),
                    EditorStyle.get(Token.TEXT_MUTED),
                    Text.translatable("gui.omni_chat.placeholder.select_target").getString()
            );
        }
        int globalBadgeCol = EditorStyle.isLightTheme() ? Semantic.SUCCESS_PRESSED : Semantic.SUCCESS_HOVER;
        return new ComposerModeInfo(
                Text.translatable("gui.omni_chat.mode.global").getString(),
                globalBadgeCol,
                Text.translatable("gui.omni_chat.placeholder.global").getString()
        );
    }

    private static String resolveCoords() {
        String coords = CommandContextHelper.crosshairCoords();
        if (coords != null && !coords.isBlank()) return coords;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.player != null) {
            BlockPos p = mc.player.getBlockPos();
            return p.getX() + " " + p.getY() + " " + p.getZ();
        }
        return "0 64 0";
    }

    private static void playClickSound() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.getSoundManager() != null) {
            mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        }
    }

    public static boolean isChatInputFocused() {
        return AiChatInputController.isChatInputFocused();
    }

    public static boolean handleChatInputKey(int keyCode, int scanCode, int modifiers) {
        return AiChatInputController.handleChatInputKey(keyCode, scanCode, modifiers);
    }

    private record ComposerModeInfo(String badgeText, int badgeColor, String placeholder) {}
}
