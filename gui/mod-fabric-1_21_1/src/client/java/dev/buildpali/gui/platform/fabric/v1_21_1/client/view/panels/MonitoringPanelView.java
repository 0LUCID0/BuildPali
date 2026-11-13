package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.common.macro.ActionSequenceStore;
import dev.buildpali.gui.integration.SystemCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.text.Text;

import java.util.Collections;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.BuildingSettingsPanel;

public class MonitoringPanelView {

    public static void buildJobsAndSystemView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // [1] 비동기 작업 큐 실시간 모니터 (Job Monitor Dashboard)
        content.child(sectionHeader(Text.translatable("gui.panel.jobs.header").getString()));
        content.child(new WorldTelemetryCanvases.LiveSystemTelemetryCanvas());

        FlowLayout jobBtnRow = iconGrid(3);
        jobBtnRow.child(w(squareIconBtn(GuiIconResources.PAUSE, 22, "monitor.pause_all",
                Text.translatable("gui.panel.monitor.pause_all"), b -> {
                    SystemCommandHelper.sendJobAllCommand("pause");
                    EditorState.get().showToast(Text.translatable("gui.job_monitor.status.paused_all").getString(), false);
                })));
        jobBtnRow.child(w(squareIconBtn(GuiIconResources.PLAY, 22, "monitor.resume_all",
                Text.translatable("gui.panel.monitor.resume_all"), b -> {
                    SystemCommandHelper.sendJobAllCommand("resume");
                    EditorState.get().showToast(Text.translatable("gui.job_monitor.status.resumed_all").getString(), false);
                })));
        jobBtnRow.child(w(squareSemanticBtn(GuiIconResources.STOP, 22, "monitor.cancel_all",
                Text.translatable("gui.panel.monitor.cancel_all"),
                0xFF991B1B, 0xFFDC2626, 0xFF7F1D1D, b -> {
                    SystemCommandHelper.sendJobAllCommand("cancel");
                    EditorState.get().showToast(Text.translatable("gui.job_monitor.status.canceled_all").getString(), false);
                })));
        jobBtnRow.child(w(squareIconBtn(GuiIconResources.MONITORING, 22, "monitor.open",
                Text.translatable("gui.job_monitor.open_btn"), b -> {
                    if (mainScreen != null) mainScreen.modals().openJobMonitorModal();
                })));
        jobBtnRow.child(w(squareIconBtn(GuiIconResources.SETTINGS, 22, "monitor.engine_settings",
                Text.translatable("gui.panel.edit.settings_btn"), b -> BuildPaliOwoMainScreen.openSettings(
                        BuildPaliSettingsModal.CAT_BUILD,
                        BuildingSettingsPanel.SEC_ENGINE))));
        jobBtnRow.child(w(squareIconBtn(GuiIconResources.LIGHT_BULB, 22, "monitor.perf_settings",
                Text.translatable("gui.settings.cat.perf"), b -> BuildPaliOwoMainScreen.openSettings(
                        BuildPaliSettingsModal.CAT_BRIDGE))));
        content.child(jobBtnRow);

        // [2] 시각적 액션 시퀀서 (GUI Action Sequencer)
        content.child(separator());
        content.child(sectionHeader(Text.translatable("gui.action_studio.title").getString()));
        content.child(new WorldTelemetryCanvases.LiveSequencerTapeCanvas());

