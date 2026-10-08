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

/**
 * The world panel's time as a dial. The ring is the sky, fixed: noon (sun) at the top, midnight (moon) at the bottom,
 * sunrise on the left and sunset on the right, so where the handle sits reads as the time without turning anything.
 * <p>
 * The dial works on the world's whole time, days included (the day sets the moon's phase): winding the handle
 * clockwise always moves time on, a full turn a day; winding it back always moves time back, down to 0 and no
 * further. Clicking the ring, or one of the four marks on it, goes to that time in the shown day. The middle has the
 * hour and the minute as two boxes, each with a ▲ above and a ▼ below (the arrow keys step them too), the whole time
 * in ticks as a third box, and the day. A drag is sent when it's let go; the wheel is left to the panel's scrolling.
 * <p>
 * The weather sits in the corner outside the ring, top right, as three icons in an L (clear and rain along the top,
 * thunder down the side): one click sets it, and the one lit is the weather now. The ring's sky follows the world's
 * weather as the game's sky does: greyer and darker as rain and then thunder come in, and white for a lightning flash.
 * <p>
 * Under the ring on the left, two switches: the time flows (doDaylightCycle) and the weather changes by itself
 * (doWeatherCycle); lit when on, dimmed when off, and the day line says when the time is stopped.
 * <p>
 * Under the ring on the right, always shown: the world's game time (/time query gametime), the ticks it has run since
 * it was made, and that as hours and minutes. /time set doesn't touch it, so it's shown, not edited. It has its own
 * strip below the ring (in the square's corner it covered the ring from 4 to 5 o'clock).
 */
public final class TimeDial extends BaseComponent {

    public static final int SIZE = 116;
    /** The strip under the ring for the game time's two lines (room for them at whole size: see gameTimeScale). */
    private static final int GAME_H = 18;
    public static final long MAX_TIME = 999_999_999L;   // what the server takes (nine digits)
    private static final int RING = 10;
    private static final int STEPS = 96;          // colour steps around the ring (runs of one colour are one fill)
    private static final int SNAP = 100;          // ticks a drag moves by
    private static final int SNAP_TO_MARK = 300;  // this close to sunrise/noon/sunset/midnight lands on it
    private static final int DAY = 24000;

    // the middle, from the centre: the hour and minute boxes' centres, their arrows, the tick box, the day line
    private static final int HM_DX = 10, HM_Y = -15, UP_Y = -26, DOWN_Y = -4, TICKS_Y = 9, DAY_LINE_Y = 19;
    private static final int ARROW_W = 12, ARROW_H = 7;

    /** The four marks on the ring: time of day and the name the panel's lang file gives it. */
    private static final int[] MARKS = {0, 6000, 12000, 18000};
    private static final String[] MARK_KEYS = {"gui.panel.world.sunrise", "gui.panel.world.noon",
        "gui.panel.world.sunset", "gui.panel.world.midnight"};

    /** The weather icons: what the panel sends, and their names in the panel's lang file. */
    static final String[] WEATHER = {"clear", "rain", "thunder"};
    static final String[] WEATHER_KEYS = {"gui.panel.world.clear", "gui.panel.world.rain",
        "gui.panel.world.thunder"};
    static final int ICON = 11;

    /** The switches under the ring, left: the game rule each flips and its name in the panel's lang file. */
    static final String[] FLOW = {"doDaylightCycle", "doWeatherCycle"};
    static final String[] FLOW_KEYS = {"gui.panel.world.rule.sun", "gui.panel.world.rule.weather"};

    private static final int NIGHT = 0x0E1433, SKY_DAY = 0x6FA8FF, DUSK = 0xFF8A3D;
    private static final int[] SKY = new int[STEPS];

    static {
        for (int i = 0; i < STEPS; i++) {
            double h = Math.cos(i * 2 * Math.PI / STEPS);   // 1 at the top (noon), -1 at the bottom (midnight)
            double day = smoothstep(-0.2, 0.3, h);
            int base = lerp(NIGHT, SKY_DAY, day);
            double glow = Math.max(0, 1 - Math.abs(h + 0.02) / 0.28) * 0.85;
            SKY[i] = 0xFF000000 | lerp(base, DUSK, glow);
        }
    }

    /** The ring's colours for the weather now (SKY when clear), and what they were made for. */
    private int[] sky = SKY;
    private int skyKey = 0;

