package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.util.math.MathHelper;

import java.util.function.IntConsumer;

/**
 * A saturation/value square with a hue strip on its right. Clicking or dragging in either picks; every change goes to
 * the listener as an opaque ARGB colour.
 */
public final class HsvPickerComponent extends BaseComponent {

    private static final int STRIP = 12, GAP = 6;

    private float hue, sat, val;
    private final IntConsumer onChange;
    /** Which part the press started in (0 none, 1 square, 2 strip), so a drag keeps editing it. */
    private int dragging;

    public HsvPickerComponent(int width, int height, int argb, IntConsumer onChange) {
        this.onChange = onChange;
        this.sizing(Sizing.fixed(width), Sizing.fixed(height));
        setColor(argb);
    }

    /** Shows {@code argb} without telling the listener (for the hex field and the eyedropper). */
    public void setColor(int argb) {
        float[] hsv = rgbToHsv(argb);
        // a grey has no hue: keep the strip where it was
        if (hsv[1] > 0f) hue = hsv[0];
        sat = hsv[1];
        val = hsv[2];
    }

    public int color() {
        return 0xFF000000 | (MathHelper.hsvToRgb(hue, sat, val) & 0xFFFFFF);
    }

    private int squareW() {
        return Math.max(1, width - STRIP - GAP);
    }

    @Override
    public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
        int sw = squareW(), h = height;
        // saturation across, one column at a time (white to the pure hue), then black rising toward the bottom
        for (int i = 0; i < sw; i++) {
            int c = 0xFF000000 | (MathHelper.hsvToRgb(hue, i / (float) Math.max(1, sw - 1), 1f) & 0xFFFFFF);
            ctx.fill(x + i, y, x + i + 1, y + h, c);
        }
        ctx.fillGradient(x, y, x + sw, y + h, 0x00000000, 0xFF000000);
        ctx.drawRectOutline(x, y, sw, h, 0xFF555555);

        int sx = x + sw + GAP;
        for (int j = 0; j < h; j++) {
            int c = 0xFF000000 | (MathHelper.hsvToRgb(j / (float) Math.max(1, h - 1), 1f, 1f) & 0xFFFFFF);
            ctx.fill(sx, y + j, sx + STRIP, y + j + 1, c);
        }
        ctx.drawRectOutline(sx, y, STRIP, h, 0xFF555555);

        // markers: a ring at the colour, a bar at the hue (black outside, white inside, readable on any colour)
        int mx = x + Math.round(sat * (sw - 1)), my = y + Math.round((1f - val) * (h - 1));
        ctx.drawRectOutline(mx - 3, my - 3, 7, 7, 0xFF000000);
        ctx.drawRectOutline(mx - 2, my - 2, 5, 5, 0xFFFFFFFF);
        int hy = y + Math.round(hue * (h - 1));
        ctx.drawRectOutline(sx - 1, hy - 2, STRIP + 2, 5, 0xFF000000);
        ctx.drawRectOutline(sx, hy - 1, STRIP, 3, 0xFFFFFFFF);
    }

    @Override
    public boolean onMouseDown(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        dragging = mouseX < squareW() ? 1 : mouseX >= squareW() + GAP ? 2 : 0;
        pick(mouseX, mouseY);
        return dragging != 0;
    }

    @Override
    public boolean onMouseDrag(double mouseX, double mouseY, double deltaX, double deltaY, int button) {
        if (dragging == 0) return false;
        pick(mouseX, mouseY);
        return true;
    }

    @Override
    public boolean onMouseUp(double mouseX, double mouseY, int button) {
        dragging = 0;
        return super.onMouseUp(mouseX, mouseY, button);
    }

    private void pick(double mouseX, double mouseY) {
        float fy = MathHelper.clamp((float) (mouseY / Math.max(1, height - 1)), 0f, 1f);
        if (dragging == 1) {
            sat = MathHelper.clamp((float) (mouseX / Math.max(1, squareW() - 1)), 0f, 1f);
            val = 1f - fy;
        } else if (dragging == 2) {
            hue = Math.min(fy, 0.9999f);
        } else {
            return;
        }
        onChange.accept(color());
    }

    static float[] rgbToHsv(int argb) {
        float r = ((argb >> 16) & 0xFF) / 255f, g = ((argb >> 8) & 0xFF) / 255f, b = (argb & 0xFF) / 255f;
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min;
        float h;
        if (d == 0f) h = 0f;
        else if (max == r) h = ((g - b) / d) % 6f;
        else if (max == g) h = (b - r) / d + 2f;
        else h = (r - g) / d + 4f;
        h /= 6f;
        if (h < 0f) h += 1f;
        return new float[]{h, max == 0f ? 0f : d / max, max};
    }
}
