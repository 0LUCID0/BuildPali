package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.LongConsumer;

/**
 * Pure {@link DrawContext} port of BuildPali's circular sky dial ({@code TimeDial}):
 * noon at top, midnight at bottom, sunrise left, sunset right, plus live weather/flow corner switches
 * and centered digital time readout with up/down step arrows.
 */
public final class TimeDialCanvas {

    public static final int WIDTH = 132;
    public static final int SIZE = 116;
    private static final int GAME_H = 18;
    public static final int HEIGHT = SIZE + GAME_H;
    public static final long MAX_TIME = 999_999_999L;

    private static final int RING = 10;
    private static final int STEPS = TimeDialRenderer.STEPS;
    private static final int SNAP = 100;
    private static final int SNAP_TO_MARK = 300;
    private static final int DAY = 24000;

    private static final int HM_DX = 10, HM_Y = -15, UP_Y = -26, DOWN_Y = -4, TICKS_Y = 9, DAY_LINE_Y = 19;
    private static final int ARROW_W = 12, ARROW_H = 7;

    private static final int[] MARKS = {0, 6000, 12000, 18000};
    private static final String[] MARK_KEYS = {
        "gui.panel.world.sunrise", "gui.panel.world.noon",
        "gui.panel.world.sunset", "gui.panel.world.midnight"
    };

    public static final String[] WEATHER = {"clear", "rain", "thunder"};
    public static final String[] WEATHER_KEYS = {
        "gui.panel.world.clear", "gui.panel.world.rain", "gui.panel.world.thunder"
    };
    public static final int ICON = 11;

    public static final String[] FLOW = {"doDaylightCycle", "doWeatherCycle"};
    public static final String[] FLOW_KEYS = {
        "gui.panel.world.rule.sun", "gui.panel.world.rule.weather"
    };

    private int[] sky = TimeDialRenderer.SKY;
    private int skyKey = 0;

    private final LongConsumer onSet;
    private final Consumer<String> onWeather;
    private final Function<String, Boolean> ruleOn;
    private final BiConsumer<String, Boolean> setRule;
    private int pendingWeather = -1;
    private long pendingWeatherSince;
    private double dragRaw = -1;
    private double dragLastTod;
    private long pending = -1;
    private long pendingSince;

    public TimeDialCanvas(
        LongConsumer onSet,
        Consumer<String> onWeather,
        Function<String, Boolean> ruleOn,
        BiConsumer<String, Boolean> setRule
    ) {
        this.onSet = onSet;
        this.onWeather = onWeather;
        this.ruleOn = ruleOn;
        this.setRule = setRule;
    }

    public boolean isDragging() {
        return dragRaw >= 0;
    }

    public void stepMinutes(int minutes) {
        long now = shownTime();
        long minute = Math.floorDiv(now * 60, 1000) + minutes;
        set(Math.max(0, (long) Math.ceil(minute * 1000 / 60.0)));
    }

    public void setClock(int h, int m) {
        int ch = Math.max(0, Math.min(23, h));
        int cm = Math.max(0, Math.min(59, m));
        set(dayStart(shownTime()) + Math.floorMod((ch - 6) * 1000 + (int) Math.ceil(cm * 1000 / 60.0), DAY));
    }

    public void setTicks(long ticks) {
        set(ticks);
    }

    private void set(long time) {
        long t = Math.max(0, Math.min(MAX_TIME, time));
        pending = t;
        pendingSince = System.currentTimeMillis();
        if (onSet != null) {
            onSet.accept(t);
        }
    }

    public long shownTime() {
        if (dragRaw >= 0) return snap(Math.round(dragRaw));
        long world = worldTime();
        if (pending >= 0) {
            if (world < 0 || Math.abs(world - pending) > 200 && System.currentTimeMillis() - pendingSince < 2000) {
                return pending;
            }
            pending = -1;
        }
        return Math.max(0, world);
    }

    private static long worldTime() {
        var mc = MinecraftClient.getInstance();
        var world = mc != null ? mc.world : null;
        return world == null ? 6000 : Math.max(0, world.getTimeOfDay());
    }

    private static long dayStart(long time) {
        return time - Math.floorMod(time, DAY);
    }

    public static int hourOf(long time) {
        return (Math.floorMod(time, DAY) / 1000 + 6) % 24;
    }

