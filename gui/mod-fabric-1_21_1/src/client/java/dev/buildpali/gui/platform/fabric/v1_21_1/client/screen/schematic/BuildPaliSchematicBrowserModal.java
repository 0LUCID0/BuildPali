package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.schematic;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SchematicListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 *  전문 스키매틱 & 블루프린트 브라우저 모달 (BuildPaliSchematicBrowserModal)
 *
 * <p>바닐라 Screen 전환 없이 에디터 3D 뷰포트 위에서 직접 동작하며,
 * 폴더 계층 구조 탐색, 실시간 검색, 3D/아이소메트릭 썸네일 미리보기,
 * 조준점(Crosshair Target) 기준 즉각 배치 및 안전한 삭제 확인 모달 연동을 지원합니다.</p>
 */
public final class BuildPaliSchematicBrowserModal {

    private final BuildPaliOwoMainScreen mainScreen;
    private final Runnable onClose;

    private final SchematicBrowserListView listView;
    private final SchematicBrowserDetailView detailView;

    private FlowLayout overlay;
    private TextBoxComponent saveNameBox;
    private boolean ignoreFirstBackdropClick = true;

    public BuildPaliSchematicBrowserModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;

        this.listView = new SchematicBrowserListView(this::playClickSound, this::rebuildDetail);
        this.detailView = new SchematicBrowserDetailView(
                mainScreen,
                this::playClickSound,
                this::closeModal,
                () -> {
                    rebuildList();
                    rebuildDetail();
                }
        );

        GuiEditorPackets.schemList();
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
        overlay.surface(Surface.BLANK); // ScreenDimRenderer가 딤 베이킹 합성 전담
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

        // 반응형 다이얼로그 카드
        int cardW = AdaptiveContainer.resolveResponsiveWidth(0.85, 720, 920);
        int innerW = Math.max(120, cardW - 20);
        FlowLayout card = AdaptiveContainer.autoCard(0.85, 0.85, 720, 920, 460, 640);
        card.surface(EditorStyle.surface(EditorStyle.Token.POPUP_BG));
        card.padding(Insets.of(10));
        card.gap(6);
        card.mouseDown().subscribe((x, y, btn) -> true);

        // 1. 헤더 (타이틀 + 새로고침 + 닫기)
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        header.verticalAlignment(VerticalAlignment.CENTER);

        int titleFill = AdaptiveContainer.fillRemainingPercent(innerW, 80 + 20 + 12, 50, 85);
        var titleLbl = Components.label(Text.literal("" + Text.translatable("gui.schematic_browser.title").getString()));
        titleLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        titleLbl.sizing(Sizing.fill(titleFill), Sizing.content());
        header.child(w(titleLbl));

        var refreshBtn = BPViewBuilder.squareIconBtn(
                GuiIconResources.REFRESH, 20, "schem.refresh",
                Text.translatable("gui.panel.io.refresh"),
                b -> {
                    playClickSound();
                    GuiEditorPackets.schemList();
                    rebuildList();
                    rebuildDetail();
                });
        header.child(w(refreshBtn));

        var closeBtn = dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.styleCloseButton(
            Components.button(Text.empty(), b -> closeModal())
        );
        w(closeBtn).id("schem.close");
        size(closeBtn, Sizing.fixed(20), Sizing.fixed(20));
        header.child(w(closeBtn));
        card.child(header);

        // 2. 바디 2열 레이아웃 (좌: 파일/폴더 트리 목록, 우: 상세 정보 및 3D 썸네일)
        FlowLayout bodyColumns = Containers.horizontalFlow(Sizing.fill(100), Sizing.expand());
        bodyColumns.gap(8);
        bodyColumns.child(listView.buildLeftColumn());
        bodyColumns.child(detailView.buildRightColumn());
        card.child(bodyColumns);

        // 3. 하단 저장 바 (선택 영역을 블루프린트로 즉시 저장)
        FlowLayout saveBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        saveBar.verticalAlignment(VerticalAlignment.CENTER);
        saveBar.gap(6);

        var saveLbl = Components.label(Text.literal(Text.translatable("gui.schematic_browser.save_label").getString() + ":"));
        saveLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        saveBar.child(w(saveLbl));

        saveNameBox = Components.textBox(Sizing.expand(), "");
        saveNameBox.setSuggestion("my_blueprint");
        saveBar.child(w(saveNameBox));

        var saveBtn = BPViewBuilder.squareIconBtn(
                GuiIconResources.SAVE, 20, "schem.save",
                Text.translatable("gui.panel.io.save"),
                b -> {
                    String name = saveNameBox.getText();
                    if (name == null || name.isBlank()) return;
                    playClickSound();
                    String fullPath = SchematicListStore.getFolder() + name.trim();
                    GuiEditorPackets.schemSaveSelection(fullPath);
                    EditorState.get().showToast(Text.translatable("gui.toast.clip_saved", fullPath).getString(), false);
                    saveNameBox.setText("");
                    GuiEditorPackets.schemList();
                    rebuildList();
                });
        saveBar.child(w(saveBtn));

        card.child(saveBar);
        overlay.child(card);

        rebuildList();
        rebuildDetail();

        return overlay;
    }

    private void rebuildList() {
        listView.rebuildList();
    }

    private void rebuildDetail() {
        detailView.rebuildDetail();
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
