#!/usr/bin/env python3
"""Refactor BPViewBuilder slider rows for consistent alignment + scaled display.

- Stack the label on its own line above a full-width control row so every slider
  has identical control width regardless of label length.
- Support a display scale + decimals so 0.1-unit sliders show the real value
  (e.g. 1.0) instead of "10 x0.1".
Only the slider public overloads + sliderRowCore are replaced; other methods stay.
"""
import io
import sys
import pathlib

TARGET = pathlib.Path(sys.argv[1])

START = "    public static FlowLayout buildSliderRow(String label, int min, int max, int current, Consumer<Integer> onChanged) {"
# unique text that ends the sliderRowCore method (its final lines)
END_MARKER = "        return row;\n    }\n"

NEW = '''    public static FlowLayout buildSliderRow(String label, int min, int max, int current, Consumer<Integer> onChanged) {
        return sliderRowCore(label, min, max, current, 1, "", 1.0, 0, onChanged);
    }

    public static FlowLayout buildSliderRow(String label, int min, int max, int current, String unit, Consumer<Integer> onChanged) {
        return sliderRowCore(label, min, max, current, 1, unit, 1.0, 0, onChanged);
    }

    /** \uac12\uc774 step \uac04\uaca9\uc5d0 \ub538\ub538 \uac78\ub9ac\ub294(snap) \uc2ac\ub77c\uc774\ub354. */
    public static FlowLayout buildSteppedSliderRow(String label, int min, int max, int current, int step, String unit, Consumer<Integer> onChanged) {
        return sliderRowCore(label, min, max, current, step, unit, 1.0, 0, onChanged);
    }

    /**
     * \ud45c\uc2dc \ubc30\uc728 \uc2ac\ub77c\uc774\ub354: \uc2ac\ub77c\uc774\ub354\ub294 \uc815\uc218\ub85c \ub3d9\uc791\ud558\ub418 \uac12\ubc15\uc2a4\uc5d0\ub294 (\uac12 * scale)\uc744
     * decimals \uc790\ub9ac\uc218\ub85c \ud45c\uc2dc\ud55c\ub2e4. \uc608: 0.1 \ub2e8\uc704 -> scale=0.1, decimals=1 \uc774\uba74 10\uc774 1.0\uc73c\ub85c \ubcf4\uc784.
     */
    public static FlowLayout buildScaledSliderRow(String label, int min, int max, int current, double scale, int decimals, String unit, Consumer<Integer> onChanged) {
        return sliderRowCore(label, min, max, current, 1, unit, scale, decimals, onChanged);
    }

    /** \uad6c\uc870: \ub77c\ubca8\uc740 \uc704 \uc904, \uc544\ub798 \uc804\uccb4\ud3ed \ucee8\ud2b8\ub864 \ud589 [--][-] <\uc2ac\ub77c\uc774\ub354> [+][++] <\uc218\uce58> <\ub2e8\uc704>. */
    private static FlowLayout sliderRowCore(String label, int min, int max, int current, int step, String unit, double dispScale, int dispDecimals, Consumer<Integer> onChanged) {
        FlowLayout col = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        col.gap(1).padding(Insets.of(0, 0, 4, 0));

        if (label != null && !label.isEmpty()) {
            var nameLabel = Components.label(Text.literal(label));
            nameLabel.color(Color.ofArgb(COL_TEXT));
            col.child(w(nameLabel));
        }

        FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(18));
        row.gap(2);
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

        final java.util.function.IntFunction<String> disp = v ->
                dispDecimals > 0 ? String.format("%." + dispDecimals + "f", v * dispScale) : String.valueOf(v);

        DiscreteSliderComponent slider = Components.discreteSlider(Sizing.expand(), min, max)
                .setFromDiscreteValue(val[0]).decimalPlaces(0);
        slider.message(v -> Text.empty());

        var valueBox = Components.textBox(Sizing.fixed(dispDecimals > 0 ? 42 : 34), disp.apply(val[0]));

        final java.util.function.IntConsumer setValue = target -> {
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
        col.child(row);
        return col;
    }
'''

def main():
    with open(TARGET, "r", encoding="utf-8", newline="") as fh:
        t = fh.read()
    nl = "\r\n" if "\r\n" in t else "\n"
    body = t.replace("\r\n", "\n")
    si = body.index(START)
    # end = first END_MARKER at/after START
    ei = body.index(END_MARKER, si) + len(END_MARKER)
    new_body = body[:si] + NEW + body[ei:]
    new_body = new_body.replace("\n", nl)
    with open(TARGET, "w", encoding="utf-8", newline="") as fh:
        fh.write(new_body)
    print("sliderRowCore refactored; newline=", "CRLF" if nl == "\r\n" else "LF")

if __name__ == "__main__":
    main()
