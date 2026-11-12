package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Sky;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;

/**
 * 빌드빨리 (BuildPali) 시간 다이얼({@link TimeDial}) 및 {@link WorldSlice} 하늘 팔레트·2D 프리미티브 렌더러.
 *
 * <p>하늘/태양/달/날씨 물리 시뮬레이션 색상은 {@link EditorFixedColors.Sky}(고정 도메인 색상)에서,
 * 다이얼 주변 버튼·입력 플레이트 표면 색상은 {@link EditorStyle}(변경 가능 테마 색상)에서 조회합니다.</p>
 */
final class TimeDialRenderer {

    static final int STEPS = 96;
    private static final int NIGHT = Sky.RING_NIGHT_RGB, SKY_DAY = Sky.RING_DAY_RGB, DUSK = Sky.RING_DUSK_RGB;
    static final int[] SKY = new int[STEPS];

    static {
        for (int i = 0; i < STEPS; i++) {
            double h = Math.cos(i * 2 * Math.PI / STEPS);   // 1 at the top (noon), -1 at the bottom (midnight)
            double day = smoothstep(-0.2, 0.3, h);
            int base = lerp(NIGHT, SKY_DAY, day);
            double glow = Math.max(0, 1 - Math.abs(h + 0.02) / 0.28) * 0.85;
            SKY[i] = 0xFF000000 | lerp(base, DUSK, glow);
        }
    }

    private TimeDialRenderer() {}

