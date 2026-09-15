package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ActionSequenceStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ActionSequenceStore.ActionCard;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ActionSequenceStore.ActionCategory;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ActionSequenceStore.ActionSequence;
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

import java.util.UUID;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 🎬 GUI 액션 시퀀스 & 매크로 스튜디오 모달 (BuildPaliActionStudioModal)
 */
public final class BuildPaliActionStudioModal {

    private final BuildPaliOwoMainScreen mainScreen;
    private final Runnable onClose;

    private FlowLayout overlay;
    private FlowLayout sequenceListContainer;
    private FlowLayout actionCardListContainer;
    private LabelComponent activeTitleLabel;
    private LabelComponent activeDescLabel;
    private LabelComponent statusLabel;
    private ButtonComponent recordBtn;

    private int stepDebugIndex = 0;
    private boolean ignoreFirstBackdropClick = true;

    public BuildPaliActionStudioModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;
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

        int modalW = Math.min(780, sw - 30);
        int modalH = Math.min(480, sh - 30);

        FlowLayout root = Containers.verticalFlow(Sizing.fixed(modalW), Sizing.fixed(modalH));
        root.surface(Surface.flat(0xF0181A20));
        root.padding(Insets.of(12));
        root.mouseDown().subscribe((x, y, btn) -> true);

        // 상단 헤더
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        header.verticalAlignment(VerticalAlignment.CENTER);
        header.margins(Insets.bottom(8));

