package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.color;

import dev.buildpali.gui.common.math.ColorMath;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;

/**
 * Controller for interactive HSV 2D Saturation/Value canvas, Hue slider bar, and Alpha slider bar.
 */
public final class ColorCanvasController {

    /** The picker's height: 130 fits the modal on a 240-high screen (150 ran 6px past it). */
    private static final int CANVAS_H = 130;


    private final ColorPickerState state;
    private final Runnable onColorChanged;

    private FlowLayout svCanvas;
    private FlowLayout hueBar;
    private FlowLayout alphaBar;

    public ColorCanvasController(ColorPickerState state, Runnable onColorChanged) {
        this.state = state;
        this.onColorChanged = onColorChanged;
    }

    public FlowLayout buildCanvasRow() {
        FlowLayout canvasRow = Containers.horizontalFlow(Sizing.fixed(250), Sizing.fill(100));
        canvasRow.gap(8);
        canvasRow.verticalAlignment(VerticalAlignment.CENTER);

        // 1. SV 2D Canvas (180 x CANVAS_H)
        svCanvas = Containers.verticalFlow(Sizing.fixed(180), Sizing.fixed(CANVAS_H));
        svCanvas.surface((context, component) -> {
            int cx = component.x();
            int cy = component.y();
            int cw = component.width();
            int ch = component.height();

            int stepsX = 18;
            int stepsY = 15;
            int blockW = cw / stepsX;
            int blockH = ch / stepsY;

            for (int sy = 0; sy < stepsY; sy++) {
                float vVal = 1.0f - ((float) sy / (stepsY - 1));
                int py = cy + sy * blockH;
                int py2 = (sy == stepsY - 1) ? cy + ch : py + blockH;

                for (int sx = 0; sx < stepsX; sx++) {
                    float sVal = (float) sx / (stepsX - 1);
                    int px = cx + sx * blockW;
                    int px2 = (sx == stepsX - 1) ? cx + cw : px + blockW;

                    int col = ColorMath.hsvToRgb(state.getHue(), sVal, vVal) | 0xFF000000;
                    context.fill(px, py, px2, py2, col);
                }
            }

            drawRectBorder(context, cx, cy, cw, ch, 0xFF4B5563);

            int selX = cx + Math.round(state.getSaturation() * (cw - 1));
            int selY = cy + Math.round((1.0f - state.getValue()) * (ch - 1));
            drawCrosshair(context, selX, selY);
        });

        svCanvas.mouseDown().subscribe((mx, my, btn) -> {
            handleSvPick(mx, my);
            return true;
        });
        svCanvas.mouseDrag().subscribe((mx, my, deltaX, deltaY, btn) -> {
            handleSvPick(mx, my);
            return true;
        });
        canvasRow.child(svCanvas);

        // 2. Hue Bar (20 x CANVAS_H)
        hueBar = Containers.verticalFlow(Sizing.fixed(20), Sizing.fixed(CANVAS_H));
        hueBar.surface((context, component) -> {
            int cx = component.x();
            int cy = component.y();
            int cw = component.width();
            int ch = component.height();

            int steps = 30;
            int blockH = ch / steps;
            for (int i = 0; i < steps; i++) {
                float hVal = ((float) i / (steps - 1)) * 360f;
                int py = cy + i * blockH;
                int py2 = (i == steps - 1) ? cy + ch : py + blockH;
                int col = ColorMath.hsvToRgb(hVal, 1.0f, 1.0f) | 0xFF000000;
                context.fill(cx, py, cx + cw, py2, col);
            }

            drawRectBorder(context, cx, cy, cw, ch, 0xFF4B5563);

            int indY = cy + Math.round((state.getHue() / 360f) * (ch - 1));
            context.fill(cx - 1, indY - 1, cx + cw + 1, indY + 2, 0xFFFFFFFF);
            context.fill(cx, indY, cx + cw, indY + 1, 0xFF000000);
        });

        hueBar.mouseDown().subscribe((mx, my, btn) -> {
            handleHuePick(my);
            return true;
        });
        hueBar.mouseDrag().subscribe((mx, my, deltaX, deltaY, btn) -> {
            handleHuePick(my);
            return true;
        });
        canvasRow.child(hueBar);

        // 3. Alpha Bar (16 x CANVAS_H)
        alphaBar = Containers.verticalFlow(Sizing.fixed(16), Sizing.fixed(CANVAS_H));
        alphaBar.surface((context, component) -> {
            int cx = component.x();
            int cy = component.y();
            int cw = component.width();
            int ch = component.height();

            int checker = 4;
            for (int py = 0; py < ch; py += checker) {
                for (int px = 0; px < cw; px += checker) {
                    boolean dark = ((px / checker) + (py / checker)) % 2 == 0;
                    context.fill(cx + px, cy + py, Math.min(cx + cw, cx + px + checker), Math.min(cy + ch, cy + py + checker),
                            dark ? 0xFF374151 : 0xFF1F2937);
                }
            }

            int baseRgb = ColorMath.hsvToRgb(state.getHue(), state.getSaturation(), state.getValue());
            int steps = 20;
            int blockH = ch / steps;
            for (int i = 0; i < steps; i++) {
                int aVal = 255 - Math.round(((float) i / (steps - 1)) * 255f);
                int py = cy + i * blockH;
                int py2 = (i == steps - 1) ? cy + ch : py + blockH;
                int col = (aVal << 24) | (baseRgb & 0x00FFFFFF);
                context.fill(cx, py, cx + cw, py2, col);
            }

            drawRectBorder(context, cx, cy, cw, ch, 0xFF4B5563);

            int indY = cy + Math.round((1.0f - (float) state.getAlpha() / 255f) * (ch - 1));
            context.fill(cx - 1, indY - 1, cx + cw + 1, indY + 2, 0xFFFFFFFF);
            context.fill(cx, indY, cx + cw, indY + 1, 0xFF000000);
        });

        alphaBar.mouseDown().subscribe((mx, my, btn) -> {
            handleAlphaPick(my);
            return true;
        });
        alphaBar.mouseDrag().subscribe((mx, my, deltaX, deltaY, btn) -> {
            handleAlphaPick(my);
            return true;
        });
        canvasRow.child(alphaBar);

        return canvasRow;
    }

