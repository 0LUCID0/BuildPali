package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.color;

import dev.buildpali.gui.common.math.ColorMath;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * View component for color previews, Hex code input synchronization, and 16 Minecraft preset color swatches.
 */
public final class ColorPalettePresetsView {

    public static final int[] PRESET_COLORS = {
            0xFFFFFFFF, 0xFF9D9D97, 0xFF474F52, 0xFF1D1D21,
            0xFFB02E26, 0xFFF9801D, 0xFFFED83D, 0xFF80C71F,
            0xFF5E7C16, 0xFF169C9C, 0xFF3AB3DA, 0xFF3C44AA,
            0xFF8932B8, 0xFFC74EBD, 0xFFF38BAA, 0xFF835432
    };

    private final ColorPickerState state;
    private final int originalColor;
    private final Runnable onColorChanged;
    private final Runnable onPlayClickSound;

    private FlowLayout newColorPreview;
    private TextBoxComponent hexInput;
    private boolean updatingHex = false;

    public ColorPalettePresetsView(
            ColorPickerState state,
            int originalColor,
            Runnable onColorChanged,
            Runnable onPlayClickSound
    ) {
        this.state = state;
        this.originalColor = originalColor;
        this.onColorChanged = onColorChanged;
        this.onPlayClickSound = onPlayClickSound;
    }

    public FlowLayout buildPresetsColumn() {
        FlowLayout rightCol = Containers.verticalFlow(Sizing.expand(), Sizing.fill(100));
        rightCol.gap(6);

        // 1. Preview Card (Before vs After)
        FlowLayout previewRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(32));
        previewRow.gap(4);

        FlowLayout origPreview = Containers.verticalFlow(Sizing.expand(50), Sizing.fill(100));
        origPreview.surface(Surface.flat(originalColor));
        tooltip(origPreview, Text.translatable("gui.color_picker.original"));
        previewRow.child(origPreview);

        newColorPreview = Containers.verticalFlow(Sizing.expand(50), Sizing.fill(100));
        newColorPreview.surface(Surface.flat(state.getCurrentArgb()));
        tooltip(newColorPreview, Text.translatable("gui.color_picker.new"));
        previewRow.child(newColorPreview);

        rightCol.child(previewRow);

        // 2. Hex Input Box
        FlowLayout hexRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(22));
        hexRow.verticalAlignment(VerticalAlignment.CENTER);
        hexRow.gap(4);

        var hexLbl = Components.label(Text.literal("HEX:"));
        hexLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        hexRow.child(w(hexLbl));

        hexInput = Components.textBox(Sizing.expand(), ColorMath.formatHex(state.getCurrentArgb()));
        hexInput.onChanged().subscribe(text -> {
            if (updatingHex) return;
            parseAndApplyHex(text);
        });
        hexRow.child(w(hexInput));
        rightCol.child(hexRow);

        // 3. Preset Palette Section (16 Minecraft Colors)
        var presetsLbl = Components.label(Text.literal(Text.translatable("gui.color_picker.presets").getString() + ":"));
        presetsLbl.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)));
        rightCol.child(w(presetsLbl));

        FlowLayout presetGrid = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        presetGrid.gap(3);

        FlowLayout row1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
        row1.gap(3);
        FlowLayout row2 = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(16));
        row2.gap(3);

        for (int i = 0; i < PRESET_COLORS.length; i++) {
            final int color = PRESET_COLORS[i];
            FlowLayout swatch = Containers.verticalFlow(Sizing.expand(12), Sizing.fill(100));
            swatch.surface(Surface.flat(color));
            swatch.mouseDown().subscribe((x, y, btn) -> {
                if (onPlayClickSound != null) onPlayClickSound.run();
                state.setFromRgb(color);
                updateUi();
                onColorChanged.run();
                return true;
            });
            tooltip(swatch, Text.literal(String.format("#%06X", color & 0x00FFFFFF)));

            if (i < 8) row1.child(swatch);
            else row2.child(swatch);
        }

        presetGrid.child(row1);
        presetGrid.child(row2);
        rightCol.child(presetGrid);

        return rightCol;
    }

    public void updateUi() {
        if (newColorPreview != null) {
            newColorPreview.surface(Surface.flat(state.getCurrentArgb()));
        }
        if (hexInput != null) {
            updatingHex = true;
            hexInput.setText(ColorMath.formatHex(state.getCurrentArgb()));
            updatingHex = false;
        }
    }

    private void parseAndApplyHex(String hex) {
        if (hex == null) return;
        int parsed = ColorMath.parseHex(hex, -1);
        if (parsed != -1) {
            state.setFromRgb(parsed);
            if (newColorPreview != null) {
                newColorPreview.surface(Surface.flat(state.getCurrentArgb()));
            }
            onColorChanged.run();
        }
    }
}
