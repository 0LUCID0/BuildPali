package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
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

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * ⚡ 비동기 작업 큐 & 성능 대시보드 모달 (BuildPaliJobMonitorModal)
 */
public final class BuildPaliJobMonitorModal {

    public static class JobEntry {
        public int id;
        public String name;
        public int progressPercent;
        public String speed;
        public String state;

        public JobEntry(int id, String name, int progressPercent, String speed, String state) {
            this.id = id;
            this.name = name;
            this.progressPercent = progressPercent;
            this.speed = speed;
            this.state = state;
        }
    }

    private final BuildPaliOwoMainScreen mainScreen;
    private final Runnable onClose;

    private FlowLayout overlay;
    private FlowLayout jobListContainer;
    private LabelComponent tpsLabel;
    private LabelComponent memLabel;
    private LabelComponent statusLabel;
    private final List<JobEntry> jobs = new ArrayList<>();
    private boolean ignoreFirstBackdropClick = true;

    public BuildPaliJobMonitorModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;

        jobs.add(new JobEntry(1, "구형 테라포밍 채우기 (//set)", 78, "52,400 b/s", "RUNNING"));
        jobs.add(new JobEntry(2, "절벽 노이즈 스무딩 브러시 (//smooth)", 34, "28,100 b/s", "RUNNING"));
        jobs.add(new JobEntry(3, "대규모 성벽 블루프린트 복원 (//paste)", 0, "대기 중", "QUEUED"));
    }

    public FlowLayout buildModal() {
        int sw = 854, sh = 480;
        var win = MinecraftClient.getInstance().getWindow();
        if (win != null) {
            sw = win.getScaledWidth();
            sh = win.getScaledHeight();
        }

        overlay = Containers.verticalFlow(Sizing.fixed(sw), Sizing.fixed(sh));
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

        int modalW = Math.min(680, sw - 30);
        int modalH = Math.min(450, sh - 30);

        FlowLayout root = Containers.verticalFlow(Sizing.fixed(modalW), Sizing.fixed(modalH));
        root.surface(Surface.flat(0xF0181A20));
        root.padding(Insets.of(12));
        root.mouseDown().subscribe((x, y, btn) -> true);

        // 상단 헤더
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        header.verticalAlignment(VerticalAlignment.CENTER);
        header.margins(Insets.bottom(8));

        LabelComponent title = Components.label(Text.literal("⚡ 비동기 작업 큐 & 성능 모니터"));
        title.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));

        statusLabel = Components.label(Text.literal("  [엔진 대시보드]"));
        statusLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        ButtonComponent closeBtn = Components.button(Text.literal("✕"), btn -> {
            if (onClose != null) onClose.run();
        });
        size(closeBtn, Sizing.fixed(20), Sizing.fixed(20));

        header.child(w(title));
        header.child(w(statusLabel));
        header.child(w(spacer));
        header.child(w(closeBtn));
        root.child(header);

        // 상단 성능 게이지 카드
        FlowLayout statsRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        statsRow.surface(Surface.flat(0x30000000));
        statsRow.padding(Insets.of(6));
        statsRow.margins(Insets.bottom(8));
        statsRow.gap(12);
        statsRow.verticalAlignment(VerticalAlignment.CENTER);

        tpsLabel = Components.label(Text.literal("서버 TPS: 20.0 / 20.0"));
        tpsLabel.color(Color.ofRgb(0x55FF55));
        statsRow.child(w(tpsLabel));

        Runtime rt = Runtime.getRuntime();
        long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        long maxMb = rt.maxMemory() / (1024 * 1024);
        memLabel = Components.label(Text.literal("메모리: " + usedMb + "MB / " + maxMb + "MB"));
        memLabel.color(Color.ofRgb(0x4A90E2));
        statsRow.child(w(memLabel));

        LabelComponent activeThreads = Components.label(Text.literal("활성 작업자 스레드: 4 Core"));
        activeThreads.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        statsRow.child(w(activeThreads));

        root.child(statsRow);

        // 작업 큐 목록 스크롤
        jobListContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        jobListContainer.gap(4);

        ScrollContainer<FlowLayout> jobScroll = Containers.verticalScroll(Sizing.fill(100), Sizing.fixed(modalH - 200), jobListContainer);
        jobScroll.surface(Surface.flat(0x20000000));
        jobScroll.padding(Insets.of(6));
        root.child(w(jobScroll));

        // 하단 전역 큐 제어 툴바
        FlowLayout footer = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        footer.verticalAlignment(VerticalAlignment.CENTER);
        footer.margins(Insets.top(8));
        footer.gap(6);

        ButtonComponent pauseAllBtn = Components.button(Text.literal("⏸️ 전체 일시정지"), b -> {
            mainScreen.sendPaletteCommand("/bp job pause all");
            for (JobEntry j : jobs) j.state = "PAUSED";
            refreshJobList();
            showStatus("전체 작업 일시정지 명령 전송됨", 0xFFFF55);
            playClickSound();
        });
        size(pauseAllBtn, Sizing.fixed(120), Sizing.fixed(22));
        footer.child(w(pauseAllBtn));

        ButtonComponent resumeAllBtn = Components.button(Text.literal("▶️ 전체 재개"), b -> {
            mainScreen.sendPaletteCommand("/bp job resume all");
            for (JobEntry j : jobs) j.state = "RUNNING";
            refreshJobList();
            showStatus("전체 작업 재개 명령 전송됨", 0x55FF55);
            playClickSound();
        });
        size(resumeAllBtn, Sizing.fixed(105), Sizing.fixed(22));
        footer.child(w(resumeAllBtn));

        ButtonComponent cancelAllBtn = Components.button(Text.literal("❌ 전체 취소"), b -> {
            mainScreen.sendPaletteCommand("/bp job cancel all");
            jobs.clear();
            refreshJobList();
            showStatus("전체 작업 취소 및 롤백 명령 전송됨", 0xFF5555);
            playClickSound();
        });
        size(cancelAllBtn, Sizing.fixed(105), Sizing.fixed(22));
        footer.child(w(cancelAllBtn));

        FlowLayout footerSpacer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        footer.child(w(footerSpacer));

        ButtonComponent closeBottomBtn = Components.button(Text.literal("닫기"), b -> {
            if (onClose != null) onClose.run();
        });
        size(closeBottomBtn, Sizing.fixed(60), Sizing.fixed(22));
        footer.child(w(closeBottomBtn));

        root.child(footer);

        refreshJobList();

        overlay.child(root);
        UIButtonStyler.apply(overlay);
        return overlay;
    }

    private void refreshJobList() {
        if (jobListContainer == null) return;
        jobListContainer.clearChildren();

        if (jobs.isEmpty()) {
            LabelComponent empty = Components.label(Text.literal("현재 실행 중이거나 대기 중인 비동기 작업이 없습니다."));
            empty.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            empty.margins(Insets.of(12));
            jobListContainer.child(w(empty));
            return;
        }

        for (int i = 0; i < jobs.size(); i++) {
            final int index = i;
            JobEntry job = jobs.get(i);

            FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            card.surface(Surface.flat(0x35101520));
            card.padding(Insets.of(6));
            card.margins(Insets.bottom(2));

            // 상단 줄: ID, 이름, 상태 배지, 속도
            FlowLayout row1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            row1.verticalAlignment(VerticalAlignment.CENTER);
            row1.gap(6);

            LabelComponent idLbl = Components.label(Text.literal("#" + job.id));
            idLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
            row1.child(w(idLbl));

            LabelComponent nameLbl = Components.label(Text.literal(job.name));
            nameLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
            size(nameLbl, Sizing.fixed(280), Sizing.fixed(16));
            row1.child(w(nameLbl));

            LabelComponent stateBadge = Components.label(Text.literal("[" + job.state + "]"));
            stateBadge.color(Color.ofRgb("RUNNING".equals(job.state) ? 0x55FF55 : "PAUSED".equals(job.state) ? 0xFFFF55 : 0xAAAAAA));
            row1.child(w(stateBadge));

            LabelComponent speedLbl = Components.label(Text.literal(job.speed));
            speedLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            row1.child(w(speedLbl));

            FlowLayout r1Spacer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
            row1.child(w(r1Spacer));

            ButtonComponent pauseBtn = Components.button(Text.literal("PAUSED".equals(job.state) ? "▶ 재개" : "⏸ 정지"), b -> {
                if ("PAUSED".equals(job.state)) {
                    mainScreen.sendPaletteCommand("/bp job resume " + job.id);
                    job.state = "RUNNING";
                } else {
                    mainScreen.sendPaletteCommand("/bp job pause " + job.id);
                    job.state = "PAUSED";
                }
                refreshJobList();
                playClickSound();
            });
            size(pauseBtn, Sizing.fixed(60), Sizing.fixed(18));
            row1.child(w(pauseBtn));

            ButtonComponent cancelBtn = Components.button(Text.literal("✕ 취소"), b -> {
                mainScreen.sendPaletteCommand("/bp job cancel " + job.id);
                jobs.remove(index);
                refreshJobList();
                showStatus("작업 #" + job.id + " 취소됨", 0xFF5555);
                playClickSound();
            });
            size(cancelBtn, Sizing.fixed(55), Sizing.fixed(18));
            row1.child(w(cancelBtn));

            card.child(row1);

            // 하단 줄: 프로그레스 바
            FlowLayout barWrapper = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(8));
            barWrapper.surface(Surface.flat(0x50000000));
            barWrapper.margins(Insets.top(4));

            FlowLayout barFill = Containers.horizontalFlow(Sizing.fill(job.progressPercent), Sizing.fill(100));
            barFill.surface(Surface.flat("RUNNING".equals(job.state) ? 0xFF4A90E2 : 0xFF888888));
            barWrapper.child(barFill);
            card.child(barWrapper);

            jobListContainer.child(card);
        }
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