    private final LongConsumer onSet;
    private final java.util.function.Consumer<String> onWeather;
    private final java.util.function.Function<String, Boolean> ruleOn;
    private final java.util.function.BiConsumer<String, Boolean> setRule;
    private int pendingWeather = -1;
    private long pendingWeatherSince;
    private TextBoxComponent hourField, minuteField, tickField;
    private String hourShows = "", minuteShows = "", tickShows = "";
    private double dragRaw = -1;      // the drag's time before snapping, wound up turn by turn
    private double dragLastTod;       // the time of day under the pointer at the last drag event
    private long pending = -1;
    private int tickResizes;          // how often the tick box asked for a new width (the harness reads it)
    private int tickWidth = -1;       // the width last asked for (the box's own lags a layout pass behind)
    /** The tick box's digits when not typed in: up to day 416 of a world; a longer count widens it. */
    private static final int TICK_DIGITS = 7;
    private long pendingSince;

    /**
     * {@code onSet} gets the chosen time: the world's whole time in ticks (0 = the first sunrise); {@code onWeather}
     * "clear", "rain" or "thunder"; {@code ruleOn} says where a game rule stands (null: not known yet) and
     * {@code setRule} sets one, for the switches under the ring.
     */
    public TimeDial(LongConsumer onSet, java.util.function.Consumer<String> onWeather,
                    java.util.function.Function<String, Boolean> ruleOn, java.util.function.BiConsumer<String, Boolean> setRule) {
        this.onSet = onSet;
        this.onWeather = onWeather;
        this.ruleOn = ruleOn;
        this.setRule = setRule;
        this.sizing(Sizing.fill(100), Sizing.fixed(SIZE + GAME_H));
    }

