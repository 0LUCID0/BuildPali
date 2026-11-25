package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.util.FocusHandler;
import net.minecraft.client.gui.DrawContext;

import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * Physical-pixel surface and button chrome rendering helpers backing {@link EditorStyle}.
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

    static Surface borderedSurface(Token fill, Token border) {
        return (context, c) -> withPhysicalPixels(context, s -> {
            int px = c.x() * s, py = c.y() * s, pw = c.width() * s, ph = c.height() * s;
            context.fill(px, py, px + pw, py + ph, EditorStyle.get(fill));
            int b = EditorStyle.get(border);
            context.fill(px, py, px + pw, py + 1, b);
            context.fill(px, py + ph - 1, px + pw, py + ph, b);
            context.fill(px, py, px + 1, py + ph, b);
            context.fill(px + pw - 1, py, px + pw, py + ph, b);
        });
    }

    static Surface accentStripeSurface(IntSupplier fillFn, IntSupplier borderFn, IntSupplier stripeFn) {
        return (context, c) -> withPhysicalPixels(context, s -> {
            int px = c.x() * s, py = c.y() * s, pw = c.width() * s, ph = c.height() * s;
            int stripeW = s <= 1 ? 2 : 3;
            context.fill(px, py, px + pw, py + ph, fillFn.getAsInt());
            int b = borderFn.getAsInt();
            context.fill(px, py, px + pw, py + 1, b);
            context.fill(px, py + ph - 1, px + pw, py + ph, b);
            context.fill(px + pw - 1, py, px + pw, py + ph, b);
            context.fill(px, py, px + stripeW, py + ph, stripeFn.getAsInt());
        });
    }

    static Surface panelHeaderSurface(BooleanSupplier isActive) {
        return (context, c) -> withPhysicalPixels(context, s -> {
            int px = c.x() * s, py = c.y() * s, pw = c.width() * s, ph = c.height() * s;
            context.fill(px, py, px + pw, py + ph, EditorStyle.get(Token.PANEL_HEADER_BG));
            if (isActive != null && isActive.getAsBoolean()) {
                context.fill(px, py, px + pw, py + 2, EditorStyle.get(Token.ACCENT));
            } else {
                context.fill(px, py + ph - 1, px + pw, py + ph, EditorStyle.get(Token.BORDER));
            }
        });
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

    static Surface softCardSurface() {
        return (context, component) -> {
            int bg = EditorStyle.tone(Token.WINDOW_BG, Token.PANEL_HEADER_BG, EditorStyle.isLightTheme() ? 0.55f : 0.45f);
            int border = EditorStyle.tone(Token.BORDER, Token.SEPARATOR, 0.35f);
            int hi = EditorStyle.blend(bg, EditorStyle.get(Token.TEXT), EditorStyle.isLightTheme() ? 0.16f : 0.06f);
            drawChamferedFrame(context, component.x(), component.y(), component.width(), component.height(), bg, border, hi);
        };
    }

    static Surface softBadgeSurface() {
        return (context, component) -> {
            int x = component.x(), y = component.y(), w = component.width(), h = component.height();
            int bg = EditorStyle.softBadgeBgArgb();
            int border = EditorStyle.tone(Token.ACCENT, Token.BORDER, 0.45f);
            int hi = EditorStyle.blend(bg, EditorStyle.get(Token.TEXT), EditorStyle.isLightTheme() ? 0.18f : 0.08f);
            drawChamferedFrame(context, x, y, w, h, bg, border, hi);
            withPhysicalPixels(context, s -> {
                int ph = h * s;
                if (ph >= 8) {
                    int px = x * s, py = y * s;
                    int inset = s <= 1 ? 2 : 3;
                    int stripeW = s <= 1 ? 2 : 3;
                    context.fill(px + inset, py + inset, px + inset + stripeW, py + ph - inset, EditorStyle.get(Token.ACCENT));
                }
            });
        };
    }

    static void drawModernButtonChrome(DrawContext context, ButtonComponent button, boolean armed) {
        int x = button.getX(), y = button.getY(), w = button.getWidth(), h = button.getHeight();
        int bg;
        if (!button.active()) {
            bg = EditorStyle.get(armed ? Token.CHIP_ARMED_DISABLED : Token.BUTTON_DISABLED);
        } else if (armed) {
            bg = button.isHovered() ? EditorStyle.get(Token.CHIP_ARMED_HOVERED) : EditorStyle.get(Token.CHIP_ARMED);
        } else {
            bg = button.isHovered() ? EditorStyle.get(Token.BUTTON_HOVERED) : EditorStyle.get(Token.BUTTON);
        }
        int border = armed ? EditorStyle.get(Token.ACCENT)
            : (button.isHovered() ? EditorStyle.get(Token.BORDER) : EditorStyle.get(Token.SEPARATOR));
        int hi = button.active() ? EditorStyle.blend(bg, EditorStyle.get(Token.TEXT), EditorStyle.isLightTheme() ? 0.22f : 0.08f) : 0;
        drawChamferedFrame(context, x, y, w, h, bg, border, hi);
        if (armed && w >= 8 && h >= 8) {
            withPhysicalPixels(context, s -> context.fill(
                x * s + 2, (y + h) * s - 2, (x + w) * s - 2, (y + h) * s - 1, EditorStyle.get(Token.ACCENT)));
        }
        Component c = (Component) (Object) button;
        FocusHandler handler = c.focusHandler();
        if (handler != null && handler.focused() == c) {
            drawFocusOutline(context, x, y, w, h);
        }
    }

    static Surface modalSectionSurface() {
        return (context, c) -> {
            int bg = EditorStyle.tone(Token.SECTION_BG, Token.PANEL_HEADER_BG, EditorStyle.isLightTheme() ? 0.45f : 0.35f);
            int border = EditorStyle.get(Token.SEPARATOR);
            withPhysicalPixels(context, s -> {
                int px = c.x() * s, py = c.y() * s, pw = c.width() * s, ph = c.height() * s;
                context.fill(px, py, px + pw, py + ph, bg);
                context.fill(px, py, px + pw, py + 1, border);
                context.fill(px, py + ph - 1, px + pw, py + ph, border);
                context.fill(px, py, px + 1, py + ph, border);
                context.fill(px + pw - 1, py, px + pw, py + ph, border);
            });
        };
    }

    static void drawSemanticButtonChrome(DrawContext context, ButtonComponent button,
                                         int idleBg, int hoverBg, int borderColor) {
        int x = button.getX(), y = button.getY(), w = button.getWidth(), h = button.getHeight();
        int bg = !button.active() ? EditorStyle.get(Token.BUTTON_DISABLED) : (button.isHovered() ? hoverBg : idleBg);
        Component c = (Component) (Object) button;
        FocusHandler handler = c.focusHandler();
        boolean focused = handler != null && handler.focused() == c;
        int border = focused ? EditorStyle.get(Token.ACCENT) : borderColor;
        int hi = button.active() ? EditorStyle.blend(bg, EditorStyle.get(Token.TEXT), EditorStyle.isLightTheme() ? 0.20f : 0.08f) : 0;
        drawChamferedFrame(context, x, y, w, h, bg, border, hi);
        if (focused) {
            drawFocusOutline(context, x, y, w, h);
        }
    }
}
