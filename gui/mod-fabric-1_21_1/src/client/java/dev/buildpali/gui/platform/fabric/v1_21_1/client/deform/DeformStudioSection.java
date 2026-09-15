package dev.buildpali.gui.platform.fabric.v1_21_1.client.deform;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 세로형 사이드패널(Vertical Side Panel)에 최적화된 기하 수식 변형 스튜디오 섹션.
 *
 * <p>수식 입력창, 실시간 3D 인터랙티브 와이어프레임 뷰포트, LaTeX 포맷팅 및 복사 기능,
 * 그리고 원클릭 프리셋을 수직 구조로 컴팩트하게 배치합니다.</p>
 */
public final class DeformStudioSection {

    private DeformStudioSection() {}

    public static FlowLayout buildSection(Runnable onFormulaChanged) {
        FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        card.surface(EditorStyle.surface(EditorStyle.Token.SECTION_BG));
        card.padding(Insets.of(6));
        card.gap(6);

        // 1. 헤더
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        header.verticalAlignment(VerticalAlignment.CENTER);
        LabelComponent title = Components.label(Text.literal("📐 기하 수식 변형 (Deform)"));
        title.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
        header.child(w(title));
        card.child(header);

        // 2. 실시간 3D 변형 메쉬 캔버스 (높이 130px - 세로 패널에 최적화)
        DeformMeshCanvas canvas = new DeformMeshCanvas(130);
        card.child(w(canvas.getContainer()));

        // 뷰 리셋 미니 툴바
        FlowLayout canvasToolbar = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        canvasToolbar.verticalAlignment(VerticalAlignment.CENTER);
        LabelComponent hintLbl = Components.label(Text.literal("좌클릭 드래그: 3D 회전 | 우클릭: 리셋"));
        hintLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        ButtonComponent resetBtn = Components.button(Text.literal("⟲ 리셋"), b -> canvas.resetView());
        size(resetBtn, Sizing.fixed(42), Sizing.fixed(16));
        canvasToolbar.child(w(hintLbl));
        FlowLayout sp1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        canvasToolbar.child(sp1);
        canvasToolbar.child(w(resetBtn));
        card.child(canvasToolbar);

        // 3. X, Y, Z 수식 입력창
        TextBoxComponent boxX = Components.textBox(Sizing.fill(100), "x");
        TextBoxComponent boxY = Components.textBox(Sizing.fill(100), "y + sin(x/3.0)*2.0");
        TextBoxComponent boxZ = Components.textBox(Sizing.fill(100), "z");

        // LaTeX 텍스트 라벨
        LabelComponent latexPreview = Components.label(Text.literal(
            DeformMathConverter.toInlineLatex(boxX.getText(), boxY.getText(), boxZ.getText())
        ));
        latexPreview.color(Color.ofArgb(0xFF93C5FD));

        Runnable updateState = () -> {
            String x = boxX.getText().trim();
            String y = boxY.getText().trim();
            String z = boxZ.getText().trim();
            canvas.updateFormulas(x, y, z);
            latexPreview.text(Text.literal(DeformMathConverter.toInlineLatex(x, y, z)));
            if (onFormulaChanged != null) onFormulaChanged.run();
        };

        boxX.onChanged().subscribe(val -> updateState.run());
        boxY.onChanged().subscribe(val -> updateState.run());
        boxZ.onChanged().subscribe(val -> updateState.run());

        card.child(buildFormulaRow("X'", 0xFFEF4444, boxX));
        card.child(buildFormulaRow("Y'", 0xFF10B981, boxY));
        card.child(buildFormulaRow("Z'", 0xFF3B82F6, boxZ));

        // 4. 프리셋 칩 버튼 (세로 패널 폭에 맞춘 2행 또는 콤팩트 버튼 행)
        FlowLayout presetRow1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        presetRow1.gap(3);
        presetRow1.child(w(presetBtn("🌊 파도", "x", "y + sin(x/3.0)*2.0", "z", boxX, boxY, boxZ, updateState)));
        presetRow1.child(w(presetBtn("🌪 비틀기", "x*cos(y/10.0)-z*sin(y/10.0)", "y", "x*sin(y/10.0)+z*cos(y/10.0)", boxX, boxY, boxZ, updateState)));
        presetRow1.child(w(presetBtn("🎈 팽창", "x*(1.0+0.2*cos(y/4.0))", "y", "z*(1.0+0.2*cos(y/4.0))", boxX, boxY, boxZ, updateState)));
        card.child(presetRow1);

        FlowLayout presetRow2 = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        presetRow2.gap(3);
        presetRow2.child(w(presetBtn("💧 녹아내림", "x", "y - abs(sin(x/4.0 + z/4.0))*2.0", "z", boxX, boxY, boxZ, updateState)));
        presetRow2.child(w(presetBtn("📐 원뿔", "x*max(0.1, 1.0 - y/20.0)", "y", "z*max(0.1, 1.0 - y/20.0)", boxX, boxY, boxZ, updateState)));
        card.child(presetRow2);

        // 5. LaTeX 수식 표시 카드 & 원클릭 클립보드 복사
        FlowLayout latexCard = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        latexCard.surface(Surface.flat(0xFF0F172A));
        latexCard.padding(Insets.of(5));
        latexCard.gap(3);

        FlowLayout latexHeader = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        latexHeader.verticalAlignment(VerticalAlignment.CENTER);
        LabelComponent latexTitle = Components.label(Text.literal("📜 LaTeX 수식 표기"));
        latexTitle.color(Color.ofArgb(0xFFCBD5E1));

        ButtonComponent copyLatexBtn = Components.button(Text.literal("📋 LaTeX 복사"), b -> {
            String fullLatex = DeformMathConverter.toSystemLatex(boxX.getText(), boxY.getText(), boxZ.getText());
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc != null && mc.keyboard != null) {
                mc.keyboard.setClipboard(fullLatex);
            }
            EditorState.get().showToast("LaTeX 수식 코드가 클립보드에 복사되었습니다.", false);
        });
        size(copyLatexBtn, Sizing.fixed(78), Sizing.fixed(16));
        tooltip(copyLatexBtn, Text.literal("표준 LaTeX system equations 코드를 클립보드로 복사합니다."));

