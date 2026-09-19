package dev.buildpali.gui.platform.fabric.v1_21_1.client.view;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntUnaryOperator;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.DiscreteSliderComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import io.wispforest.owo.ui.util.FocusHandler;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import org.lwjgl.glfw.GLFW;

/**
 * AXIOM 스타일 순수 UI 컴포넌트 빌더 유틸리티 (BPViewBuilder)
 */
public class BPViewBuilder {

    public static final int PANEL_WIDTH = 260;
    // The dark preset's values, kept for callers; what is drawn comes from EditorStyle.
    public static final int COL_BG      = 0xFF1A1A1A;
    public static final int COL_SURFACE = 0xFF242424;
    public static final int COL_SECTION = 0xFF2C2C2C;
    public static final int COL_ACCENT  = 0xFF4A9EFF;
    public static final int COL_TEXT    = 0xFFEEEEEE;
    public static final int COL_MUTED   = 0xFF888888;
    public static final int COL_BORDER  = 0xFF3A3A3A;

    public static FlowLayout sectionHeader(String label) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
        row.surface(EditorStyle.surface(EditorStyle.Token.SECTION_BG)).padding(Insets.of(3, 6, 3, 6));
        row.child(Components.label(Text.literal(label)).color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT))));
        return row;
    }

    public static FlowLayout separator() {
        FlowLayout line = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        line.surface(EditorStyle.surface(EditorStyle.Token.BORDER));
        return line;
    }

    public static FlowLayout infoLabel(String text) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row.padding(Insets.of(1, 0, 3, 2));
        row.child(Components.label(Text.literal(text)).color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED))));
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
        // expand(n) is n% of the space left, per child: two expand(100) pushed the second
        // button off the dock (only the first ever showed)
        var btn1 = Components.button(Text.literal(lbl1), p1::accept);
        size(btn1, Sizing.expand(50), Sizing.fixed(20));
        var btn2 = Components.button(Text.literal(lbl2), p2::accept);
        size(btn2, Sizing.expand(50), Sizing.fixed(20));
        row.child(w(btn1));
        row.child(w(btn2));
        return row;
    }

    /** One on/off lever across the row, for what used to be an "X off" | "X on" button pair. */
    public static FlowLayout leverRow(String label, java.util.function.Supplier<Boolean> state, Consumer<Boolean> onSet) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        row.padding(Insets.of(0, 0, 2, 0));
        var lever = new dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.LeverComponent(Text.literal(label), state, onSet);
        size(lever, Sizing.fill(100), Sizing.fixed(18));
        row.child(w(lever));
        return row;
    }

    public static FlowLayout buildSliderRow(String label, int min, int max, int current, Consumer<Integer> onChanged) {
        return sliderRowCore(label, min, max, current, 1, "", 1.0, 0, onChanged);
    }

    public static FlowLayout buildSliderRow(String label, int min, int max, int current, String unit, Consumer<Integer> onChanged) {
        return sliderRowCore(label, min, max, current, 1, unit, 1.0, 0, onChanged);
    }

    /** 값이 step 간격에 딸딸 걸리는(snap) 슬라이더. */
    public static FlowLayout buildSteppedSliderRow(String label, int min, int max, int current, int step, String unit, Consumer<Integer> onChanged) {
        return sliderRowCore(label, min, max, current, step, unit, 1.0, 0, onChanged);
    }

    /**
     * 표시 배율 슬라이더: 슬라이더는 정수로 동작하되 값박스에는 (값 * scale)을
     * decimals 자리수로 표시한다. 예: 0.1 단위 -> scale=0.1, decimals=1 이면 10이 1.0으로 보임.
     */
    public static FlowLayout buildScaledSliderRow(String label, int min, int max, int current, double scale, int decimals, String unit, Consumer<Integer> onChanged) {
        return sliderRowCore(label, min, max, current, 1, unit, scale, decimals, onChanged);
    }

    /** 구조: 라벨은 위 줄, 아래 전체폭 컨트롤 행 [--][-] <슬라이더> [+][++] <수치> <단위>. */
    private static FlowLayout sliderRowCore(String label, int min, int max, int current, int step, String unit, double dispScale, int dispDecimals, Consumer<Integer> onChanged) {
        FlowLayout col = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        col.gap(2).padding(Insets.of(0, 0, 4, 0));

        final int stp = Math.max(1, step);
        final int lo = min, hi = max;
        final IntUnaryOperator snap = x -> {
            int c = Math.max(lo, Math.min(hi, x));
            int s = lo + (int) Math.round((c - lo) / (double) stp) * stp;
            return Math.max(lo, Math.min(hi, s));
        };
        final int[] val = { snap.applyAsInt(current) };
        final int bigStep = Math.max(stp, (int) (Math.round((hi - lo) / 10.0 / stp) * stp));
        final boolean[] updating = { false };

        final IntFunction<String> disp = v ->
                dispDecimals > 0 ? String.format("%." + dispDecimals + "f", v * dispScale) : String.valueOf(v);

        DiscreteSliderComponent slider = new io.wispforest.owo.ui.component.NonScrollableDiscreteSlider(Sizing.expand(), min, max)
                .setFromDiscreteValue(val[0]).decimalPlaces(0);
        slider.message(v -> Text.empty());

        var valueBox = Components.textBox(Sizing.fixed(32), disp.apply(val[0]));
        ((Component) (Object) valueBox).keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER || keyCode == GLFW.GLFW_KEY_ESCAPE) {
                FocusHandler handler = ((Component) (Object) valueBox).focusHandler();
                if (handler != null) handler.focus(null, Component.FocusSource.KEYBOARD_CYCLE);
                return true;
            }
            return false;
        });

        final IntConsumer setValue = target -> {
            if (updating[0]) return;
            updating[0] = true;
            val[0] = snap.applyAsInt(target);
            slider.setFromDiscreteValue(val[0]);
            valueBox.setText(disp.apply(val[0]));
            onChanged.accept(val[0]);
            updating[0] = false;
        };

        slider.onChanged().subscribe(v -> {
            if (updating[0]) return;
            updating[0] = true;
            val[0] = snap.applyAsInt((int) Math.round(v));
            slider.setFromDiscreteValue(val[0]);
            valueBox.setText(disp.apply(val[0]));
            onChanged.accept(val[0]);
            updating[0] = false;
        });

        valueBox.onChanged().subscribe(s -> {
            if (updating[0]) return;
            try {
                double typed = Double.parseDouble(s.trim());
                int iv = (int) Math.round(dispScale != 0 ? typed / dispScale : typed);
                updating[0] = true;
                val[0] = snap.applyAsInt(iv);
                slider.setFromDiscreteValue(val[0]);
                onChanged.accept(val[0]);
                updating[0] = false;
            } catch (NumberFormatException ignored) {
            }
        });

        // 1행: 라벨 (좌측 expand) + 수치 박스 + 단위 + 초기화 버튼
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
        header.gap(2);
        header.verticalAlignment(VerticalAlignment.CENTER);

        if (label != null && !label.isEmpty()) {
            var nameLabel = Components.label(Text.literal(label));
            nameLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
            nameLabel.sizing(Sizing.expand(), Sizing.content());
            header.child(w(nameLabel));
        }

        header.child(w(valueBox));

        if (unit != null && !unit.isEmpty()) {
            var unitLabel = Components.label(Text.literal(unit));
            unitLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            unitLabel.sizing(Sizing.content(), Sizing.content());
            header.child(w(unitLabel));
        }

        var resetBtn = Components.button(Text.literal("↺"), b -> {
            MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.2f));
            setValue.accept(current);
        });
        size(resetBtn, Sizing.fixed(14), Sizing.fixed(14));
        resetBtn.renderer(EditorStyle.button());
        tooltip(resetBtn, Text.translatable("gui.builder.reset_tooltip", disp.apply(current) + (unit != null && !unit.isEmpty() ? " " + unit : "")));
        header.child(w(resetBtn));
        col.child(header);

        // 2행: [-] 슬라이더 [+]
        FlowLayout sliderRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
        sliderRow.gap(2);
        sliderRow.verticalAlignment(VerticalAlignment.CENTER);

        sliderRow.child(w(stepBtn("-", () -> setValue.accept(val[0] - stp))));
        sliderRow.child(w(slider));
        sliderRow.child(w(stepBtn("+", () -> setValue.accept(val[0] + stp))));

        col.child(sliderRow);
        return col;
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
        FlowLayout col = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        col.gap(2).padding(Insets.of(0, 0, 4, 0));

        final int[] table = stops;
        final int n = Math.max(1, table.length);
        final int[] idx = { nearestStopIndex(table, current) };
        final boolean[] updating = { false };

        DiscreteSliderComponent slider = new io.wispforest.owo.ui.component.NonScrollableDiscreteSlider(Sizing.expand(), 0, n - 1)
                .setFromDiscreteValue(idx[0]).decimalPlaces(0);
        slider.message(v -> Text.empty());

        var valueBox = Components.textBox(Sizing.fixed(32), String.valueOf(table[idx[0]]));
        ((Component) (Object) valueBox).keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER || keyCode == GLFW.GLFW_KEY_ESCAPE) {
                FocusHandler handler = ((Component) (Object) valueBox).focusHandler();
                if (handler != null) handler.focus(null, Component.FocusSource.KEYBOARD_CYCLE);
                return true;
            }
            return false;
        });

        final IntConsumer setIndex = target -> {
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

        // 1행: 라벨 (좌측 expand) + 수치 박스 + 단위 + 초기화 버튼
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
        header.gap(2);
        header.verticalAlignment(VerticalAlignment.CENTER);

        if (label != null && !label.isEmpty()) {
            var nameLabel = Components.label(Text.literal(label));
            nameLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT)));
            nameLabel.sizing(Sizing.expand(), Sizing.content());
            header.child(w(nameLabel));
        }

        header.child(w(valueBox));

        if (unit != null && !unit.isEmpty()) {
            var unitLabel = Components.label(Text.literal(unit));
            unitLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
            unitLabel.sizing(Sizing.content(), Sizing.content());
            header.child(w(unitLabel));
        }

        final int defaultIndex = nearestStopIndex(table, current);
        var resetBtn = Components.button(Text.literal("↺"), b -> {
            MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.2f));
            setIndex.accept(defaultIndex);
        });
        size(resetBtn, Sizing.fixed(14), Sizing.fixed(14));
        resetBtn.renderer(EditorStyle.button());
        tooltip(resetBtn, Text.translatable("gui.builder.reset_tooltip", current + (unit != null && !unit.isEmpty() ? " " + unit : "")));
        header.child(w(resetBtn));
        col.child(header);

        // 2행: [-] 슬라이더 [+]
        FlowLayout sliderRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
        sliderRow.gap(2);
        sliderRow.verticalAlignment(VerticalAlignment.CENTER);

        sliderRow.child(w(stepBtn("-", () -> setIndex.accept(idx[0] - 1))));
        sliderRow.child(w(slider));
        sliderRow.child(w(stepBtn("+", () -> setIndex.accept(idx[0] + 1))));

        col.child(sliderRow);
        return col;
    }
    private static ButtonComponent stepBtn(String glyph, Runnable onPress) {
        var btn = Components.button(Text.literal(glyph), b -> onPress.run());
        size(btn, Sizing.fixed(glyph.length() >= 2 ? 16 : 12), Sizing.fixed(16));
        btn.renderer(EditorStyle.button());
        btn.textShadow(false);
        return btn;
    }
    public static FlowLayout buildFloatSliderRow(String label, int min, int max, int currentDiscrete, Consumer<Integer> onChanged) {
        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        row.gap(4).padding(Insets.of(0, 0, 4, 0));
        DiscreteSliderComponent slider = new io.wispforest.owo.ui.component.NonScrollableDiscreteSlider(Sizing.fill(), min, max)
                .setFromDiscreteValue(currentDiscrete).decimalPlaces(0);
        slider.message(v -> Text.literal(label + " " + String.format("%.1f", Double.parseDouble(v) / 10.0)));
        slider.onChanged().subscribe(v -> onChanged.accept((int) Math.round(v)));
        row.child(w(slider));
        return row;
    }

    /** 클릭 시 아래로 펼쳐지는 인라인 드롭다운(콤보박스). 옵션 선택 시 접히며, 외부 클릭/포커스 상실/ESC 시 자동 닫힘. */
    public static FlowLayout buildDropdown(String[] options, int current, Consumer<Integer> onSelect) {
        FlowLayout box = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        box.gap(1);
        final String[] opts = (options == null || options.length == 0) ? new String[]{""} : options;
        final int[] sel = { Math.max(0, Math.min(opts.length - 1, current)) };
        final boolean[] open = { false };

        FlowLayout list = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        list.gap(1);

        ButtonComponent display = Components.button(Text.literal(opts[sel[0]] + "   \u25be"), b -> {});
        size(display, Sizing.fill(100), Sizing.fixed(20));
        display.renderer(EditorStyle.button());

        final Runnable[] rebuild = new Runnable[1];
        rebuild[0] = () -> {
            display.setMessage(Text.literal(opts[sel[0]] + (open[0] ? "   \u25b4" : "   \u25be")));
            list.clearChildren();
            if (open[0]) {
                for (int i = 0; i < opts.length; i++) {
                    final int idx = i;
                    boolean cur = idx == sel[0];
                    var opt = Components.button(Text.literal((cur ? "\u25cf " : "\u25cb ") + opts[idx]), bb -> {
                        sel[0] = idx;
                        open[0] = false;
                        onSelect.accept(idx);
                        rebuild[0].run();
                    });
                    size(opt, Sizing.fill(100), Sizing.fixed(18));
                    opt.renderer(EditorStyle.chip(cur));
                    opt.textShadow(false);
                    list.child(w(opt));
                }
            }
        };

        Component displayComp = (Component) (Object) display;

        display.onPress(b -> {
            open[0] = !open[0];
            rebuild[0].run();
            if (open[0]) {
                FocusHandler handler = displayComp.focusHandler();
                if (handler != null) {
                    handler.focus(displayComp, Component.FocusSource.MOUSE_CLICK);
                }
            }
        });

        // 포커스 상실 시 (드롭다운 외부 클릭 등) 자동 닫힘
        displayComp.focusLost().subscribe(() -> {
            if (!open[0]) return;
            MinecraftClient.getInstance().execute(() -> {
                if (!open[0]) return;
                FocusHandler handler = displayComp.focusHandler();
                Component focused = handler != null ? handler.focused() : null;
                if (focused != null && isDescendantOf(focused, box)) {
                    return;
                }
                open[0] = false;
                rebuild[0].run();
            });
        });

        // 키보드 조작: ESC로 닫기, 위/아래 방향키로 옵션 탐색, Enter로 선택/닫기
        displayComp.keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (open[0] && keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
                open[0] = false;
                rebuild[0].run();
                return true;
            }
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN) {
                if (!open[0]) {
                    open[0] = true;
                    rebuild[0].run();
                } else if (sel[0] < opts.length - 1) {
                    sel[0]++;
                    onSelect.accept(sel[0]);
                    rebuild[0].run();
                }
                return true;
            }
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_UP) {
                if (!open[0]) {
                    open[0] = true;
                    rebuild[0].run();
                } else if (sel[0] > 0) {
                    sel[0]--;
                    onSelect.accept(sel[0]);
                    rebuild[0].run();
                }
                return true;
            }
            if (open[0] && (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER)) {
                open[0] = false;
                rebuild[0].run();
                return true;
            }
            return false;
        });

        box.child(w(display));
        box.child(list);
        rebuild[0].run();
        return box;
    }

    public static ButtonComponent armChip(String label, boolean armed, Consumer<ButtonComponent> onPress) {
        var btn = Components.button(Text.literal((armed ? "■ " : "□ ") + label), onPress::accept);
        size(btn, Sizing.content(), Sizing.fixed(16));
        btn.renderer(EditorStyle.chip(armed));
        btn.textShadow(false);
        return btn;
    }

    /** 옵션 뷰 공용: 라벨 칩 그룹(세부 종류 선택). */
    public static FlowLayout optionChips(String[] labels, IntConsumer onPick) {
        FlowLayout row = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        row.gap(3);
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            var btn = Components.button(Text.literal(labels[i]), b -> onPick.accept(idx));
            size(btn, Sizing.content(), Sizing.fixed(16));
            btn.renderer(EditorStyle.button());
            btn.textShadow(false);
            row.child(w(btn));
        }
        return row;
    }

    private static boolean isDescendantOf(Component child, Component targetParent) {
        Component cur = child;
        while (cur != null) {
            if (cur == targetParent) return true;
            if (!cur.hasParent()) break;
            cur = (Component) cur.parent();
        }
        return false;
    }
}