    /**
     * The dial with its three boxes over the middle. The dial has id {@code id}, the boxes {@code id + "-hour"},
     * {@code id + "-minute"} and {@code id + "-ticks"}.
     */
    public static FlowLayout panel(String id, LongConsumer onSet, java.util.function.Consumer<String> onWeather,
                                   java.util.function.Function<String, Boolean> ruleOn,
                                   java.util.function.BiConsumer<String, Boolean> setRule) {
        TimeDial dial = new TimeDial(onSet, onWeather, ruleOn, setRule);
        dial.id(id);
        var font = MinecraftClient.getInstance().textRenderer;
        int two = font.getWidth("00") + 3;
        // each box is placed by its margins in a stack that centres everything: 2·dx of margin moves it dx
        dial.hourField = box(id + "-hour", two, 2, Insets.of(0, -2 * HM_Y + GAME_H, 0, 2 * HM_DX), dial::commitHour, 60, dial);
        dial.minuteField = box(id + "-minute", two, 2, Insets.of(0, -2 * HM_Y + GAME_H, 2 * HM_DX, 0), dial::commitMinute, 1, dial);
        // the tick box, with room on its left for the sun/moon mark
        dial.tickField = box(id + "-ticks", font.getWidth("000000000") + 3, 9, Insets.of(2 * TICKS_Y, GAME_H, 10, 0),
            dial::commitTicks, 0, dial);
        ((Component) (Object) dial.tickField).focusGained().subscribe(source -> dial.fitTicks(9));
        // right-aligned: a text field only draws from its left, so while it isn't typed in it draws nothing and the
        // dial draws the number flush with the plate's right edge (see draw)
        TextBoxComponent ticks = dial.tickField;
        ticks.setRenderTextProvider((text, first) -> ticks.isFocused()
            ? net.minecraft.text.OrderedText.styledForwardsVisitedString(text, net.minecraft.text.Style.EMPTY)
            : net.minecraft.text.OrderedText.EMPTY);
        // the ring's square on top, the game time's strip under it; the boxes are placed against the ring's centre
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

    /** A box: Enter or leaving it sends what it says; ↑/↓ step {@code stepMinutes} (0: no stepping). */
    private static TextBoxComponent box(String id, int width, int maxLength, Insets margins, Runnable commit,
                                        int stepMinutes, TimeDial dial) {
        TextBoxComponent box = Components.textBox(Sizing.fixed(width));
        Component c = (Component) (Object) box;   // owo's side of the vanilla text field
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

    // ── what the boxes and arrows do ──

    /** The hour box: that hour, same minute, in the shown day; a text that isn't 0..23 is put back. */
    void commitHour() {
        if (hourField == null) return;
        int h = parseUpTo(hourField.getText(), 23);
        if (h >= 0 && !hourField.getText().equals(hourShows)) setClock(h, minuteOf(shownTime()));
        resync();
    }

    /** The minute box: that minute of the shown hour; a text that isn't 0..59 is put back. */
    void commitMinute() {
        if (minuteField == null) return;
        int m = parseUpTo(minuteField.getText(), 59);
        if (m >= 0 && !minuteField.getText().equals(minuteShows)) setClock(hourOf(shownTime()), m);
        resync();
    }

    /** The tick box: the world's whole time; a text that isn't a count up to nine digits is put back. */
    void commitTicks() {
        if (tickField == null) return;
        long t = parseTicks(tickField.getText());
        if (t >= 0 && !tickField.getText().equals(tickShows)) set(t);
        resync();
    }

    /** An arrow (or ↑/↓ in a box): whole clock minutes on or back, not below 0. */
    public void stepMinutes(int minutes) {
        long now = shownTime();
        long minute = Math.floorDiv(now * 60, 1000) + minutes;   // clock minutes since the first sunrise
        set(Math.max(0, (long) Math.ceil(minute * 1000 / 60.0)));   // the first tick the clock shows that minute at
    }

    /** {@code h}:{@code m} in the shown day (the day runs 06:00 to 06:00, as the world's does). */
    private void setClock(int h, int m) {
        set(dayStart(shownTime()) + Math.floorMod((h - 6) * 1000 + (int) Math.ceil(m * 1000 / 60.0), DAY));
    }

    /** A number 0..{@code max} of one or two digits, or -1. */
    static int parseUpTo(String text, int max) {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty() || t.length() > 2 || !t.chars().allMatch(Character::isDigit)) return -1;
        int v = Integer.parseInt(t);
        return v <= max ? v : -1;
    }

    /** A tick count up to {@link #MAX_TIME}, or -1. */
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

    /** The boxes show the dial's time again (after Enter, and whenever they aren't being typed in). */
    private void resync() {
        long t = shownTime();
        hourShows = String.format(java.util.Locale.ROOT, "%02d", hourOf(t));
        minuteShows = String.format(java.util.Locale.ROOT, "%02d", minuteOf(t));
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

    /**
     * The tick box {@code digits} digits wide (all digits are one width), at least {@link #TICK_DIGITS}: it used to
     * fit the number, so it resized and moved (the sun mark with it) whenever the count of digits changed, which
     * winding the dial near 0 did every step. Nine wide while being typed in.
     */
    private void fitTicks(int digits) {
        Component c = (Component) (Object) tickField;
        int w = MinecraftClient.getInstance().textRenderer.getWidth("0".repeat(Math.max(TICK_DIGITS, digits))) + 3;
        if (w == tickWidth) return;
        tickWidth = w;
        tickResizes++;
        // not in the middle of drawing the tree (a new size lays it out again): next on the client's queue
        MinecraftClient.getInstance().send(() -> c.sizing(Sizing.fixed(w), Sizing.fixed(10)));
    }

    // ── time and angle ──

    /** What the dial shows: the drag, a time just set until the world has caught up with it, else the world's. */
    /** How often the tick box has asked for a new width (only past seven digits, or for typing). For the harness. */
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
        return (int) ((Math.floorMod(time, DAY) / 1000 + 6) % 24);
    }

    private static int minuteOf(long time) {
        return (int) ((Math.floorMod(time, DAY) % 1000) * 60 / 1000);
    }

    /** Clockwise from the top, where noon is. */
    private static double angleOf(long time) {
        return (Math.floorMod(time, DAY) - 6000) / (double) DAY * 2 * Math.PI;
    }

    /** The time of day (unsnapped, 0..24000) at a point relative to the dial's centre. */
    private static double todAt(double dx, double dy) {
        double a = Math.atan2(dx, -dy);
        if (a < 0) a += 2 * Math.PI;
        return (a / (2 * Math.PI) * DAY + 6000) % DAY;
    }

    /** To the nearest {@link #SNAP} ticks, or onto a mark when that close to one. */
    private static long snap(long time) {
        long start = dayStart(time);
        long tod = time - start;
        for (int mark = 0; mark <= DAY; mark += 6000) {
            if (Math.abs(tod - mark) <= SNAP_TO_MARK) return start + mark;
        }
        return Math.max(0, start + Math.round(tod / (double) SNAP) * SNAP);
    }

    /** Where on the ring (relative to the component) time of day {@code tod} sits: for the harness. */
    public int[] pointFor(int tod) {
        double a = angleOf(tod);
        int r = radius() - RING / 2;
        return new int[]{width / 2 + (int) Math.round(r * Math.sin(a)), SIZE / 2 - (int) Math.round(r * Math.cos(a))};
    }

    /** The middle of an arrow (relative to the component): the hour's or the minute's, ▲ or ▼. For the harness too. */
    public int[] arrowPoint(boolean hour, boolean up) {
        return new int[]{width / 2 + (hour ? -HM_DX : HM_DX), SIZE / 2 + (up ? UP_Y : DOWN_Y)};
    }

    /** The arrow at a point relative to the centre: minutes it steps, or 0. */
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

    /** The weather now: 0 clear, 1 rain, 2 thunder; one just clicked until the world has turned (it fades in). */
    private int weatherNow() {
        var world = MinecraftClient.getInstance().world;
        int now = world == null ? 0 : world.isThundering() ? 2 : world.isRaining() ? 1 : 0;
        if (pendingWeather >= 0) {
            if (now != pendingWeather && System.currentTimeMillis() - pendingWeatherSince < 5000) return pendingWeather;
            pendingWeather = -1;
        }
        return now;
    }

    /**
     * The middle of weather icon {@code i} (relative to the component): an L round the top-right corner of the
     * dial's square, clear and rain along the top, thunder under rain; a little further out if the panel is wider.
     */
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

    /**
     * The middle of switch {@code i} (relative to the component): side by side under the ring on the left, level with
     * the game time on the right; mirrors the weather's corner.
     */
    public int[] flowPoint(int i) {
        int left = Math.max(1, width / 2 - SIZE / 2 - 6);
        return new int[]{left + ICON / 2 + i * (ICON + 3), SIZE + 5};
    }

    /** The switch at a point relative to the component, or -1. */
    private int flowAt(double mx, double my) {
        for (int i = 0; i < FLOW.length; i++) {
            int[] p = flowPoint(i);
            if (Math.abs(mx - p[0]) <= ICON / 2.0 + 1 && Math.abs(my - p[1]) <= ICON / 2.0 + 1) return i;
        }
        return -1;
    }

    /** Whether switch {@code i}'s rule is on; unknown counts as the game's default (on). */
    public boolean flowOn(int i) {
        Boolean on = ruleOn == null ? null : ruleOn.apply(FLOW[i]);
        return on == null || on;
    }

    /** The weather icon at a point relative to the component, or -1. */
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

    /** "18:30" for a time (0 is 06:00 of the first day). */
    public static String clock(long time) {
        return String.format(java.util.Locale.ROOT, "%02d:%02d", hourOf(time), minuteOf(time));
    }

    // ── input ──

    /** Focus on click is what brings the drag and the release here (owo sends those to the focused component). */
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
        if (d < radius() - RING - 4 || d > radius() + 3) return false;   // the middle has its boxes
        // a press goes to that point of the shown day; from there the drag winds
        dragLastTod = todAt(dx, dy);
        dragRaw = dayStart(shownTime()) + dragLastTod;
        return true;
    }

