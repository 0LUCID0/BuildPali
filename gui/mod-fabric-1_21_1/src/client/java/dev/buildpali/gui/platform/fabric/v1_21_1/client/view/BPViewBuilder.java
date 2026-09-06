package dev.buildpali.gui.platform.fabric.v1_21_1.client.view;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.DiscreteSliderComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.text.Text;

import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.*;

/**
 * 🛠️ AXIOM 스타일 순수 UI 컴포넌트 빌더 유틸리티 (BPViewBuilder)
 */
public class BPViewBuilder {

    public static final int PANEL_WIDTH = 260;
    public static final int COL_BG      = 0xFF1A1A1A;
    public static final int COL_SURFACE = 0xFF242424;
    public static final int COL_SECTION = 0xFF2C2C2C;
    public static final int COL_ACCENT  = 0xFF4A9EFF;
    public static final int COL_TEXT    = 0xFFEEEEEE;
    public static final int COL_MUTED   = 0xFF888888;
    public static final int COL_BORDER  = 0xFF3A3A3A;

    public static FlowLayout sectionHeader(String label) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
        row.surface(Surface.flat(COL_SECTION)).padding(Insets.of(3, 6, 3, 6));
        row.child(Components.label(Text.literal(label)).color(Color.ofArgb(COL_ACCENT)));
        return row;
    }

    public static FlowLayout separator() {
        FlowLayout line = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        line.surface(Surface.flat(COL_BORDER));
        return line;
    }

    public static FlowLayout infoLabel(String text) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.padding(Insets.of(1, 0, 3, 2));
        row.child(Components.label(Text.literal(text)).color(Color.ofArgb(COL_MUTED)));
        return row;
    }

    public static FlowLayout fullWidthBtn(String label, Consumer<ButtonComponent> onPress) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.padding(Insets.of(0, 0, 2, 0));
        var btn = Components.button(Text.literal(label), onPress::accept);
        size(btn, Sizing.fill(100), Sizing.fixed(20));
        row.child(w(btn));
        return row;
    }

    public static FlowLayout halfBtnRow(String lbl1, Consumer<ButtonComponent> p1, String lbl2, Consumer<ButtonComponent> p2) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        row.gap(4); row.padding(Insets.of(0, 0, 2, 0));
        // 고정 픽셀(PANEL_WIDTH) 대신 실제 행 너비를 gap 포함해 균등 분배(expand)한다.
        // 독 패널은 150~600px로 리사이즈 가능하므로 동적 분배가 필수.
        var btn1 = Components.button(Text.literal(lbl1), p1::accept);
        size(btn1, Sizing.expand(), Sizing.fixed(20));
        var btn2 = Components.button(Text.literal(lbl2), p2::accept);
        size(btn2, Sizing.expand(), Sizing.fixed(20));
        row.child(w(btn1));
        row.child(w(btn2));
        return row;
    }

    public static FlowLayout buildSliderRow(String label, int min, int max, int current, Consumer<Integer> onChanged) {
        return sliderRowCore(label, min, max, current, 1, "", onChanged);
    }

    public static FlowLayout buildSliderRow(String label, int min, int max, int current, String unit, Consumer<Integer> onChanged) {
        return sliderRowCore(label, min, max, current, 1, unit, onChanged);
    }

    /** 값이 step 간격에 딱딱 걸리는(snap) 슬라이더. 예: 메모리 256 단위. */
    public static FlowLayout buildSteppedSliderRow(String label, int min, int max, int current, int step, String unit, Consumer<Integer> onChanged) {
        return sliderRowCore(label, min, max, current, step, unit, onChanged);
    }

    /** 구조: <텍스트>: [--][-] <슬라이더> [+][++] <수치 직접입력> <단위>. step>1이면 스냅. */
    private static FlowLayout sliderRowCore(String label, int min, int max, int current, int step, String unit, Consumer<Integer> onChanged) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
        row.gap(2).padding(Insets.of(0, 0, 4, 0));
        row.verticalAlignment(VerticalAlignment.CENTER);

        final int stp = Math.max(1, step);
        final int lo = min, hi = max;
        final java.util.function.IntUnaryOperator snap = x -> {
            int c = Math.max(lo, Math.min(hi, x));
            int s = lo + (int) Math.round((c - lo) / (double) stp) * stp;
            return Math.max(lo, Math.min(hi, s));
        };
        final int[] val = { snap.applyAsInt(current) };
        final int bigStep = Math.max(stp, (int) (Math.round((hi - lo) / 10.0 / stp) * stp));
        final boolean[] updating = { false };

        if (label != null && !label.isEmpty()) {
            var nameLabel = Components.label(Text.literal(label));
            nameLabel.color(Color.ofArgb(COL_TEXT));
            row.child(w(nameLabel));
        }

        DiscreteSliderComponent slider = Components.discreteSlider(Sizing.expand(), min, max)
                .setFromDiscreteValue(val[0]).decimalPlaces(0);
        slider.message(v -> Text.empty());

        var valueBox = Components.textBox(Sizing.fixed(34), String.valueOf(val[0]));

        final java.util.function.IntConsumer setValue = target -> {
            if (updating[0]) return;
            updating[0] = true;
            val[0] = snap.applyAsInt(target);
            slider.setFromDiscreteValue(val[0]);
            valueBox.setText(String.valueOf(val[0]));
            onChanged.accept(val[0]);
            updating[0] = false;
        };

        slider.onChanged().subscribe(v -> {
            if (updating[0]) return;
            updating[0] = true;
            val[0] = snap.applyAsInt((int) Math.round(v));
            slider.setFromDiscreteValue(val[0]); // 스냅 위치로 핸들을 되돌려 "걸리는" 느낌
            valueBox.setText(String.valueOf(val[0]));
            onChanged.accept(val[0]);
            updating[0] = false;
        });

        valueBox.onChanged().subscribe(s -> {
            if (updating[0]) return;
            try {
                int typed = Integer.parseInt(s.trim());
                updating[0] = true;
                val[0] = snap.applyAsInt(typed);
                slider.setFromDiscreteValue(val[0]);
                onChanged.accept(val[0]);
                updating[0] = false;
            } catch (NumberFormatException ignored) {
            }
        });

        row.child(w(stepBtn("--", () -> setValue.accept(val[0] - bigStep))));
        row.child(w(stepBtn("-",  () -> setValue.accept(val[0] - stp))));
        row.child(w(slider));
        row.child(w(stepBtn("+",  () -> setValue.accept(val[0] + stp))));
        row.child(w(stepBtn("++", () -> setValue.accept(val[0] + bigStep))));
        row.child(w(valueBox));
        if (unit != null && !unit.isEmpty()) {
            var unitLabel = Components.label(Text.literal(unit));
            unitLabel.color(Color.ofArgb(COL_MUTED));
            row.child(w(unitLabel));
        }
        return row;
    }
    /** 임의의 스냅 지점(stops)에만 걸리는 슬라이더. 지수 스냅 예: {256,512,1024,2048,4096}. */
    public static FlowLayout buildSnapSliderRow(String label, int[] stops, int current, String unit, Consumer<Integer> onChanged) {
        return stopsRowCore(label, stops, current, unit, onChanged);
    }

    /** 2의 거듭제곱 스냅 슬라이더. minPow..maxPow (예: 8..12 -> 256..4096). */
    public static FlowLayout buildPow2SliderRow(String label, int minPow, int maxPow, int current, String unit, Consumer<Integer> onChanged) {
        int n = Math.max(1, maxPow - minPow + 1);
        int[] stops = new int[n];
        for (int i = 0; i < n; i++) stops[i] = 1 << (minPow + i);
        return stopsRowCore(label, stops, current, unit, onChanged);
    }

    private static int nearestStopIndex(int[] stops, int value) {
        int idx = 0; long best = Long.MAX_VALUE;
        for (int i = 0; i < stops.length; i++) {
            long d = Math.abs((long) stops[i] - value);
            if (d < best) { best = d; idx = i; }
        }
        return idx;
    }

    private static FlowLayout stopsRowCore(String label, int[] stops, int current, String unit, Consumer<Integer> onChanged) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
        row.gap(2).padding(Insets.of(0, 0, 4, 0));
        row.verticalAlignment(VerticalAlignment.CENTER);

        final int[] table = stops;
        final int n = Math.max(1, table.length);
        final int[] idx = { nearestStopIndex(table, current) };
        final int bigStep = Math.max(1, n / 5);
        final boolean[] updating = { false };

        if (label != null && !label.isEmpty()) {
            var nameLabel = Components.label(Text.literal(label));
            nameLabel.color(Color.ofArgb(COL_TEXT));
            row.child(w(nameLabel));
        }

        DiscreteSliderComponent slider = Components.discreteSlider(Sizing.expand(), 0, n - 1)
                .setFromDiscreteValue(idx[0]).decimalPlaces(0);
        slider.message(v -> Text.empty());

        var valueBox = Components.textBox(Sizing.fixed(38), String.valueOf(table[idx[0]]));

        final java.util.function.IntConsumer setIndex = target -> {
            if (updating[0]) return;
            updating[0] = true;
            idx[0] = Math.max(0, Math.min(n - 1, target));
            slider.setFromDiscreteValue(idx[0]);
            valueBox.setText(String.valueOf(table[idx[0]]));
            onChanged.accept(table[idx[0]]);
            updating[0] = false;
        };

        slider.onChanged().subscribe(v -> {
            if (updating[0]) return;
            updating[0] = true;
            idx[0] = Math.max(0, Math.min(n - 1, (int) Math.round(v)));
            slider.setFromDiscreteValue(idx[0]);
            valueBox.setText(String.valueOf(table[idx[0]]));
            onChanged.accept(table[idx[0]]);
            updating[0] = false;
        });

        valueBox.onChanged().subscribe(s -> {
            if (updating[0]) return;
            try {
                int typed = Integer.parseInt(s.trim());
                updating[0] = true;
                idx[0] = nearestStopIndex(table, typed);
                slider.setFromDiscreteValue(idx[0]);
                onChanged.accept(table[idx[0]]);
                updating[0] = false;
            } catch (NumberFormatException ignored) {
            }
        });

        row.child(w(stepBtn("--", () -> setIndex.accept(idx[0] - bigStep))));
        row.child(w(stepBtn("-",  () -> setIndex.accept(idx[0] - 1))));
        row.child(w(slider));
        row.child(w(stepBtn("+",  () -> setIndex.accept(idx[0] + 1))));
        row.child(w(stepBtn("++", () -> setIndex.accept(idx[0] + bigStep))));
        row.child(w(valueBox));
        if (unit != null && !unit.isEmpty()) {
            var unitLabel = Components.label(Text.literal(unit));
            unitLabel.color(Color.ofArgb(COL_MUTED));
            row.child(w(unitLabel));
        }
        return row;
    }
    private static ButtonComponent stepBtn(String glyph, Runnable onPress) {
        var btn = Components.button(Text.literal(glyph), b -> onPress.run());
        size(btn, Sizing.fixed(glyph.length() >= 2 ? 16 : 12), Sizing.fixed(16));
        btn.renderer(ButtonComponent.Renderer.flat(0xFF2A2A2E, 0xFF3D3D44, 0xFF1A1A1C));
        btn.textShadow(false);
        return btn;
    }
    public static FlowLayout buildFloatSliderRow(String label, int min, int max, int currentDiscrete, Consumer<Integer> onChanged) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        row.gap(4).padding(Insets.of(0, 0, 4, 0));
        DiscreteSliderComponent slider = Components.discreteSlider(Sizing.fill(), min, max).setFromDiscreteValue(currentDiscrete).decimalPlaces(0);
        slider.message(v -> Text.literal(label + " " + String.format("%.1f", Double.parseDouble(v) / 10.0)));
        slider.onChanged().subscribe(v -> onChanged.accept((int) Math.round(v)));
        row.child(w(slider));
        return row;
    }
}
