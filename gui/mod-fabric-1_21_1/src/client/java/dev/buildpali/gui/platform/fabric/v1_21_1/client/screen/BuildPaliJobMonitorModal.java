package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.integration.SystemCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.JobListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Semantic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import org.lwjgl.glfw.GLFW;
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

    private static final Surface CARD = (ctx, comp) -> {
        int bg = (EditorStyle.get(EditorStyle.Token.POPUP_BG) & 0x00FFFFFF) | 0xFB000000;
        ctx.fill(comp.x(), comp.y(), comp.x() + comp.width(), comp.y() + comp.height(), bg);
        ctx.drawBorder(comp.x(), comp.y(), comp.width(), comp.height(), EditorStyle.get(EditorStyle.Token.BORDER));
    };

    private final BuildPaliOwoMainScreen mainScreen;
    private final Runnable onClose;

    private FlowLayout overlay;
    private FlowLayout jobListContainer;
    private LabelComponent tpsLabel;
    private LabelComponent memLabel;
    private LabelComponent waitingLabel;
    private LabelComponent statusLabel;
    private boolean ignoreFirstBackdropClick = true;
    /** The store's answer the list shows; a newer one rebuilds it. */
    private long shownVersion = -1;
    private long statsShownMs = 0;

    public BuildPaliJobMonitorModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;
        JobListStore.request();
    }

    public FlowLayout buildModal() {
        int sw = 854, sh = 480;
        var win = MinecraftClient.getInstance().getWindow();
        if (win != null) {
            sw = win.getScaledWidth();
            sh = win.getScaledHeight();
        }

        overlay = AdaptiveContainer.screenOverlay();
        overlay.positioning(Positioning.absolute(0, 0));
        overlay.surface(Surface.BLANK);
        overlay.horizontalAlignment(HorizontalAlignment.CENTER);
        overlay.verticalAlignment(VerticalAlignment.CENTER);
        ignoreFirstBackdropClick = true;

        overlay.mouseDown().subscribe((x, y, btn) -> {
            if (ignoreFirstBackdropClick) {
                ignoreFirstBackdropClick = false;
                return true;
            }
            if (btn == 0 && onClose != null) {
                onClose.run();
                return true;
            }
            return false;
        });

        FlowLayout root = AdaptiveContainer.autoCard(0.85, 0.85, 520, 720, 360, 480);
        // drawn every frame while open: ask the server again and show a newer answer
        root.surface((context, component) -> {
            CARD.draw(context, component);
            poll();
        });
        root.padding(Insets.of(12));
        root.mouseDown().subscribe((x, y, btn) -> true);
        root.keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                if (onClose != null) onClose.run();
                return true;
            }
            return false;
        });

        // 상단 헤더
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        header.verticalAlignment(VerticalAlignment.CENTER);
        header.margins(Insets.bottom(8));

        LabelComponent title = Components.label(Text.translatable("gui.job_monitor.title"));
        title.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));

        statusLabel = Components.label(Text.literal("  [" + Text.translatable("gui.job_monitor.engine_dashboard").getString() + "]"));
        statusLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(100), Sizing.fixed(1));
        ButtonComponent closeBtn = GuiIconResources.styleCloseButton(Components.button(Text.empty(), btn -> {
            if (onClose != null) onClose.run();
        }));
        size(closeBtn, Sizing.fixed(20), Sizing.fixed(20));

        header.child(w(title));
        header.child(w(statusLabel));
        header.child(w(spacer));
        header.child(w(closeBtn));
        root.child(header);

        // 상단 성능 게이지 카드
        FlowLayout statsRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        statsRow.surface(EditorStyle.surface(EditorStyle.Token.SECTION_BG));
        statsRow.padding(Insets.of(6));
        statsRow.margins(Insets.bottom(8));
        statsRow.gap(12);
        statsRow.verticalAlignment(VerticalAlignment.CENTER);

        tpsLabel = Components.label(Text.translatable("gui.job_monitor.tps", "…"));
        tpsLabel.color(Color.ofRgb(0x55FF55));
        statsRow.child(w(tpsLabel));

        memLabel = Components.label(Text.empty());
        memLabel.color(Color.ofRgb(0x4A90E2));
        statsRow.child(w(memLabel));

        waitingLabel = Components.label(Text.empty());
        waitingLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        statsRow.child(w(waitingLabel));

        root.child(statsRow);

        // 작업 큐 목록 스크롤
        jobListContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        jobListContainer.gap(4);

        ScrollContainer<FlowLayout> jobScroll = Containers.verticalScroll(Sizing.fill(100), Sizing.expand(), jobListContainer);
        jobScroll.surface(EditorStyle.surface(EditorStyle.Token.WINDOW_BG));
        jobScroll.padding(Insets.of(6));
        root.child(w(jobScroll));

        // 하단 전역 큐 제어 툴바
        FlowLayout footer = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        footer.verticalAlignment(VerticalAlignment.CENTER);
        footer.margins(Insets.top(8));
        footer.gap(6);

        ButtonComponent pauseAllBtn = BPViewBuilder.squareIconBtn(GuiIconResources.PAUSE, 22, "jobs.pause_all",
                Text.translatable("gui.job_monitor.btn_pause_all"), b -> {
            SystemCommandHelper.sendJobAllCommand("pause");
            JobListStore.request();
            showStatus(Text.translatable("gui.job_monitor.status.paused_all").getString(), 0xFFFF55);
            playClickSound();
        });
        footer.child(w(pauseAllBtn));

        ButtonComponent resumeAllBtn = BPViewBuilder.squareSemanticBtn(GuiIconResources.PLAY, 22, "jobs.resume_all",
                Text.translatable("gui.job_monitor.btn_resume_all"),
                Semantic.SUCCESS, Semantic.SUCCESS_HOVER, Semantic.SUCCESS_HOVER, b -> {
            SystemCommandHelper.sendJobAllCommand("resume");
            JobListStore.request();
            showStatus(Text.translatable("gui.job_monitor.status.resumed_all").getString(), 0x55FF55);
            playClickSound();
        });
        footer.child(w(resumeAllBtn));

        ButtonComponent cancelAllBtn = BPViewBuilder.squareSemanticBtn(GuiIconResources.STOP, 22, "jobs.cancel_all",
                Text.translatable("gui.job_monitor.btn_cancel_all"),
                Semantic.DANGER_BG, Semantic.DANGER_HOVER, Semantic.DANGER, b -> {
            SystemCommandHelper.sendJobAllCommand("cancel");
            JobListStore.request();
            showStatus(Text.translatable("gui.job_monitor.status.canceled_all").getString(), 0xFF5555);
            playClickSound();
        });
        footer.child(w(cancelAllBtn));

        FlowLayout footerSpacer = Containers.horizontalFlow(Sizing.expand(100), Sizing.fixed(1));
        footer.child(w(footerSpacer));

        ButtonComponent closeBottomBtn = BPViewBuilder.squareIconBtn(GuiIconResources.CLOSE, 22, "jobs.close",
                Text.translatable("gui.modal.close"), b -> {
            if (onClose != null) onClose.run();
        });
        footer.child(w(closeBottomBtn));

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
        tpsLabel.color(Color.ofRgb(tps < 0 || tps >= 18 ? 0x55FF55 : tps >= 12 ? 0xFFFF55 : 0xFF5555));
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
        if (jobs.isEmpty() && queued.isEmpty()) {
            LabelComponent empty = Components.label(Text.translatable("gui.job_monitor.empty_jobs"));
            empty.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            empty.margins(Insets.of(12));
            jobListContainer.child(w(empty));
            return;
        }

        for (JobListStore.Job job : jobs) {
            String number = String.valueOf(job.number());

            FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            card.surface(EditorStyle.surface(EditorStyle.Token.SECTION_BG));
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
            stateBadge.color(Color.ofRgb(job.paused() ? 0xFFFF55 : 0x55FF55));
            row1.child(w(stateBadge));

            LabelComponent speedLbl = Components.label(GuiText.tr("gui.job_monitor.rate", job.blocksPerSecond()));
            speedLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            row1.child(w(speedLbl));

            FlowLayout r1Spacer = Containers.horizontalFlow(Sizing.expand(100), Sizing.fixed(1));
            row1.child(w(r1Spacer));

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

            ButtonComponent cancelBtn = BPViewBuilder.squareSemanticBtn(
                    GuiIconResources.CLOSE, 20, "jobs.item.cancel." + number,
                    Text.translatable("gui.job_monitor.btn_cancel"),
                    Semantic.DANGER_BG, Semantic.DANGER_HOVER, Semantic.DANGER, b -> {
                SystemCommandHelper.sendJobCancelCommand(number);
                JobListStore.request();
                showStatus(Text.translatable("gui.job_monitor.status.job_canceled", number).getString(), 0xFF5555);
                playClickSound();
            });
            row1.child(w(cancelBtn));

            card.child(row1);

            // 하단 줄: 진행 막대 (완료/전체)
            FlowLayout barWrapper = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(8));
            barWrapper.surface(Surface.flat(0x50000000));
            barWrapper.margins(Insets.top(4));

            FlowLayout barFill = Containers.horizontalFlow(Sizing.fill(Math.max(0, Math.min(100, job.percent()))), Sizing.fill(100));
            barFill.surface(Surface.flat(job.paused() ? 0xFF888888 : 0xFF4A90E2));
            barWrapper.child(barFill);
            card.child(barWrapper);

            var count = GuiText.tr("gui.job_monitor.progress", job.completed(), job.total(), job.percent());
            if (job.leftMs() >= 0) {
                count.append("  ").append(GuiText.tr("gui.job_monitor.eta_left", duration(job.leftMs()), clock(job.leftMs())));
            }
            LabelComponent countLbl = Components.label(count);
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

    private void showStatus(String msg, int colorRgb) {
        if (statusLabel != null) {
            statusLabel.text(Text.literal("  " + msg));
            statusLabel.color(Color.ofRgb(colorRgb));
        }
    }

    private void playClickSound() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getSoundManager() != null) {
            mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}