    @Override
    public boolean onMouseDrag(double mouseX, double mouseY, double deltaX, double deltaY, int button) {
        super.onMouseDrag(mouseX, mouseY, deltaX, deltaY, button);
        if (dragRaw < 0) return false;
        double tod = todAt(mouseX - width / 2.0, mouseY - SIZE / 2.0);
        double step = tod - dragLastTod;   // the short way round: clockwise on, anticlockwise back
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

    // ── drawing ──

    @Override
    public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
        int cx = x + width / 2, cy = y + SIZE / 2;
        int r = radius(), ri = r - RING;
        int[] sky = skyNow(partialTicks);
        int r2 = r * r, ri2 = ri * ri;
        // the sky ring, a row at a time, one fill per run of the same colour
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
        // the middle, and a notch every three hours on the inner edge
        disc(ctx, cx, cy, ri - 1, 0xFF16161C);
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            int px = cx + (int) Math.round((ri + 1.5) * Math.sin(a)), py = cy - (int) Math.round((ri + 1.5) * Math.cos(a));
            ctx.fill(px, py, px + 1, py + 1, 0x88FFFFFF);
        }

        // the four marks: the game's sun at noon, its moon at midnight (in the phase of the day the dial shows), the
        // sun half under the horizon at sunrise and sunset. They're places on the ring like any other (a click there
        // goes to that time); under the mouse one lights up and says its name
        int mid = r - RING / 2;
        boolean dragging = dragRaw >= 0;
        int phase = moonPhase(shownTime());
        int hovered = -1;
        for (int i = 0; i < MARKS.length; i++) {
            double a = angleOf(MARKS[i]);
            int mx = cx + (int) Math.round(mid * Math.sin(a)), my = cy - (int) Math.round(mid * Math.cos(a));
            boolean over = !dragging && (mouseX - mx) * (mouseX - mx) + (mouseY - my) * (mouseY - my) <= 49;
            if (over) {
                hovered = i;
                disc(ctx, mx, my, 6, 0x66FFFFFF);
            }
            switch (i) {
                case 1 -> GameArt.sunOrMoon(ctx, true, 0, mx, my, 10);        // noon
                case 3 -> GameArt.sunOrMoon(ctx, false, phase, mx, my, 10);   // midnight
                default -> {  // sunrise / sunset: the sun half under the horizon
                    GameArt.sunOrMoon(ctx, true, 0, mx, my, 9);
                    ctx.fill(mx - 6, my + 1, mx + 7, my + 6, sky[i == 0 ? STEPS * 3 / 4 : STEPS / 4]);
                    ctx.fill(mx - 6, my + 1, mx + 7, my + 2, 0xFFFFE0B0);
                }
            }
        }