        latexHeader.child(w(latexTitle));
        FlowLayout sp2 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        latexHeader.child(sp2);
        latexHeader.child(w(copyLatexBtn));
        latexCard.child(latexHeader);

        latexCard.child(w(latexPreview));
        card.child(latexCard);

        // 6. 기하 변형 적용 버튼
        ButtonComponent applyBtn = Components.button(Text.literal("🚀 기하 변형 적용 (Apply Deform)"), b -> {
            String expr = boxX.getText().trim() + ";" + boxY.getText().trim() + ";" + boxZ.getText().trim();
            EditCommandHelper.sendDeformCommand(expr);
            EditorState.get().showToast("디폼 수식 적용됨: " + expr, false);
        });
        size(applyBtn, Sizing.fill(100), Sizing.fixed(22));
        card.child(w(applyBtn));

        UIButtonStyler.apply(card);
        return card;
    }

    private static FlowLayout buildFormulaRow(String axis, int axisColor, TextBoxComponent box) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        row.verticalAlignment(VerticalAlignment.CENTER);
        row.gap(4);

        LabelComponent lbl = Components.label(Text.literal(axis + " ="));
        lbl.color(Color.ofArgb(axisColor));
        size(lbl, Sizing.fixed(26), Sizing.fixed(16));
        row.child(w(lbl));

        size(box, Sizing.fill(100), Sizing.fixed(18));
        row.child(w(box));
        return row;
    }

    private static ButtonComponent presetBtn(String label, String x, String y, String z,
                                             TextBoxComponent boxX, TextBoxComponent boxY, TextBoxComponent boxZ,
                                             Runnable onUpdate) {
        ButtonComponent btn = Components.button(Text.literal(label), b -> {
            boxX.setText(x);
            boxY.setText(y);
            boxZ.setText(z);
            onUpdate.run();
        });
        size(btn, Sizing.fill(100), Sizing.fixed(18));
        return btn;
    }
}
