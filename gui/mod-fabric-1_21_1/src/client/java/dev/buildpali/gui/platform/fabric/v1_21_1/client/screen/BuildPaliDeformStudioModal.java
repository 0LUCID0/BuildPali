package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.LabelComponent;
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

import dev.buildpali.gui.platform.fabric.v1_21_1.client.deform.DeformMeshCanvas;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.deform.DeformMathConverter;

/**
 * 📐 기하 수식 변형 & 메쉬 디폼 스튜디오 모달 (BuildPaliDeformStudioModal)
 */
public final class BuildPaliDeformStudioModal {

    private final BuildPaliOwoMainScreen mainScreen;
    private final Runnable onClose;

    private FlowLayout overlay;
    private TextBoxComponent xBox;
    private TextBoxComponent yBox;
    private TextBoxComponent zBox;
    private DeformMeshCanvas canvas;
    private LabelComponent latexPreview;
    private LabelComponent syntaxStatusLabel;
    private LabelComponent statusLabel;
    private boolean ignoreFirstBackdropClick = true;

    public BuildPaliDeformStudioModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose) {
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

        int modalW = Math.min(620, sw - 30);
        int modalH = Math.min(420, sh - 30);

        FlowLayout root = Containers.verticalFlow(Sizing.fixed(modalW), Sizing.fixed(modalH));
        root.surface(Surface.flat(0xF0181A20));
        root.padding(Insets.of(12));
        root.mouseDown().subscribe((x, y, btn) -> true);

        // 상단 헤더
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        header.verticalAlignment(VerticalAlignment.CENTER);
        header.margins(Insets.bottom(8));

        LabelComponent title = Components.label(Text.literal("📐 기하 수식 변형 & 메쉬 디폼"));
        title.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));

        statusLabel = Components.label(Text.literal("  [파라메트릭 수학 변형]"));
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

        // 수식 안내 도움말 박스
        FlowLayout helpBox = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        helpBox.surface(Surface.flat(0x30000000));
        helpBox.padding(Insets.of(6));
        helpBox.margins(Insets.bottom(8));

        LabelComponent help1 = Components.label(Text.literal("💡 지원 변수: x, y, z (선택 중심 상대좌표) | 지원 함수: sin, cos, tan, abs, sqrt, max, min"));
        help1.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        LabelComponent help2 = Components.label(Text.literal("   수식 결과 좌표 (x', y', z')로 원본 메쉬 블록들이 재배치됩니다."));
        help2.color(Color.ofRgb(0x88AAAAAA));

        helpBox.child(w(help1));
        helpBox.child(w(help2));
        root.child(helpBox);

        // X, Y, Z 수식 입력 행
        FlowLayout formulaCard = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        formulaCard.surface(Surface.flat(0x40101520));
        formulaCard.padding(Insets.of(8));
        formulaCard.gap(6);

        // X 수식
        FlowLayout xRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        xRow.verticalAlignment(VerticalAlignment.CENTER);
        xRow.gap(6);
        LabelComponent xLbl = Components.label(Text.literal("X' = "));
        xLbl.color(Color.ofRgb(0xFF6B6B));
        size(xLbl, Sizing.fixed(30), Sizing.fixed(16));
        xBox = Components.textBox(Sizing.fill(100));
        xBox.text("x");
        xBox.onChanged().subscribe(val -> validateFormulas());
        size(xBox, Sizing.fixed(460), Sizing.fixed(20));
        xRow.child(w(xLbl));
        xRow.child(w(xBox));
        formulaCard.child(xRow);

        // Y 수식
        FlowLayout yRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        yRow.verticalAlignment(VerticalAlignment.CENTER);
        yRow.gap(6);
        LabelComponent yLbl = Components.label(Text.literal("Y' = "));
        yLbl.color(Color.ofRgb(0x55FF55));
        size(yLbl, Sizing.fixed(30), Sizing.fixed(16));
        yBox = Components.textBox(Sizing.fill(100));
        yBox.text("y + sin(x/5.0)*3.0");
        yBox.onChanged().subscribe(val -> validateFormulas());
        size(yBox, Sizing.fixed(460), Sizing.fixed(20));
        yRow.child(w(yLbl));
        yRow.child(w(yBox));
        formulaCard.child(yRow);

        // Z 수식
        FlowLayout zRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(24));
        zRow.verticalAlignment(VerticalAlignment.CENTER);
        zRow.gap(6);
        LabelComponent zLbl = Components.label(Text.literal("Z' = "));
        zLbl.color(Color.ofRgb(0x4A90E2));
        size(zLbl, Sizing.fixed(30), Sizing.fixed(16));
        zBox = Components.textBox(Sizing.fill(100));
        zBox.text("z");
        zBox.onChanged().subscribe(val -> validateFormulas());
        size(zBox, Sizing.fixed(460), Sizing.fixed(20));
        zRow.child(w(zLbl));
        zRow.child(w(zBox));
        formulaCard.child(zRow);

        root.child(formulaCard);

        // 3D 실시간 변형 메쉬 뷰 캔버스
        canvas = new DeformMeshCanvas(120);
        root.child(w(canvas.getContainer()));

        // 문법 검증 상태 및 LaTeX 뷰 카드
        FlowLayout latexCard = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        latexCard.surface(Surface.flat(0xFF0F172A));
        latexCard.padding(Insets.of(4, 6, 4, 6));
        latexCard.verticalAlignment(VerticalAlignment.CENTER);
        latexCard.margins(Insets.top(4));

        latexPreview = Components.label(Text.literal(
            DeformMathConverter.toInlineLatex(xBox.getText(), yBox.getText(), zBox.getText())
        ));
        latexPreview.color(Color.ofArgb(0xFF93C5FD));

        ButtonComponent copyLatexBtn = Components.button(Text.literal("📋 LaTeX 복사"), b -> {
            String fullLatex = DeformMathConverter.toSystemLatex(xBox.getText(), yBox.getText(), zBox.getText());
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc != null && mc.keyboard != null) {
                mc.keyboard.setClipboard(fullLatex);
            }
            showStatus("LaTeX 수식이 클립보드에 복사되었습니다.", 0x55FF55);
        });
        size(copyLatexBtn, Sizing.fixed(78), Sizing.fixed(16));

        latexCard.child(w(latexPreview));
        FlowLayout lSp = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        latexCard.child(lSp);
        latexCard.child(w(copyLatexBtn));
        root.child(latexCard);

        // 문법 검증 상태
        syntaxStatusLabel = Components.label(Text.literal("✔ 수식 문법 정상"));
        syntaxStatusLabel.color(Color.ofRgb(0x55FF55));
        syntaxStatusLabel.margins(Insets.of(2, 4, 2, 2));
        root.child(w(syntaxStatusLabel));

        // 프리셋 툴바
        FlowLayout presetBar = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        presetBar.verticalAlignment(VerticalAlignment.CENTER);
        presetBar.margins(Insets.top(4));
        presetBar.gap(4);

        LabelComponent presetLbl = Components.label(Text.literal("변형 프리셋: "));
        presetLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        presetBar.child(w(presetLbl));

        ButtonComponent pWave = Components.button(Text.literal("🌊 파도(Wave)"), b -> setPreset("x", "y + sin(x/5.0)*3.0", "z"));
        size(pWave, Sizing.fixed(90), Sizing.fixed(18));
        presetBar.child(w(pWave));

        ButtonComponent pTwist = Components.button(Text.literal("🌪️ 비틀기(Twist)"), b -> setPreset("x*cos(y/8.0) - z*sin(y/8.0)", "y", "x*sin(y/8.0) + z*cos(y/8.0)"));
        size(pTwist, Sizing.fixed(100), Sizing.fixed(18));
        presetBar.child(w(pTwist));

        ButtonComponent pBulge = Components.button(Text.literal("🎈 팽창(Bulge)"), b -> setPreset("x*(1.0 + 0.25*cos(y/4.0))", "y", "z*(1.0 + 0.25*cos(y/4.0))"));
        size(pBulge, Sizing.fixed(95), Sizing.fixed(18));
        presetBar.child(w(pBulge));

        ButtonComponent pTaper = Components.button(Text.literal("📐 원뿔(Taper)"), b -> setPreset("x*max(0.1, 1.0 - y/20.0)", "y", "z*max(0.1, 1.0 - y/20.0)"));
        size(pTaper, Sizing.fixed(95), Sizing.fixed(18));
        presetBar.child(w(pTaper));

        ButtonComponent pMelt = Components.button(Text.literal("💧 녹아내림"), b -> setPreset("x", "y - abs(sin(x/4.0 + z/4.0))*2.0", "z"));
        size(pMelt, Sizing.fixed(80), Sizing.fixed(18));
        presetBar.child(w(pMelt));

        root.child(presetBar);

        // 하단 제어 버튼
        FlowLayout footer = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        footer.verticalAlignment(VerticalAlignment.CENTER);
        footer.margins(Insets.top(8));
        footer.gap(6);

        ButtonComponent applyBtn = Components.button(Text.literal("🚀 기하 변형 적용 (Apply Deform)"), b -> {
            applyDeform();
            playClickSound();
        });
        size(applyBtn, Sizing.fixed(200), Sizing.fixed(22));
        footer.child(w(applyBtn));

        FlowLayout footerSpacer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        footer.child(w(footerSpacer));

        ButtonComponent closeBottomBtn = Components.button(Text.literal("닫기"), b -> {
            if (onClose != null) onClose.run();
        });
        size(closeBottomBtn, Sizing.fixed(60), Sizing.fixed(22));
        footer.child(w(closeBottomBtn));

        root.child(footer);

        overlay.child(root);
        UIButtonStyler.apply(overlay);
        return overlay;
    }

    private void setPreset(String xExpr, String yExpr, String zExpr) {
        if (xBox != null) xBox.text(xExpr);
        if (yBox != null) yBox.text(yExpr);
        if (zBox != null) zBox.text(zExpr);
        validateFormulas();
        showStatus("프리셋 로드됨", 0x55FF55);
        playClickSound();
    }

    private void validateFormulas() {
        if (syntaxStatusLabel == null) return;
        String x = xBox != null ? xBox.getText().trim() : "";
        String y = yBox != null ? yBox.getText().trim() : "";
        String z = zBox != null ? zBox.getText().trim() : "";

        if (x.isEmpty() || y.isEmpty() || z.isEmpty()) {
            syntaxStatusLabel.text(Text.literal("⚠ 수식이 비어있습니다."));
            syntaxStatusLabel.color(Color.ofRgb(0xF5A623));
            return;
        }

        if (!hasBalancedParentheses(x) || !hasBalancedParentheses(y) || !hasBalancedParentheses(z)) {
            syntaxStatusLabel.text(Text.literal("❌ 괄호 '('와 ')'의 개수가 일치하지 않습니다."));
            syntaxStatusLabel.color(Color.ofRgb(0xFF5555));
            return;
        }

        syntaxStatusLabel.text(Text.literal("✔ 수식 문법 정상"));
        syntaxStatusLabel.color(Color.ofRgb(0x55FF55));

        if (canvas != null) {
            canvas.updateFormulas(x, y, z);
        }
        if (latexPreview != null) {
            latexPreview.text(Text.literal(DeformMathConverter.toInlineLatex(x, y, z)));
        }
    }

    private boolean hasBalancedParentheses(String expr) {
        int count = 0;
        for (char c : expr.toCharArray()) {
            if (c == '(') count++;
            else if (c == ')') {
                count--;
                if (count < 0) return false;
            }
        }
        return count == 0;
    }

    private void applyDeform() {
        String x = xBox != null ? xBox.getText().trim() : "x";
        String y = yBox != null ? yBox.getText().trim() : "y";
        String z = zBox != null ? zBox.getText().trim() : "z";

        String combinedExpr = x + ";" + y + ";" + z;
        EditCommandHelper.sendDeformCommand(combinedExpr);
        showStatus("디폼 명령 전송됨: " + combinedExpr, 0x55FF55);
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