    private void handleSvPick(double mx, double my) {
        if (svCanvas == null) return;
        double cw = svCanvas.width();
        double ch = svCanvas.height();
        if (cw <= 0 || ch <= 0) return;

        state.setSaturation((float) Math.max(0.0, Math.min(1.0, mx / cw)));
        state.setValue((float) Math.max(0.0, Math.min(1.0, 1.0 - (my / ch))));
        onColorChanged.run();
    }

    private void handleHuePick(double my) {
        if (hueBar == null) return;
        double ch = hueBar.height();
        if (ch <= 0) return;

        state.setHue((float) Math.max(0.0, Math.min(360.0, (my / ch) * 360.0)));
        onColorChanged.run();
    }

    private void handleAlphaPick(double my) {
        if (alphaBar == null) return;
        double ch = alphaBar.height();
        if (ch <= 0) return;

        state.setAlpha(Math.max(0, Math.min(255, (int) Math.round((1.0 - (my / ch)) * 255.0))));
        onColorChanged.run();
    }

    private static void drawRectBorder(OwoUIDrawContext context, int x, int y, int w, int h, int color) {
        context.fill(x, y, x + w, y + 1, color);
        context.fill(x, y + h - 1, x + w, y + h, color);
        context.fill(x, y + 1, x + 1, y + h, color);
        context.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static void drawCrosshair(OwoUIDrawContext context, int x, int y) {
        context.fill(x - 4, y, x + 5, y + 1, 0xFF000000);
        context.fill(x, y - 4, x + 1, y + 5, 0xFF000000);
        context.fill(x - 3, y, x + 4, y + 1, 0xFFFFFFFF);
        context.fill(x, y - 3, x + 1, y + 4, 0xFFFFFFFF);
    }
}