        var activeSeq = ActionSequenceStore.getActiveSequence();
        if (activeSeq != null) {
            FlowLayout cardPreview = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            cardPreview.surface(Surface.flat(0x25000000));
            cardPreview.padding(Insets.of(4));
            cardPreview.gap(2);

            var actions = activeSeq.getActions();
            int showCount = Math.min(3, actions.size());
            for (int i = 0; i < showCount; i++) {
                var act = actions.get(i);
                var actLbl = Components.label(Text.literal((i + 1) + ". " + act.getCategory().icon + " " + act.getTitle()));
                actLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
                cardPreview.child(w(actLbl));
            }
            if (actions.size() > 3) {
                var moreLbl = Components.label(GuiText.tr("gui.panel.monitor.more_actions", actions.size() - 3));
                moreLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
                cardPreview.child(w(moreLbl));
            }
            content.child(cardPreview);

            FlowLayout actCtrlRow = iconGrid(3);
            actCtrlRow.child(w(squareIconBtn(GuiIconResources.STEP_FORWARD, 22, "monitor.seq.step",
                    Text.translatable("gui.panel.monitor.step_one"), b -> {
                        if (!activeSeq.getActions().isEmpty()) {
                            int stepIdx = activeSeq.advanceStepCursor();
                            if (mainScreen != null) ActionSequenceStore.executeStep(activeSeq, stepIdx, mainScreen::sendPaletteCommand);
                            EditorState.get().showToast(GuiText.tr("gui.action_studio.status_step", stepIdx + 1, activeSeq.getActions().size()).getString(), false);
                        }
                    })));
            actCtrlRow.child(w(squareSemanticBtn(GuiIconResources.PLAY, 22, "monitor.seq.run",
                    Text.translatable("gui.panel.monitor.run_all"),
                    0xFF1E3A2F, 0xFF2B5443, 0xFF34D399, b -> {
                        activeSeq.setStepCursor(0);
                        int count = mainScreen != null ? ActionSequenceStore.executeAll(activeSeq, mainScreen::sendPaletteCommand) : 0;
                        EditorState.get().showToast(GuiText.tr("gui.action_studio.status_all", count).getString(), false);
                    })));
            actCtrlRow.child(w(squareToggleBtn(GuiIconResources.RECORD, 22, "monitor.seq.record",
                    Text.translatable("gui.panel.monitor.rec_start"),
                    ActionSequenceStore::isRecording, b -> {
                        boolean r = !ActionSequenceStore.isRecording();
                        ActionSequenceStore.setRecording(r);
                        OwoCompat.tooltip(b,
                                Text.translatable(r ? "gui.panel.monitor.rec_stop" : "gui.panel.monitor.rec_start"));
                        EditorState.get().showToast(Text.translatable(r ? "gui.action_studio.status_recording" : "gui.action_studio.status_rec_done").getString(), false);
                    })));
            actCtrlRow.child(w(squareIconBtn(GuiIconResources.LAYERS, 22, "monitor.seq.open",
                    Text.translatable("gui.action_studio.open_btn"), b -> {
                        if (mainScreen != null) mainScreen.modals().openActionStudioModal();
                    })));
            content.child(actCtrlRow);
        } else {
            FlowLayout seqOpenRow = iconRow(3);
            seqOpenRow.child(w(squareIconBtn(GuiIconResources.LAYERS, 22, "monitor.seq.open",
                    Text.translatable("gui.action_studio.open_btn"), b -> {
                        if (mainScreen != null) mainScreen.modals().openActionStudioModal();
                    })));
            content.child(seqOpenRow);
        }

        // [3] 서버 런타임 성능 및 진단 & [4] 명령어 별칭 (기본 접힘)
        content.child(separator());
        FlowLayout more = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        more.child(sectionHeader(Text.translatable("gui.panel.sys.header").getString()));
        more.child(infoLabel(Text.translatable("gui.panel.sys.desc").getString()));

        FlowLayout sysRow = iconRow(3);
        sysRow.child(w(squareIconBtn(GuiIconResources.MONITORING, 22, "monitor.sys.perf",
                Text.translatable("gui.panel.sys.perf"), b -> SystemCommandHelper.sendSysPerfCommand())));
        sysRow.child(w(squareIconBtn(GuiIconResources.LIST_VIEW, 22, "monitor.sys.threads",
                Text.translatable("gui.panel.sys.threads"), b -> SystemCommandHelper.sendSysThreadsCommand())));
        sysRow.child(w(squareIconBtn(GuiIconResources.REFRESH, 22, "monitor.sys.reload",
                Text.translatable("gui.panel.sys.reload"), b -> SystemCommandHelper.sendSysReloadCommand())));
        more.child(sysRow);

        more.child(sectionHeader(Text.translatable("gui.panel.alias.header").getString()));
        more.child(infoLabel(Text.translatable("gui.panel.alias.desc").getString()));

        FlowLayout nameRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        nameRow.gap(4);
        nameRow.verticalAlignment(VerticalAlignment.CENTER);
        nameRow.child(Components.label(Text.translatable("gui.panel.alias.name_label")).color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT))));
        var aliasNameBox = Components.textBox(Sizing.expand(), "");
        aliasNameBox.setPlaceholder(Text.translatable("gui.panel.alias.name_placeholder"));
        nameRow.child(w(aliasNameBox));
        more.child(nameRow);

        FlowLayout cmdRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        cmdRow.gap(4);
        cmdRow.verticalAlignment(VerticalAlignment.CENTER);
        cmdRow.child(Components.label(Text.translatable("gui.panel.alias.cmd_label")).color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT))));
        var aliasCmdBox = Components.textBox(Sizing.expand(), "");
        aliasCmdBox.setPlaceholder(Text.translatable("gui.panel.alias.cmd_placeholder"));
        cmdRow.child(w(aliasCmdBox));
        more.child(cmdRow);

        FlowLayout aliasBtnRow = iconRow(3);
        aliasBtnRow.child(w(squareSemanticBtn(GuiIconResources.PLUS, 22, "monitor.alias.register",
                Text.translatable("gui.panel.alias.register"),
                0xFF1E3A2F, 0xFF2B5443, 0xFF34D399,
                b -> SystemCommandHelper.sendAliasSetCommand(aliasNameBox.getText().trim(), aliasCmdBox.getText().trim()))));
        aliasBtnRow.child(w(squareIconBtn(GuiIconResources.LIST_VIEW, 22, "monitor.alias.list",
                Text.translatable("gui.panel.alias.list"),
                b -> SystemCommandHelper.sendAliasListCommand())));
        more.child(aliasBtnRow);

        foldSections(more, content, "monitoring", Collections.emptySet(), onRebuild);
    }
}