    static void drawSkyRing(OwoUIDrawContext ctx, int cx, int cy, int r, int ri, int[] sky) {
        int r2 = r * r, ri2 = ri * ri;
        for (int dy = -r; dy <= r; dy++) {
            int runStart = 0, runColor = 0;
            boolean inRun = false;
            for (int dx = -r; dx <= r + 1; dx++) {
                int d2 = dx * dx + dy * dy;
                boolean in = dx <= r && d2 <= r2 && d2 >= ri2;
                int color = 0;
                if (in) {
                    double a = Math.atan2(dx + 0.5, -(dy + 0.5));
                    if (a < 0) a += 2 * Math.PI;
                    color = sky[(int) (a / (2 * Math.PI) * STEPS) % STEPS];
                }
                if (inRun && (!in || color != runColor)) {
                    ctx.fill(cx + runStart, cy + dy, cx + dx, cy + dy + 1, runColor);
                    inRun = false;
                }
                if (in && !inRun) {
                    runStart = dx;
                    runColor = color;
                    inRun = true;
                }
            }
        }
        disc(ctx, cx, cy, ri - 1, Sky.RING_INNER_DISC);
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            int px = cx + (int) Math.round((ri + 1.5) * Math.sin(a));
            int py = cy - (int) Math.round((ri + 1.5) * Math.cos(a));
            ctx.fill(px, py, px + 1, py + 1, Sky.RING_TICK_MARK);
        }
    }

    static int drawMarks(OwoUIDrawContext ctx, int cx, int cy, int mid, int[] marks, boolean dragging,
                         int phase, int[] sky, int mouseX, int mouseY) {
        int hovered = -1;
        for (int i = 0; i < marks.length; i++) {
            double a = TimeDial.angleOf(marks[i]);
            int mx = cx + (int) Math.round(mid * Math.sin(a));
            int my = cy - (int) Math.round(mid * Math.cos(a));
            boolean over = !dragging && (mouseX - mx) * (mouseX - mx) + (mouseY - my) * (mouseY - my) <= 49;
            if (over) {
                hovered = i;
                disc(ctx, mx, my, 6, Sky.MARK_HOVER_GLOW);
            }
            switch (i) {
                case 1 -> GameArt.sunOrMoon(ctx, true, 0, mx, my, 10);        // noon
                case 3 -> GameArt.sunOrMoon(ctx, false, phase, mx, my, 10);   // midnight
                default -> {  // sunrise / sunset: the sun half under the horizon
                    GameArt.sunOrMoon(ctx, true, 0, mx, my, 9);
                    ctx.fill(mx - 6, my + 1, mx + 7, my + 6, sky[i == 0 ? STEPS * 3 / 4 : STEPS / 4]);
                    ctx.fill(mx - 6, my + 1, mx + 7, my + 2, Sky.HORIZON_LINE);
                }
            }
        }
        return hovered;
    }

    static void drawHandle(OwoUIDrawContext ctx, int cx, int cy, int mid, double a, boolean dragging, int[] sky) {
        int hx = cx + (int) Math.round(mid * Math.sin(a));
        int hy = cy - (int) Math.round(mid * Math.cos(a));
        int hr = dragging ? 6 : 5;
        disc(ctx, hx, hy, hr, Sky.HANDLE_OUTER);
        disc(ctx, hx, hy, hr - 1, Sky.HANDLE_RING);
        disc(ctx, hx, hy, hr - 3, sky[(int) Math.floorMod(Math.round(a / (2 * Math.PI) * STEPS), (long) STEPS)]);
    }

    static void weatherIcon(OwoUIDrawContext ctx, int i, int wx, int wy, boolean now, boolean over) {
        int h = TimeDial.ICON / 2;
        int bg = now ? EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED)
            : over ? EditorStyle.get(EditorStyle.Token.BUTTON) : EditorStyle.get(EditorStyle.Token.PILL_BG);
        ctx.fill(wx - h - 1, wy - h - 1, wx + h + 2, wy + h + 2, bg);
        if (now) ctx.fill(wx - h - 1, wy + h + 1, wx + h + 2, wy + h + 2, Sky.WEATHER_SUN_GOLD);
        int dim = now || over ? 0 : Sky.WEATHER_DIM_OVERLAY;
        switch (i) {
            case 0 -> {
                disc(ctx, wx, wy, 2, Sky.WEATHER_SUN_GOLD);
                ctx.fill(wx, wy - 5, wx + 1, wy - 3, Sky.WEATHER_SUN_GOLD);
                ctx.fill(wx, wy + 4, wx + 1, wy + 6, Sky.WEATHER_SUN_GOLD);
                ctx.fill(wx - 5, wy, wx - 3, wy + 1, Sky.WEATHER_SUN_GOLD);
                ctx.fill(wx + 4, wy, wx + 6, wy + 1, Sky.WEATHER_SUN_GOLD);
            }
            case 1 -> {
                cloud(ctx, wx, wy - 2, Sky.WEATHER_CLOUD_LIGHT);
                for (int d = -3; d <= 3; d += 3) {
                    ctx.fill(wx + d, wy + 2 + Math.abs(d) / 3, wx + d + 1, wy + 4 + Math.abs(d) / 3, Sky.WEATHER_RAIN_BLUE);
                }
            }
            default -> {
                cloud(ctx, wx, wy - 2, Sky.WEATHER_CLOUD_DARK);
                ctx.fill(wx, wy + 1, wx + 2, wy + 2, Sky.WEATHER_SUN_GOLD);
                ctx.fill(wx - 1, wy + 2, wx + 1, wy + 3, Sky.WEATHER_SUN_GOLD);
                ctx.fill(wx, wy + 3, wx + 2, wy + 4, Sky.WEATHER_SUN_GOLD);
                ctx.fill(wx - 1, wy + 4, wx + 1, wy + 5, Sky.WEATHER_SUN_GOLD);
            }
        }
        if (dim != 0) ctx.fill(wx - h - 1, wy - h - 1, wx + h + 2, wy + h + 2, dim);
    }

    static void flowIcon(OwoUIDrawContext ctx, int i, int wx, int wy, boolean on, boolean over) {
        int h = TimeDial.ICON / 2;
        int bg = on ? EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED)
            : over ? EditorStyle.get(EditorStyle.Token.BUTTON) : EditorStyle.get(EditorStyle.Token.PILL_BG);
        ctx.fill(wx - h - 1, wy - h - 1, wx + h + 2, wy + h + 2, bg);
        if (on) ctx.fill(wx - h - 1, wy + h + 1, wx + h + 2, wy + h + 2, Sky.WEATHER_SUN_GOLD);
        if (i == 0) {
            int c = Sky.WEATHER_CLOCK_RING;
            ctx.fill(wx - 2, wy - 4, wx + 3, wy - 3, c);
            ctx.fill(wx - 2, wy + 4, wx + 3, wy + 5, c);
            ctx.fill(wx - 4, wy - 2, wx - 3, wy + 3, c);
            ctx.fill(wx + 4, wy - 2, wx + 5, wy + 3, c);
            ctx.fill(wx - 3, wy - 3, wx - 2, wy - 2, c);
            ctx.fill(wx + 3, wy - 3, wx + 4, wy - 2, c);
            ctx.fill(wx - 3, wy + 3, wx - 2, wy + 4, c);
            ctx.fill(wx + 3, wy + 3, wx + 4, wy + 4, c);
            ctx.fill(wx, wy - 2, wx + 1, wy + 1, Sky.WEATHER_SUN_GOLD);
            ctx.fill(wx, wy, wx + 3, wy + 1, Sky.WEATHER_SUN_GOLD);
        } else {
            cloud(ctx, wx, wy - 2, Sky.WEATHER_CLOUD_LIGHT);
            ctx.fill(wx - 3, wy + 3, wx + 3, wy + 4, Sky.WEATHER_RAIN_BLUE);
            ctx.fill(wx + 2, wy + 2, wx + 3, wy + 5, Sky.WEATHER_RAIN_BLUE);
            ctx.fill(wx - 4, wy + 2, wx - 3, wy + 3, Sky.WEATHER_RAIN_BLUE);
        }
        if (!on && !over) ctx.fill(wx - h - 1, wy - h - 1, wx + h + 2, wy + h + 2, Sky.WEATHER_DIM_OVERLAY);
    }

    static void cloud(OwoUIDrawContext ctx, int cx, int cy, int color) {
        disc(ctx, cx - 2, cy + 1, 2, color);
        disc(ctx, cx + 1, cy, 3, color);
        ctx.fill(cx - 4, cy + 1, cx + 5, cy + 3, color);
    }

    static void arrow(OwoUIDrawContext ctx, int ax, int ay, int arrowW, int arrowH, boolean up, int mouseX, int mouseY) {
        boolean over = Math.abs(mouseX - ax) <= arrowW / 2 && Math.abs(mouseY - ay) <= arrowH / 2 + 1;
        if (over) ctx.fill(ax - arrowW / 2, ay - arrowH / 2 - 1, ax + arrowW / 2 + 1, ay + arrowH / 2 + 2,
            EditorStyle.get(EditorStyle.Token.BUTTON));
        int color = over ? Sky.WEATHER_SUN_GOLD : EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
        for (int row = 0; row < 4; row++) {
            int half = up ? row : 3 - row;
            int yy = ay - 2 + row;
            ctx.fill(ax - half, yy, ax + half + 1, yy + 1, color);
        }
    }

    static Component plate(OwoUIDrawContext ctx, TextBoxComponent box, int left, int mouseX, int mouseY) {
        if (box == null) return null;
        Component c = (Component) (Object) box;
        boolean typing = box.isFocused();
        boolean lit = typing || c.isInBoundingBox(mouseX, mouseY);
        int x0 = c.x() - left, x1 = c.x() + c.width() + 1, y0 = c.y() - 1, y1 = c.y() + c.height() + 1;
        ctx.fill(x0, y0, x1, y1, lit ? EditorStyle.get(EditorStyle.Token.BUTTON) : EditorStyle.get(EditorStyle.Token.PILL_BG));
        ctx.fill(x0, y1 - 1, x1, y1, typing ? Sky.WEATHER_SUN_GOLD
            : lit ? EditorStyle.get(EditorStyle.Token.BORDER) : EditorStyle.get(EditorStyle.Token.SEPARATOR));
        return c;
    }

    static int skyAt(int i, float rain, float thunder, float flash) {
        int c = SKY[Math.floorMod(i, STEPS)];
        double r = ((c >> 16) & 0xFF) / 255.0, g = ((c >> 8) & 0xFF) / 255.0, b = (c & 0xFF) / 255.0;
        if (rain > 0) {
            double grey = (r * 0.3 + g * 0.59 + b * 0.11) * 0.6, keep = 1 - rain * 0.75;
            r = r * keep + grey * (1 - keep);
            g = g * keep + grey * (1 - keep);
            b = b * keep + grey * (1 - keep);
        }
        if (thunder > 0) {
            double grey = (r * 0.3 + g * 0.59 + b * 0.11) * 0.2, keep = 1 - thunder * 0.75;
            r = r * keep + grey * (1 - keep);
            g = g * keep + grey * (1 - keep);
            b = b * keep + grey * (1 - keep);
        }
        if (flash > 0) {
            double f = Math.min(1, flash) * 0.45;
            r = r * (1 - f) + 0.8 * f;
            g = g * (1 - f) + 0.8 * f;
            b = b * (1 - f) + f;
        }
        return 0xFF000000 | ((int) Math.round(r * 255) << 16) | ((int) Math.round(g * 255) << 8) | (int) Math.round(b * 255);
    }

    static TextRenderer font() {
        return MinecraftClient.getInstance().textRenderer;
    }

    static void smallText(OwoUIDrawContext ctx, String text, int tx, int ty, float scale, int color) {
        ctx.getMatrices().push();
        ctx.getMatrices().translate(tx, ty, 0);
        ctx.getMatrices().scale(scale, scale, 1);
        ctx.drawText(font(), text, 0, 0, color, false);
        ctx.getMatrices().pop();
    }

    static void disc(OwoUIDrawContext ctx, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int hw = (int) Math.floor(Math.sqrt(r * r - dy * dy + 0.5));
            ctx.fill(cx - hw, cy + dy, cx + hw + 1, cy + dy + 1, color);
        }
    }

    private static double smoothstep(double lo, double hi, double v) {
        double t = Math.max(0, Math.min(1, (v - lo) / (hi - lo)));
        return t * t * (3 - 2 * t);
    }

    private static int lerp(int a, int b, double t) {
        int r = (int) Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = (int) Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = (int) Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return (r << 16) | (g << 8) | bl;
    }
}
