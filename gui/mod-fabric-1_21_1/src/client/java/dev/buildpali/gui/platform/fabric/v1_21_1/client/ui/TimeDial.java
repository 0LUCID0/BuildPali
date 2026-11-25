package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.StackLayout;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.function.LongConsumer;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;

/**
 * The world panel's time as a dial. The ring is the sky, fixed: noon (sun) at the top, midnight (moon) at the bottom,
 * sunrise on the left and sunset on the right, so where the handle sits reads as the time without turning anything.
 *
 * <p>Low-level sky palette computation and primitive/icon rendering are delegated to {@link TimeDialRenderer}.</p>
 */
public final class TimeDial extends BaseComponent {

    public static final int SIZE = 116;
    private static final int GAME_H = 18;
    public static final long MAX_TIME = 999_999_999L;
    private static final int RING = 10;
    private static final int STEPS = TimeDialRenderer.STEPS;
    private static final int SNAP = 100;
    private static final int SNAP_TO_MARK = 300;
    private static final int DAY = 24000;

    private static final int HM_DX = 10, HM_Y = -15, UP_Y = -26, DOWN_Y = -4, TICKS_Y = 9, DAY_LINE_Y = 19;
    private static final int ARROW_W = 12, ARROW_H = 7;

    private static final int[] MARKS = {0, 6000, 12000, 18000};
    private static final String[] MARK_KEYS = {"gui.panel.world.sunrise", "gui.panel.world.noon",
        "gui.panel.world.sunset", "gui.panel.world.midnight"};

    static final String[] WEATHER = {"clear", "rain", "thunder"};
    static final String[] WEATHER_KEYS = {"gui.panel.world.clear", "gui.panel.world.rain",
        "gui.panel.world.thunder"};
    static final int ICON = 11;

    static final String[] FLOW = {"doDaylightCycle", "doWeatherCycle"};
    static final String[] FLOW_KEYS = {"gui.panel.world.rule.sun", "gui.panel.world.rule.weather"};

    private int[] sky = TimeDialRenderer.SKY;
    private int skyKey = 0;

    private final LongConsumer onSet;
    private final Consumer<String> onWeather;
    private final Function<String, Boolean> ruleOn;
    private final BiConsumer<String, Boolean> setRule;
    private int pendingWeather = -1;
    private long pendingWeatherSince;
    private TextBoxComponent hourField, minuteField, tickField;
    private String hourShows = "", minuteShows = "", tickShows = "";
    private double dragRaw = -1;
    private double dragLastTod;
    private long pending = -1;
    private int tickResizes;
    private int tickWidth = -1;
    private static final int TICK_DIGITS = 7;
    private long pendingSince;

    public TimeDial(LongConsumer onSet, Consumer<String> onWeather,
                    Function<String, Boolean> ruleOn, BiConsumer<String, Boolean> setRule) {
        this.onSet = onSet;
        this.onWeather = onWeather;
        this.ruleOn = ruleOn;
        this.setRule = setRule;
        this.sizing(Sizing.fill(100), Sizing.fixed(SIZE + GAME_H));
    }