        LabelComponent title = Components.label(Text.literal("🎬 GUI 액션 시퀀서 & 매크로 스튜디오"));
        title.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));

        statusLabel = Components.label(Text.literal("  [시각적 블록 시퀀서]"));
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

        // 본문
        FlowLayout body = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(modalH - 95));
        body.gap(8);

        // ── 좌측 시퀀스 사이드바 ──
        FlowLayout leftSidebar = Containers.verticalFlow(Sizing.fixed(220), Sizing.fill(100));
        leftSidebar.surface(Surface.flat(0x40000000));
        leftSidebar.padding(Insets.of(6));

        LabelComponent sidebarHeader = Components.label(Text.literal("📁 저장된 시퀀스"));
        sidebarHeader.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        sidebarHeader.margins(Insets.bottom(4));
        leftSidebar.child(w(sidebarHeader));

        sequenceListContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        sequenceListContainer.gap(3);

        ScrollContainer<FlowLayout> seqScroll = Containers.verticalScroll(Sizing.fill(100), Sizing.fill(100), sequenceListContainer);
        leftSidebar.child(w(seqScroll));

        FlowLayout leftActions = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        leftActions.margins(Insets.top(4));
        leftActions.gap(4);

        ButtonComponent newSeqBtn = Components.button(Text.literal("+ 새 시퀀스"), b -> {
            ActionSequenceStore.createNewSequence("새 시퀀스 #" + (ActionSequenceStore.getSequences().size() + 1));
            refreshSequenceList();
            refreshActionTimeline();
            showStatus("새 시퀀스 생성됨", 0x55FF55);
        });
        size(newSeqBtn, Sizing.fixed(100), Sizing.fixed(18));

        ButtonComponent delSeqBtn = Components.button(Text.literal("🗑️ 삭제"), b -> {
            ActionSequence active = ActionSequenceStore.getActiveSequence();
            if (active != null) {
                ActionSequenceStore.deleteSequence(active.getId());
                refreshSequenceList();
                refreshActionTimeline();
                showStatus("시퀀스 삭제됨", 0xFF5555);
            }
        });
        size(delSeqBtn, Sizing.fixed(100), Sizing.fixed(18));

        leftActions.child(w(newSeqBtn));
        leftActions.child(w(delSeqBtn));
        leftSidebar.child(leftActions);

        body.child(leftSidebar);

        // ── 우측 액션 카드 타임라인 ──
        FlowLayout rightContent = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
        rightContent.surface(Surface.flat(0x30000000));
        rightContent.padding(Insets.of(6));

        FlowLayout seqInfoBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        seqInfoBar.verticalAlignment(VerticalAlignment.CENTER);
        seqInfoBar.margins(Insets.bottom(6));

        activeTitleLabel = Components.label(Text.literal("시퀀스 제목"));
        activeTitleLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));

        activeDescLabel = Components.label(Text.literal("  - 시퀀스 설명"));
        activeDescLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));

        seqInfoBar.child(w(activeTitleLabel));
        seqInfoBar.child(w(activeDescLabel));
        rightContent.child(seqInfoBar);

        actionCardListContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        actionCardListContainer.gap(4);

        ScrollContainer<FlowLayout> actionScroll = Containers.verticalScroll(Sizing.fill(100), Sizing.fill(100), actionCardListContainer);
        rightContent.child(w(actionScroll));

        // 액션 추가 빠른 바
        FlowLayout addBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        addBar.verticalAlignment(VerticalAlignment.CENTER);
        addBar.margins(Insets.top(4));
        addBar.gap(3);

        LabelComponent addLabel = Components.label(Text.literal("블록 추가: "));
        addLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        addBar.child(w(addLabel));

        ButtonComponent addCopy = Components.button(Text.literal("✂️ 복사"), b -> addActionCard(ActionCategory.CLIPBOARD, "클립보드 복사", "선택 영역 복사", "/bp clip copy"));
        size(addCopy, Sizing.fixed(60), Sizing.fixed(16));
        addBar.child(w(addCopy));

        ButtonComponent addRot = Components.button(Text.literal("🔄 90°회전"), b -> addActionCard(ActionCategory.TRANSFORM, "Y축 90° 회전", "클립보드 90도 회전", "/bp clip rotate 90"));
        size(addRot, Sizing.fixed(72), Sizing.fixed(16));
        addBar.child(w(addRot));

        ButtonComponent addPaste = Components.button(Text.literal("📋 붙여넣기"), b -> addActionCard(ActionCategory.CLIPBOARD, "공기 제외 붙여넣기", "조준점에 붙여넣기", "/bp clip paste -a"));
        size(addPaste, Sizing.fixed(75), Sizing.fixed(16));
        addBar.child(w(addPaste));

        ButtonComponent addReplace = Components.button(Text.literal("🧱 치환"), b -> addActionCard(ActionCategory.BLOCK_EDIT, "블록 치환", "돌을 조약돌로 치환", "/bp edit replace stone cobblestone"));
        size(addReplace, Sizing.fixed(60), Sizing.fixed(16));
        addBar.child(w(addReplace));

        ButtonComponent addCustom = Components.button(Text.literal("+ 커스텀"), b -> addActionCard(ActionCategory.CUSTOM, "사용자 정의 작업", "커스텀 빌드 명령", "/bp help"));
        size(addCustom, Sizing.fixed(65), Sizing.fixed(16));
        addBar.child(w(addCustom));

        rightContent.child(addBar);
        body.child(rightContent);
        root.child(body);

        // ── 하단 컨트롤러 툴바 ──
        FlowLayout footer = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        footer.verticalAlignment(VerticalAlignment.CENTER);
        footer.margins(Insets.top(8));
        footer.gap(6);

        recordBtn = Components.button(Text.literal("🔴 GUI 녹화 시작"), b -> {
            boolean rec = !ActionSequenceStore.isRecording();
            ActionSequenceStore.setRecording(rec);
            updateRecordButton();
            if (rec) {
                showStatus("🔴 GUI 액션 녹화 중... (버튼/도구 조작 자동 기록)", 0xFF5555);
            } else {
                showStatus("녹화 완료됨", 0x55FF55);
                refreshActionTimeline();
            }
        });
        size(recordBtn, Sizing.fixed(125), Sizing.fixed(22));
        updateRecordButton();
        footer.child(w(recordBtn));

        ButtonComponent stepBtn = Components.button(Text.literal("⏯️ 1단계씩 실행 (Step)"), b -> {
            ActionSequence active = ActionSequenceStore.getActiveSequence();
            if (active != null && !active.getActions().isEmpty()) {
                if (stepDebugIndex >= active.getActions().size()) {
                    stepDebugIndex = 0;
                }
                boolean success = ActionSequenceStore.executeStep(active, stepDebugIndex, mainScreen);
                showStatus("단계 [" + (stepDebugIndex + 1) + "/" + active.getActions().size() + "] 실행됨" + (success ? "" : " (비활성 건너뜀)"), 0xFFFF55);
                stepDebugIndex = (stepDebugIndex + 1) % active.getActions().size();
                playClickSound();
            }
        });
        size(stepBtn, Sizing.fixed(145), Sizing.fixed(22));
        footer.child(w(stepBtn));

        ButtonComponent runAllBtn = Components.button(Text.literal("▶ 전체 실행 (Run All)"), b -> {
            ActionSequence active = ActionSequenceStore.getActiveSequence();
            if (active != null) {
                int count = ActionSequenceStore.executeAll(active, mainScreen);
                showStatus("총 " + count + "개 활성 액션 카드 일괄 실행 완료!", 0x55FF55);
                playClickSound();
            }
        });
        size(runAllBtn, Sizing.fixed(140), Sizing.fixed(22));
        footer.child(w(runAllBtn));

        FlowLayout footerSpacer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        footer.child(w(footerSpacer));

        ButtonComponent closeBottomBtn = Components.button(Text.literal("닫기"), b -> {
            if (onClose != null) onClose.run();
        });
        size(closeBottomBtn, Sizing.fixed(60), Sizing.fixed(22));
        footer.child(w(closeBottomBtn));

        root.child(footer);

        refreshSequenceList();
        refreshActionTimeline();

        overlay.child(root);
        UIButtonStyler.apply(overlay);
        return overlay;
    }

    private void addActionCard(ActionCategory cat, String title, String detail, String command) {
        ActionSequence active = ActionSequenceStore.getActiveSequence();
        if (active == null) {
            active = ActionSequenceStore.createNewSequence("내 시퀀스");
            refreshSequenceList();
        }
        active.addAction(new ActionCard(UUID.randomUUID().toString(), cat, title, detail, command, true));
        refreshActionTimeline();
        showStatus("액션 카드 추가됨: " + title, 0x55FF55);
        playClickSound();
    }

    private void updateRecordButton() {
        if (recordBtn == null) return;
        if (ActionSequenceStore.isRecording()) {
            recordBtn.setMessage(Text.literal("⏹️ 녹화 중지"));
        } else {
            recordBtn.setMessage(Text.literal("🔴 GUI 녹화 시작"));
        }
    }

    private void refreshSequenceList() {
        if (sequenceListContainer == null) return;
        sequenceListContainer.clearChildren();

        var sequences = ActionSequenceStore.getSequences();
        var active = ActionSequenceStore.getActiveSequence();

        for (ActionSequence seq : sequences) {
            boolean isSelected = active != null && active.getId().equals(seq.getId());
            FlowLayout item = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
            item.surface(Surface.flat(isSelected ? 0x604A90E2 : 0x20FFFFFF));
            item.padding(Insets.of(3, 3, 6, 6));
            item.verticalAlignment(VerticalAlignment.CENTER);

            LabelComponent nameLbl = Components.label(Text.literal((isSelected ? "▶ " : "  ") + seq.getName()));
            nameLbl.color(Color.ofArgb(isSelected ? 0xFFFFFFFF : EditorStyle.get(EditorStyle.Token.TEXT)));
            size(nameLbl, Sizing.fixed(160), Sizing.fixed(16));

            item.mouseDown().subscribe((x, y, btn) -> {
                if (btn == 0) {
                    ActionSequenceStore.setActiveSequenceId(seq.getId());
                    stepDebugIndex = 0;
                    refreshSequenceList();
                    refreshActionTimeline();
                    playClickSound();
                    return true;
                }
                return false;
            });

            item.child(w(nameLbl));
            sequenceListContainer.child(item);
        }
    }

    private void refreshActionTimeline() {
        if (actionCardListContainer == null) return;
        actionCardListContainer.clearChildren();

        var active = ActionSequenceStore.getActiveSequence();
        if (active == null) {
            activeTitleLabel.text(Text.literal("선택된 시퀀스 없음"));
            activeDescLabel.text(Text.literal(""));
            return;
        }

        activeTitleLabel.text(Text.literal(active.getName() + " (" + active.getActions().size() + "개 액션)"));
        activeDescLabel.text(Text.literal("  - " + active.getDescription()));

        var actions = active.getActions();
        for (int i = 0; i < actions.size(); i++) {
            final int index = i;
            ActionCard card = actions.get(i);

            FlowLayout cardRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(32));
            cardRow.surface(Surface.flat(card.isEnabled() ? 0x401A2436 : 0x20151515));
            cardRow.padding(Insets.of(4, 4, 6, 6));
            cardRow.verticalAlignment(VerticalAlignment.CENTER);
            cardRow.gap(4);

            // 1. 순번 및 활성화 체크박스
            ButtonComponent toggleBtn = Components.button(Text.literal(card.isEnabled() ? "☑" : "☐"), b -> {
                card.setEnabled(!card.isEnabled());
                refreshActionTimeline();
            });
            size(toggleBtn, Sizing.fixed(20), Sizing.fixed(20));
            cardRow.child(w(toggleBtn));

            // 2. 카테고리 배지
            LabelComponent badge = Components.label(Text.literal("[" + card.getCategory().icon + "]"));
            badge.color(Color.ofRgb(0x4A90E2));
            cardRow.child(w(badge));

            // 3. 타이틀 및 상세
            FlowLayout textCol = Containers.verticalFlow(Sizing.fixed(240), Sizing.content());
            LabelComponent cardTitle = Components.label(Text.literal((index + 1) + ". " + card.getTitle()));
            cardTitle.color(Color.ofArgb(card.isEnabled() ? EditorStyle.get(EditorStyle.Token.TEXT) : EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));

            LabelComponent cardDetail = Components.label(Text.literal(card.getDetail() + "  (" + card.getCommand() + ")"));
            cardDetail.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));

            textCol.child(w(cardTitle));
            textCol.child(w(cardDetail));
            cardRow.child(textCol);

            FlowLayout cardSpacer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
            cardRow.child(w(cardSpacer));

            // 4. 컨트롤 버튼: 위로, 아래로, 삭제
            ButtonComponent upBtn = Components.button(Text.literal("▲"), b -> {
                active.moveUp(index);
                refreshActionTimeline();
            });
            size(upBtn, Sizing.fixed(18), Sizing.fixed(18));
            if (index == 0) upBtn.active = false;

            ButtonComponent downBtn = Components.button(Text.literal("▼"), b -> {
                active.moveDown(index);
                refreshActionTimeline();
            });
            size(downBtn, Sizing.fixed(18), Sizing.fixed(18));
            if (index == actions.size() - 1) downBtn.active = false;

            ButtonComponent delBtn = Components.button(Text.literal("✕"), b -> {
                active.removeAction(index);
                refreshActionTimeline();
            });
            size(delBtn, Sizing.fixed(18), Sizing.fixed(18));

            cardRow.child(w(upBtn));
            cardRow.child(w(downBtn));
            cardRow.child(w(delBtn));

            actionCardListContainer.child(cardRow);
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
