package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import net.minecraft.client.gui.DrawContext;

import java.util.function.IntConsumer;

/**
 * Physical-pixel primitive chrome rendering helpers backing {@link EditorStyle}.
 */
final class EditorStyleChrome {

    private EditorStyleChrome() {}

    static void withPhysicalPixels(DrawContext ctx, IntConsumer physicalDraw) {
        double exact = EditorStyle.guiScaleExact();
        if (exact <= 1.0 || Math.abs(exact - Math.rint(exact)) > 1e-4) {
            physicalDraw.accept(1);
            return;
        }
        int s = (int) Math.rint(exact);
        var m = ctx.getMatrices();
        m.push();
        m.scale(1f / s, 1f / s, 1f);
        try {
            physicalDraw.accept(s);
        } finally {
            m.pop();
        }
    }

    static void drawFocusOutline(DrawContext context, int x, int y, int width, int height) {
        withPhysicalPixels(context, s -> {
            int px = x * s, py = y * s, pw = width * s, ph = height * s, accent = EditorStyle.get(Token.ACCENT);
            context.fill(px - 1, py - 1, px + pw + 1, py, accent);
            context.fill(px - 1, py + ph, px + pw + 1, py + ph + 1, accent);
            context.fill(px - 1, py, px, py + ph, accent);
            context.fill(px + pw, py, px + pw + 1, py + ph, accent);
        });
    }

    static void drawChamferedFrame(DrawContext ctx, int x, int y, int w, int h,
                                   int bg, int border, int topHighlight) {
        if (w <= 0 || h <= 0) return;
        withPhysicalPixels(ctx, s -> {
            int px = x * s, py = y * s, pw = w * s, ph = h * s;
            if (pw < 6 || ph < 6) {
                ctx.fill(px, py, px + pw, py + ph, bg);
                if (pw >= 3 && ph >= 3) ctx.drawBorder(px, py, pw, ph, border);
                return;
            }
            ctx.fill(px + 1, py + 1, px + pw - 1, py + ph - 1, bg);
            ctx.fill(px + 1, py, px + pw - 1, py + 1, border);
            ctx.fill(px + 1, py + ph - 1, px + pw - 1, py + ph, border);
            ctx.fill(px, py + 1, px + 1, py + ph - 1, border);
            ctx.fill(px + pw - 1, py + 1, px + pw, py + ph - 1, border);
            if (topHighlight != 0 && ph >= 8) {
                ctx.fill(px + 1, py + 1, px + pw - 1, py + 2, topHighlight);
            }
        });
    }
}
