package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.integration.SystemCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.JobListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.List;
import java.util.Locale;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

/**
 *  작업 대기열 & 엔진 모니터 (BuildPaliJobMonitorModal): the player's running edit jobs as the
 * server reports them ({@link JobListStore}, asked twice a second while the modal is drawn), the
 * server's TPS and the jobs waiting, with pause / resume / cancel per job or for all of them.
 */
public final class BuildPaliJobMonitorModal {

    private final BuildPaliOwoMainScreen mainScreen;
    private final Runnable onClose;

    private FlowLayout overlay;
    private FlowLayout jobListContainer;
    private LabelComponent tpsLabel;
    private LabelComponent memLabel;
    private LabelComponent waitingLabel;
    private LabelComponent statusLabel;
    private ButtonComponent cancelAllBtn;
    /** The store's answer the list shows; a newer one rebuilds it. */
    private long shownVersion = -1;
    private long statsShownMs = 0;

    public BuildPaliJobMonitorModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;
        JobListStore.request();
    }

    public FlowLayout buildModal() {
        overlay = ModalChrome.backdrop(onClose);

        FlowLayout root = AdaptiveContainer.autoCard(0.85, 0.85, 520, 720, 360, 480);
        // drawn every frame while open: ask the server again and show a newer answer
        ModalChrome.styleCardWithHook(root, this::poll);
        ModalChrome.bindEscape(root, onClose);

        statusLabel = Components.label(Text.literal("[" + Text.translatable("gui.job_monitor.engine_dashboard").getString() + "]"));
        root.child(ModalChrome.headerBlock(
                Text.translatable("gui.job_monitor.title"),
                statusLabel,
                "jobs.close_top",
                onClose
        ));

        // 상단 성능 게이지 카드 (소형 화면에서 자동 줄바꿈)
        FlowLayout statsRow = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        statsRow.surface(EditorStyle.modalSectionSurface());
        statsRow.padding(Insets.of(6));
        statsRow.gap(10);
        statsRow.verticalAlignment(VerticalAlignment.CENTER);

        tpsLabel = Components.label(Text.translatable("gui.job_monitor.tps", "…"));
        tpsLabel.color(Color.ofArgb(EditorStyle.semanticSuccessText()));
        statsRow.child(w(tpsLabel));

        memLabel = Components.label(Text.empty());
        memLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        statsRow.child(w(memLabel));

        waitingLabel = Components.label(Text.empty());
        waitingLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        statsRow.child(w(waitingLabel));

        root.child(statsRow);

        // 작업 큐 목록 스크롤
        jobListContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        jobListContainer.gap(4);

        ScrollContainer<FlowLayout> jobScroll = Containers.verticalScroll(Sizing.fill(100), Sizing.expand(), jobListContainer);
        jobScroll.surface(EditorStyle.modalInsetSurface());
        jobScroll.padding(Insets.of(6));
        root.child(w(jobScroll));

        // 하단 전역 큐 제어 툴바
        FlowLayout footer = ModalChrome.footer();

        ButtonComponent pauseAllBtn = BPViewBuilder.squareIconBtn(GuiIconResources.PAUSE, 22, "jobs.pause_all",
                Text.translatable("gui.job_monitor.btn_pause_all"), b -> {
            SystemCommandHelper.sendJobAllCommand("pause");
            JobListStore.request();
            showStatus(Text.translatable("gui.job_monitor.status.paused_all").getString(), EditorStyle.semanticWarningText());
            playClickSound();
        });
        footer.child(w(pauseAllBtn));

        ButtonComponent resumeAllBtn = BPViewBuilder.squarePrimaryBtn(GuiIconResources.PLAY, 22, "jobs.resume_all",
                Text.translatable("gui.job_monitor.btn_resume_all"), b -> {
            SystemCommandHelper.sendJobAllCommand("resume");
            JobListStore.request();
            showStatus(Text.translatable("gui.job_monitor.status.resumed_all").getString(), EditorStyle.semanticSuccessText());
            playClickSound();
        });
        footer.child(w(resumeAllBtn));

        cancelAllBtn = BPViewBuilder.squareDangerBtn(GuiIconResources.STOP, 22, "jobs.cancel_all",
                Text.translatable("gui.job_monitor.btn_cancel_all"), b -> {
            playClickSound();
            if (JobListStore.jobs().isEmpty() && JobListStore.queued().isEmpty()) return;
            Runnable doCancelAll = () -> {
                SystemCommandHelper.sendJobAllCommand("cancel");
                JobListStore.request();
                showStatus(Text.translatable("gui.job_monitor.status.canceled_all").getString(), EditorStyle.semanticDangerText());
            };
            if (mainScreen != null) {
                mainScreen.modals().openDecisionModal(
                        Text.translatable("gui.job_monitor.btn_cancel_all").getString(),
                        Text.translatable("gui.job_monitor.cancel_all_confirm_headline").getString(),
                        Text.translatable("gui.job_monitor.cancel_all_confirm_detail").getString(),
                        "",
                        Text.translatable("gui.job_monitor.btn_cancel_all").getString(),
                        Text.translatable("gui.modal.cancel").getString(),
                        0,
                        doCancelAll,
                        null
                );
            } else {
                doCancelAll.run();
            }
        });
        footer.child(w(cancelAllBtn));

        root.child(footer);

        shownVersion = JobListStore.version();
        refreshJobList();
        refreshStats();

        overlay.child(root);
        UIButtonStyler.apply(overlay);
        return overlay;
    }

    /** Each frame: ask again twice a second; a newer answer (or a second gone) is shown next tick. */
    private void poll() {
        JobListStore.requestIfStale(500);
        long v = JobListStore.version();
        long now = System.currentTimeMillis();
        boolean newer = v != shownVersion;
        if (!newer && now - statsShownMs < 1000) return;
        shownVersion = v;
        statsShownMs = now;
        // not while the tree is being drawn: send queues it (execute would run it right here)
        MinecraftClient.getInstance().send(() -> {
            if (newer) refreshJobList();
            refreshStats();
        });
    }

    private void refreshStats() {
        if (tpsLabel == null) return;
        double tps = JobListStore.tps();
        tpsLabel.text(Text.translatable("gui.job_monitor.tps",
            tps < 0 ? "…" : String.format(Locale.ROOT, "%.1f / 20", tps)));
        tpsLabel.color(Color.ofArgb(tps < 0 || tps >= 18
                ? EditorStyle.semanticSuccessText()
                : tps >= 12 ? EditorStyle.semanticWarningText() : EditorStyle.semanticDangerText()));
        Runtime rt = Runtime.getRuntime();
        long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        long maxMb = rt.maxMemory() / (1024 * 1024);
        memLabel.text(GuiText.tr("gui.job_monitor.memory", usedMb, maxMb));
        waitingLabel.text(GuiText.tr("gui.job_monitor.waiting", JobListStore.waiting()));
    }

    private void refreshJobList() {
        if (jobListContainer == null) return;
        jobListContainer.clearChildren();

        List<JobListStore.Job> jobs = JobListStore.jobs();
        List<JobListStore.Queued> queued = JobListStore.queued();
        if (cancelAllBtn != null) {
            cancelAllBtn.active(!jobs.isEmpty() || !queued.isEmpty());
        }
        if (jobs.isEmpty() && queued.isEmpty()) {
            LabelComponent empty = Components.label(Text.translatable("gui.job_monitor.empty_jobs"));
            empty.horizontalSizing(Sizing.fill(100));
            empty.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            empty.margins(Insets.of(12));
            jobListContainer.child(w(empty));
            return;
        }

        for (JobListStore.Job job : jobs) {
            String number = String.valueOf(job.number());

            FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            card.surface(EditorStyle.modalSectionSurface());
            card.padding(Insets.of(6));
            card.margins(Insets.bottom(2));

            // 상단 줄: 번호, 이름, 상태 배지, 속도
            FlowLayout row1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            row1.verticalAlignment(VerticalAlignment.CENTER);
            row1.gap(6);

            LabelComponent idLbl = Components.label(Text.literal("#" + number));
            idLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
            row1.child(w(idLbl));

            LabelComponent nameLbl = Components.label(Text.literal(job.name()));
            nameLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
            size(nameLbl, Sizing.expand(100), Sizing.fixed(16));
            row1.child(w(nameLbl));

            LabelComponent stateBadge = Components.label(Text.literal("[").append(Text.translatable(
                job.paused() ? "gui.job_monitor.state.paused" : "gui.job_monitor.state.running")).append("]"));
            stateBadge.color(Color.ofArgb(job.paused() ? EditorStyle.semanticWarningText() : EditorStyle.semanticSuccessText()));
            row1.child(w(stateBadge));

            LabelComponent speedLbl = Components.label(GuiText.tr("gui.job_monitor.rate", job.blocksPerSecond()));
            speedLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            row1.child(w(speedLbl));

            ButtonComponent pauseBtn = BPViewBuilder.squareIconBtn(
                    job.paused() ? GuiIconResources.PLAY : GuiIconResources.PAUSE, 20,
                    "jobs.item.toggle." + number,
                    Text.translatable(job.paused() ? "gui.job_monitor.btn_resume" : "gui.job_monitor.btn_pause"), b -> {
                if (job.paused()) SystemCommandHelper.sendJobResumeCommand(number);
                else SystemCommandHelper.sendJobPauseCommand(number);
                JobListStore.request();
                playClickSound();
            });
            row1.child(w(pauseBtn));

            ButtonComponent cancelBtn = BPViewBuilder.squareDangerBtn(
                    GuiIconResources.CLOSE, 20, "jobs.item.cancel." + number,
                    Text.translatable("gui.job_monitor.btn_cancel"), b -> {
                SystemCommandHelper.sendJobCancelCommand(number);
                JobListStore.request();
                showStatus(Text.translatable("gui.job_monitor.status.job_canceled", number).getString(), EditorStyle.semanticDangerText());
                playClickSound();
            });
            row1.child(w(cancelBtn));

            card.child(row1);

            // 하단 줄: 진행 막대 (완료/전체)
            FlowLayout barWrapper = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(8));
            barWrapper.surface(EditorStyle.surface(EditorStyle.Token.WINDOW_BG));
            barWrapper.margins(Insets.top(4));

            FlowLayout barFill = Containers.horizontalFlow(Sizing.fill(Math.max(0, Math.min(100, job.percent()))), Sizing.fill(100));
            barFill.surface(EditorStyle.surface(job.paused() ? EditorStyle.Token.TEXT_MUTED : EditorStyle.Token.ACCENT));
            barWrapper.child(barFill);
            card.child(barWrapper);

            var count = GuiText.tr("gui.job_monitor.progress", job.completed(), job.total(), job.percent());
            if (job.leftMs() >= 0) {
                count.append("  ").append(GuiText.tr("gui.job_monitor.eta_left", duration(job.leftMs()), clock(job.leftMs())));
            }
            LabelComponent countLbl = Components.label(count);
            countLbl.horizontalSizing(Sizing.fill(100));
            countLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            card.child(w(countLbl));

            jobListContainer.child(card);
        }

        // the jobs still waiting, in the order they should start: when, and when they should be done
        for (JobListStore.Queued q : queued) {
            Text line = q.finishesInMs() >= 0
                ? GuiText.tr("gui.job_monitor.queued", q.name(), duration(q.startsInMs()), clock(q.finishesInMs()))
                : q.startsInMs() >= 0
                    ? GuiText.tr("gui.job_monitor.queued_start_only", q.name(), duration(q.startsInMs()))
                    : GuiText.tr("gui.job_monitor.queued_unknown", q.name());
            LabelComponent lbl = Components.label(line);
            lbl.horizontalSizing(Sizing.fill(100));
            lbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            lbl.margins(Insets.of(2, 2, 6, 6));
            jobListContainer.child(w(lbl));
        }
    }

    /** "12s", "3m 5s", "1h 2m". */
    private static Text duration(long ms) {
        long s = Math.max(1, (ms + 999) / 1000);
        if (s < 60) return GuiText.tr("gui.job_monitor.seconds", s);
        long m = s / 60;
        if (m < 60) return GuiText.tr("gui.job_monitor.minutes", m, s % 60);
        return GuiText.tr("gui.job_monitor.hours", m / 60, m % 60);
    }

    /** The clock time {@code ms} after the server's answer, "14:03:22". */
    private static String clock(long ms) {
        return java.time.LocalTime.ofInstant(java.time.Instant.ofEpochMilli(JobListStore.answeredAt() + ms),
            java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"));
    }

    private void showStatus(String msg, int colorArgb) {
        if (statusLabel != null) {
            statusLabel.text(Text.literal("[" + msg + "]"));
            statusLabel.color(Color.ofArgb(colorArgb));
        }
    }

    private void playClickSound() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getSoundManager() != null) {
            mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}
