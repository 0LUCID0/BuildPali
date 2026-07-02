package dev.buildpali.gui.platform.fabric.v1_21_1.client.owo;

import dev.buildpali.gui.integration.CommandBuilder;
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
 * BRUSH 패널 — owo-lib 마이그레이션.
 * 구형/원통/평탄/부드럽게/침식/중력/높이맵/눈덮기 브러시 + 반경/강도 슬라이더.
 */
public class OwoBrushScreen extends BaseOwoEditorPanel {

    private int brushTypeIndex = 0;
    private int radius         = 5;
    private double intensity   = 1.0;
    private boolean active     = false;

    public OwoBrushScreen(Screen parentScreen) {
        super(Text.translatable("gui.screen.brush"), parentScreen);
    }

    @Override
    protected void buildContent(FlowLayout content) {

        // ── 브러시 종류 ───────────────────────────────────
        content.child(sectionHeader("▶ 브러시 종류"));
        content.child(buildTypeGrid());

        // ── 설정 ─────────────────────────────────────────
        content.child(sectionHeader("▶ 설정"));
        content.child(buildIntSliderRow("반경:", 1, 50, radius, v -> radius = v));
        content.child(buildFloatLabel("강도: " + String.format("%.1f", intensity)));

        // 강도 슬라이더 (1~50 → /10.0)
        FlowLayout intRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        intRow.gap(4);
        intRow.padding(Insets.of(0, 0, 4, 0));
        DiscreteSliderComponent intSlider = Components
                .discreteSlider(Sizing.fill(), 1, 50)
                .setFromDiscreteValue((int)(intensity * 10))
                .decimalPlaces(0);
        intSlider.message(v -> Text.literal(String.format("%.1f", Double.parseDouble(v) / 10.0)));
        intSlider.onChanged().subscribe(v -> intensity = v / 10.0);
        intRow.child(w(intSlider));
        content.child(intRow);

        // ── 제어 ─────────────────────────────────────────
        content.child(sectionHeader("▶ 제어"));
        content.child(halfBtnRow(
                active ? "🔴 비활성화" : "🟢 활성화",
                b -> {
                    active = !active;
                    if (active) {
                        CommandBuilder.sendBrushCommand(
                                WorldEditorPanelState.BRUSH_TYPE_IDS[brushTypeIndex],
                                radius, "stone");
                        // 브러시 원형 HUD 활성화
                        EditorState f = EditorState.get();
                        f.brushActive = true;
                        f.brushRadius = radius;
                        f.brushType   = WorldEditorPanelState.BRUSH_TYPE_IDS[brushTypeIndex];
                        f.activeTool  = "brush";
                    } else {
                        CommandBuilder.sendBrushClearCommand();
                        EditorState.get().brushActive = false;
                        EditorState.get().activeTool  = "";
                    }
                    if (this.client != null)
                        this.client.setScreen(new OwoBrushScreen(null));
                },
                "초기화", b -> {
                    active = false;
                    CommandBuilder.sendBrushClearCommand();
                    EditorState.get().brushActive = false;
                    EditorState.get().activeTool  = "";
                    if (this.client != null)
                        this.client.setScreen(new OwoBrushScreen(null));
                }
        ));
        content.child(fullWidthBtn("▶ 현재 위치에 브러시 적용",
                b -> CommandBuilder.sendBrushApplyCommand()));

        // ── 빠른 브러시 ────────────────────────────────────
        content.child(sectionHeader("▶ 빠른 실행"));
        content.child(halfBtnRow(
                "부드럽게 5", b -> {
                    CommandBuilder.sendBrushCommand("smooth", 5, "air");
                    CommandBuilder.sendBrushApplyCommand();
                },
                "침식 4", b -> {
                    CommandBuilder.sendBrushCommand("erode", 4, "air");
                    CommandBuilder.sendBrushApplyCommand();
                }
        ));
        content.child(halfBtnRow(
                "올리기 5", b -> {
                    CommandBuilder.sendTerrainBrushCommand("raise", 5, 0.6);
                    CommandBuilder.sendTerrainApplyCommand();
                },
                "내리기 5", b -> {
                    CommandBuilder.sendTerrainBrushCommand("lower", 5, 0.4);
                    CommandBuilder.sendTerrainApplyCommand();
                }
        ));
    }

    private FlowLayout buildTypeGrid() {
        FlowLayout grid = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        grid.gap(3);
        grid.padding(Insets.of(2, 0, 6, 0));
        String[] labels = WorldEditorPanelState.BRUSH_TYPE_LABELS;
        int cols = 4;
        int btnW = (PANEL_WIDTH - 20 - 4 * (cols - 1)) / cols;
        int rows = (int) Math.ceil((double) labels.length / cols);
        for (int r = 0; r < rows; r++) {
            FlowLayout rowL = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            rowL.gap(4);
            for (int c = 0; c < cols; c++) {
                int idx = r * cols + c;
                if (idx >= labels.length) break;
                final int fi = idx;
                boolean sel = brushTypeIndex == fi;
                rowL.child(
                    ws(Components.button(Text.literal(sel ? "§b✔" + labels[fi] : labels[fi]),
                        b -> {
                            brushTypeIndex = fi;
                            if (this.client != null)
                                this.client.setScreen(new OwoBrushScreen(null));
                        }), Sizing.fixed(btnW), Sizing.fixed(18))
                );
            }
            grid.child(rowL);
        }
        return grid;
    }

    private FlowLayout buildIntSliderRow(String label, int min, int max, int initial,
                                          java.util.function.Consumer<Integer> setter) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(6);
        row.padding(Insets.of(0, 0, 4, 0));
        row.child(Components.label(Text.literal(label))
                .color(Color.ofArgb(COL_MUTED)).sizing(Sizing.fixed(32), Sizing.content()));
        DiscreteSliderComponent s = Components.discreteSlider(Sizing.fill(), min, max)
                .setFromDiscreteValue(initial).decimalPlaces(0);
        s.message(v -> Text.literal(String.valueOf((int) Double.parseDouble(v))));
        s.onChanged().subscribe(v -> setter.accept((int) Math.round(v)));
        row.child(w(s));
        return row;
    }

    private FlowLayout buildFloatLabel(String text) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.padding(Insets.of(1, 0, 2, 0));
        row.child(Components.label(Text.literal(text)).color(Color.ofArgb(COL_MUTED)));
        return row;
    }
}



