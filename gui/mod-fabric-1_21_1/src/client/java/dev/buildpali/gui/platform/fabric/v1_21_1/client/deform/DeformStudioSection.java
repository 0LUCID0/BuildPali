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

import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 세로형 사이드패널(Vertical Side Panel)에 최적화된 순수 창작 기하 수식 변형 스튜디오.
 *
 * <p>사용자의 창작 자유도를 해치는 하드코딩된 기본 프리셋을 일절 배제하고,
 * 깨끗한 항등식(x, y, z)에서 출발하여 자유로운 실험, 동적 해상도(LOD) 조절,
 * 실시간 3D 오빗 프리뷰, LaTeX 수식 복사 및 사용자만의 커스텀 프리셋 저장을 지원합니다.</p>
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

        // 2. 실시간 3D 변형 메쉬 캔버스 (높이 135px - 세로 패널에 최적화)
        DeformMeshCanvas canvas = new DeformMeshCanvas(135, 9);
        card.child(w(canvas.getContainer()));

        // 뷰 툴바 (해상도 토글 + 리셋)
        FlowLayout canvasToolbar = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
        canvasToolbar.verticalAlignment(VerticalAlignment.CENTER);
        canvasToolbar.gap(2);

        LabelComponent lodLbl = Components.label(Text.literal("LOD:"));
        lodLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        size(lodLbl, Sizing.content(), Sizing.fixed(14));
        canvasToolbar.child(w(lodLbl));

        ButtonComponent lod7Btn = Components.button(Text.literal("7²"), b -> canvas.setGridSize(7));
        size(lod7Btn, Sizing.fixed(24), Sizing.fixed(16));
        tooltip(lod7Btn, Text.literal("저사양 모드 (7×7 격자)"));

        ButtonComponent lod9Btn = Components.button(Text.literal("9²"), b -> canvas.setGridSize(9));
        size(lod9Btn, Sizing.fixed(24), Sizing.fixed(16));
        tooltip(lod9Btn, Text.literal("표준 모드 (9×9 격자)"));

        ButtonComponent lod13Btn = Components.button(Text.literal("13²"), b -> canvas.setGridSize(13));
        size(lod13Btn, Sizing.fixed(28), Sizing.fixed(16));
        tooltip(lod13Btn, Text.literal("고정밀 모드 (13×13 격자)"));

        canvasToolbar.child(w(lod7Btn));
        canvasToolbar.child(w(lod9Btn));
        canvasToolbar.child(w(lod13Btn));

        FlowLayout sp1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        canvasToolbar.child(sp1);

        ButtonComponent resetBtn = Components.button(Text.literal("⟲ 각도"), b -> canvas.resetView());
        size(resetBtn, Sizing.fixed(38), Sizing.fixed(16));
        tooltip(resetBtn, Text.literal("3D 뷰포트 회전 각도를 초기 상태로 리셋"));
        canvasToolbar.child(w(resetBtn));

        card.child(canvasToolbar);

        // 3. X, Y, Z 수식 입력창 (기본값: 깨끗한 항등식 x, y, z)
        TextBoxComponent boxX = Components.textBox(Sizing.fill(100), "x");
        TextBoxComponent boxY = Components.textBox(Sizing.fill(100), "y");
        TextBoxComponent boxZ = Components.textBox(Sizing.fill(100), "z");

        // 초기 수식을 캔버스에 동기화
        canvas.updateFormulas("x", "y", "z");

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

        // 4. 사용자 커스텀 프리셋 섹션 (창작 자유도를 위해 기본 프리셋 제거, 사용자 저장 프리셋만 관리)
        FlowLayout presetSection = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        presetSection.gap(3);

        FlowLayout presetHeader = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        presetHeader.verticalAlignment(VerticalAlignment.CENTER);
        LabelComponent presetTitle = Components.label(Text.literal("📁 내 수식 프리셋"));
        presetTitle.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        presetHeader.child(w(presetTitle));

        FlowLayout spPreset = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        presetHeader.child(spPreset);

        // 새 프리셋 입력 행 (토글형)
        FlowLayout newPresetRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        newPresetRow.verticalAlignment(VerticalAlignment.CENTER);
        newPresetRow.gap(3);

        TextBoxComponent presetNameBox = Components.textBox(Sizing.fill(100), "내 수식");
        size(presetNameBox, Sizing.fill(100), Sizing.fixed(18));

        FlowLayout presetListContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        presetListContainer.gap(2);

        Runnable rebuildPresetList = new Runnable() {
            @Override
            public void run() {
                presetListContainer.clearChildren();
                List<DeformPresetStore.Preset> presets = DeformPresetStore.getPresets();
                if (presets.isEmpty()) {
                    LabelComponent emptyLbl = Components.label(Text.literal("저장된 프리셋 없음 (자유롭게 저장 가능)"));
                    emptyLbl.color(Color.ofArgb(0xFF64748B));
                    presetListContainer.child(w(emptyLbl));
                } else {
                    for (DeformPresetStore.Preset p : presets) {
                        FlowLayout itemRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
                        itemRow.verticalAlignment(VerticalAlignment.CENTER);
                        itemRow.gap(2);

                        ButtonComponent loadBtn = Components.button(Text.literal("• " + p.name()), b -> {
                            boxX.setText(p.xExpr());
                            boxY.setText(p.yExpr());
                            boxZ.setText(p.zExpr());
                            updateState.run();
                        });
                        size(loadBtn, Sizing.fill(100), Sizing.fixed(18));
                        tooltip(loadBtn, Text.literal("X': " + p.xExpr() + "\nY': " + p.yExpr() + "\nZ': " + p.zExpr()));

                        ButtonComponent delBtn = Components.button(Text.literal("✕"), b -> {
                            DeformPresetStore.deletePreset(p.id());
                            this.run();
                        });
                        size(delBtn, Sizing.fixed(18), Sizing.fixed(18));
                        tooltip(delBtn, Text.literal("프리셋 삭제"));

                        itemRow.child(w(loadBtn));
                        itemRow.child(w(delBtn));
                        presetListContainer.child(itemRow);
                    }
                }
            }
        };

        ButtonComponent savePresetBtn = Components.button(Text.literal("＋ 저장"), b -> {
            String name = presetNameBox.getText().trim();
            if (name.isEmpty()) name = "수식 #" + (DeformPresetStore.count() + 1);
            DeformPresetStore.savePreset(name, boxX.getText(), boxY.getText(), boxZ.getText());
            EditorState.get().showToast("프리셋 '" + name + "' 저장 완료", false);
            presetNameBox.setText("");
            rebuildPresetList.run();
        });
        size(savePresetBtn, Sizing.fixed(42), Sizing.fixed(18));
        tooltip(savePresetBtn, Text.literal("현재 입력된 X', Y', Z' 수식을 새 프리셋으로 등록"));

        newPresetRow.child(w(presetNameBox));
        newPresetRow.child(w(savePresetBtn));

        presetSection.child(presetHeader);
        presetSection.child(newPresetRow);
        presetSection.child(presetListContainer);
        rebuildPresetList.run();
        card.child(presetSection);

        // 5. LaTeX 수식 표시 카드 & 원클릭 클립보드 복사
        FlowLayout latexCard = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        latexCard.surface(Surface.flat(0xFF0F172A));
        latexCard.padding(Insets.of(5));
        latexCard.gap(3);

        FlowLayout latexHeader = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        latexHeader.verticalAlignment(VerticalAlignment.CENTER);
        LabelComponent latexTitle = Components.label(Text.literal("📜 LaTeX 표기"));
        latexTitle.color(Color.ofArgb(0xFFCBD5E1));

        ButtonComponent copyLatexBtn = Components.button(Text.literal("📋 복사"), b -> {
            String fullLatex = DeformMathConverter.toSystemLatex(boxX.getText(), boxY.getText(), boxZ.getText());
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc != null && mc.keyboard != null) {
                mc.keyboard.setClipboard(fullLatex);
            }
            EditorState.get().showToast("LaTeX 수식 코드가 복사되었습니다.", false);
        });
        size(copyLatexBtn, Sizing.fixed(46), Sizing.fixed(16));
        tooltip(copyLatexBtn, Text.literal("표준 LaTeX 수식 코드를 클립보드로 복사"));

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
            EditorState.get().showToast("디폼 수식 적용: " + expr, false);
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
}