    public static int minuteOf(long time) {
        return (Math.floorMod(time, DAY) % 1000) * 60 / 1000;
    }

    static double angleOf(long time) {
        return (Math.floorMod(time, DAY) - 6000) / (double) DAY * 2 * Math.PI;
    }

    private static double todAt(double dx, double dy) {
        double a = Math.atan2(dx, -dy);
        if (a < 0) a += 2 * Math.PI;
        return (a / (2 * Math.PI) * DAY + 6000) % DAY;
    }

    private static long snap(long time) {
        long start = dayStart(time);
        long tod = time - start;
        for (int mark = 0; mark <= DAY; mark += 6000) {
            if (Math.abs(tod - mark) <= SNAP_TO_MARK) return start + mark;
        }
        return Math.max(0, start + Math.round(tod / (double) SNAP) * SNAP);
    }

    public int[] weatherPoint(int i) {
        int right = Math.min(WIDTH - 1, WIDTH / 2 + SIZE / 2 + 6);
        int step = ICON + 3;
        int corner = right - ICON / 2;
        return switch (i) {
            case 0 -> new int[]{corner - step, ICON / 2 + 1};
            case 1 -> new int[]{corner, ICON / 2 + 1};
            default -> new int[]{corner, ICON / 2 + 1 + step};
        };
    }

    public int[] flowPoint(int i) {
        int left = Math.max(1, WIDTH / 2 - SIZE / 2 - 6);
        return new int[]{left + ICON / 2 + i * (ICON + 3), SIZE + 5};
    }

    private int flowAt(double mx, double my) {
        for (int i = 0; i < FLOW.length; i++) {
            int[] p = flowPoint(i);
            if (Math.abs(mx - p[0]) <= ICON / 2.0 + 1 && Math.abs(my - p[1]) <= ICON / 2.0 + 1) return i;
        }
        return -1;
    }

    public boolean flowOn(int i) {
        Boolean on = ruleOn == null ? null : ruleOn.apply(FLOW[i]);
        return on == null || on;
    }

    private int weatherAt(double mx, double my) {
        for (int i = 0; i < WEATHER.length; i++) {
            int[] p = weatherPoint(i);
            if (Math.abs(mx - p[0]) <= ICON / 2.0 + 1 && Math.abs(my - p[1]) <= ICON / 2.0 + 1) return i;
        }
        return -1;
    }

    private static int arrowAt(double dx, double dy) {
        for (int hm = 0; hm < 2; hm++) {
            double ax = hm == 0 ? -HM_DX : HM_DX;
            if (Math.abs(dx - ax) > ARROW_W / 2.0) continue;
            int step = hm == 0 ? 60 : 1;
            if (Math.abs(dy - UP_Y) <= ARROW_H / 2.0 + 1) return step;
            if (Math.abs(dy - DOWN_Y) <= ARROW_H / 2.0 + 1) return -step;
        }
        return 0;
    }

    private int weatherNow() {
        var mc = MinecraftClient.getInstance();
        var world = mc != null ? mc.world : null;
        int now = world == null ? 0 : world.isThundering() ? 2 : world.isRaining() ? 1 : 0;
        if (pendingWeather >= 0) {
            if (now != pendingWeather && System.currentTimeMillis() - pendingWeatherSince < 5000) return pendingWeather;
            pendingWeather = -1;
        }
        return now;
    }

    private int radius() {
        return Math.min(WIDTH, SIZE) / 2 - 2;
    }

    public static String clock(long time) {
        return String.format(Locale.ROOT, "%02d:%02d", hourOf(time), minuteOf(time));
    }

    public boolean onMouseDown(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        int flow = flowAt(mouseX, mouseY);
        if (flow >= 0) {
            if (setRule != null) setRule.accept(FLOW[flow], !flowOn(flow));
            return true;
        }
        int weather = weatherAt(mouseX, mouseY);
        if (weather >= 0) {
            pendingWeather = weather;
            pendingWeatherSince = System.currentTimeMillis();
            if (onWeather != null) onWeather.accept(WEATHER[weather]);
            return true;
        }
        double dx = mouseX - WIDTH / 2.0, dy = mouseY - SIZE / 2.0;
        int arrow = arrowAt(dx, dy);
        if (arrow != 0) {
            stepMinutes(arrow);
            return true;
        }
        double d = Math.sqrt(dx * dx + dy * dy);
        if (d < radius() - RING - 4 || d > radius() + 3) return false;
        dragLastTod = todAt(dx, dy);
        dragRaw = dayStart(shownTime()) + dragLastTod;
        return true;
    }

