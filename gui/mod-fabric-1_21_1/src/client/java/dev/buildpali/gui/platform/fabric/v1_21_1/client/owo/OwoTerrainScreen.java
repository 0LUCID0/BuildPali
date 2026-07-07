package dev.buildpali.gui.platform.fabric.v1_21_1.client.owo;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.DiscreteSliderComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import dev.buildpali.gui.integration.CommandBuilder;

/**
 * TERRAIN 패널 — owo-lib 마이그레이션.
 *
 * <p>지형 브러시 종류 + 크기/강도 슬라이더 + 노이즈/평탄화.</p>
 */
public class OwoTerrainScreen extends BaseOwoEditorPanel {

    private int brushIndex     = 0;
    private int terrainSize    = 5;
    private double strength    = 0.5;
    private int noiseTypeIndex = 0;

    private static final String[] NOISE_LABELS = {"펄린", "심플렉스", "리지드", "빌로우"};
    private static final String[] NOISE_IDS    = {"perlin", "simplex", "ridged", "billow"};

    public OwoTerrainScreen(Screen parentScreen) {
        super(Text.translatable("gui.screen.terrain"), parentScreen);
    }

    @Override
    protected void buildContent(FlowLayout content) {

        // ── 브러시 종류 ───────────────────────────────────
        content.child(sectionHeader("▶ 브러시 종류"));
        content.child(buildBrushGrid());

        // ── 크기 & 강도 ───────────────────────────────────
        content.child(sectionHeader("▶ 브러시 크기 & 강도"));
        content.child(buildSliderRow("크기:", 1, 50, terrainSize, v -> terrainSize = v));
        content.child(buildFloatSliderRow("강도:", 1, 50, (int)(strength * 10),
                v -> strength = v / 10.0));

        // ── 빠른 실행 ─────────────────────────────────────
        content.child(sectionHeader("▶ 빠른 실행"));
        int w3 = (PANEL_WIDTH - 20 - 8) / 3;
        FlowLayout quickRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        quickRow.gap(4).padding(Insets.of(0, 0, 4, 0));
        quickRow.child(ws(Components.button(Text.translatable("gui.button.smooth"), b -> {
            CommandBuilder.sendTerrainBrushCommand("smooth", terrainSize, strength);
            CommandBuilder.sendTerrainApplyCommand();
        }), Sizing.fixed(w3), Sizing.fixed(20)));
        quickRow.child(ws(Components.button(Text.translatable("gui.button.flatten"), b -> {
            CommandBuilder.sendTerrainGenerateCommand("flat", terrainSize);
        }), Sizing.fixed(w3), Sizing.fixed(20)));
        quickRow.child(ws(Components.button(Text.translatable("gui.button.apply_terrain"), b -> {
            CommandBuilder.sendTerrainBrushCommand(
                    WorldEditorPanelState.BRUSH_IDS[brushIndex], terrainSize, strength);
            CommandBuilder.sendTerrainApplyCommand();
        }), Sizing.fixed(w3), Sizing.fixed(20)));
        content.child(quickRow);

        // ── 노이즈 생성 ───────────────────────────────────
        content.child(sectionHeader("▶ 노이즈 지형 생성"));
        content.child(buildNoiseGrid());
        content.child(halfBtnRow(
                "🌊 노이즈 적용", b ->
                    CommandBuilder.sendTerrainGenerateCommand(NOISE_IDS[noiseTypeIndex], 32),
                "🌄 지형 생성 (Perlin)", b ->
                    CommandBuilder.sendTerrainGenerateCommand("perlin", 32)
        ));
    }

    private FlowLayout buildBrushGrid() {
        FlowLayout grid = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        grid.gap(3).padding(Insets.of(2, 0, 6, 0));
        String[] labels = WorldEditorPanelState.BRUSH_LABELS;
        int cols = 2;
        int btnW = (PANEL_WIDTH - 20 - 4 * (cols - 1)) / cols;
        int rows = (int) Math.ceil((double) labels.length / cols);
        for (int r = 0; r < rows; r++) {
            FlowLayout rowL = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
            rowL.gap(4);
            for (int c = 0; c < cols; c++) {
                int idx = r * cols + c;
                if (idx >= labels.length) break;
                final int fi = idx;
                boolean sel = brushIndex == fi;
                rowL.child(ws(Components.button(
                        Text.literal(sel ? "§b✔ " + labels[fi] : labels[fi]), b -> {
                            brushIndex = fi;
                            if (this.client != null)
                                this.client.setScreen(new OwoTerrainScreen(null));
                        }), Sizing.fixed(btnW), Sizing.fixed(18)));
            }
            grid.child(rowL);
        }
        return grid;
    }

    private FlowLayout buildNoiseGrid() {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(4).padding(Insets.of(2, 0, 4, 0));
        int btnW = (PANEL_WIDTH - 20 - 4 * (NOISE_LABELS.length - 1)) / NOISE_LABELS.length;
        for (int i = 0; i < NOISE_LABELS.length; i++) {
            final int fi = i;
            boolean sel = noiseTypeIndex == fi;
            row.child(ws(Components.button(
                    Text.literal(sel ? "§b✔" + NOISE_LABELS[fi] : NOISE_LABELS[fi]), b -> {
                        noiseTypeIndex = fi;
                        if (this.client != null)
                            this.client.setScreen(new OwoTerrainScreen(null));
                    }), Sizing.fixed(btnW), Sizing.fixed(18)));
        }
        return row;
    }

    private FlowLayout buildSliderRow(String label, int min, int max, int initial,
                                       java.util.function.Consumer<Integer> setter) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(6).padding(Insets.of(0, 0, 3, 0));
        row.child(Components.label(Text.literal(label))
                .color(Color.ofArgb(COL_MUTED)).sizing(Sizing.fixed(32), Sizing.content()));
        DiscreteSliderComponent s = Components.discreteSlider(Sizing.fill(), min, max)
                .setFromDiscreteValue(initial).decimalPlaces(0);
        s.message(v -> Text.literal(String.valueOf((int) Double.parseDouble(v))));
        s.onChanged().subscribe(v -> setter.accept((int) Math.round(v)));
        row.child(w(s));
        return row;
    }

    private FlowLayout buildFloatSliderRow(String label, int min, int max, int initial,
                                            java.util.function.Consumer<Double> setter) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(6).padding(Insets.of(0, 0, 3, 0));
        row.child(Components.label(Text.literal(label))
                .color(Color.ofArgb(COL_MUTED)).sizing(Sizing.fixed(32), Sizing.content()));
        DiscreteSliderComponent s = Components.discreteSlider(Sizing.fill(), min, max)
                .setFromDiscreteValue(initial).decimalPlaces(0);
        s.message(v -> Text.literal(String.format("%.1f", Double.parseDouble(v) / 10.0)));
        s.onChanged().subscribe(v -> setter.accept(v / 10.0));
        row.child(w(s));
        return row;
    }
}



