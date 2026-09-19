package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.integration.CommandBuilder;
import net.minecraft.util.math.BlockPos;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardHistoryStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

/**
 * 📋 클립보드 스냅샷 히스토리 모달 (BuildPaliClipboardHistoryModal)
 *
 * <p>최근 복사/잘라내기한 클립보드 구조물 스냅샷을 열람하고,
 * 원하는 이전 클립을 즉시 현재 활성 클립보드로 복구하거나
 * 3D 카메라 조준점(Crosshair Target) 위치에 즉시 붙여넣는 인스크린 모달입니다.</p>
 */
public final class BuildPaliClipboardHistoryModal {

    private final BuildPaliOwoMainScreen mainScreen;
    private final Runnable onClose;

    private FlowLayout overlay;
    private FlowLayout listContainer;
    private FlowLayout detailContainer;
    private int selectedIndex = 0;
    private boolean ignoreFirstBackdropClick = true;
    /** The store's answer the list shows; a newer one rebuilds it. */
    private long shownVersion = -1;
    private long lastAskedMs = System.currentTimeMillis();

    public BuildPaliClipboardHistoryModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;
        ClipboardHistoryStore.request();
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
        overlay.surface(Surface.BLANK); // ScreenDimRenderer handles dimming
        overlay.horizontalAlignment(HorizontalAlignment.CENTER);
        overlay.verticalAlignment(VerticalAlignment.CENTER);
        ignoreFirstBackdropClick = true;

        overlay.mouseDown().subscribe((x, y, btn) -> {
            if (ignoreFirstBackdropClick) {
                ignoreFirstBackdropClick = false;
                return true;
            }
            closeModal();
            return true;
        });

        // 적응형 다이얼로그 카드 (680~880px 너비, 440~580px 높이)
        int cardW = AdaptiveContainer.resolveResponsiveWidth(0.85, 680, 880);
        int innerW = Math.max(120, cardW - 24);
        FlowLayout card = AdaptiveContainer.autoCard(0.85, 0.85, 680, 880, 440, 580);
        Surface cardSurface = EditorStyle.surface(EditorStyle.Token.POPUP_BG);
        card.surface((context, component) -> {
            cardSurface.draw(context, component);
            // ask again once a second (a copy made meanwhile shows up)
            long now = System.currentTimeMillis();
            if (now - lastAskedMs >= 1000) {
                lastAskedMs = now;
                ClipboardHistoryStore.request();
            }
            // the server's answer came in: show it (next tick, not while drawing)
            long v = ClipboardHistoryStore.version();
            if (v != shownVersion) {
                shownVersion = v;
                MinecraftClient.getInstance().send(() -> {
                    selectedIndex = Math.max(0, Math.min(selectedIndex, ClipboardHistoryStore.getEntries().size() - 1));
                    rebuildList();
                    rebuildDetail();
                });
            }
        });
        card.padding(Insets.of(12));
        card.gap(8);
        card.mouseDown().subscribe((x, y, btn) -> true);