    public static FlowLayout panel(String id, LongConsumer onSet, Consumer<String> onWeather,
                                   Function<String, Boolean> ruleOn,
                                   BiConsumer<String, Boolean> setRule) {
        TimeDial dial = new TimeDial(onSet, onWeather, ruleOn, setRule);
        dial.id(id);
        var font = MinecraftClient.getInstance().textRenderer;
        int two = font.getWidth("00") + 3;
        dial.hourField = box(id + "-hour", two, 2, Insets.of(0, -2 * HM_Y + GAME_H, 0, 2 * HM_DX), dial::commitHour, 60, dial);
        dial.minuteField = box(id + "-minute", two, 2, Insets.of(0, -2 * HM_Y + GAME_H, 2 * HM_DX, 0), dial::commitMinute, 1, dial);
        dial.tickField = box(id + "-ticks", font.getWidth("000000000") + 3, 9, Insets.of(2 * TICKS_Y, GAME_H, 10, 0),
            dial::commitTicks, 0, dial);
        ((Component) (Object) dial.tickField).focusGained().subscribe(source -> dial.fitTicks(9));
        TextBoxComponent ticks = dial.tickField;
        ticks.setRenderTextProvider((text, first) -> ticks.isFocused()
            ? OrderedText.styledForwardsVisitedString(text, Style.EMPTY)
            : OrderedText.EMPTY);
        StackLayout stack = Containers.stack(Sizing.fill(100), Sizing.fixed(SIZE + GAME_H));
        stack.horizontalAlignment(HorizontalAlignment.CENTER);
        stack.verticalAlignment(VerticalAlignment.CENTER);
        stack.child(dial);
        stack.child((Component) (Object) dial.hourField);
        stack.child((Component) (Object) dial.minuteField);
        stack.child((Component) (Object) dial.tickField);
        FlowLayout all = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        all.child(stack);
        return all;
    }

