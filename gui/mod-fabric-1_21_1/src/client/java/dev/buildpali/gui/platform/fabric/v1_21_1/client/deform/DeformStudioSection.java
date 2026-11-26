package dev.buildpali.gui.platform.fabric.v1_21_1.client.deform;

import dev.buildpali.gui.common.math.DeformFormulaValidator;
import dev.buildpali.gui.common.math.DeformMathConverter;
import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * 세로형 사이드패널(Vertical Side Panel)에 최적화된 순수 창작 기하 수식 변형 스튜디오.
 *
 * <p>사용자의 창작 자유도를 해치는 하드코딩된 기본 프리셋을 일절 배제하고,
 * 깨끗한 항등식(x, y, z)에서 출발하여 자유로운 실험, 동적 해상도(LOD) 조절,
 * 실시간 3D 오빗 프리뷰, LaTeX 수식 복사 및 사용자만의 커스텀 프리셋 저장을 지원합니다.</p>
 */
public final class DeformStudioSection {

    private static final ScheduledExecutorService DEBOUNCER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "buildpali-deform-section-debounce");
        t.setDaemon(true);
        return t;
    });

    private DeformStudioSection() {}

    public static FlowLayout buildSection(Runnable onFormulaChanged) {
        FlowLayout card = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        card.surface(EditorStyle.surface(EditorStyle.Token.SECTION_BG));
        card.padding(Insets.of(6));
        card.gap(6);

        // 1. 헤더
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        header.verticalAlignment(VerticalAlignment.CENTER);
        LabelComponent title = Components.label(Text.translatable("gui.deform.title"));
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

        LabelComponent lodLbl = Components.label(Text.translatable("gui.deform.lod"));
        lodLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        size(lodLbl, Sizing.content(), Sizing.fixed(14));
        canvasToolbar.child(w(lodLbl));

        ButtonComponent lod7Btn = Components.button(Text.literal("7²"), b -> canvas.setGridSize(7));
        size(lod7Btn, Sizing.fixed(24), Sizing.fixed(16));
        tooltip(lod7Btn, Text.translatable("gui.deform.lod.low"));

        ButtonComponent lod9Btn = Components.button(Text.literal("9²"), b -> canvas.setGridSize(9));
        size(lod9Btn, Sizing.fixed(24), Sizing.fixed(16));
        tooltip(lod9Btn, Text.translatable("gui.deform.lod.standard"));

        ButtonComponent lod13Btn = Components.button(Text.literal("13²"), b -> canvas.setGridSize(13));
        size(lod13Btn, Sizing.fixed(28), Sizing.fixed(16));
        tooltip(lod13Btn, Text.translatable("gui.deform.lod.high"));

        canvasToolbar.child(w(lod7Btn));
        canvasToolbar.child(w(lod9Btn));
        canvasToolbar.child(w(lod13Btn));

        FlowLayout sp1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        canvasToolbar.child(sp1);

        ButtonComponent resetBtn = BPViewBuilder.squareIconBtn(GuiIconResources.REFRESH, 18, "deform.reset_view",
                Text.translatable("gui.deform.reset_view.tooltip"), b -> canvas.resetView());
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
        latexPreview.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));

        AtomicInteger debounceSeq = new AtomicInteger();

        Consumer<Boolean> doUpdate = immediate -> {
            String x = boxX.getText().trim();
            String y = boxY.getText().trim();
            String z = boxZ.getText().trim();
            var valResult = DeformFormulaValidator.validate(x, y, z);
            if (!valResult.isValid()) {
                latexPreview.color(Color.ofArgb(EditorStyle.semanticDangerText()));
                latexPreview.text(Text.translatable(valResult.messageKey()));
                return;
            }
            latexPreview.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
            latexPreview.text(Text.literal(DeformMathConverter.toInlineLatex(x, y, z)));
            if (immediate) {
                canvas.updateFormulas(x, y, z);
                if (onFormulaChanged != null) onFormulaChanged.run();
                return;
            }
            int currentSeq = debounceSeq.incrementAndGet();
            DEBOUNCER.schedule(() -> {
                if (debounceSeq.get() == currentSeq) {
                    MinecraftClient mc = MinecraftClient.getInstance();
                    if (mc != null) {
                        mc.execute(() -> {
                            if (debounceSeq.get() == currentSeq) {
                                canvas.updateFormulas(x, y, z);
                                if (onFormulaChanged != null) onFormulaChanged.run();
                            }
                        });
                    }
                }
            }, 100, TimeUnit.MILLISECONDS);
        };

        Runnable updateState = () -> doUpdate.accept(false);
        Runnable updateStateImmediate = () -> doUpdate.accept(true);

        boxX.onChanged().subscribe(val -> updateState.run());
        boxY.onChanged().subscribe(val -> updateState.run());
        boxZ.onChanged().subscribe(val -> updateState.run());

        card.child(buildFormulaRow("X'", EditorStyle.axisColor('X'), boxX));
        card.child(buildFormulaRow("Y'", EditorStyle.axisColor('Y'), boxY));
        card.child(buildFormulaRow("Z'", EditorStyle.axisColor('Z'), boxZ));

        // 4. 사용자 커스텀 프리셋 섹션 (창작 자유도를 위해 기본 프리셋 제거, 사용자 저장 프리셋만 관리)
        FlowLayout presetSection = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        presetSection.gap(3);

        FlowLayout presetHeader = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        presetHeader.verticalAlignment(VerticalAlignment.CENTER);
        LabelComponent presetTitle = Components.label(Text.translatable("gui.deform.presets"));
        presetTitle.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        presetHeader.child(w(presetTitle));

        FlowLayout spPreset = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        presetHeader.child(spPreset);

        // 새 프리셋 입력 행 (토글형)
        FlowLayout newPresetRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        newPresetRow.verticalAlignment(VerticalAlignment.CENTER);
        newPresetRow.gap(3);

        TextBoxComponent presetNameBox = Components.textBox(Sizing.fill(100), Text.translatable("gui.deform.presets.default_name").getString());
        size(presetNameBox, Sizing.fill(100), Sizing.fixed(18));

        FlowLayout presetListContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        presetListContainer.gap(2);

        Runnable rebuildPresetList = new Runnable() {
            @Override
            public void run() {
                presetListContainer.clearChildren();
                List<DeformPresetStore.Preset> presets = DeformPresetStore.getPresets();
                if (presets.isEmpty()) {
                    LabelComponent emptyLbl = Components.label(Text.translatable("gui.deform.presets.empty"));
                    emptyLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
                    presetListContainer.child(w(emptyLbl));
                } else {
                    for (DeformPresetStore.Preset p : presets) {
                        FlowLayout itemRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
                        itemRow.verticalAlignment(VerticalAlignment.CENTER);
                        itemRow.gap(2);

                        ButtonComponent loadBtn = Components.button(Text.literal(p.name()), b -> {
                            boxX.setText(p.xExpr());
                            boxY.setText(p.yExpr());
                            boxZ.setText(p.zExpr());
                            updateStateImmediate.run();
                        });
                        size(loadBtn, Sizing.fill(100), Sizing.fixed(18));
                        tooltip(loadBtn, Text.literal("X': " + p.xExpr() + "\nY': " + p.yExpr() + "\nZ': " + p.zExpr()));

                        ButtonComponent delBtn = GuiIconResources.styleCloseButton(Components.button(Text.empty(), b -> {
                            DeformPresetStore.deletePreset(p.id());
                            this.run();
                        }));
                        size(delBtn, Sizing.fixed(18), Sizing.fixed(18));
                        tooltip(delBtn, Text.translatable("gui.deform.presets.delete"));

                        itemRow.child(w(loadBtn));
                        itemRow.child(w(delBtn));
                        presetListContainer.child(itemRow);
                    }
                }
            }
        };

        ButtonComponent savePresetBtn = BPViewBuilder.squareIconBtn(GuiIconResources.SAVE, 18, "deform.preset.save",
                Text.translatable("gui.deform.presets.save.tooltip"), b -> {
            String name = presetNameBox.getText().trim();
            if (name.isEmpty()) name = Text.translatable("gui.deform.presets.default_name").getString() + " #" + (DeformPresetStore.count() + 1);
            DeformPresetStore.savePreset(name, boxX.getText(), boxY.getText(), boxZ.getText());
            EditorState.get().showToast(Text.translatable("gui.deform.presets.saved_toast", name).getString(), false);
            presetNameBox.setText("");
            rebuildPresetList.run();
        });

        newPresetRow.child(w(presetNameBox));
        newPresetRow.child(w(savePresetBtn));

        presetSection.child(presetHeader);
        presetSection.child(newPresetRow);
        presetSection.child(presetListContainer);
        rebuildPresetList.run();
        card.child(presetSection);

        // 5. LaTeX 수식 표시 카드 & 원클릭 클립보드 복사
        FlowLayout latexCard = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        latexCard.surface(EditorStyle.borderedSurface(EditorStyle.Token.WINDOW_BG, EditorStyle.Token.BORDER));
        latexCard.padding(Insets.of(5));
        latexCard.gap(3);

        FlowLayout latexHeader = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        latexHeader.verticalAlignment(VerticalAlignment.CENTER);
        LabelComponent latexTitle = Components.label(Text.translatable("gui.deform.latex.title"));
        latexTitle.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));

        ButtonComponent copyLatexBtn = BPViewBuilder.squareIconBtn(GuiIconResources.CLIPBOARD, 18, "deform.copy_latex",
                Text.translatable("gui.deform.latex.copy.tooltip"), b -> {
            String fullLatex = DeformMathConverter.toSystemLatex(boxX.getText(), boxY.getText(), boxZ.getText());
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc != null && mc.keyboard != null) {
                mc.keyboard.setClipboard(fullLatex);
            }
            EditorState.get().showToast(Text.translatable("gui.deform.latex.copied_toast").getString(), false);
        });

        latexHeader.child(w(latexTitle));
        FlowLayout sp2 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        latexHeader.child(sp2);
        latexHeader.child(w(copyLatexBtn));
        latexCard.child(latexHeader);

        latexCard.child(w(latexPreview));
        card.child(latexCard);

        // 6. 기하 변형 적용 버튼
        FlowLayout applyRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        applyRow.horizontalAlignment(HorizontalAlignment.RIGHT);
        ButtonComponent applyBtn = BPViewBuilder.squarePrimaryBtn(GuiIconResources.CHECK, 22, "deform.apply",
                Text.translatable("gui.deform.apply"), b -> {
            String x = boxX.getText().trim();
            String y = boxY.getText().trim();
            String z = boxZ.getText().trim();
            var valResult = DeformFormulaValidator.validate(x, y, z);
            if (!valResult.isValid()) {
                EditorState.get().showToast(Text.translatable(valResult.messageKey()).getString(), true);
                return;
            }
            String expr = "x=" + x + "; y=" + y + "; z=" + z;
            EditCommandHelper.sendDeformCommand(expr);
            EditorState.get().showToast(Text.translatable("gui.deform.apply.toast", expr).getString(), false);
        });
        applyRow.child(w(applyBtn));
        card.child(applyRow);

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
