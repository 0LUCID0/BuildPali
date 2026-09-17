package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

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

import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 🎨 고급 색상 스펙트럼 선택기 모달 (BuildPaliColorPickerModal)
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

    private float hue = 0.0f;        // 0..360
    private float saturation = 1.0f; // 0..1
    private float value = 1.0f;      // 0..1
    private int alpha = 255;         // 0..255

    private FlowLayout overlay;
    private FlowLayout svCanvas;
    private FlowLayout hueBar;
    private FlowLayout alphaBar;
    private FlowLayout newColorPreview;
    private TextBoxComponent hexInput;
    private boolean ignoreFirstBackdropClick = true;
    private boolean updatingHex = false;

    // 마인크래프트 대표 16종 염료/블록 컬러 프리셋
    private static final int[] PRESET_COLORS = {
            0xFFFFFFFF, 0xFF9D9D97, 0xFF474F52, 0xFF1D1D21,
            0xFFB02E26, 0xFFF9801D, 0xFFFED83D, 0xFF80C71F,
            0xFF5E7C16, 0xFF169C9C, 0xFF3AB3DA, 0xFF3C44AA,
            0xFF8932B8, 0xFFC74EBD, 0xFFF38BAA, 0xFF835432
    };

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

        setFromRgb(initialColor);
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

        // 1. 헤더 (타이틀 + ✖ 닫기)
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        header.verticalAlignment(VerticalAlignment.CENTER);

        int titleFill = AdaptiveContainer.fillRemainingPercent(innerW, 18 + 6, 60, 92);
        var titleLbl = Components.label(Text.literal("🎨 " + Text.translatable("gui.color_picker.title").getString()));
        titleLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
        titleLbl.sizing(Sizing.fill(titleFill), Sizing.content());
        header.child(w(titleLbl));

        var closeBtn = Components.button(Text.literal("✖"), b -> closeModal());
        size(closeBtn, Sizing.fixed(18), Sizing.fixed(18));
        closeBtn.renderer(EditorStyle.button());
        UIButtonStyler.markCustomRenderer(closeBtn);
        header.child(w(closeBtn));
        card.child(header);

        // 2. 바디 (좌측: HSV 2D 캔버스 + Hue 바 + Alpha 바, 우측: 프리뷰 + Hex + 프리셋)
        FlowLayout body = Containers.horizontalFlow(Sizing.fill(100), Sizing.expand());
        body.gap(10);

        // ── 좌측: 인터랙티브 컬러 캔버스 영역 ──
        FlowLayout canvasRow = Containers.horizontalFlow(Sizing.fixed(250), Sizing.fill(100));
        canvasRow.gap(8);
        canvasRow.verticalAlignment(VerticalAlignment.CENTER);

        // SV 2D 캔버스 (180 x 150)
        svCanvas = Containers.verticalFlow(Sizing.fixed(180), Sizing.fixed(150));
        svCanvas.surface((context, component) -> {
            int cx = component.x();
            int cy = component.y();
            int cw = component.width();
            int ch = component.height();

            // 18x15 해상도 정밀 그래디언트
            int stepsX = 18;
            int stepsY = 15;
            int blockW = cw / stepsX;
            int blockH = ch / stepsY;

            for (int sy = 0; sy < stepsY; sy++) {
                float vVal = 1.0f - ((float) sy / (stepsY - 1));
                int py = cy + sy * blockH;
                int py2 = (sy == stepsY - 1) ? cy + ch : py + blockH;

                for (int sx = 0; sx < stepsX; sx++) {
                    float sVal = (float) sx / (stepsX - 1);
                    int px = cx + sx * blockW;
                    int px2 = (sx == stepsX - 1) ? cx + cw : px + blockW;

                    int col = hsvToRgb(hue, sVal, vVal) | 0xFF000000;
                    context.fill(px, py, px2, py2, col);
                }
            }

            // 테두리
            drawRectBorder(context, cx, cy, cw, ch, 0xFF4B5563);

            // 현재 선택 위치 크로스헤어 포인터
            int selX = cx + Math.round(saturation * (cw - 1));
            int selY = cy + Math.round((1.0f - value) * (ch - 1));
            drawCrosshair(context, selX, selY);
        });

        svCanvas.mouseDown().subscribe((mx, my, btn) -> {
            handleSvPick(mx, my);
            return true;
        });
        svCanvas.mouseDrag().subscribe((mx, my, deltaX, deltaY, btn) -> {
            handleSvPick(mx, my);
            return true;
        });
        canvasRow.child(svCanvas);

        // Hue 바 (20 x 150)
        hueBar = Containers.verticalFlow(Sizing.fixed(20), Sizing.fixed(150));
        hueBar.surface((context, component) -> {
            int cx = component.x();
            int cy = component.y();
            int cw = component.width();
            int ch = component.height();

            int steps = 30;
            int blockH = ch / steps;
            for (int i = 0; i < steps; i++) {
                float hVal = ((float) i / (steps - 1)) * 360f;
                int py = cy + i * blockH;
                int py2 = (i == steps - 1) ? cy + ch : py + blockH;
                int col = hsvToRgb(hVal, 1.0f, 1.0f) | 0xFF000000;
                context.fill(cx, py, cx + cw, py2, col);
            }

            drawRectBorder(context, cx, cy, cw, ch, 0xFF4B5563);

            // Hue 선택 지시자
            int indY = cy + Math.round((hue / 360f) * (ch - 1));
            context.fill(cx - 1, indY - 1, cx + cw + 1, indY + 2, 0xFFFFFFFF);
            context.fill(cx, indY, cx + cw, indY + 1, 0xFF000000);
        });

        hueBar.mouseDown().subscribe((mx, my, btn) -> {
            handleHuePick(my);
            return true;
        });
        hueBar.mouseDrag().subscribe((mx, my, deltaX, deltaY, btn) -> {
            handleHuePick(my);
            return true;
        });
        canvasRow.child(hueBar);

        // Alpha 바 (16 x 150)
        alphaBar = Containers.verticalFlow(Sizing.fixed(16), Sizing.fixed(150));
        alphaBar.surface((context, component) -> {
            int cx = component.x();
            int cy = component.y();
            int cw = component.width();
            int ch = component.height();

            // 체커보드 바탕
            int checker = 4;
            for (int py = 0; py < ch; py += checker) {
                for (int px = 0; px < cw; px += checker) {
                    boolean dark = ((px / checker) + (py / checker)) % 2 == 0;
                    context.fill(cx + px, cy + py, Math.min(cx + cw, cx + px + checker), Math.min(cy + ch, cy + py + checker),
                            dark ? 0xFF374151 : 0xFF1F2937);
                }
            }

            // 알파 그래디언트
            int baseRgb = hsvToRgb(hue, saturation, value);
            int steps = 20;
            int blockH = ch / steps;
            for (int i = 0; i < steps; i++) {
                int aVal = 255 - Math.round(((float) i / (steps - 1)) * 255f);
                int py = cy + i * blockH;
                int py2 = (i == steps - 1) ? cy + ch : py + blockH;
                int col = (aVal << 24) | (baseRgb & 0x00FFFFFF);
                context.fill(cx, py, cx + cw, py2, col);
            }

            drawRectBorder(context, cx, cy, cw, ch, 0xFF4B5563);

            // 알파 지시자
            int indY = cy + Math.round((1.0f - (float) alpha / 255f) * (ch - 1));
            context.fill(cx - 1, indY - 1, cx + cw + 1, indY + 2, 0xFFFFFFFF);
            context.fill(cx, indY, cx + cw, indY + 1, 0xFF000000);
        });

        alphaBar.mouseDown().subscribe((mx, my, btn) -> {
            handleAlphaPick(my);
            return true;
        });
        alphaBar.mouseDrag().subscribe((mx, my, deltaX, deltaY, btn) -> {
            handleAlphaPick(my);
            return true;
        });
        canvasRow.child(alphaBar);

        body.child(canvasRow);

        // ── 우측: 세부 정보, 프리뷰, Hex 입력, 프리셋 팔레트 ──
        FlowLayout rightCol = Containers.verticalFlow(Sizing.expand(), Sizing.fill(100));
        rightCol.gap(6);

        // 프리뷰 카드 (Before vs After)
        FlowLayout previewRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(32));
        previewRow.gap(4);

        FlowLayout origPreview = Containers.verticalFlow(Sizing.expand(50), Sizing.fill(100));
        origPreview.surface(Surface.flat(originalColor));
        tooltip(origPreview, Text.literal("Original Color"));
        previewRow.child(origPreview);

        newColorPreview = Containers.verticalFlow(Sizing.expand(50), Sizing.fill(100));
        newColorPreview.surface(Surface.flat(getCurrentArgb()));
        tooltip(newColorPreview, Text.literal("New Selected Color"));
        previewRow.child(newColorPreview);

        rightCol.child(previewRow);

        // Hex 입력 박스
        FlowLayout hexRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        hexRow.verticalAlignment(VerticalAlignment.CENTER);
        hexRow.gap(4);

        var hexLbl = Components.label(Text.literal("HEX:"));
        hexLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        hexRow.child(w(hexLbl));

        hexInput = Components.textBox(Sizing.expand(), formatHex(getCurrentArgb()));
        hexInput.onChanged().subscribe(text -> {
            if (updatingHex) return;
            parseAndApplyHex(text);
        });
        hexRow.child(w(hexInput));
        rightCol.child(hexRow);

        // 프리셋 팔레트 섹션
        var presetsLbl = Components.label(Text.literal("Palette Presets:"));
        presetsLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        rightCol.child(w(presetsLbl));

        FlowLayout presetGrid = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        presetGrid.gap(3);

        FlowLayout row1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
        row1.gap(3);
        FlowLayout row2 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
        row2.gap(3);

        for (int i = 0; i < PRESET_COLORS.length; i++) {
            final int color = PRESET_COLORS[i];
            FlowLayout swatch = Containers.verticalFlow(Sizing.expand(12), Sizing.fill(100));
            swatch.surface(Surface.flat(color));
            swatch.mouseDown().subscribe((x, y, btn) -> {
                playClickSound();
                setFromRgb(color);
                updateUi();
                return true;
            });
            tooltip(swatch, Text.literal(String.format("#%06X", color & 0x00FFFFFF)));

            if (i < 8) row1.child(swatch);
            else row2.child(swatch);
        }

        presetGrid.child(row1);
        presetGrid.child(row2);
        rightCol.child(presetGrid);

        body.child(rightCol);
        card.child(body);

        // 3. 하단 액션 버튼 (취소 / 적용) - 2개 버튼과 갭(6px)에 맞춘 동적 fill 변수 산출
        int actionBtnFill = AdaptiveContainer.fillColumnsPercent(innerW, 2, 6);

        FlowLayout actions = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        actions.gap(6);
        actions.verticalAlignment(VerticalAlignment.CENTER);

        var cancelBtn = Components.button(Text.literal(Text.translatable("gui.modal.cancel").getString()), b -> closeModal());
        size(cancelBtn, Sizing.fill(actionBtnFill), Sizing.fixed(22));
        cancelBtn.renderer(EditorStyle.button());
        actions.child(w(cancelBtn));

        var applyBtn = Components.button(Text.literal(Text.translatable("gui.modal.apply").getString()), b -> {
            playClickSound();
            if (onColorSelected != null) {
                onColorSelected.accept(getCurrentArgb());
            }
            closeModal();
        });
        size(applyBtn, Sizing.fill(actionBtnFill), Sizing.fixed(22));
        applyBtn.renderer(ButtonComponent.Renderer.flat(
                0xFF2563EB,
                0xFF3B82F6,
                0xFF1D4ED8
        ));
        UIButtonStyler.markCustomRenderer(applyBtn);
        actions.child(w(applyBtn));

        card.child(actions);
        overlay.child(card);

        return overlay;
    }

    private void handleSvPick(double mx, double my) {
        if (svCanvas == null) return;
        double cw = svCanvas.width();
        double ch = svCanvas.height();
        if (cw <= 0 || ch <= 0) return;

        saturation = (float) Math.max(0.0, Math.min(1.0, mx / cw));
        value = (float) Math.max(0.0, Math.min(1.0, 1.0 - (my / ch)));
        updateUi();
    }

    private void handleHuePick(double my) {
        if (hueBar == null) return;
        double ch = hueBar.height();
        if (ch <= 0) return;

        hue = (float) Math.max(0.0, Math.min(360.0, (my / ch) * 360.0));
        updateUi();
    }

    private void handleAlphaPick(double my) {
        if (alphaBar == null) return;
        double ch = alphaBar.height();
        if (ch <= 0) return;

        alpha = Math.max(0, Math.min(255, (int) Math.round((1.0 - (my / ch)) * 255.0)));
        updateUi();
    }

    private void updateUi() {
        if (newColorPreview != null) {
            newColorPreview.surface(Surface.flat(getCurrentArgb()));
        }
        if (hexInput != null) {
            updatingHex = true;
            hexInput.setText(formatHex(getCurrentArgb()));
            updatingHex = false;
        }
    }

    private void parseAndApplyHex(String hex) {
        if (hex == null) return;
        String clean = hex.trim().replace("#", "");
        try {
            if (clean.length() == 6) {
                int rgb = Integer.parseInt(clean, 16);
                setFromRgb((alpha << 24) | rgb);
            } else if (clean.length() == 8) {
                long argb = Long.parseLong(clean, 16);
                alpha = (int) ((argb >> 24) & 0xFF);
                setFromRgb((int) argb);
            }
        } catch (NumberFormatException ignored) {}
    }

    public int getCurrentArgb() {
        int rgb = hsvToRgb(hue, saturation, value);
        return (alpha << 24) | (rgb & 0x00FFFFFF);
    }

    public void setFromRgb(int argb) {
        this.alpha = (argb >> 24) & 0xFF;
        if (this.alpha == 0 && (argb & 0x00FFFFFF) != 0) {
            this.alpha = 255; // 완전 투명 방지
        }

        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;

        float[] hsv = rgbToHsv(r, g, b);
        this.hue = hsv[0];
        this.saturation = hsv[1];
        this.value = hsv[2];
    }

    private static String formatHex(int argb) {
        return String.format("#%02X%06X", (argb >> 24) & 0xFF, argb & 0x00FFFFFF);
    }

    // ── 순수 수학적 RGB <-> HSV 변환 (AWT 비의존) ──
    private static float[] rgbToHsv(int r, int g, int b) {
        float rf = r / 255f, gf = g / 255f, bf = b / 255f;
        float max = Math.max(rf, Math.max(gf, bf));
        float min = Math.min(rf, Math.min(gf, bf));
        float delta = max - min;
        float h = 0;
        if (delta > 0.00001f) {
            if (max == rf) {
                h = (gf - bf) / delta + (gf < bf ? 6 : 0);
            } else if (max == gf) {
                h = (bf - rf) / delta + 2;
            } else {
                h = (rf - gf) / delta + 4;
            }
            h /= 6f;
        }
        float s = (max <= 0.00001f) ? 0 : (delta / max);
        float v = max;
        return new float[]{h * 360f, s, v};
    }

    private static int hsvToRgb(float h, float s, float v) {
        h = (h % 360f + 360f) % 360f;
        float c = v * s;
        float x = c * (1 - Math.abs((h / 60f) % 2 - 1));
        float m = v - c;
        float r = 0, g = 0, b = 0;
        if (h < 60) { r = c; g = x; b = 0; }
        else if (h < 120) { r = x; g = c; b = 0; }
        else if (h < 180) { r = 0; g = c; b = x; }
        else if (h < 240) { r = 0; g = x; b = c; }
        else if (h < 300) { r = x; g = 0; b = c; }
        else { r = c; g = 0; b = x; }

        int ri = Math.round((r + m) * 255);
        int gi = Math.round((g + m) * 255);
        int bi = Math.round((b + m) * 255);
        return (ri << 16) | (gi << 8) | bi;
    }

    private static void drawRectBorder(OwoUIDrawContext context, int x, int y, int w, int h, int color) {
        context.fill(x, y, x + w, y + 1, color);
        context.fill(x, y + h - 1, x + w, y + h, color);
        context.fill(x, y, x + 1, y + h, color);
        context.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static void drawCrosshair(OwoUIDrawContext context, int x, int y) {
        // 흑백 이중 원/십자선으로 어떤 배경에서도 뚜렷하게 식별
        context.fill(x - 4, y, x + 5, y + 1, 0xFF000000);
        context.fill(x, y - 4, x + 1, y + 5, 0xFF000000);
        context.fill(x - 3, y, x + 4, y + 1, 0xFFFFFFFF);
        context.fill(x, y - 3, x + 1, y + 4, 0xFFFFFFFF);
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
