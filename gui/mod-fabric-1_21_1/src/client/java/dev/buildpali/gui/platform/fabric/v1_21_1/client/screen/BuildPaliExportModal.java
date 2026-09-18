package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.io.Web3DViewerExporter;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.ButtonComponent;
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
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

/**
 * 📦 통합 3D & 스키매틱 다중 포맷 익스포트 모달 (BuildPaliExportModal)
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
    private boolean ignoreFirstBackdropClick = true;

    public BuildPaliExportModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose) {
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

        // 적응형 다이얼로그 카드 (640~820px 너비, 440~580px 높이)
        int cardW = AdaptiveContainer.resolveResponsiveWidth(0.85, 640, 820);
        int innerW = Math.max(120, cardW - 24);
        FlowLayout card = AdaptiveContainer.autoCard(0.85, 0.85, 640, 820, 440, 580);
        card.surface(EditorStyle.surface(EditorStyle.Token.POPUP_BG));
        card.padding(Insets.of(12));
        card.gap(8);
        card.mouseDown().subscribe((x, y, btn) -> true);

        // 1. 헤더 (아이콘 + 타이틀 + ✖ 닫기)
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        header.verticalAlignment(VerticalAlignment.CENTER);

        int titleFill = AdaptiveContainer.fillRemainingPercent(innerW, 20 + 8, 60, 92);
        var titleLbl = Components.label(Text.literal("📦 " + Text.translatable("gui.export_modal.title").getString()));
        titleLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        titleLbl.sizing(Sizing.fill(titleFill), Sizing.content());
        header.child(w(titleLbl));

        var closeBtn = Components.button(Text.literal("✖"), b -> closeModal());
        size(closeBtn, Sizing.fixed(20), Sizing.fixed(20));
        closeBtn.renderer(EditorStyle.button());
        UIButtonStyler.markCustomRenderer(closeBtn);
        header.child(w(closeBtn));
        card.child(header);

        // 2. 바디 내용
        // ── 2-1. 선택 영역 정보 ──
        FlowLayout infoBox = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        infoBox.surface(Surface.flat(0xFF1E1E24));
        infoBox.padding(Insets.of(8));
        infoBox.gap(4);

        EditorState state = EditorState.get();
        Text selInfo = state.hasSelection
                ? Text.translatable("gui.export_modal.active_selection", (state.selectionSize.isEmpty() ? Text.translatable("gui.export_modal.ready").getString() : state.selectionSize))
                : Text.translatable("gui.export_modal.no_selection_warning");
        var selLbl = Components.label(selInfo);
        selLbl.color(Color.ofArgb(state.hasSelection ? 0xFF10B981 : 0xFFEF4444));
        infoBox.child(w(selLbl));
        card.child(infoBox);

        // ── 2-2. 포맷 선택 라디오 버튼 카드 ──
        FlowLayout formatBox = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        formatBox.surface(Surface.flat(0xFF1E1E24));
        formatBox.padding(Insets.of(8));
        formatBox.gap(5);

        var fmtLbl = Components.label(Text.translatable("gui.export_modal.select_format"));
        fmtLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
        formatBox.child(w(fmtLbl));

        for (ExportFormat fmt : ExportFormat.values()) {
            var fmtBtn = Components.button(Text.literal((selectedFormat == fmt ? "● " : "○ ") + fmt.label), b -> {
                playClickSound();
                selectedFormat = fmt;
                updateFormatButtons(formatBox);
            });
            size(fmtBtn, Sizing.fill(100), Sizing.fixed(20));
            fmtBtn.renderer(EditorStyle.button());
            formatBox.child(w(fmtBtn));
        }
        card.child(formatBox);

        // ── 2-3. 파일명 및 옵션 ──
        FlowLayout optBox = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        optBox.surface(Surface.flat(0xFF1E1E24));
        optBox.padding(Insets.of(8));
        optBox.gap(6);

        FlowLayout nameRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        nameRow.verticalAlignment(VerticalAlignment.CENTER);
        nameRow.gap(6);

        var nameLbl = Components.label(Text.translatable("gui.export_modal.file_name"));
        nameLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        nameRow.child(w(nameLbl));

        String defaultName = "buildpali_export_" + LocalDateTime.now().format(DATE_FORMATTER);
        int nameFill = AdaptiveContainer.fillRemainingPercent(innerW - 16, 70 + 6, 50, 85);
        fileNameBox = Components.textBox(Sizing.fill(nameFill), defaultName);
        size(fileNameBox, Sizing.fill(nameFill), Sizing.fixed(20));
        nameRow.child(w(fileNameBox));
        optBox.child(nameRow);

        // 옵션 체크박스
        FlowLayout checkRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        checkRow.gap(8);

        var openBtn = Components.button(Text.literal((openAfterExport ? "☑ " : "☐ ") + Text.translatable("gui.export_modal.open_after_export").getString()), b -> {
            playClickSound();
            openAfterExport = !openAfterExport;
            b.setMessage(Text.literal((openAfterExport ? "☑ " : "☐ ") + Text.translatable("gui.export_modal.open_after_export").getString()));
        });
        size(openBtn, Sizing.content(), Sizing.fixed(18));
        openBtn.renderer(EditorStyle.button());
        checkRow.child(w(openBtn));

        var tileBtn = Components.button(Text.literal((includeTileEntities ? "☑ " : "☐ ") + Text.translatable("gui.export_modal.include_tile_entities").getString()), b -> {
            playClickSound();
            includeTileEntities = !includeTileEntities;
            b.setMessage(Text.literal((includeTileEntities ? "☑ " : "☐ ") + Text.translatable("gui.export_modal.include_tile_entities").getString()));
        });
        size(tileBtn, Sizing.content(), Sizing.fixed(18));
        tileBtn.renderer(EditorStyle.button());
        checkRow.child(w(tileBtn));

        optBox.child(checkRow);
        card.child(optBox);

        // 엔터 키 입력 시 즉시 익스포트 실행
        card.keyPress().subscribe((keyCode, scanCode, modifiers) -> {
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

        // 3. 하단 액션 버튼 - 40:60 가중치 비례 동적 Sizing.fill 변수 산출
        int cancelFill = AdaptiveContainer.fillWeightedPercent(innerW, 0.40, 8);
        int exportFill = AdaptiveContainer.fillWeightedPercent(innerW, 0.60, 8);

        FlowLayout actions = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        actions.gap(8);
        actions.verticalAlignment(VerticalAlignment.CENTER);

        var cancelBtn = Components.button(Text.literal(Text.translatable("gui.modal.cancel").getString()), b -> closeModal());
        size(cancelBtn, Sizing.fill(cancelFill), Sizing.fixed(22));
        cancelBtn.renderer(EditorStyle.button());
        actions.child(w(cancelBtn));

        var exportBtn = Components.button(Text.literal("🚀 " + Text.translatable("gui.export_modal.export_button").getString()), b -> executeExport());
        size(exportBtn, Sizing.fill(exportFill), Sizing.fixed(22));
        exportBtn.renderer(ButtonComponent.Renderer.flat(
                0xFF2563EB,
                0xFF3B82F6,
                0xFF1D4ED8
        ));
        UIButtonStyler.markCustomRenderer(exportBtn);
        actions.child(w(exportBtn));

        card.child(actions);
        overlay.child(card);

        return overlay;
    }

    private void updateFormatButtons(FlowLayout formatBox) {
        formatBox.clearChildren();
        var fmtLbl = Components.label(Text.translatable("gui.export_modal.select_format"));
        fmtLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
        formatBox.child(w(fmtLbl));

        for (ExportFormat fmt : ExportFormat.values()) {
            var fmtBtn = Components.button(Text.literal((selectedFormat == fmt ? "● " : "○ ") + fmt.label), b -> {
                playClickSound();
                selectedFormat = fmt;
                updateFormatButtons(formatBox);
            });
            size(fmtBtn, Sizing.fill(100), Sizing.fixed(20));
            fmtBtn.renderer(EditorStyle.button());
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