    private static TextBoxComponent box(String id, int width, int maxLength, Insets margins, Runnable commit,
                                        int stepMinutes, TimeDial dial) {
        TextBoxComponent box = Components.textBox(Sizing.fixed(width));
        Component c = (Component) (Object) box;
        c.sizing(Sizing.fixed(width), Sizing.fixed(10));
        c.id(id);
        c.margins(margins);
        box.setDrawsBackground(false);
        box.setMaxLength(maxLength);
        c.keyPress().subscribe((key, scan, mods) -> {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                commit.run();
                return true;
            }
            if (stepMinutes != 0 && (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN)) {
                dial.stepMinutes(key == GLFW.GLFW_KEY_UP ? stepMinutes : -stepMinutes);
                dial.resync();
                return true;
            }
            return false;
        });
        c.focusLost().subscribe(commit::run);
        return box;
    }

    void commitHour() {
        if (hourField == null) return;
        int h = parseUpTo(hourField.getText(), 23);
        if (h >= 0 && !hourField.getText().equals(hourShows)) setClock(h, minuteOf(shownTime()));
        resync();
    }

    void commitMinute() {
        if (minuteField == null) return;
        int m = parseUpTo(minuteField.getText(), 59);
        if (m >= 0 && !minuteField.getText().equals(minuteShows)) setClock(hourOf(shownTime()), m);
        resync();
    }

    void commitTicks() {
        if (tickField == null) return;
        long t = parseTicks(tickField.getText());
        if (t >= 0 && !tickField.getText().equals(tickShows)) set(t);
        resync();
    }

    public void stepMinutes(int minutes) {
        long now = shownTime();
        long minute = Math.floorDiv(now * 60, 1000) + minutes;
        set(Math.max(0, (long) Math.ceil(minute * 1000 / 60.0)));
    }

    private void setClock(int h, int m) {
        set(dayStart(shownTime()) + Math.floorMod((h - 6) * 1000 + (int) Math.ceil(m * 1000 / 60.0), DAY));
    }

    static int parseUpTo(String text, int max) {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty() || t.length() > 2 || !t.chars().allMatch(Character::isDigit)) return -1;
        int v = Integer.parseInt(t);
        return v <= max ? v : -1;
    }

    public static long parseTicks(String text) {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty() || t.length() > 9 || !t.chars().allMatch(Character::isDigit)) return -1;
        return Long.parseLong(t);
    }

    private void set(long time) {
        long t = Math.max(0, Math.min(MAX_TIME, time));
        pending = t;
        pendingSince = System.currentTimeMillis();
        onSet.accept(t);
    }

    private void resync() {
        long t = shownTime();
        hourShows = String.format(Locale.ROOT, "%02d", hourOf(t));
        minuteShows = String.format(Locale.ROOT, "%02d", minuteOf(t));
        tickShows = String.valueOf(t);
        show(hourField, hourShows);
        show(minuteField, minuteShows);
        if (tickField != null) {
            fitTicks(tickShows.length());
            show(tickField, tickShows);
        }
    }

    private static void show(TextBoxComponent box, String text) {
        if (box == null) return;
        box.text(text);
        box.setCursorToStart(false);
    }

    private void fitTicks(int digits) {
        Component c = (Component) (Object) tickField;
        int w = MinecraftClient.getInstance().textRenderer.getWidth("0".repeat(Math.max(TICK_DIGITS, digits))) + 3;
        if (w == tickWidth) return;
        tickWidth = w;
        tickResizes++;
        MinecraftClient.getInstance().send(() -> c.sizing(Sizing.fixed(w), Sizing.fixed(10)));
    }

    public int tickResizes() {
        return tickResizes;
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
        var world = MinecraftClient.getInstance().world;
        return world == null ? -1 : Math.max(0, world.getTimeOfDay());
    }

    private static long dayStart(long time) {
        return time - Math.floorMod(time, DAY);
    }

    private static int hourOf(long time) {
        return (Math.floorMod(time, DAY) / 1000 + 6) % 24;
    }

    private static int minuteOf(long time) {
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

    public int[] pointFor(int tod) {
        double a = angleOf(tod);
        int r = radius() - RING / 2;
        return new int[]{width / 2 + (int) Math.round(r * Math.sin(a)), SIZE / 2 - (int) Math.round(r * Math.cos(a))};
    }

    public int[] arrowPoint(boolean hour, boolean up) {
        return new int[]{width / 2 + (hour ? -HM_DX : HM_DX), SIZE / 2 + (up ? UP_Y : DOWN_Y)};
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
        var world = MinecraftClient.getInstance().world;
        int now = world == null ? 0 : world.isThundering() ? 2 : world.isRaining() ? 1 : 0;
        if (pendingWeather >= 0) {
            if (now != pendingWeather && System.currentTimeMillis() - pendingWeatherSince < 5000) return pendingWeather;
            pendingWeather = -1;
        }
        return now;
    }

    public int[] weatherPoint(int i) {
        int right = Math.min(width - 1, width / 2 + SIZE / 2 + 6);
        int step = ICON + 3;
        int corner = right - ICON / 2;
        return switch (i) {
            case 0 -> new int[]{corner - step, ICON / 2 + 1};
            case 1 -> new int[]{corner, ICON / 2 + 1};
            default -> new int[]{corner, ICON / 2 + 1 + step};
        };
    }

    public int[] flowPoint(int i) {
        int left = Math.max(1, width / 2 - SIZE / 2 - 6);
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

    private int radius() {
        return Math.min(width, SIZE) / 2 - 2;
    }

    public static String clock(long time) {
        return String.format(Locale.ROOT, "%02d:%02d", hourOf(time), minuteOf(time));
    }

    @Override
    public boolean canFocus(FocusSource source) {
        return source == FocusSource.MOUSE_CLICK;
    }

    @Override
    public boolean onMouseDown(double mouseX, double mouseY, int button) {
        super.onMouseDown(mouseX, mouseY, button);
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
            onWeather.accept(WEATHER[weather]);
            return true;
        }
        double dx = mouseX - width / 2.0, dy = mouseY - SIZE / 2.0;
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

    @Override
    public boolean onMouseDrag(double mouseX, double mouseY, double deltaX, double deltaY, int button) {
        super.onMouseDrag(mouseX, mouseY, deltaX, deltaY, button);
        if (dragRaw < 0) return false;
        double tod = todAt(mouseX - width / 2.0, mouseY - SIZE / 2.0);
        double step = tod - dragLastTod;
        if (step > DAY / 2.0) step -= DAY;
        if (step < -DAY / 2.0) step += DAY;
        dragRaw = Math.max(0, Math.min(MAX_TIME, dragRaw + step));
        dragLastTod = tod;
        return true;
    }

    @Override
    public boolean onMouseUp(double mouseX, double mouseY, int button) {
        super.onMouseUp(mouseX, mouseY, button);
        if (dragRaw < 0) return false;
        long t = snap(Math.round(dragRaw));
        dragRaw = -1;
        set(t);
        return true;
    }

    @Override
    public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
        int cx = x + width / 2, cy = y + SIZE / 2;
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
            int wx = x + p[0], wy = y + p[1];
            boolean over = Math.abs(mouseX - wx) <= ICON / 2 + 1 && Math.abs(mouseY - wy) <= ICON / 2 + 1;
            if (over) weatherHovered = i;
            weatherIcon(ctx, i, wx, wy, i == now, over);
        }

        int flowHovered = -1;
        for (int i = 0; i < FLOW.length; i++) {
            int[] p = flowPoint(i);
            int fx = x + p[0], fy = y + p[1];
            boolean over = Math.abs(mouseX - fx) <= ICON / 2 + 1 && Math.abs(mouseY - fy) <= ICON / 2 + 1;
            if (over) flowHovered = i;
            flowIcon(ctx, i, fx, fy, flowOn(i), over);
        }

        String[] game = gameTimeLines();
        boolean gameHovered = false;
        int[] box = gameTimeBox();
        int textCol = EditorStyle.get(EditorStyle.Token.TEXT);
        int mutedCol = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
        if (game != null && box != null) {
            float s = gameTimeScale(game);
            int right = x + box[2];
            int w0 = Math.round(TimeDialRenderer.font().getWidth(game[0]) * s);
            int w1 = Math.round(TimeDialRenderer.font().getWidth(game[1]) * s);
            int top = y + box[1];
            gameHovered = mouseX >= x + box[0] && mouseX <= right && mouseY >= top && mouseY <= y + box[3];
            int line1Col = gameHovered ? textCol : mutedCol;
            int line2Col = gameHovered
                ? textCol
                : EditorStyle.blend(mutedCol, EditorStyle.get(EditorStyle.Token.SECTION_BG), 0.25f);
            TimeDialRenderer.smallText(ctx, game[0], right - w0, top, s, line1Col);
            TimeDialRenderer.smallText(ctx, game[1], right - w1, top + gameTimePitch(s), s, line2Col);
        }

        var font = MinecraftClient.getInstance().textRenderer;
        boolean typing = focused(hourField) || focused(minuteField) || focused(tickField);
        if (!typing && (!String.valueOf(t).equals(tickShows)
            || !String.format(Locale.ROOT, "%02d", minuteOf(t)).equals(minuteShows))) {
            resync();
        }
        TimeDialRenderer.plate(ctx, hourField, 2, mouseX, mouseY);
        TimeDialRenderer.plate(ctx, minuteField, 2, mouseX, mouseY);
        ctx.drawText(font, ":", cx - font.getWidth(":") / 2, cy + HM_Y - 4, mutedCol, false);
        for (int hm = 0; hm < 2; hm++) {
            int ax = cx + (hm == 0 ? -HM_DX : HM_DX);
            TimeDialRenderer.arrow(ctx, ax, cy + UP_Y, ARROW_W, ARROW_H, true, mouseX, mouseY);
            TimeDialRenderer.arrow(ctx, ax, cy + DOWN_Y, ARROW_W, ARROW_H, false, mouseX, mouseY);
        }
        boolean day = Math.floorMod(t, DAY) < 12500 || Math.floorMod(t, DAY) > 23500;
        Component tc = TimeDialRenderer.plate(ctx, tickField, 11, mouseX, mouseY);
        if (tc != null) {
            ctx.fill(tc.x() - 11, tc.y() - 1, tc.x() - 1, tc.y() + 9, EditorStyle.get(EditorStyle.Token.WINDOW_BG));
            GameArt.sunOrMoon(ctx, day, moonPhase(t), tc.x() - 6, tc.y() + 4, 8);
            if (!focused(tickField)) {
                String n = tickField.getText();
                ctx.drawText(font, n, tc.x() + tc.width() - 1 - font.getWidth(n), tc.y() + (tc.height() - 8) / 2,
                    textCol, !EditorStyle.isLightTheme());
            }
        }
        int mdx = mouseX - cx, mdy = mouseY - cy;
        int md2 = mdx * mdx + mdy * mdy;
        int r2 = r * r, ri2 = ri * ri;
        boolean onRing = !dragging && md2 >= ri2 && md2 <= r2;
        String below = flowHovered >= 0 ? Text.translatable(FLOW_KEYS[flowHovered]).getString() + " · "
                + Text.translatable(flowOn(flowHovered) ? "gui.panel.world.dial.on" : "gui.panel.world.dial.off").getString()
            : gameHovered ? Text.translatable("gui.panel.world.dial.gametime.tip").getString()
            : weatherHovered >= 0 ? Text.translatable(WEATHER_KEYS[weatherHovered]).getString()
            : hovered >= 0 ? Text.translatable(MARK_KEYS[hovered]).getString() + " " + clock(MARKS[hovered])
            : onRing ? Text.translatable("gui.panel.world.dial.hint").getString()
            : GuiText.tr("gui.panel.world.dial.day", Math.floorDiv(t, DAY)).getString()
                + (flowOn(0) ? "" : " · " + Text.translatable("gui.panel.world.dial.stopped").getString());
        boolean named = hovered >= 0 || weatherHovered >= 0 || onRing || gameHovered || flowHovered >= 0;
        ctx.drawText(font, below, cx - font.getWidth(below) / 2, cy + DAY_LINE_Y, named ? textCol : mutedCol, false);
    }

    static void weatherIcon(OwoUIDrawContext ctx, int i, int wx, int wy, boolean now, boolean over) {
        TimeDialRenderer.weatherIcon(ctx, i, wx, wy, now, over);
    }

    static void flowIcon(OwoUIDrawContext ctx, int i, int wx, int wy, boolean on, boolean over) {
        TimeDialRenderer.flowIcon(ctx, i, wx, wy, on, over);
    }

    static int moonPhase(long time) {
        return (int) Math.floorMod(Math.floorDiv(time, DAY), 8L);
    }

    private static boolean focused(TextBoxComponent box) {
        return box != null && box.isFocused();
    }

    public int[] gameTimeBox() {
        String[] game = gameTimeLines();
        if (game == null) return null;
        float s = gameTimeScale(game);
        int w = Math.round(Math.max(TimeDialRenderer.font().getWidth(game[0]), TimeDialRenderer.font().getWidth(game[1])) * s);
        int right = Math.min(width - 1, width / 2 + SIZE / 2 + 6);
        int top = SIZE - 1;
        return new int[]{right - w, top, right, top + 2 * gameTimePitch(s)};
    }

    public static float gameTimeScale(String[] game) {
        return GuiText.needsUnicodeFont(game[0]) || GuiText.needsUnicodeFont(game[1]) ? 1f : 0.75f;
    }

    private static int gameTimePitch(float s) {
        return s < 1 ? 7 : 9;
    }

    public boolean gameTimeClearOfRing() {
        int[] b = gameTimeBox();
        if (b == null) return true;
        double cx = width / 2.0, cy = SIZE / 2.0, r = radius() + 1;
        double nx = Math.max(b[0], Math.min(cx, b[2])), ny = Math.max(b[1], Math.min(cy, b[3]));
        return (nx - cx) * (nx - cx) + (ny - cy) * (ny - cy) > r * r;
    }

    private int[] skyNow(float partialTicks) {
        var world = MinecraftClient.getInstance().world;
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

    public static String[] gameTimeLines() {
        var world = MinecraftClient.getInstance().world;
        if (world == null) return null;
        long t = world.getTime();
        return new String[]{String.format(Locale.ROOT, "%,d", t),
            GuiText.tr("gui.panel.world.dial.gametime.span", t / 72000, (t / 1200) % 60).getString()};
    }
}
