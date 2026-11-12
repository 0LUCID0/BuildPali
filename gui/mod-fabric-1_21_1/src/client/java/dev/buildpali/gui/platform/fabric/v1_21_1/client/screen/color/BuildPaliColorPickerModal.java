package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.color;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 *  고급 색상 스펙트럼 선택기 모달 (BuildPaliColorPickerModal)
 *
 * <p>HSV 2D 채도/명도(Saturation/Value) 스펙트럼 캔버스, 세로형 색상환(Hue) 슬라이더,
 * 투명도(Alpha) 슬라이더, Hex 헥스코드 양방향 동기화 입력기 및 마인크래프트 16종 프리셋 팔레트를
 * 탑재한 전문 인스크린 컬러 피커 모달입니다.</p>
 */
public final class BuildPaliColorPickerModal {

    private final BuildPaliOwoMainScreen mainScreen;
    private final int originalColor;
    private final Consumer<Integer> onColorSelected;
    private final Runnable onClose;

    private final ColorPickerState state;
    private final ColorCanvasController canvasController;
    private final ColorPalettePresetsView presetsView;

    private FlowLayout overlay;
    private boolean ignoreFirstBackdropClick = true;

    public BuildPaliColorPickerModal(
            BuildPaliOwoMainScreen mainScreen,
            int initialColor,
            Consumer<Integer> onColorSelected,
            Runnable onClose
    ) {
        this.mainScreen = mainScreen;
        this.originalColor = initialColor;
        this.onColorSelected = onColorSelected;
        this.onClose = onClose;

        this.state = new ColorPickerState(initialColor);
        this.canvasController = new ColorCanvasController(state, this::updateUi);
        this.presetsView = new ColorPalettePresetsView(state, originalColor, this::updateUi, this::playClickSound);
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
        int cardW = AdaptiveContainer.resolveResponsiveWidth(0.85, 520, 640);
        int innerW = Math.max(120, cardW - 24);
        FlowLayout card = AdaptiveContainer.autoCard(0.85, 0.85, 520, 640, 360, 440);
        card.surface(EditorStyle.surface(EditorStyle.Token.POPUP_BG));
        card.padding(Insets.of(12));
        card.gap(8);
        card.mouseDown().subscribe((x, y, btn) -> true);
        card.keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                closeModal();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                playClickSound();
                if (onColorSelected != null) {
                    onColorSelected.accept(getCurrentArgb());
                }
                closeModal();
                return true;
            }
            return false;
        });

        // 1. 헤더 (타이틀 + ✗ 닫기)
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        header.verticalAlignment(VerticalAlignment.CENTER);

        int titleFill = AdaptiveContainer.fillRemainingPercent(innerW, 18 + 6, 60, 92);
        var titleLbl = Components.label(Text.literal("" + Text.translatable("gui.color_picker.title").getString()));
        titleLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        titleLbl.sizing(Sizing.fill(titleFill), Sizing.content());
        header.child(w(titleLbl));

        var closeBtn = dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.styleCloseButton(
            Components.button(Text.empty(), b -> closeModal())
        );
        size(closeBtn, Sizing.fixed(18), Sizing.fixed(18));
        header.child(w(closeBtn));
        card.child(header);

        // 2. 바디 (좌측: HSV 2D 캔버스 + Hue 바 + Alpha 바, 우측: 프리뷰 + Hex + 프리셋)
        FlowLayout body = Containers.horizontalFlow(Sizing.fill(100), Sizing.expand());
        body.gap(10);
        body.child(canvasController.buildCanvasRow());
        body.child(presetsView.buildPresetsColumn());
        card.child(body);

        // 3. 하단 액션 버튼 (취소 / 적용)
        FlowLayout actions = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        actions.horizontalAlignment(HorizontalAlignment.RIGHT);
        actions.gap(6);
        actions.verticalAlignment(VerticalAlignment.CENTER);

        var cancelBtn = BPViewBuilder.squareIconBtn(
                GuiIconResources.CLOSE, 22, "color_picker.cancel",
                Text.translatable("gui.modal.cancel"),
                b -> closeModal());
        actions.child(w(cancelBtn));

        var applyBtn = BPViewBuilder.squareSemanticBtn(
                GuiIconResources.CHECK, 22, "color_picker.apply",
                Text.translatable("gui.modal.apply"),
                0xFF2563EB, 0xFF3B82F6, 0xFF1D4ED8,
                b -> {
                    playClickSound();
                    if (onColorSelected != null) {
                        onColorSelected.accept(getCurrentArgb());
                    }
                    closeModal();
                });
        actions.child(w(applyBtn));

        card.child(actions);
        overlay.child(card);

        return overlay;
    }

    private void updateUi() {
        if (presetsView != null) {
            presetsView.updateUi();
        }
    }

    public int getCurrentArgb() {
        return state.getCurrentArgb();
    }

    public void setFromRgb(int argb) {
        state.setFromRgb(argb);
        updateUi();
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