    public boolean onMouseDrag(double mouseX, double mouseY, int button) {
        if (button != 0 || dragRaw < 0) return false;
        double tod = todAt(mouseX - WIDTH / 2.0, mouseY - SIZE / 2.0);
        double step = tod - dragLastTod;
        if (step > DAY / 2.0) step -= DAY;
        if (step < -DAY / 2.0) step += DAY;
        dragRaw = Math.max(0, Math.min(MAX_TIME, dragRaw + step));
        dragLastTod = tod;
        return true;
    }

    public boolean onMouseUp(int button) {
        if (button != 0 || dragRaw < 0) return false;
        long t = snap(Math.round(dragRaw));
        dragRaw = -1;
        set(t);
        return true;
    }

    public void draw(DrawContext ctx, int localMouseX, int localMouseY, boolean isHovered, float partialTicks) {
        int mouseX = isHovered ? localMouseX : -9999;
        int mouseY = isHovered ? localMouseY : -9999;
        int cx = WIDTH / 2, cy = SIZE / 2;
        int r = radius(), ri = r - RING;
        int[] curSky = skyNow(partialTicks);
        TimeDialRenderer.drawSkyRing(ctx, cx, cy, r, ri, curSky);

        int mid = r - RING / 2;
        boolean dragging = dragRaw >= 0;
        int hovered = TimeDialRenderer.drawMarks(ctx, cx, cy, mid, MARKS, dragging, moonPhase(shownTime()), curSky, mouseX, mouseY);

        long t = shownTime();
        TimeDialRenderer.drawHandle(ctx, cx, cy, mid, angleOf(t), dragging, curSky);

        int now = weatherNow();
        int weatherHovered = -1;
        for (int i = 0; i < WEATHER.length; i++) {
            int[] p = weatherPoint(i);
            int wx = p[0], wy = p[1];
            boolean over = Math.abs(mouseX - wx) <= ICON / 2 + 1 && Math.abs(mouseY - wy) <= ICON / 2 + 1;
            if (over) weatherHovered = i;
            TimeDialRenderer.weatherIcon(ctx, i, wx, wy, i == now, over);
        }

        int flowHovered = -1;
        for (int i = 0; i < FLOW.length; i++) {
            int[] p = flowPoint(i);
            int fx = p[0], fy = p[1];
            boolean over = Math.abs(mouseX - fx) <= ICON / 2 + 1 && Math.abs(mouseY - fy) <= ICON / 2 + 1;
            if (over) flowHovered = i;
            TimeDialRenderer.flowIcon(ctx, i, fx, fy, flowOn(i), over);
        }

        var font = MinecraftClient.getInstance().textRenderer;
        int textCol = EditorStyle.get(EditorStyle.Token.TEXT);
        int mutedCol = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);

        String hourStr = String.format(Locale.ROOT, "%02d", hourOf(t));
        String minStr = String.format(Locale.ROOT, "%02d", minuteOf(t));
        String tickStr = String.valueOf(t);

        int plateW = font.getWidth("00") + 4;
        int hx0 = cx - HM_DX - plateW / 2, hy0 = cy + HM_Y - 5;
        int mx0 = cx + HM_DX - plateW / 2, my0 = cy + HM_Y - 5;
        TimeDialRenderer.plate(ctx, hx0 - 1, hy0 - 1, hx0 + plateW + 1, hy0 + 10,
            mouseX >= hx0 && mouseX <= hx0 + plateW && mouseY >= hy0 && mouseY <= hy0 + 10);
        TimeDialRenderer.plate(ctx, mx0 - 1, my0 - 1, mx0 + plateW + 1, my0 + 10,
            mouseX >= mx0 && mouseX <= mx0 + plateW && mouseY >= my0 && mouseY <= my0 + 10);
        ctx.drawText(font, hourStr, hx0 + 2, hy0 + 1, textCol, false);
        ctx.drawText(font, ":", cx - font.getWidth(":") / 2, hy0 + 1, mutedCol, false);
        ctx.drawText(font, minStr, mx0 + 2, my0 + 1, textCol, false);