        // the handle
        long t = shownTime();
        double a = angleOf(t);
        int hx = cx + (int) Math.round(mid * Math.sin(a)), hy = cy - (int) Math.round(mid * Math.cos(a));
        int hr = dragging ? 6 : 5;
        disc(ctx, hx, hy, hr, 0xFF101014);
        disc(ctx, hx, hy, hr - 1, 0xFFFFFFFF);
        disc(ctx, hx, hy, hr - 3, sky[(int) Math.floorMod(Math.round(a / (2 * Math.PI) * STEPS), (long) STEPS)]);

        // the weather, in the corner
        int now = weatherNow();
        int weatherHovered = -1;
        for (int i = 0; i < WEATHER.length; i++) {
            int[] p = weatherPoint(i);
            int wx = x + p[0], wy = y + p[1];
            boolean over = Math.abs(mouseX - wx) <= ICON / 2 + 1 && Math.abs(mouseY - wy) <= ICON / 2 + 1;
            if (over) weatherHovered = i;
            weatherIcon(ctx, i, wx, wy, i == now, over);
        }

        // the switches, under the ring on the left
        int flowHovered = -1;
        for (int i = 0; i < FLOW.length; i++) {
            int[] p = flowPoint(i);
            int fx = x + p[0], fy = y + p[1];
            boolean over = Math.abs(mouseX - fx) <= ICON / 2 + 1 && Math.abs(mouseY - fy) <= ICON / 2 + 1;
            if (over) flowHovered = i;
            flowIcon(ctx, i, fx, fy, flowOn(i), over);
        }

        // the game time, under the ring on the right (right-aligned to the panel's edge; three-quarter size only in the
        // Latin font, see gameTimeScale)
        String[] game = gameTimeLines();
        boolean gameHovered = false;
        int[] box = gameTimeBox();
        if (game != null && box != null) {
            float s = gameTimeScale(game);
            int right = x + box[2];
            int w0 = Math.round(font().getWidth(game[0]) * s), w1 = Math.round(font().getWidth(game[1]) * s);
            int top = y + box[1];
            gameHovered = mouseX >= x + box[0] && mouseX <= right && mouseY >= top && mouseY <= y + box[3];
            smallText(ctx, game[0], right - w0, top, s, gameHovered ? 0xFFFFFFFF : 0xFF8A8A9A);
            smallText(ctx, game[1], right - w1, top + gameTimePitch(s), s, gameHovered ? 0xFFB0B0BC : 0xFF6A6A7A);
        }

