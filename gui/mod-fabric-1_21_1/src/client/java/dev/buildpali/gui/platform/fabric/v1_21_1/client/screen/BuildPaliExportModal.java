package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.io.Web3DViewerExporter;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

/**
 *  통합 3D & 스키매틱 다중 포맷 익스포트 모달 (BuildPaliExportModal)
 *
 * <p>선택 영역을 Three.js 3D 대화형 웹 뷰어 HTML, WorldEdit 스키매틱(.schem),
 * Litematica 블루프린트(.litematic) 및 마인크래프트 구조물 블록(.nbt)으로
 * 통합 내보내기하고 파일 탐색기 및 브라우저에서 즉시 열어볼 수 있는 전문 스튜디오 모달입니다.</p>
 */
public final class BuildPaliExportModal {

    private final BuildPaliOwoMainScreen mainScreen;
    private final Runnable onClose;

    public enum ExportFormat {
        THREE_JS_HTML("Interactive 3D Web Viewer (.html)", ".html"),
        WORLDEDIT_SCHEM("WorldEdit Schematic (.schem)", ".schem"),
        LITEMATICA("Litematica Blueprint (.litematic)", ".litematic"),
        VANILLA_NBT("Vanilla Structure Block (.nbt)", ".nbt");

        public final String label;
        public final String extension;
        ExportFormat(String label, String extension) {
            this.label = label;
            this.extension = extension;
        }
    }

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private ExportFormat selectedFormat = ExportFormat.THREE_JS_HTML;
    private FlowLayout overlay;
    private TextBoxComponent fileNameBox;
    private boolean openAfterExport = true;
    private boolean includeTileEntities = true;

