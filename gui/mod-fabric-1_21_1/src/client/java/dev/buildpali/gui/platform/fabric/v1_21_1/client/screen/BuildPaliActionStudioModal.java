package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.common.macro.ActionSequenceStore;
import dev.buildpali.gui.common.macro.ActionSequenceStore.ActionCard;
import dev.buildpali.gui.common.macro.ActionSequenceStore.ActionCategory;
import dev.buildpali.gui.common.macro.ActionSequenceStore.ActionSequence;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Semantic;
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
import org.lwjgl.glfw.GLFW;

import java.util.UUID;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

/**
 *  GUI 액션 시퀀스 & 매크로 스튜디오 모달 (BuildPaliActionStudioModal)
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

        // 적응형 다이얼로그 카드 (680~860px 너비, 420~560px 높이)
        FlowLayout root = AdaptiveContainer.autoCard(0.85, 0.85, 680, 860, 420, 560);
        root.surface(Surface.flat(0xF0181A20));
        root.padding(Insets.of(12));
        root.mouseDown().subscribe((x, y, btn) -> true);

        // 키보드 내비게이션 (Esc: 닫기)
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

        LabelComponent title = Components.label(Text.translatable("gui.action_studio.title"));
        title.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));

        statusLabel = Components.label(Text.translatable("gui.action_studio.status_seq"));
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

        // 본문: 좌우 2열 분할 레이아웃
        FlowLayout body = Containers.horizontalFlow(Sizing.fill(100), Sizing.expand());
        body.gap(8);

        // ── 좌측 시퀀스 사이드바 (32% 너비) ──
        FlowLayout leftSidebar = Containers.verticalFlow(Sizing.expand(32), Sizing.fill(100));
        leftSidebar.surface(Surface.flat(0x40000000));
        leftSidebar.padding(Insets.of(6));

        LabelComponent sidebarHeader = Components.label(Text.translatable("gui.action_studio.sidebar_header"));
        sidebarHeader.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        sidebarHeader.margins(Insets.bottom(4));
        leftSidebar.child(w(sidebarHeader));

        sequenceListContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        sequenceListContainer.gap(3);

        ScrollContainer<FlowLayout> seqScroll = Containers.verticalScroll(Sizing.fill(100), Sizing.expand(), sequenceListContainer);
        leftSidebar.child(w(seqScroll));

        FlowLayout leftActions = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        leftActions.margins(Insets.top(4));
        leftActions.gap(4);

        ButtonComponent newSeqBtn = BPViewBuilder.squareIconBtn(GuiIconResources.PLUS, 20, "action.new_seq",
                Text.translatable("gui.action_studio.new_seq"), b -> {
            ActionSequenceStore.createNewSequence("gui.action_studio.new_seq_name|" + (ActionSequenceStore.getSequences().size() + 1));
            refreshSequenceList();
            refreshActionTimeline();
            showStatus(Text.translatable("gui.action_studio.status_seq_created").getString(), 0x55FF55);
        });

        ButtonComponent delSeqBtn = BPViewBuilder.squareSemanticBtn(GuiIconResources.CLEAR, 20, "action.del_seq",
                Text.translatable("gui.action_studio.delete_seq"),
                Semantic.DANGER_BG, Semantic.DANGER_HOVER, Semantic.DANGER, b -> {
            ActionSequence active = ActionSequenceStore.getActiveSequence();
            if (active != null) {
                ActionSequenceStore.deleteSequence(active.getId());
                refreshSequenceList();
                refreshActionTimeline();
                showStatus(Text.translatable("gui.action_studio.status_seq_deleted").getString(), 0xFF5555);
            }
        });

        leftActions.child(w(newSeqBtn));
        leftActions.child(w(delSeqBtn));
        leftSidebar.child(leftActions);

        body.child(leftSidebar);

        // ── 우측 액션 카드 타임라인 (68% 너비) ──
        FlowLayout rightContent = Containers.verticalFlow(Sizing.expand(68), Sizing.fill(100));
        rightContent.surface(Surface.flat(0x30000000));
        rightContent.padding(Insets.of(6));

        FlowLayout seqInfoBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        seqInfoBar.verticalAlignment(VerticalAlignment.CENTER);
        seqInfoBar.margins(Insets.bottom(6));

        activeTitleLabel = Components.label(Text.translatable("gui.action_studio.seq_title_placeholder"));
        activeTitleLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));

        activeDescLabel = Components.label(Text.literal("  - ").append(Text.translatable("gui.action_studio.seq_desc_placeholder")));
        activeDescLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        activeDescLabel.horizontalSizing(Sizing.expand(100));   // wraps in what the title leaves

        seqInfoBar.child(w(activeTitleLabel));
        seqInfoBar.child(w(activeDescLabel));
        rightContent.child(seqInfoBar);

        actionCardListContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        actionCardListContainer.gap(4);

        ScrollContainer<FlowLayout> actionScroll = Containers.verticalScroll(Sizing.fill(100), Sizing.expand(), actionCardListContainer);
        rightContent.child(w(actionScroll));

        // 액션 추가 빠른 바
        FlowLayout addBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        addBar.verticalAlignment(VerticalAlignment.CENTER);
        addBar.margins(Insets.top(4));
        addBar.gap(3);

        LabelComponent addLabel = Components.label(Text.translatable("gui.action_studio.add_label"));
        addLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        addBar.child(w(addLabel));

        ButtonComponent addCopy = BPViewBuilder.squareIconBtn(GuiIconResources.CLIPBOARD, 20, "action.add_copy",
                Text.translatable("gui.action_studio.add_copy"),
                b -> addActionCard(ActionCategory.CLIPBOARD, "gui.action_studio.card.copy", "gui.action_studio.card.copy_selection", "/bp clip copy"));
        addBar.child(w(addCopy));

        ButtonComponent addRot = BPViewBuilder.squareIconBtn(GuiIconResources.ROTATE, 20, "action.add_rot",
                Text.translatable("gui.action_studio.add_rot"),
                b -> addActionCard(ActionCategory.TRANSFORM, "gui.action_studio.card.rotate90", "gui.action_studio.card.rotate90_first", "/bp clip rotate 90"));
        addBar.child(w(addRot));

        ButtonComponent addPaste = BPViewBuilder.squareIconBtn(GuiIconResources.PASTE, 20, "action.add_paste",
                Text.translatable("gui.action_studio.add_paste"),
                b -> addActionCard(ActionCategory.CLIPBOARD, "gui.action_studio.card.paste_no_air", "gui.action_studio.card.paste_at_aim", "/bp clip paste -a"));
        addBar.child(w(addPaste));

        ButtonComponent addReplace = BPViewBuilder.squareIconBtn(GuiIconResources.REPLACE, 20, "action.add_replace",
                Text.translatable("gui.action_studio.add_replace"),
                b -> addActionCard(ActionCategory.BLOCK_EDIT, "gui.action_studio.card.replace", "gui.action_studio.card.replace_detail", "/bp edit replace stone cobblestone"));
        addBar.child(w(addReplace));

        ButtonComponent addCustom = BPViewBuilder.squareIconBtn(GuiIconResources.COMMAND, 20, "action.add_custom",
                Text.translatable("gui.action_studio.add_custom"),
                b -> addActionCard(ActionCategory.CUSTOM, "gui.action_studio.card.custom", "gui.action_studio.card.custom_detail", "/bp help"));
        addBar.child(w(addCustom));

        rightContent.child(addBar);
        body.child(rightContent);
        root.child(body);

        // ── 하단 컨트롤러 툴바 ──
        FlowLayout footer = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        footer.verticalAlignment(VerticalAlignment.CENTER);
        footer.margins(Insets.top(8));
        footer.gap(6);

        recordBtn = Components.button(Text.empty(), b -> {
            boolean rec = !ActionSequenceStore.isRecording();
            ActionSequenceStore.setRecording(rec);
            updateRecordButton();
            if (rec) {
                showStatus(Text.translatable("gui.action_studio.status_recording").getString(), 0xFF5555);
            } else {
                showStatus(Text.translatable("gui.action_studio.status_rec_done").getString(), 0x55FF55);
                refreshActionTimeline();
            }
        });
        size(recordBtn, Sizing.fixed(22), Sizing.fixed(22));
        w(recordBtn).id("action.record");
        updateRecordButton();
        footer.child(w(recordBtn));

        ButtonComponent stepBtn = BPViewBuilder.squareIconBtn(GuiIconResources.STEP_FORWARD, 22, "action.step",
                Text.translatable("gui.action_studio.btn_step"), b -> {
            ActionSequence active = ActionSequenceStore.getActiveSequence();
            if (active != null && !active.getActions().isEmpty()) {
                int stepIdx = active.advanceStepCursor();
                boolean success = ActionSequenceStore.executeStep(active, stepIdx, mainScreen::sendPaletteCommand);
                showStatus(GuiText.tr("gui.action_studio.status_step", stepIdx + 1, active.getActions().size()).getString() + (success ? "" : " " + Text.translatable("gui.action_studio.step_skipped").getString()), 0xFFFF55);
                playClickSound();
            }
        });
        footer.child(w(stepBtn));

        ButtonComponent runAllBtn = BPViewBuilder.squareSemanticBtn(GuiIconResources.PLAY, 22, "action.run_all",
                Text.translatable("gui.action_studio.btn_run_all"),
                Semantic.SUCCESS, Semantic.SUCCESS_HOVER, Semantic.SUCCESS_HOVER, b -> {
            ActionSequence active = ActionSequenceStore.getActiveSequence();
            if (active != null) {
                int count = ActionSequenceStore.executeAll(active, mainScreen::sendPaletteCommand);
                showStatus(GuiText.tr("gui.action_studio.status_all", count).getString(), 0x55FF55);
                playClickSound();
            }
        });
        footer.child(w(runAllBtn));

        FlowLayout footerSpacer = Containers.horizontalFlow(Sizing.expand(100), Sizing.fixed(1));
        footer.child(w(footerSpacer));

        ButtonComponent closeBottomBtn = BPViewBuilder.squareIconBtn(GuiIconResources.CLOSE, 22, "action.close",
                Text.translatable("gui.action_studio.btn_close"), b -> {
            if (onClose != null) onClose.run();
        });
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
            active = ActionSequenceStore.createNewSequence("gui.action_studio.my_seq");
            refreshSequenceList();
        }
        active.addAction(new ActionCard(UUID.randomUUID().toString(), cat, title, detail, command, true));
        refreshActionTimeline();
        showStatus(Text.translatable("gui.action_studio.status_card_added", title).getString(), 0x55FF55);
        playClickSound();
    }

    private void updateRecordButton() {
        if (recordBtn == null) return;
        boolean rec = ActionSequenceStore.isRecording();
        if (rec) {
            GuiIconResources.styleSemanticSquareButton(recordBtn, GuiIconResources.STOP,
                    Semantic.DANGER, Semantic.DANGER_HOVER, Semantic.DANGER_HOVER);
            dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip(
                    recordBtn, Text.translatable("gui.action_studio.rec_stop"));
        } else {
            GuiIconResources.styleSquareIconButton(recordBtn, GuiIconResources.RECORD);
            dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip(
                    recordBtn, Text.translatable("gui.action_studio.rec_start"));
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

            LabelComponent nameLbl = Components.label(Text.literal(GuiText.label(seq.getName())));
            nameLbl.color(Color.ofArgb(isSelected ? 0xFFFFFFFF : EditorStyle.get(EditorStyle.Token.TEXT)));
            size(nameLbl, Sizing.fill(100), Sizing.fixed(16));

            item.mouseDown().subscribe((x, y, btn) -> {
                if (btn == 0) {
                    ActionSequenceStore.setActiveSequenceId(seq.getId());
                    seq.setStepCursor(0);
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
            activeTitleLabel.text(Text.translatable("gui.action_studio.no_seq_selected"));
            activeDescLabel.text(Text.empty());
            return;
        }

        activeTitleLabel.text(Text.literal(GuiText.label(active.getName()) + " (" + active.getActions().size() + ")"));
        activeDescLabel.text(Text.literal("  - " + GuiText.label(active.getDescription())));

        var actions = active.getActions();
        for (int i = 0; i < actions.size(); i++) {
            final int index = i;
            ActionCard card = actions.get(i);

            FlowLayout cardRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());   // as tall as its wrapped text
            cardRow.surface(Surface.flat(card.isEnabled() ? 0x401A2436 : 0x20151515));
            cardRow.padding(Insets.of(4, 4, 6, 6));
            cardRow.verticalAlignment(VerticalAlignment.CENTER);
            cardRow.gap(4);

            // 1. 순번 및 활성화 체크박스
            var toggleBtn = new dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.LeverComponent(Text.translatable("gui.action_studio.card_enabled"),
                card::isEnabled, v -> {
                    card.setEnabled(v);
                    // the row's colour follows it; not while this click is being handled by the row
                    net.minecraft.client.MinecraftClient.getInstance().send(this::refreshActionTimeline);
                }).compact();
            size(toggleBtn, Sizing.fixed(26), Sizing.fixed(16));
            cardRow.child(w(toggleBtn));

            // 2. 카테고리 배지
            LabelComponent badge = Components.label(Text.literal("[" + card.getCategory().icon + "]"));
            badge.color(Color.ofRgb(0x4A90E2));
            cardRow.child(w(badge));

            // 3. 타이틀 및 상세
            // what the switch, badge and buttons leave, wrapping (70% of the row ran the buttons out on a small screen)
            FlowLayout textCol = Containers.verticalFlow(Sizing.expand(100), Sizing.content());
            LabelComponent cardTitle = Components.label(Text.literal((index + 1) + ". " + GuiText.label(card.getTitle())));
            cardTitle.color(Color.ofArgb(card.isEnabled() ? EditorStyle.get(EditorStyle.Token.TEXT) : EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));

            LabelComponent cardDetail = Components.label(Text.literal(GuiText.label(card.getDetail()) + "  (" + card.getCommand() + ")"));
            cardDetail.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));

            cardTitle.horizontalSizing(Sizing.fill(100));
            cardDetail.horizontalSizing(Sizing.fill(100));
            textCol.child(w(cardTitle));
            textCol.child(w(cardDetail));
            cardRow.child(textCol);

            // 4. 컨트롤 버튼: 위로, 아래로, 삭제
            ButtonComponent upBtn = GuiIconResources.styleSquareIconButton(Components.button(Text.empty(), b -> {
                active.moveUp(index);
                refreshActionTimeline();
            }), GuiIconResources.ARROW_UP);
            size(upBtn, Sizing.fixed(18), Sizing.fixed(18));
            if (index == 0) upBtn.active = false;

            ButtonComponent downBtn = GuiIconResources.styleSquareIconButton(Components.button(Text.empty(), b -> {
                active.moveDown(index);
                refreshActionTimeline();
            }), GuiIconResources.ARROW_DOWN);
            size(downBtn, Sizing.fixed(18), Sizing.fixed(18));
            if (index == actions.size() - 1) downBtn.active = false;

            ButtonComponent delBtn = GuiIconResources.styleCloseButton(Components.button(Text.empty(), b -> {
                active.removeAction(index);
                refreshActionTimeline();
            }));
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