        // 키보드 내비게이션 (Esc: 닫기, Enter: 복원, 위/아래 방향키: 스냅샷 탐색)
        card.keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                closeModal();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                applySelectedSnapshot();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_UP) {
                if (selectedIndex > 0) {
                    selectedIndex--;
                    playClickSound();
                    rebuildList();
                    rebuildDetail();
                }
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_DOWN) {
                int total = ClipboardHistoryStore.getEntries().size();
                if (selectedIndex < total - 1) {
                    selectedIndex++;
                    playClickSound();
                    rebuildList();
                    rebuildDetail();
                }
                return true;
            }
            return false;
        });

        // 1. 헤더 (아이콘 + 타이틀 + 전체 비우기 + ✖ 닫기)
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        header.verticalAlignment(VerticalAlignment.CENTER);

        int titleFill = AdaptiveContainer.fillRemainingPercent(innerW, 80 + 20 + 12, 50, 85);
        var titleLbl = Components.label(Text.translatable("gui.clipboard_history.title"));
        titleLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        titleLbl.sizing(Sizing.fill(titleFill), Sizing.content());
        header.child(w(titleLbl));

        var clearBtn = Components.button(Text.translatable("gui.clipboard_history.btn_clear_all"), b -> {
            playClickSound();
            GuiEditorPackets.bpCommand("clip history clear");
            ClipboardHistoryStore.request();
        });
        size(clearBtn, Sizing.content(), Sizing.fixed(20));
        clearBtn.renderer(EditorStyle.button());
        header.child(w(clearBtn));

        var closeBtn = Components.button(Text.literal("✖"), b -> closeModal());
        size(closeBtn, Sizing.fixed(20), Sizing.fixed(20));
        closeBtn.renderer(EditorStyle.button());
        UIButtonStyler.markCustomRenderer(closeBtn);
        header.child(w(closeBtn));
        card.child(header);

        // 2. 바디 2열 레이아웃 (좌: 히스토리 목록 42%, 우: 세부 정보 및 동작 58%)
        FlowLayout body = Containers.horizontalFlow(Sizing.fill(100), Sizing.expand());
        body.gap(8);

        // ── 좌측: 스냅샷 목록 ──
        FlowLayout leftCol = Containers.verticalFlow(Sizing.fill(42), Sizing.fill(100));
        leftCol.surface(Surface.flat(0xFF1E1E24));
        leftCol.padding(Insets.of(6));
        leftCol.gap(4);

        listContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        listContainer.gap(3);

        var scroll = Containers.verticalScroll(Sizing.fill(100), Sizing.expand(), listContainer);
        scroll.scrollbar(ScrollContainer.Scrollbar.vanilla());
        scroll.padding(Insets.of(2));
        leftCol.child(scroll);
        body.child(leftCol);

        // ── 우측: 세부 정보 & 액션 버튼 ──
        FlowLayout rightCol = Containers.verticalFlow(Sizing.fill(58), Sizing.fill(100));
        rightCol.surface(Surface.flat(0xFF1E1E24));
        rightCol.padding(Insets.of(10));
        rightCol.gap(8);

        detailContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
        rightCol.child(detailContainer);
        body.child(rightCol);

        card.child(body);
        overlay.child(card);

        rebuildList();
        rebuildDetail();

        return overlay;
    }

    private void rebuildList() {
        if (listContainer == null) return;
        listContainer.clearChildren();

        List<ClipboardHistoryStore.ClipboardEntry> entries = ClipboardHistoryStore.getEntries();
        if (entries.isEmpty()) {
            var emptyLbl = Components.label(Text.translatable("gui.clipboard_history.empty_list"));
            emptyLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            listContainer.child(w(emptyLbl));
            return;
        }

        for (int i = 0; i < entries.size(); i++) {
            final int index = i;
            var entry = entries.get(i);
            boolean isSelected = (index == selectedIndex);

            String label = (isSelected ? "▸ " : "• ") + GuiText.tr("gui.clipboard_history.row", entry.formattedTime(),
                    entry.width(), entry.height(), entry.depth(), entry.blockCount()).getString()
                    + (entry.current() ? "  ◆" : "");

            var itemBtn = Components.button(Text.literal(label), b -> {
                playClickSound();
                selectedIndex = index;
                rebuildList();
                rebuildDetail();
            });
            size(itemBtn, Sizing.fill(100), Sizing.fixed(22));
            itemBtn.renderer(EditorStyle.button());
            listContainer.child(w(itemBtn));
        }

        UIButtonStyler.apply(listContainer);
    }

    private void rebuildDetail() {
        if (detailContainer == null) return;
        detailContainer.clearChildren();

        List<ClipboardHistoryStore.ClipboardEntry> entries = ClipboardHistoryStore.getEntries();
        if (entries.isEmpty() || selectedIndex < 0 || selectedIndex >= entries.size()) {
            detailContainer.horizontalAlignment(HorizontalAlignment.CENTER);
            detailContainer.verticalAlignment(VerticalAlignment.CENTER);

            var emptyLbl = Components.label(Text.translatable("gui.clipboard_history.empty_detail"));
            emptyLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            detailContainer.child(w(emptyLbl));
            return;
        }

        detailContainer.horizontalAlignment(HorizontalAlignment.LEFT);
        detailContainer.verticalAlignment(VerticalAlignment.TOP);

        var entry = entries.get(selectedIndex);

        // 1. 헤더 라벨
        var titleLbl = Components.label(Text.translatable("gui.clipboard_history.snapshot_title", entry.formattedTime()));
        titleLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        detailContainer.child(w(titleLbl));

        // 2. 메타데이터 박스
        FlowLayout metaCard = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        metaCard.surface(Surface.flat(0xFF141418));
        metaCard.padding(Insets.of(8));
        metaCard.gap(4);

        metaCard.child(w(Components.label(GuiText.tr("gui.clipboard_history.meta_dim", entry.width(), entry.height(), entry.depth()))));
        metaCard.child(w(Components.label(GuiText.tr("gui.clipboard_history.meta_blocks", entry.blockCount()))));
        metaCard.child(w(Components.label(Text.translatable("gui.clipboard_history.meta_captured", entry.formattedTime()))));
        metaCard.child(w(Components.label(Text.translatable("gui.clipboard_history.meta_target_mode"))));
        detailContainer.child(metaCard);

        // 여백 확장
        FlowLayout spacer = Containers.verticalFlow(Sizing.fill(100), Sizing.expand());
        detailContainer.child(spacer);

        // 3. 액션 버튼 행
        FlowLayout actions = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        actions.gap(6);
        actions.verticalAlignment(VerticalAlignment.CENTER);

        var restoreBtn = Components.button(Text.translatable("gui.clipboard_history.btn_restore"), b -> applySelectedSnapshot());
        int actionBtnFill = AdaptiveContainer.fillColumnsPercent(100, 2, 6);
        size(restoreBtn, Sizing.fill(actionBtnFill), Sizing.fixed(22));
        restoreBtn.renderer(EditorStyle.button());
        tooltip(restoreBtn, Text.translatable("gui.clipboard_history.tip_restore"));
        actions.child(w(restoreBtn));

        var pasteBtn = Components.button(Text.translatable("gui.clipboard_history.btn_paste_target"), b -> {
            playClickSound();
            BlockPos aimed = CommandContextHelper.getCrosshairTarget();
            if (aimed == null) {
                EditorState.get().showToast(Text.translatable("gui.panel.common.no_target").getString(), true);
                return;
            }
            // that clipboard becomes the server's, then it is pasted on the aimed block
            GuiEditorPackets.bpCommand("clip history slot " + entry.slot());
            GuiEditorPackets.pasteAt(aimed.up());
            closeModal();
        });
        size(pasteBtn, Sizing.fill(actionBtnFill), Sizing.fixed(22));
        pasteBtn.renderer(ButtonComponent.Renderer.flat(
                0xFF2563EB,
                0xFF3B82F6,
                0xFF1D4ED8
        ));
        UIButtonStyler.markCustomRenderer(pasteBtn);
        tooltip(pasteBtn, Text.translatable("gui.clipboard_history.tip_paste"));
        actions.child(w(pasteBtn));

        detailContainer.child(actions);
    }

    private void applySelectedSnapshot() {
        List<ClipboardHistoryStore.ClipboardEntry> entries = ClipboardHistoryStore.getEntries();
        if (selectedIndex >= 0 && selectedIndex < entries.size()) {
            var entry = entries.get(selectedIndex);
            playClickSound();
            // the server's clipboard becomes that one; it sends its blocks for the preview
            GuiEditorPackets.bpCommand("clip history slot " + entry.slot());
            EditorState.get().armPastePlacement();
            EditorState.get().showToast(GuiText.tr("gui.clipboard_history.toast.restored", entry.blockCount()).getString(), false);
            closeModal();
        }
    }

    public void closeModal() {
        playClickSound();
        if (onClose != null) onClose.run();
    }

    private void playClickSound() {
        var mc = MinecraftClient.getInstance();
        if (mc != null && mc.getSoundManager() != null) {
            mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        }
    }
}
