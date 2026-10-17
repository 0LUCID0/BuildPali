package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.common.macro.ActionSequenceStore;
import dev.buildpali.gui.integration.SystemCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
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

public class MonitoringPanelView {

    public static void buildJobsAndSystemView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        // [1] 비동기 작업 큐 실시간 모니터 (Job Monitor Dashboard)
        content.child(sectionHeader(Text.translatable("gui.panel.jobs.header").getString()));
        content.child(new WorldTelemetryCanvases.LiveSystemTelemetryCanvas());

        FlowLayout jobBtnRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        jobBtnRow.gap(2);
        var pauseAll = Components.button(Text.literal("⏸ ").append(Text.translatable("gui.panel.monitor.pause_all")), b -> {
            SystemCommandHelper.sendJobAllCommand("pause");
            EditorState.get().showToast(Text.translatable("gui.job_monitor.status.paused_all").getString(), false);
        });
        size(pauseAll, Sizing.expand(33), Sizing.fixed(18));
        var resumeAll = Components.button(Text.literal("▶ ").append(Text.translatable("gui.panel.monitor.resume_all")), b -> {
            SystemCommandHelper.sendJobAllCommand("resume");
            EditorState.get().showToast(Text.translatable("gui.job_monitor.status.resumed_all").getString(), false);
        });
        size(resumeAll, Sizing.expand(33), Sizing.fixed(18));
        var cancelAll = Components.button(Text.literal("× ").append(Text.translatable("gui.panel.monitor.cancel_all")), b -> {
            SystemCommandHelper.sendJobAllCommand("cancel");
            EditorState.get().showToast(Text.translatable("gui.job_monitor.status.cancelled_all").getString(), false);
        });
        size(cancelAll, Sizing.expand(34), Sizing.fixed(18));
        jobBtnRow.child(w(pauseAll));
        jobBtnRow.child(w(resumeAll));
        jobBtnRow.child(w(cancelAll));
        content.child(jobBtnRow);

        content.child(fullWidthBtn("⚡ " + Text.translatable("gui.job_monitor.open_btn").getString(), b -> {
            if (mainScreen != null) mainScreen.modals().openJobMonitorModal();
        }));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.edit.settings_btn").getString(),
            b -> BuildPaliOwoMainScreen.openSettings(
                dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal.CAT_BUILD,
                dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.BuildingSettingsPanel.SEC_ENGINE),
            "⚙ " + Text.translatable("gui.settings.cat.perf").getString(),
            b -> BuildPaliOwoMainScreen.openSettings(
                dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal.CAT_BRIDGE)
        ));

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
                var moreLbl = Components.label(Text.literal("§7" + GuiText.tr("gui.panel.monitor.more_actions", actions.size() - 3).getString() + "§r"));
                cardPreview.child(w(moreLbl));
            }
            content.child(cardPreview);

            FlowLayout actCtrlRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            actCtrlRow.gap(2);
            var stepBtn = Components.button(Text.literal("⏯ ").append(Text.translatable("gui.panel.monitor.step_one")), b -> {
                if (!activeSeq.getActions().isEmpty()) {
                    int stepIdx = activeSeq.advanceStepCursor();
                    if (mainScreen != null) ActionSequenceStore.executeStep(activeSeq, stepIdx, mainScreen::sendPaletteCommand);
                    EditorState.get().showToast(GuiText.tr("gui.action_studio.status_step", stepIdx + 1, activeSeq.getActions().size()).getString(), false);
                }
            });
            size(stepBtn, Sizing.expand(33), Sizing.fixed(18));
            var runBtn = Components.button(Text.literal("▶ ").append(Text.translatable("gui.panel.monitor.run_all")), b -> {
                activeSeq.setStepCursor(0);
                int count = mainScreen != null ? ActionSequenceStore.executeAll(activeSeq, mainScreen::sendPaletteCommand) : 0;
                EditorState.get().showToast(GuiText.tr("gui.action_studio.status_all", count).getString(), false);
            });
            size(runBtn, Sizing.expand(33), Sizing.fixed(18));
            var recBtn = Components.button(Text.literal(ActionSequenceStore.isRecording() ? ("⏹ " + Text.translatable("gui.panel.monitor.rec_stop").getString()) : ("● " + Text.translatable("gui.panel.monitor.rec_start").getString())), b -> {
                boolean r = !ActionSequenceStore.isRecording();
                ActionSequenceStore.setRecording(r);
                b.setMessage(Text.literal(r ? ("⏹ " + Text.translatable("gui.panel.monitor.rec_stop").getString()) : ("● " + Text.translatable("gui.panel.monitor.rec_start").getString())));
                EditorState.get().showToast(Text.translatable(r ? "gui.action_studio.status_recording" : "gui.action_studio.status_rec_done").getString(), false);
            });
            size(recBtn, Sizing.expand(34), Sizing.fixed(18));
            actCtrlRow.child(w(stepBtn));
            actCtrlRow.child(w(runBtn));
            actCtrlRow.child(w(recBtn));
            content.child(actCtrlRow);
        }

        content.child(fullWidthBtn(Text.translatable("gui.action_studio.open_btn").getString(), b -> {
            if (mainScreen != null) mainScreen.modals().openActionStudioModal();
        }));

        // [3] 서버 런타임 성능 및 진단 & [4] 명령어 별칭 (기본 접힘)
        content.child(separator());
        FlowLayout more = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        more.child(sectionHeader(Text.translatable("gui.panel.sys.header").getString()));
        more.child(infoLabel(Text.translatable("gui.panel.sys.desc").getString()));

        FlowLayout sysRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        sysRow.gap(2);
        var perfBtn = Components.button(Text.translatable("gui.panel.sys.perf"), b -> SystemCommandHelper.sendSysPerfCommand());
        size(perfBtn, Sizing.expand(33), Sizing.fixed(20));
        var threadsBtn = Components.button(Text.translatable("gui.panel.sys.threads"), b -> SystemCommandHelper.sendSysThreadsCommand());
        size(threadsBtn, Sizing.expand(33), Sizing.fixed(20));
        var reloadBtn = Components.button(Text.translatable("gui.panel.sys.reload"), b -> SystemCommandHelper.sendSysReloadCommand());
        size(reloadBtn, Sizing.expand(34), Sizing.fixed(20));
        sysRow.child(w(perfBtn));
        sysRow.child(w(threadsBtn));
        sysRow.child(w(reloadBtn));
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

        FlowLayout aliasBtnRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        aliasBtnRow.gap(2);
        var regBtn = Components.button(Text.translatable("gui.panel.alias.register"), b ->
            SystemCommandHelper.sendAliasSetCommand(aliasNameBox.getText().trim(), aliasCmdBox.getText().trim()));
        size(regBtn, Sizing.expand(50), Sizing.fixed(20));
        var listBtn = Components.button(Text.translatable("gui.panel.alias.list"), b -> SystemCommandHelper.sendAliasListCommand());
        size(listBtn, Sizing.expand(50), Sizing.fixed(20));
        aliasBtnRow.child(w(regBtn));
        aliasBtnRow.child(w(listBtn));
        more.child(aliasBtnRow);

        foldSections(more, content, "monitoring", Collections.emptySet(), onRebuild);
    }
}