        // the middle: the boxes (kept to the dial unless one is being typed in) on plates that light up under the
        // mouse or while typing, so they read as editable; the arrows; the day, or the name of the mark under the mouse
        var font = MinecraftClient.getInstance().textRenderer;
        boolean typing = focused(hourField) || focused(minuteField) || focused(tickField);
        if (!typing && (!String.valueOf(t).equals(tickShows)
            || !String.format(java.util.Locale.ROOT, "%02d", minuteOf(t)).equals(minuteShows))) {
            resync();
        }
        plate(ctx, hourField, 2, mouseX, mouseY);
        plate(ctx, minuteField, 2, mouseX, mouseY);
        ctx.drawText(font, ":", cx - font.getWidth(":") / 2, cy + HM_Y - 4, 0xFFB0B0BC, false);
        for (int hm = 0; hm < 2; hm++) {
            int ax = cx + (hm == 0 ? -HM_DX : HM_DX);
            arrow(ctx, ax, cy + UP_Y, true, mouseX, mouseY);
            arrow(ctx, ax, cy + DOWN_Y, false, mouseX, mouseY);
        }
        boolean day = Math.floorMod(t, DAY) < 12500 || Math.floorMod(t, DAY) > 23500;
        Component tc = plate(ctx, tickField, 11, mouseX, mouseY);
        if (tc != null) {
            ctx.fill(tc.x() - 11, tc.y() - 1, tc.x() - 1, tc.y() + 9, 0xFF101016);   // a bit of night for it to shine on
            GameArt.sunOrMoon(ctx, day, moonPhase(t), tc.x() - 6, tc.y() + 4, 8);
            if (!focused(tickField)) {   // the number, right-aligned (the field draws it only while typed in)
                String n = tickField.getText();
                ctx.drawText(font, n, tc.x() + tc.width() - 1 - font.getWidth(n), tc.y() + (tc.height() - 8) / 2,
                    0xFFE0E0E0, true);
            }
        }
        // no tooltip (it covered the dial while using it): the line under the boxes says what's under the mouse
        int mdx = mouseX - cx, mdy = mouseY - cy;
        int md2 = mdx * mdx + mdy * mdy;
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
        ctx.drawText(font, below, cx - font.getWidth(below) / 2, cy + DAY_LINE_Y, named ? 0xFFFFFFFF : 0xFF8A8A9A, false);
    }

    /** Weather icon {@code i} centred at ({@code wx}, {@code wy}) on a plate: lit if it's the weather now. */
    static void weatherIcon(OwoUIDrawContext ctx, int i, int wx, int wy, boolean now, boolean over) {
        int h = ICON / 2;
        ctx.fill(wx - h - 1, wy - h - 1, wx + h + 2, wy + h + 2, now ? 0xFF3A3A4A : over ? 0xFF2C2C38 : 0xFF1E1E26);
        if (now) ctx.fill(wx - h - 1, wy + h + 1, wx + h + 2, wy + h + 2, 0xFFFFD84A);
        int dim = now || over ? 0 : 0x55000000;   // the others a little darker
        switch (i) {
            case 0 -> {   // the sun and four rays
                disc(ctx, wx, wy, 2, 0xFFFFD84A);
                ctx.fill(wx, wy - 5, wx + 1, wy - 3, 0xFFFFD84A);
                ctx.fill(wx, wy + 4, wx + 1, wy + 6, 0xFFFFD84A);
                ctx.fill(wx - 5, wy, wx - 3, wy + 1, 0xFFFFD84A);
                ctx.fill(wx + 4, wy, wx + 6, wy + 1, 0xFFFFD84A);
            }
            case 1 -> {   // a grey cloud, three drops
                cloud(ctx, wx, wy - 2, 0xFFC8CCD6);
                for (int d = -3; d <= 3; d += 3) ctx.fill(wx + d, wy + 2 + Math.abs(d) / 3, wx + d + 1, wy + 4 + Math.abs(d) / 3, 0xFF6FA8FF);
            }
            default -> {  // a dark cloud and a bolt
                cloud(ctx, wx, wy - 2, 0xFF7A7F8C);
                ctx.fill(wx, wy + 1, wx + 2, wy + 2, 0xFFFFD84A);
                ctx.fill(wx - 1, wy + 2, wx + 1, wy + 3, 0xFFFFD84A);
                ctx.fill(wx, wy + 3, wx + 2, wy + 4, 0xFFFFD84A);
                ctx.fill(wx - 1, wy + 4, wx + 1, wy + 5, 0xFFFFD84A);
            }
        }
        if (dim != 0) ctx.fill(wx - h - 1, wy - h - 1, wx + h + 2, wy + h + 2, dim);
    }

    /**
     * Switch {@code i} centred at ({@code wx}, {@code wy}) on a plate, as the weather icons are: lit with a yellow
     * underline when its rule is on, dimmed when off (as the weather icons that aren't the weather now). The time's
     * is a clock, the weather's a cloud with a turning arrow.
     */
    static void flowIcon(OwoUIDrawContext ctx, int i, int wx, int wy, boolean on, boolean over) {
        int h = ICON / 2;
        ctx.fill(wx - h - 1, wy - h - 1, wx + h + 2, wy + h + 2, on ? 0xFF3A3A4A : over ? 0xFF2C2C38 : 0xFF1E1E26);
        if (on) ctx.fill(wx - h - 1, wy + h + 1, wx + h + 2, wy + h + 2, 0xFFFFD84A);
        if (i == 0) {   // a clock: a 9 px ring, hands at twelve and three
            int c = 0xFFE8ECF5;
            ctx.fill(wx - 2, wy - 4, wx + 3, wy - 3, c);
            ctx.fill(wx - 2, wy + 4, wx + 3, wy + 5, c);
            ctx.fill(wx - 4, wy - 2, wx - 3, wy + 3, c);
            ctx.fill(wx + 4, wy - 2, wx + 5, wy + 3, c);
            ctx.fill(wx - 3, wy - 3, wx - 2, wy - 2, c);
            ctx.fill(wx + 3, wy - 3, wx + 4, wy - 2, c);
            ctx.fill(wx - 3, wy + 3, wx - 2, wy + 4, c);
            ctx.fill(wx + 3, wy + 3, wx + 4, wy + 4, c);
            ctx.fill(wx, wy - 2, wx + 1, wy + 1, 0xFFFFD84A);
            ctx.fill(wx, wy, wx + 3, wy + 1, 0xFFFFD84A);
        } else {        // a cloud and an arrow turning under it
            cloud(ctx, wx, wy - 2, 0xFFC8CCD6);
            ctx.fill(wx - 3, wy + 3, wx + 3, wy + 4, 0xFF6FA8FF);
            ctx.fill(wx + 2, wy + 2, wx + 3, wy + 5, 0xFF6FA8FF);
            ctx.fill(wx - 4, wy + 2, wx - 3, wy + 3, 0xFF6FA8FF);
        }
        if (!on && !over) ctx.fill(wx - h - 1, wy - h - 1, wx + h + 2, wy + h + 2, 0x55000000);
    }

    /** The moon's phase (0 full .. 7) on the day of world time {@code time}, as the game counts it. */
    static int moonPhase(long time) {
        return (int) Math.floorMod(Math.floorDiv(time, DAY), 8L);
    }

    private static void cloud(OwoUIDrawContext ctx, int cx, int cy, int color) {
        disc(ctx, cx - 2, cy + 1, 2, color);
        disc(ctx, cx + 1, cy, 3, color);
        ctx.fill(cx - 4, cy + 1, cx + 5, cy + 3, color);
    }

    private static boolean focused(TextBoxComponent box) {
        return box != null && box.isFocused();
    }

    /** A ▲ or ▼ centred at ({@code ax}, {@code ay}), lit under the mouse. */
    private static void arrow(OwoUIDrawContext ctx, int ax, int ay, boolean up, int mouseX, int mouseY) {
        boolean over = Math.abs(mouseX - ax) <= ARROW_W / 2 && Math.abs(mouseY - ay) <= ARROW_H / 2 + 1;
        if (over) ctx.fill(ax - ARROW_W / 2, ay - ARROW_H / 2 - 1, ax + ARROW_W / 2 + 1, ay + ARROW_H / 2 + 2, 0xFF2C2C38);
        int color = over ? 0xFFFFD84A : 0xFF8A8A9A;
        for (int row = 0; row < 4; row++) {   // a 7-wide triangle, 4 rows
            int half = up ? row : 3 - row;
            int yy = ay - 2 + row;
            ctx.fill(ax - half, yy, ax + half + 1, yy + 1, color);
        }
    }

    /** The plate behind a box, {@code left} px wider on its left; returns the box as a component. */
    private static Component plate(OwoUIDrawContext ctx, TextBoxComponent box, int left, int mouseX, int mouseY) {
        if (box == null) return null;
        Component c = (Component) (Object) box;
        boolean typing = box.isFocused();
        boolean lit = typing || c.isInBoundingBox(mouseX, mouseY);
        int x0 = c.x() - left, x1 = c.x() + c.width() + 1, y0 = c.y() - 1, y1 = c.y() + c.height() + 1;
        ctx.fill(x0, y0, x1, y1, lit ? 0xFF2C2C38 : 0xFF1E1E26);
        ctx.fill(x0, y1 - 1, x1, y1, typing ? 0xFFFFD84A : lit ? 0xFF6A6A7A : 0xFF3A3A46);
        return c;
    }

    /**
     * Where the game time's two lines sit, relative to the component: {x0, y0, x1, y1}, right-aligned where the
     * weather's corner is, starting just under the ring's square (at its right the ring has curved away); null with
     * no world. For the harness too.
     */
    public int[] gameTimeBox() {
        String[] game = gameTimeLines();
        if (game == null) return null;
        float s = gameTimeScale(game);
        int w = Math.round(Math.max(font().getWidth(game[0]), font().getWidth(game[1])) * s);
        int right = Math.min(width - 1, width / 2 + SIZE / 2 + 6);
        int top = SIZE - 1;
        return new int[]{right - w, top, right, top + 2 * gameTimePitch(s)};
    }

    /**
     * The game time's text size: three-quarters while both lines are in the Latin font, whole otherwise — the unicode
     * font (the Korean "시간", the ⌛) loses strokes at three-quarters and reads wrong (시간 as 시긴).
     */
    public static float gameTimeScale(String[] game) {
        return GuiText.needsUnicodeFont(game[0]) || GuiText.needsUnicodeFont(game[1]) ? 1f : 0.75f;
    }

    /** The step from the first line to the second at text size {@code s}. */
    private static int gameTimePitch(float s) {
        return s < 1 ? 7 : 9;
    }

    /** Whether the game time's lines are clear of the ring (none of their box is within it). For the harness. */
    public boolean gameTimeClearOfRing() {
        int[] b = gameTimeBox();
        if (b == null) return true;
        double cx = width / 2.0, cy = SIZE / 2.0, r = radius() + 1;
        double nx = Math.max(b[0], Math.min(cx, b[2])), ny = Math.max(b[1], Math.min(cy, b[3]));   // nearest point
        return (nx - cx) * (nx - cx) + (ny - cy) * (ny - cy) > r * r;
    }

    /** The ring's colours for the world's weather now (rain and thunder fade in and out, as the sky does). */
    private int[] skyNow(float partialTicks) {
        var world = MinecraftClient.getInstance().world;
        if (world == null) return SKY;
        float rain = world.getRainGradient(partialTicks), thunder = world.getThunderGradient(partialTicks);
        float flash = world.getLightningTicksLeft() > 0 ? 1 : 0;
        int key = 1 + Math.round(rain * 32) * 66 + Math.round(thunder * 32) * 2 + (int) flash;
        if (rain <= 0 && thunder <= 0 && flash <= 0) return SKY;
        if (key != skyKey) {
            int[] made = new int[STEPS];
            for (int i = 0; i < STEPS; i++) made[i] = skyAt(i, rain, thunder, flash);
            sky = made;
            skyKey = key;
        }
        return sky;
    }

    /**
     * The ring's colour at step {@code i} under the weather: the game's own sky rule (ClientWorld.getSkyColor) —
     * rain takes it three-quarters of the way to a grey of its brightness × 0.6, thunder then to × 0.2, and a
     * lightning flash lifts it towards white.
     */
    /** The ring's colour at time {@code time} (its time of day) under the weather: the world panel's sky uses it. */
    public static int skyColorAt(long time, float rain, float thunder, float flash) {
        return skyAt((int) Math.floorMod(Math.round(angleOf(time) / (2 * Math.PI) * STEPS), (long) STEPS), rain, thunder, flash);
    }

    public static int skyAt(int i, float rain, float thunder, float flash) {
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

    /** The game time's two lines, "⌛ 619,700" and "8h 36m" (20 ticks a second); null with no world. */
    public static String[] gameTimeLines() {
        var world = MinecraftClient.getInstance().world;
        if (world == null) return null;
        long t = world.getTime();
        return new String[]{"⌛ " + String.format(java.util.Locale.ROOT, "%,d", t),
            GuiText.tr("gui.panel.world.dial.gametime.span", t / 72000, (t / 1200) % 60).getString()};
    }

    private static net.minecraft.client.font.TextRenderer font() {
        return MinecraftClient.getInstance().textRenderer;
    }

    private static void smallText(OwoUIDrawContext ctx, String text, int tx, int ty, float scale, int color) {
        ctx.getMatrices().push();
        ctx.getMatrices().translate(tx, ty, 0);
        ctx.getMatrices().scale(scale, scale, 1);
        ctx.drawText(font(), text, 0, 0, color, false);
        ctx.getMatrices().pop();
    }

    private static void disc(OwoUIDrawContext ctx, int cx, int cy, int r, int color) {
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
