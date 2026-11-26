package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.integration.CommandBuilder;
import net.minecraft.util.math.BlockPos;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardHistoryStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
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
 *  클립보드 스냅샷 히스토리 모달 (BuildPaliClipboardHistoryModal)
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
    /** The store's answer the list shows; a newer one rebuilds it. */
    private long shownVersion = -1;
    private long lastAskedMs = System.currentTimeMillis();

    public BuildPaliClipboardHistoryModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;
        ClipboardHistoryStore.request();
    }

    public FlowLayout buildModal() {
        overlay = ModalChrome.backdrop(this::closeModal);

        // 적응형 다이얼로그 카드 (680~880px 너비, 440~580px 높이)
        FlowLayout card = ModalChrome.styleCardWithHook(
                AdaptiveContainer.autoCard(0.85, 0.85, 680, 880, 440, 580), () -> {
            long now = System.currentTimeMillis();
            if (now - lastAskedMs >= 1000) {
                lastAskedMs = now;
                ClipboardHistoryStore.request();
            }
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

        // 1. 헤더 (타이틀 + 전체 비우기 + ✗ 닫기)
        var clearBtn = BPViewBuilder.squareDangerBtn(GuiIconResources.CLEAR, ModalChrome.CLOSE_SIZE, "cliphist.clear_all",
                Text.translatable("gui.clipboard_history.btn_clear_all"), b -> {
            playClickSound();
            if (ClipboardHistoryStore.getEntries().isEmpty()) return;
            Runnable doClear = () -> {
                GuiEditorPackets.bpCommand("clip history clear");
                ClipboardHistoryStore.request();
                EditorState.get().showToast(Text.translatable("gui.clipboard_history.toast.cleared").getString(), false);
            };
            if (mainScreen != null) {
                mainScreen.modals().openDecisionModal(
                        Text.translatable("gui.clipboard_history.btn_clear_all").getString(),
                        Text.translatable("gui.clipboard_history.clear_confirm_headline").getString(),
                        Text.translatable("gui.clipboard_history.clear_confirm_detail").getString(),
                        "",
                        Text.translatable("gui.clipboard_history.btn_clear_all").getString(),
                        Text.translatable("gui.modal.cancel").getString(),
                        0,
                        doClear,
                        null
                );
            } else {
                doClear.run();
            }
        });
        card.child(ModalChrome.headerBlock(
                Text.translatable("gui.clipboard_history.title"), null, null, this::closeModal, w(clearBtn)));

        // 2. 바디 2열 레이아웃 (좌: 히스토리 목록 42%, 우: 세부 정보 및 동작 58%)
        FlowLayout body = Containers.horizontalFlow(Sizing.fill(100), Sizing.expand());
        body.gap(8);

        // ── 좌측: 스냅샷 목록 ──
        FlowLayout leftCol = Containers.verticalFlow(Sizing.expand(42), Sizing.fill(100));
        leftCol.surface(EditorStyle.modalSectionSurface());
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
        FlowLayout rightCol = Containers.verticalFlow(Sizing.expand(58), Sizing.fill(100));
        rightCol.surface(EditorStyle.modalSectionSurface());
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
            emptyLbl.sizing(Sizing.fill(100), Sizing.content());
            emptyLbl.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
            listContainer.child(w(emptyLbl));
            return;
        }

        for (int i = 0; i < entries.size(); i++) {
            final int index = i;
            var entry = entries.get(i);
            boolean isSelected = (index == selectedIndex);

            String rawRow = GuiText.tr("gui.clipboard_history.row", entry.formattedTime(),
                    entry.width(), entry.height(), entry.depth(), entry.blockCount()).getString();
            String label = entry.current()
                    ? "[" + Text.translatable("gui.clipboard_history.badge_current").getString() + "] " + rawRow
                    : rawRow;

            var itemBtn = Components.button(EditorStyle.styledButtonText(Text.literal(label), isSelected), b -> {
                playClickSound();
                selectedIndex = index;
                rebuildList();
                rebuildDetail();
            });
            size(itemBtn, Sizing.fill(100), Sizing.fixed(22));
            itemBtn.renderer(EditorStyle.chip(isSelected));
            itemBtn.textShadow(false);
            UIButtonStyler.markCustomRenderer(itemBtn);
            tooltip(itemBtn, Text.literal(label));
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
            emptyLbl.horizontalSizing(Sizing.fill(100));
            emptyLbl.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
            detailContainer.child(w(emptyLbl));
            return;
        }

        detailContainer.horizontalAlignment(HorizontalAlignment.LEFT);
        detailContainer.verticalAlignment(VerticalAlignment.TOP);

        var entry = entries.get(selectedIndex);

        FlowLayout metaScrollContent = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        metaScrollContent.gap(6);

        // 1. 헤더 라벨
        var titleLbl = Components.label(Text.translatable("gui.clipboard_history.snapshot_title", entry.formattedTime()));
        titleLbl.horizontalSizing(Sizing.fill(100));
        titleLbl.color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
        metaScrollContent.child(w(titleLbl));

        // 2. 메타데이터 박스
        FlowLayout metaCard = ModalChrome.insetBox();
        metaCard.padding(Insets.of(8));

        BlockPos aimedPreview = CommandContextHelper.getCrosshairTarget();
        Text targetInfo = aimedPreview != null
                ? Text.translatable("gui.clipboard_history.meta_target_coords", aimedPreview.toShortString())
                : Text.translatable("gui.clipboard_history.meta_target_mode");

        for (Text metaText : new Text[]{
                GuiText.tr("gui.clipboard_history.meta_dim", entry.width(), entry.height(), entry.depth()),
                GuiText.tr("gui.clipboard_history.meta_blocks", entry.blockCount()),
                Text.translatable("gui.clipboard_history.meta_captured", entry.formattedTime()),
                targetInfo
        }) {
            var ml = Components.label(metaText);
            ml.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
            ml.horizontalSizing(Sizing.fill(100));
            metaCard.child(w(ml));
        }
        metaScrollContent.child(metaCard);

        var detailScroll = Containers.verticalScroll(Sizing.fill(100), Sizing.expand(), metaScrollContent);
        detailScroll.scrollbar(ScrollContainer.Scrollbar.vanilla());
        detailContainer.child(detailScroll);

        // 3. 고정 액션 버튼 행 (복원 좌측 / 붙여넣기 우측)
        FlowLayout actions = ModalChrome.footer();

        var restoreBtn = ModalChrome.neutralButton(
                Text.translatable("gui.clipboard_history.btn_restore"), "cliphist.restore", b -> applySelectedSnapshot());
        actions.child(w(restoreBtn));

        var pasteBtn = ModalChrome.primaryButton(
                Text.translatable("gui.clipboard_history.btn_paste_target"), "cliphist.paste", b -> {
            BlockPos aimed = CommandContextHelper.getCrosshairTarget();
            if (aimed == null) {
                playClickSound();
                EditorState.get().showToast(Text.translatable("gui.panel.common.no_target").getString(), true);
                return;
            }
            GuiEditorPackets.bpCommand("clip history slot " + entry.slot());
            GuiEditorPackets.pasteAt(aimed.up());
            closeModal();
        });
        actions.child(w(pasteBtn));

        detailContainer.child(actions);
        UIButtonStyler.apply(detailContainer);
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