    public BuildPaliExportModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;
    }

    public FlowLayout buildModal() {
        overlay = ModalChrome.backdrop(this::closeModal);

        // 적응형 다이얼로그 카드 (640~820px 너비, 440~580px 높이)
        int cardW = AdaptiveContainer.resolveResponsiveWidth(0.85, 640, 820);
        int innerW = Math.max(120, cardW - 24);
        FlowLayout card = ModalChrome.styleCard(AdaptiveContainer.autoCard(0.85, 0.85, 640, 820, 440, 580));

        // 1. 헤더 (타이틀 + ✗ 닫기)
        card.child(ModalChrome.headerBlock(Text.translatable("gui.export_modal.title"), null, null, this::closeModal));

        // 2. 바디 내용
        // ── 2-1. 선택 영역 정보 ──
        FlowLayout infoBox = ModalChrome.sectionCard();
        infoBox.gap(4);

        EditorState state = EditorState.get();
        Text selInfo = state.hasSelection
                ? Text.translatable("gui.export_modal.active_selection", (state.selectionSize.isEmpty() ? Text.translatable("gui.export_modal.ready").getString() : state.selectionSize))
                : Text.translatable("gui.export_modal.no_selection_warning");
        var selLbl = Components.label(selInfo);
        selLbl.color(Color.ofArgb(state.hasSelection ? EditorStyle.semanticSuccessText() : EditorStyle.semanticDangerText()));
        selLbl.horizontalSizing(Sizing.fill(100));
        infoBox.child(w(selLbl));
        card.child(infoBox);

        // ── 2-2. 포맷 선택 라디오 버튼 카드 ──
        FlowLayout formatBox = ModalChrome.sectionCard();
        updateFormatButtons(formatBox);
        card.child(formatBox);

        // ── 2-3. 파일명 및 옵션 ──
        FlowLayout optBox = ModalChrome.sectionCard();
        optBox.gap(6);

        FlowLayout nameRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        nameRow.verticalAlignment(VerticalAlignment.CENTER);
        nameRow.gap(6);

        var nameLbl = Components.label(Text.translatable("gui.export_modal.file_name"));
        nameLbl.color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
        nameRow.child(w(nameLbl));

        String defaultName = "buildpali_export_" + LocalDateTime.now().format(DATE_FORMATTER);
        int nameFill = AdaptiveContainer.fillRemainingPercent(innerW - 16, 70 + 6, 50, 85);
        fileNameBox = Components.textBox(Sizing.fill(nameFill), defaultName);
        size(fileNameBox, Sizing.fill(nameFill), Sizing.fixed(20));
        nameRow.child(w(fileNameBox));
        optBox.child(nameRow);

        // options, as levers
        FlowLayout checkRow = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        checkRow.gap(8);
        checkRow.child(BPViewBuilder.fitLever(
            Text.translatable("gui.export_modal.open_after_export").getString(), () -> openAfterExport, v -> {
                playClickSound();
                openAfterExport = v;
            }));
        checkRow.child(BPViewBuilder.fitLever(
            Text.translatable("gui.export_modal.include_tile_entities").getString(), () -> includeTileEntities, v -> {
                playClickSound();
                includeTileEntities = v;
            }));

        optBox.child(checkRow);
        card.child(optBox);

        // 키보드: Esc 닫기, Enter 즉시 익스포트
        card.keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                closeModal();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                executeExport();
                return true;
            }
            return false;
        });
        ((Component) (Object) fileNameBox).keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                executeExport();
                return true;
            }
            return false;
        });

        // 3. 하단 액션 버튼
        FlowLayout actions = ModalChrome.footer();

        var cancelBtn = BPViewBuilder.squareIconBtn(GuiIconResources.CLOSE, 22, "export.cancel",
                Text.translatable("gui.modal.cancel"), b -> closeModal());
        actions.child(w(cancelBtn));

        var exportBtn = BPViewBuilder.squarePrimaryBtn(GuiIconResources.EXPORT, 22, "export.confirm",
                Text.translatable("gui.export_modal.export_button"), b -> executeExport());
        actions.child(w(exportBtn));

        card.child(actions);
        AdaptiveContainer.scrollMiddle(card);   // on a small screen the footer's buttons went off the bottom
        overlay.child(card);

        return overlay;
    }

    private void updateFormatButtons(FlowLayout formatBox) {
        formatBox.clearChildren();
        var fmtLbl = Components.label(Text.translatable("gui.export_modal.select_format"));
        fmtLbl.color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
        formatBox.child(w(fmtLbl));

        for (ExportFormat fmt : ExportFormat.values()) {
            boolean sel = selectedFormat == fmt;
            var fmtBtn = Components.button(EditorStyle.styledButtonText(Text.literal(fmt.label), sel), b -> {
                playClickSound();
                selectedFormat = fmt;
                updateFormatButtons(formatBox);
            });
            size(fmtBtn, Sizing.fill(100), Sizing.fixed(20));
            fmtBtn.renderer(EditorStyle.chip(sel));
            fmtBtn.textShadow(false);
            UIButtonStyler.markCustomRenderer(fmtBtn);
            formatBox.child(w(fmtBtn));
        }
        UIButtonStyler.apply(formatBox);
    }

    private void executeExport() {
        playClickSound();
        if (!EditorState.get().hasSelection) {
            EditorState.get().showToast(Text.translatable("gui.export_modal.toast.select_first").getString(), true);
            return;
        }

        String rawName = fileNameBox != null ? fileNameBox.getText().trim() : "export";
        if (rawName.isEmpty()) rawName = "export";

        if (selectedFormat == ExportFormat.THREE_JS_HTML) {
            var res = Web3DViewerExporter.exportCurrentSelection(rawName);
            if (res.success) {
                EditorState.get().showToast(GuiText.tr("gui.export_modal.toast.success_3d", res.blockCount).getString(), false);
                if (openAfterExport && res.filePath != null) {
                    Util.getOperatingSystem().open(res.filePath.toFile());
                }
                closeModal();
            } else {
                EditorState.get().showToast(Text.translatable("gui.export_modal.toast.failed_3d", res.message).getString(), true);
            }
        } else {
            // 스키매틱 / 구조물 블록 포맷 저장 패킷 발행
            String fullPath = rawName + selectedFormat.extension;
            GuiEditorPackets.schemSaveSelection(fullPath);
            EditorState.get().showToast(Text.translatable("gui.export_modal.toast.success_file", fullPath).getString(), false);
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