        for (int hm = 0; hm < 2; hm++) {
            int ax = cx + (hm == 0 ? -HM_DX : HM_DX);
            TimeDialRenderer.arrow(ctx, ax, cy + UP_Y, ARROW_W, ARROW_H, true, mouseX, mouseY);
            TimeDialRenderer.arrow(ctx, ax, cy + DOWN_Y, ARROW_W, ARROW_H, false, mouseX, mouseY);
        }

        boolean day = Math.floorMod(t, DAY) < 12500 || Math.floorMod(t, DAY) > 23500;
        int tw = Math.max(font.getWidth("000000"), font.getWidth(tickStr)) + 6;
        int tx0 = cx - (tw + 12) / 2 + 11;
        int ty0 = cy + TICKS_Y - 5;
        TimeDialRenderer.plate(ctx, tx0 - 11, ty0 - 1, tx0 + tw + 1, ty0 + 10,
            mouseX >= tx0 - 11 && mouseX <= tx0 + tw && mouseY >= ty0 && mouseY <= ty0 + 10);
        ctx.fill(tx0 - 11, ty0 - 1, tx0 - 1, ty0 + 9, EditorStyle.get(EditorStyle.Token.WINDOW_BG));
        GameArt.sunOrMoon(ctx, day, moonPhase(t), tx0 - 6, ty0 + 4, 8);
        ctx.drawText(font, tickStr, tx0 + tw - 2 - font.getWidth(tickStr), ty0 + 1, textCol, !EditorStyle.isLightTheme());

        int mdx = mouseX - cx, mdy = mouseY - cy;
        int md2 = mdx * mdx + mdy * mdy;
        int r2 = r * r, ri2 = ri * ri;
        boolean onRing = !dragging && md2 >= ri2 && md2 <= r2;
        String below = flowHovered >= 0 ? Text.translatable(FLOW_KEYS[flowHovered]).getString() + " · "
                + Text.translatable(flowOn(flowHovered) ? "gui.panel.world.dial.on" : "gui.panel.world.dial.off").getString()
            : weatherHovered >= 0 ? Text.translatable(WEATHER_KEYS[weatherHovered]).getString()
            : hovered >= 0 ? Text.translatable(MARK_KEYS[hovered]).getString() + " " + clock(MARKS[hovered])
            : onRing ? Text.translatable("gui.panel.world.dial.hint").getString()
            : GuiText.tr("gui.panel.world.dial.day", Math.floorDiv(t, DAY)).getString()
                + (flowOn(0) ? "" : " · " + Text.translatable("gui.panel.world.dial.stopped").getString());
        boolean named = hovered >= 0 || weatherHovered >= 0 || onRing || flowHovered >= 0;
        ctx.drawText(font, below, cx - font.getWidth(below) / 2, cy + DAY_LINE_Y, named ? textCol : mutedCol, false);

        GameArt.sealOpaqueAlpha(ctx, 0, 0, WIDTH, HEIGHT);
    }

    static int moonPhase(long time) {
        return (int) Math.floorMod(Math.floorDiv(time, DAY), 8L);
    }

    private int[] skyNow(float partialTicks) {
        var mc = MinecraftClient.getInstance();
        var world = mc != null ? mc.world : null;
        if (world == null) return TimeDialRenderer.SKY;
        float rain = world.getRainGradient(partialTicks), thunder = world.getThunderGradient(partialTicks);
        float flash = world.getLightningTicksLeft() > 0 ? 1 : 0;
        int key = 1 + Math.round(rain * 32) * 66 + Math.round(thunder * 32) * 2 + (int) flash;
        if (rain <= 0 && thunder <= 0 && flash <= 0) return TimeDialRenderer.SKY;
        if (key != skyKey) {
            int[] made = new int[STEPS];
            for (int i = 0; i < STEPS; i++) made[i] = skyAt(i, rain, thunder, flash);
            sky = made;
            skyKey = key;
        }
        return sky;
    }

    public static int skyColorAt(long time, float rain, float thunder, float flash) {
        return skyAt((int) Math.floorMod(Math.round(angleOf(time) / (2 * Math.PI) * STEPS), (long) STEPS), rain, thunder, flash);
    }

    public static int skyAt(int i, float rain, float thunder, float flash) {
        return TimeDialRenderer.skyAt(i, rain, thunder, flash);
    }
}
