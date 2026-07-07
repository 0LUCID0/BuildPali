package dev.buildpali.gui.platform.fabric.v1_21_1.client.owo;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.GhostPreviewRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.DiscreteSliderComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import dev.buildpali.gui.integration.CommandBuilder;

/**
 * SHAPE 패널 — owo-lib 마이그레이션 버전.
 *
 * <h3>개선된 부분</h3>
 * <ul>
 *   <li>슬라이더가 반응형</li>
 *   <li>Hollow 옵션 추가</li>
 *   <li>도형/재질 그리드 정렬 개선</li>
 * </ul>
 */
public class OwoShapeScreen extends BaseOwoEditorPanel {

    private int shapeTypeIndex     = 0;
    private int shapeMaterialIndex = 0;
    private int shapeRadius        = 5;
    private int shapeHeight        = 5;
    private boolean hollow         = false;

    public OwoShapeScreen(Screen parentScreen) {
        super(Text.translatable("gui.screen.shape"), parentScreen);
    }

    @Override
    protected void buildContent(FlowLayout content) {

        // ── 도형 선택 ─────────────────────────────────────
        content.child(sectionHeader("▶ 도형 선택"));
        content.child(buildToggleGrid(
                WorldEditorPanelState.SHAPE_TYPE_LABELS,
                () -> shapeTypeIndex,
                i -> shapeTypeIndex = i, 3));

        // ── 블록 재질 ─────────────────────────────────────
        content.child(sectionHeader("▶ 블록 재질"));
        content.child(buildToggleGrid(
                WorldEditorPanelState.MATERIAL_LABELS,
                () -> shapeMaterialIndex,
                i -> {
                    shapeMaterialIndex = i;
                    // 고스트 재질도 업데이트
                    EditorState.get().shapePreviewMaterial =
                            WorldEditorPanelState.MATERIAL_IDS[i];
                }, 5));

        // ── 크기 설정 ─────────────────────────────────────
        content.child(sectionHeader("▶ 크기 설정"));
        content.child(buildSliderRow("반경:", 1, 100, shapeRadius, v -> {
            shapeRadius = v;
            EditorState f2 = EditorState.get();
            f2.shapePreviewActive = true;
            f2.shapePreviewRadius = v;
            f2.shapePreviewType   = WorldEditorPanelState.SHAPE_TYPE_IDS[shapeTypeIndex];
            GhostPreviewRenderer.invalidateCache(); // 슬라이더 변경 시 재계산
        }));
        content.child(buildSliderRow("높이:", 1, 100, shapeHeight,
                v -> shapeHeight = v));

        // ── 옵션 ──────────────────────────────────────────
        content.child(sectionHeader("▶ 옵션"));
        content.child(halfBtnRow(
                hollow ? "§a속 비우기 ON" : "§8속 비우기 OFF",
                b -> {
                    hollow = !hollow;
                    if (this.client != null)
                        this.client.setScreen(new OwoShapeScreen(null));
                },
                "초기화",
                b -> {
                    shapeRadius = 5; shapeHeight = 5; hollow = false;
                    if (this.client != null)
                        this.client.setScreen(new OwoShapeScreen(null));
                }
        ));

        // ── 실행 ──────────────────────────────────────────
        content.child(sectionHeader("▶ 실행"));
        content.child(infoLabel("§8미리보기: §7바라보는 블록에 주황 박스 표시"));
        content.child(halfBtnRow(
                "🔴 프리뷰 끄기", b -> EditorState.get().shapePreviewActive = false,
                "✅ 도형 적용",   b -> {
                    EditorState.get().shapePreviewActive = false;
                    CommandBuilder.sendShapeCommand(
                            WorldEditorPanelState.SHAPE_TYPE_IDS[shapeTypeIndex],
                            WorldEditorPanelState.MATERIAL_IDS[shapeMaterialIndex],
                            shapeRadius,
                            hollow ? 0 : shapeHeight);
                }));
    }

    // ── 토글 그리드 (N열) ────────────────────────────────

    private FlowLayout buildToggleGrid(
            String[] labels,
            java.util.function.Supplier<Integer> getter,
            java.util.function.Consumer<Integer> setter,
            int cols) {

        FlowLayout grid = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        grid.gap(3).padding(Insets.of(2, 0, 6, 0));

        int availW = PANEL_WIDTH - 20;
        int gap    = 4;
        int btnW   = (availW - gap * (cols - 1)) / cols;

        int rows = (int) Math.ceil((double) labels.length / cols);
        for (int r = 0; r < rows; r++) {
            FlowLayout rowLayout = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            rowLayout.gap(gap);
            for (int c = 0; c < cols; c++) {
                int idx = r * cols + c;
                if (idx >= labels.length) break;
                final int fi = idx;
                boolean sel  = getter.get() == fi;
                String lbl   = sel ? "§b✔ " + labels[fi] : labels[fi];
                rowLayout.child(ws(
                    Components.button(Text.literal(lbl), b -> {
                        setter.accept(fi);
                        GhostPreviewRenderer.invalidateCache(); // 도형 타입 변경 시 재계산
                        if (this.client != null)
                            this.client.setScreen(new OwoShapeScreen(null));
                    }), Sizing.fixed(btnW), Sizing.fixed(18)
                ));
            }
            grid.child(rowLayout);
        }
        return grid;
    }

    // ── 슬라이더 행 ─────────────────────────────────────

    private FlowLayout buildSliderRow(
            String label, int min, int max, int initial,
            java.util.function.Consumer<Integer> setter) {

        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(6).padding(Insets.of(0, 0, 3, 0));

        row.child(
            Components.label(Text.literal(label))
                .color(Color.ofArgb(COL_MUTED))
                .sizing(Sizing.fixed(32), Sizing.content())
        );

        DiscreteSliderComponent slider = Components
                .discreteSlider(Sizing.fill(), min, max)
                .setFromDiscreteValue(initial)
                .decimalPlaces(0);
        slider.message(v -> Text.literal(String.valueOf((int) Double.parseDouble(v))));
        slider.onChanged().subscribe(v -> setter.accept((int) Math.round(v)));
        row.child(w(slider));

        return row;
    }
}


