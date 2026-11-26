package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.text.Text;

import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * One colour setting as one row: swatch, name and hex field, left to right from the page's edge.
 *
 * <p>Every colour row of the settings looks the same (the theme accent, the style editor's tokens, the viewport
 * colours). The swatch opens {@link ColorEditorDialog} (square, hue strip, hex, screen eyedropper).</p>
 */
public final class CustomColorPicker {

    /** The name column: wide enough for the longest colour name, so the hex fields line up down the page. */
    private static final int LABEL_WIDTH = 120;

    private int currentColorArgb;
    private final Consumer<Integer> onColorChanged;

    private final FlowLayout rootLayout;
    private final TextBoxComponent hexInput;
    /** Set while the hex field is written from code, so its listener does not report the colour back. */
    private boolean writingHex;

    public CustomColorPicker(String label, int defaultArgb, Consumer<Integer> onColorChanged) {
        this.currentColorArgb = defaultArgb;
        this.onColorChanged = onColorChanged;

        rootLayout = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        rootLayout.verticalAlignment(VerticalAlignment.CENTER);
        rootLayout.gap(4);

        // the swatch is the button that opens the colour editor
        ButtonComponent swatchBtn = Components.button(Text.empty(), b ->
                ColorEditorDialog.open(label, currentColorArgb, argb -> setColorInternal(argb, true)));
        size(swatchBtn, Sizing.fixed(16), Sizing.fixed(16));
        swatchBtn.renderer((ctx, btn, delta) -> {
            ctx.fill(btn.getX(), btn.getY(), btn.getX() + btn.getWidth(), btn.getY() + btn.getHeight(), currentColorArgb);
            int edge = btn.isHovered() ? EditorStyle.get(Token.ACCENT) : EditorStyle.get(Token.BORDER);
            ctx.drawBorder(btn.getX(), btn.getY(), btn.getWidth(), btn.getHeight(), edge);
        });
        tooltip(swatchBtn, Text.translatable("gui.color.editor.open"));
        rootLayout.child(w(swatchBtn));

        var nameLbl = Components.label(Text.literal(label));
        nameLbl.color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
        nameLbl.horizontalSizing(Sizing.fixed(LABEL_WIDTH));
        rootLayout.child(nameLbl);

        hexInput = Components.textBox(Sizing.fixed(65), ColorEditorDialog.formatHex(currentColorArgb));
        hexInput.setMaxLength(7);
        hexInput.onChanged().subscribe(val -> {
            if (writingHex) return;
            Integer argb = ColorEditorDialog.parseHex(val);
            if (argb != null) setColorInternal(argb, false);
        });
        rootLayout.child(w(hexInput));
    }

    private void setColorInternal(int argb, boolean updateInputText) {
        this.currentColorArgb = argb;
        if (updateInputText) {
            writingHex = true;
            hexInput.setText(ColorEditorDialog.formatHex(argb));
            writingHex = false;
        }
        if (onColorChanged != null) {
            onColorChanged.accept(argb);
        }
    }

    public FlowLayout getLayout() {
        return rootLayout;
    }
}
