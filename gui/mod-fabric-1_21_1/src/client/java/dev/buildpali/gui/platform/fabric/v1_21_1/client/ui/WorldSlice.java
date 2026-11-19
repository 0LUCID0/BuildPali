package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.core.Component.FocusSource;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.GameArt.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.SliceLayout.*;

import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.BooleanSupplier;
import java.util.function.LongConsumer;

/**
 * The world panel's rules as one picture: a cross-section of a world on a grid of blocks (8 x 20, 16 px each, as the
 * game's own), drawn with the game's own textures - its blocks (animated where the game animates them), its items
 * (with the thickness of a dropped item), its mobs (Steve and the creeper as little boxes, from their skins) and its
 * HUD's hearts. Sky over a plateau (Steve) and a lowland (farmland); under them one cave, zigzagging down from a mouth
 * at the cliff's foot - a cave by the plateau (lava, the campfire, a dead bush), a nook (the chest, the bed), a mine
 * (the creeper, a minecart on its rail) and, deepest, a chamber (the command block). Every level is three blocks tall
 * (things on its floor, two blocks of air over them) and every air cell reaches the sky; vines on the back wall are
 * the ladders between the levels. Behind the cave's air is a second layer of blocks, darker, shadowed by the front.
 * <p>
 * Each game rule is a thing in it - the water Steve could drown in, the phantom, the chest that keeps the inventory,
 * the creeper's crater... - drawn in its colours when the rule is on and dimmed when off, flipped by a click. A few
 * things open their detail screen instead (Steve, the bed, the farmland and the snow, the mob mark, the command block).
 * The sky is the clock: coloured by the world's time and weather as the time dial's ring is, the game's sun and moon
 * (in its phase) on an arc over the land; dragging them sets the time; the weather and the time's and the weather's
 * own switches sit in its corners; a click on the open sky opens the dial. Hovering a thing outlines it and names it.
 */
public final class WorldSlice extends BaseComponent {

    public static final int W = COLS * CELL, H = ROWS * CELL, CAPTION = 11;
    private static final int DAY = 24000;
    /** The things in the picture (see {@link SliceLayout#SPOTS}). */
    public static final List<Spot> SPOTS = SliceLayout.SPOTS;
    /** The sun's and the moon's arc: an ellipse over the land, noon at its top, sunrise left, sunset right. */
    private static final int ARC_CX = W / 2, ARC_CY = 92, ARC_RX = 58, ARC_RY = 84;


    /** BuildPali's own rules, named by the panel's lang file; the game's are named by its own ("gamerule.<name>"). */
    private static final Map<String, String> OWN_RULES = Map.of(
        "buildpaliDoBlockGravity", "gui.panel.world.rule.gravity",
        "buildpaliDoTrampleFarmland", "gui.panel.world.rule.trample",
        "buildpaliPlayerInvulnerability", "gui.panel.world.rule.invulnerable");


    // ── state ──

    private final Function<String, Boolean> ruleOn;
    private final Function<String, Integer> ruleNumber;
    private final BiConsumer<String, Boolean> setRule;
    private final Consumer<String> onDrawer;
    private final Supplier<String> openDrawer;
    private final LongConsumer onTime;
    private final Consumer<String> onWeather;
    private final Runnable onSky;
    private final BooleanSupplier dialOpen;
    /** A drag of the sun (0) or the moon (1), or -1; the time of day it's at; a time just set, until the world shows it. */
    private int dragging = -1;
    private long dragTime;
    private double dragLastTod;
    private boolean dragMoved;
    private long pendingTime = -1, pendingSince;

    /**
     * {@code ruleOn}: where a rule stands (null: not known yet); {@code ruleNumber}: a number rule's value;
     * {@code setRule} flips one; {@code onDrawer} gets the screen a thing opens; {@code openDrawer} says which is open.
     */
    public WorldSlice(Function<String, Boolean> ruleOn, Function<String, Integer> ruleNumber, BiConsumer<String, Boolean> setRule,
                      Consumer<String> onDrawer, Supplier<String> openDrawer, LongConsumer onTime,
                      Consumer<String> onWeather, Runnable onSky, BooleanSupplier dialOpen) {
        this.onTime = onTime;
        this.onWeather = onWeather;
        this.onSky = onSky;
        this.dialOpen = dialOpen;
        this.ruleOn = ruleOn;
        this.ruleNumber = ruleNumber;
        this.setRule = setRule;
        this.onDrawer = onDrawer;
        this.openDrawer = openDrawer;
        this.sizing(Sizing.fill(100), Sizing.fixed(H + CAPTION));
    }

    private int lastSizedH = H + CAPTION;

    /** Integer pixel size of one block cell (snapped in [8..CELL] to avoid fractional-scale atlas seam lines). */
    private int cellPx() {
        if (width <= 0 || width >= W) return CELL;
        return Math.max(8, Math.min(CELL, width / COLS));
    }

    /** Responsive scale factor: exact {@code cellPx() / 16f} so every block lands on integer pixels. */
    private float scale() {
        return cellPx() / (float) CELL;
    }

    private int drawnW() {
        return COLS * cellPx();
    }

    private int drawnH() {
        return ROWS * cellPx();
    }

    /** Converts picture-space coordinates to component-relative coordinates (accounting for responsive scale). */
    private int[] toComponent(int px, int py) {
        float s = scale();
        return new int[]{left() + Math.round(px * s), Math.round(py * s)};
    }

    /** The picture's left edge, relative to the component (centred for the actual drawn width). */
    private int left() {
        return Math.max(0, (width - drawnW()) / 2);
    }

    /** The name a rule or a screen goes by on the caption line. */
    public static String labelKey(Spot s) {
        if (s.drawer()) return "gui.panel.world.slice." + s.id();
        return OWN_RULES.getOrDefault(s.what(), "gamerule." + s.what());
    }

    private static Spot spot(String id) {
        for (Spot s : SPOTS) if (s.id().equals(id)) return s;
        return null;
    }

    /** The thing that flips {@code rule}, or null. */
    public static Spot spotForRule(String rule) {
        for (Spot s : SPOTS) if (s.what().equals(rule)) return s;
        return null;
    }

    /** The middle of thing {@code id}, relative to the component (for the harness), or null. */
    public int[] spotPoint(String id) {
        Spot s = spot(id);
        return s == null ? null : toComponent(s.x() + s.w() / 2, s.y() + s.h() / 2);
    }

    /** Where the rule thing {@code id} flips stands (null: not known, or a screen). */
    public Boolean spotOn(String id) {
        Spot s = spot(id);
        return s == null || s.drawer() ? null : ruleOn.apply(s.what());
    }

    private boolean lit(String id) {
        Spot s = spot(id);
        return s == null || s.drawer() || Boolean.TRUE.equals(ruleOn.apply(s.what()));
    }

    private float[] col(String id) {
        return lit(id) ? ON : OFF;
    }

    // ── the sky clock ──

    private static long worldTime() {
        var world = MinecraftClient.getInstance().world;
        return world == null ? 6000 : Math.max(0, world.getTimeOfDay());
    }

    /** The time the sky shows: a drag, a time just set (until the world has it, 2 s at most), else the world's. */
    public long shownTime() {
        long world = worldTime();
        if (dragging >= 0) return dragTime;
        if (pendingTime >= 0) {
            if (Math.abs(world - pendingTime) > 200 && System.currentTimeMillis() - pendingSince < 2000) return pendingTime;
            pendingTime = -1;
        }
        return world;
    }

    /** Where on the arc (relative to the picture) a body at time of day {@code tod} is: the sun's, or the moon's at tod - 12000. */
    private static int[] onArc(double tod) {
        double a = (tod - 6000) / DAY * 2 * Math.PI;
        return new int[]{(int) Math.round(ARC_CX + ARC_RX * Math.sin(a)), (int) Math.round(ARC_CY - ARC_RY * Math.cos(a))};
    }

    /** The time of day the sun would have at a point relative to the picture (the moon: 12000 more). */
    private static int todAt(double px, double py) {
        double a = Math.atan2((px - ARC_CX) / ARC_RX, -(py - ARC_CY) / ARC_RY);
        int tod = (int) Math.round(a / (2 * Math.PI) * DAY + 6000);
        return Math.floorMod(Math.round(tod / 100f) * 100, DAY);
    }

    /** The sun's middle now, relative to the component (for the harness). */
    public int[] sunPoint() {
        int[] p = onArc(Math.floorMod(shownTime(), DAY));
        return toComponent(p[0], p[1]);
    }

    /** Where the sun is at time of day {@code tod}, relative to the component (for the harness). */
    public int[] sunPointAt(int tod) {
        int[] p = onArc(tod);
        return toComponent(p[0], p[1]);
    }

    /** The sky's bottom at x (relative to the picture): the plateau's or the lowland's grass. */
    private static int surface(double px) {
        return (px < CLIFF * B ? PLATEAU : LOW) * B;
    }

    /** The middle of weather icon {@code i} in the sky's top right (an L, as on the dial), relative to the picture. */
    private static int[] weatherAt(int i) {
        int r = W - 2 - TimeDial.ICON / 2, step = TimeDial.ICON + 3;
        return switch (i) {
            case 0 -> new int[]{r - step, 2 + TimeDial.ICON / 2};
            case 1 -> new int[]{r, 2 + TimeDial.ICON / 2};
            default -> new int[]{r, 2 + TimeDial.ICON / 2 + step};
        };
    }

    /** The middle of switch {@code i} (the time flows, the weather changes) in the sky's top left, relative to the picture. */
    private static int[] flowAt(int i) {
        return new int[]{2 + TimeDial.ICON / 2 + i * (TimeDial.ICON + 3), 2 + TimeDial.ICON / 2};
    }

    /** Weather icon {@code i}'s middle, relative to the component (for the harness). */
    public int[] weatherPoint(int i) {
        int[] p = weatherAt(i);
        return toComponent(p[0], p[1]);
    }

    /** Switch {@code i}'s middle, relative to the component (for the harness). */
    public int[] flowPoint(int i) {
        int[] p = flowAt(i);
        return toComponent(p[0], p[1]);
    }

    private static boolean near(double px, double py, int[] p, double r) {
        return Math.abs(px - p[0]) <= r && Math.abs(py - p[1]) <= r;
    }

    /** What part of the sky is at a point relative to the picture: "sun", "moon", "w0".."w2", "f0", "f1", "sky", or null. */
    private String skyAt(double px, double py) {
        if (px < 0 || px >= W || py < 0 || py >= surface(px)) return null;
        if (!dialOpen.getAsBoolean()) {
            for (int i = 0; i < 3; i++) if (near(px, py, weatherAt(i), TimeDial.ICON / 2.0 + 1)) return "w" + i;
            for (int i = 0; i < 2; i++) if (near(px, py, flowAt(i), TimeDial.ICON / 2.0 + 1)) return "f" + i;
        }
        long tod = Math.floorMod(shownTime(), DAY);
        if (near(px, py, onArc(tod), 7)) return "sun";
        if (near(px, py, onArc(tod + DAY / 2), 7)) return "moon";
        return "sky";
    }

    /** A point of open sky (nothing on it), relative to the component: a click there opens the dial. For the harness. */
    public int[] skyPoint() {
        for (int py = 4; py < 60; py += 3) {
            for (int px = 30; px < 110; px += 3) {
                if ("sky".equals(skyAt(px, py)) && spotAtPic(px, py) == null
                        && !near(px, py, onArc(Math.floorMod(shownTime(), DAY)), 11)
                        && !near(px, py, onArc(Math.floorMod(shownTime() + DAY / 2, DAY)), 11)) {
                    return toComponent(px, py);
                }
            }
        }
        return toComponent(W / 2, 4);
    }

    /** Focus on click brings the drag and the release here (owo sends those to the focused component). */
    @Override
    public boolean canFocus(FocusSource source) {
        return source == FocusSource.MOUSE_CLICK;
    }

    /** The thing at a point in picture-space (0..W, 0..H), or null: the last listed wins. */
    private Spot spotAtPic(double px, double py) {
        Spot hit = null;
        for (Spot s : SPOTS) {
            if (px >= s.x() && px < s.x() + s.w() && py >= s.y() && py < s.y() + s.h()) hit = s;
        }
        return hit;
    }

    /** The thing at a point relative to the component, or null: the last listed wins. */
    private Spot spotAt(double mx, double my) {
        float s = scale();
        return spotAtPic((mx - left()) / s, my / s);
    }

    @Override
    public boolean onMouseDown(double mouseX, double mouseY, int button) {
        super.onMouseDown(mouseX, mouseY, button);
        if (button != 0) return false;
        float sc = scale();
        double px = (mouseX - left()) / sc, py = mouseY / sc;
        String sky = skyAt(px, py);
        // the sky's icons and its sun and moon come first (a thing can sit in the sky's cells too)
        boolean skyThing = sky != null && !sky.equals("sky");
        Spot s = skyThing ? null : spotAtPic(px, py);
        if (s == null && sky == null) return false;
        if (s == null) {
            switch (sky) {
                case "sun", "moon" -> {
                    dragTime = shownTime();   // capture the current world time while shownTime() still reads the world (dragging < 0)
                    dragLastTod = Math.floorMod(dragTime, DAY);
                    dragging = sky.equals("sun") ? 0 : 1;
                    dragMoved = false;
                }
                case "w0", "w1", "w2" -> onWeather.accept(TimeDial.WEATHER[sky.charAt(1) - '0']);
                case "f0", "f1" -> {
                    String rule = TimeDial.FLOW[sky.charAt(1) - '0'];
                    setRule.accept(rule, Boolean.FALSE.equals(ruleOn.apply(rule)));
                }
                default -> onSky.run();
            }
            return true;
        }
        if (s.drawer()) onDrawer.accept(s.id());
        else setRule.accept(s.what(), !Boolean.TRUE.equals(ruleOn.apply(s.what())));
        return true;
    }

    @Override
    public boolean onMouseDrag(double mouseX, double mouseY, double deltaX, double deltaY, int button) {
        super.onMouseDrag(mouseX, mouseY, deltaX, deltaY, button);
        if (dragging < 0) return false;
        float sc = scale();
        int raw = todAt((mouseX - left()) / sc, mouseY / sc);
        double eff = dragging == 0 ? raw : Math.floorMod(raw + DAY / 2, DAY);   // the moon is half a day from the sun
        double step = eff - dragLastTod;   // wind the whole world time, the short way round, clamped so it never falls below 0
        if (step > DAY / 2.0) step -= DAY;
        if (step < -DAY / 2.0) step += DAY;
        dragTime = Math.max(0, Math.min(TimeDial.MAX_TIME, dragTime + Math.round(step)));
        dragLastTod = eff;
        dragMoved = true;
        return true;
    }

    @Override
    public boolean onMouseUp(double mouseX, double mouseY, int button) {
        super.onMouseUp(mouseX, mouseY, button);
        if (dragging < 0) return false;
        boolean moved = dragMoved;
        dragging = -1;
        dragMoved = false;
        if (!moved) return true;   // a click alone doesn't set the time; only dragging the sun or moon does
        long time = dragTime;   // the wound time, already clamped to [0, MAX_TIME]
        pendingTime = time;
        pendingSince = System.currentTimeMillis();
        onTime.accept(time);
        return true;
    }

    // ── drawing ──

    @Override
    public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
        int targetH = drawnH() + CAPTION;
        if (width > 0 && targetH != lastSizedH) {
            lastSizedH = targetH;
            this.verticalSizing(Sizing.fixed(targetH));
        }
        float sc = scale();
        int bx = x + left(), by = y;
        long tod = Math.floorMod(shownTime(), DAY);
        Spot hovered = null;
        String skyHover = null;
        if (isInBoundingBox(mouseX, mouseY)) {
            double px = (mouseX - bx) / sc, py = (mouseY - by) / sc;
            skyHover = skyAt(px, py);
            if (skyHover == null || skyHover.equals("sky")) hovered = spotAtPic(px, py);
            if (hovered != null) skyHover = null;
        }
        if (dragging >= 0) {
            skyHover = dragging == 0 ? "sun" : "moon";
            hovered = null;
        }
        var matrices = ctx.getMatrices();
        matrices.push();
        matrices.translate(bx, by, 0);
        if (sc < 1f) matrices.scale(sc, sc, 1f);
        // an opaque base under the whole picture: translucent blocks (water) must blend with this, never the live world behind the GUI
        ctx.fill(0, 0, W, H, 0xFF0E1433);
        drawSky(ctx, 0, 0, partialTicks);
        drawBodies(ctx, 0, 0, tod);
        drawGround(ctx, 0, 0);
        drawThings(ctx, 0, 0);
        String open = openDrawer.get();
        for (Spot s : SPOTS) {   // a screen's mark: a small ▾ by its top right (the mob mark is one itself)
            if (!s.drawer() || s.id().equals("mobs") || s.id().equals("snow")) continue;
            int mx = s.x() + s.w() - 3, my = s.y() + 1;
            ctx.fill(mx - 2, my, mx + 3, my + 1, 0xFFE8E8F0);
            ctx.fill(mx - 1, my + 1, mx + 2, my + 2, 0xFFE8E8F0);
            ctx.fill(mx, my + 2, mx + 1, my + 3, 0xFFE8E8F0);
        }
        if (!dialOpen.getAsBoolean()) {   // the sky's corners: the weather, and the time's and the weather's own switches
            var world = MinecraftClient.getInstance().world;
            int now = world == null ? 0 : world.isThundering() ? 2 : world.isRaining() ? 1 : 0;
            for (int i = 0; i < 3; i++) {
                int[] p = weatherAt(i);
                TimeDial.weatherIcon(ctx, i, p[0], p[1], i == now, ("w" + i).equals(skyHover));
            }
            for (int i = 0; i < 2; i++) {
                int[] p = flowAt(i);
                TimeDial.flowIcon(ctx, i, p[0], p[1], !Boolean.FALSE.equals(ruleOn.apply(TimeDial.FLOW[i])), ("f" + i).equals(skyHover));
            }
        }
        if (hovered != null) {   // a white outline round its cells
            int x0 = hovered.x() - 1, y0 = hovered.y() - 1, x1 = hovered.x() + hovered.w(), y1 = hovered.y() + hovered.h();
            ctx.fill(x0, y0, x1 + 1, y0 + 1, 0xFFFFFFFF);
            ctx.fill(x0, y1, x1 + 1, y1 + 1, 0xFFFFFFFF);
            ctx.fill(x0, y0, x0 + 1, y1, 0xFFFFFFFF);
            ctx.fill(x1, y0, x1 + 1, y1, 0xFFFFFFFF);
        }
        // Seal FBO alpha to 1.0 so translucent sprites (water_still) and shadow fills never let the live world bleed through
        sealOpaqueAlpha(ctx, 0, 0, W, H);
        matrices.pop();
        var font = MinecraftClient.getInstance().textRenderer;
        String line;
        int color = 0xFFFFFFFF;
        if (hovered == null && skyHover != null) {
            line = switch (skyHover) {
                case "sun", "moon" -> TimeDial.clock(shownTime()) + (dragging >= 0 ? ""
                    : " · " + Text.translatable("gui.panel.world.slice.drag_time").getString());
                case "w0", "w1", "w2" -> Text.translatable(TimeDial.WEATHER_KEYS[skyHover.charAt(1) - '0']).getString();
                case "f0", "f1" -> {
                    int i = skyHover.charAt(1) - '0';
                    yield Text.translatable(TimeDial.FLOW_KEYS[i]).getString() + " · " + Text.translatable(
                        !Boolean.FALSE.equals(ruleOn.apply(TimeDial.FLOW[i])) ? "gui.panel.world.dial.on" : "gui.panel.world.dial.off").getString();
                }
                default -> TimeDial.clock(shownTime()) + " · " + Text.translatable(dialOpen.getAsBoolean()
                    ? "gui.panel.world.slice.fold_dial" : "gui.panel.world.slice.unfold_dial").getString();
            };
        } else if (hovered == null) {
            line = TimeDial.clock(shownTime()) + " · " + Text.translatable("gui.panel.world.slice.hint").getString();
            color = 0xFF8A8A9A;
        } else if (hovered.drawer()) {
            line = Text.translatable(labelKey(hovered)).getString() + " · " + Text.translatable(
                hovered.id().equals(open) ? "gui.panel.world.slice.fold" : "gui.panel.world.slice.unfold").getString();
        } else {
            Boolean on = ruleOn.apply(hovered.what());
            Integer n = ruleNumber.apply(hovered.what());   // a number rule's value (null for an on/off rule)
            String state = on == null ? "…" : Text.translatable(on ? "gui.panel.world.dial.on" : "gui.panel.world.dial.off").getString();
            line = Text.translatable(labelKey(hovered)).getString() + " · " + state + (n != null ? " (" + n + ")" : "");
        }
        String shown = font.trimToWidth(line, width);
        if (isInBoundingBox(mouseX, mouseY)) {
            // float the caption by the cursor, over a dark strip, so it stays visible even when the tall picture is scrolled past the panel's edge
            int tw = font.getWidth(shown);
            int tx = Math.max(x + 1, Math.min(mouseX + 8, x + width - tw - 2));
            int ty = Math.max(y + 1, Math.min(mouseY + 10, y + H + CAPTION - 10));
            ctx.fill(tx - 2, ty - 2, tx + tw + 2, ty + 10, 0xD0000000);
            ctx.drawText(font, shown, tx, ty, color, false);
        } else {
            ctx.drawText(font, shown, x + left(), by + drawnH() + 2, color, false);
        }
    }

    /** The sky behind the land, as the time dial colours its ring for the world's time and weather now. */
    private void drawSky(OwoUIDrawContext ctx, int bx, int by, float partialTicks) {
        var world = MinecraftClient.getInstance().world;
        long time = shownTime();
        float rain = world == null ? 0 : world.getRainGradient(partialTicks);
        float thunder = world == null ? 0 : world.getThunderGradient(partialTicks);
        float flash = world != null && world.getLightningTicksLeft() > 0 ? 1 : 0;
        int horizon = TimeDial.skyColorAt(time, rain, thunder, flash);
        int skyH = LOW * B;
        ctx.fillGradient(bx, by, bx + W, by + skyH, 0xFF000000 | darker(horizon), 0xFF000000 | horizon);
    }

    /**
     * The game's sun and moon (in its phase) on their arc, drawn before the land so they set behind the hills; stars
     * while the moon is up and the sky is dark; rain while it rains.
     */
    private void drawBodies(OwoUIDrawContext ctx, int bx, int by, long tod) {
        var world = MinecraftClient.getInstance().world;
        if (tod > 12800 && tod < 23200) {
            for (int i = 0; i < 22; i++) {   // the same stars every frame
                int sx = (i * 53 + 17) % W, sy = (i * 29 + 5) % (LOW * B - 10);
                if (sy < surface(sx) - 3) ctx.fill(bx + sx, by + sy, bx + sx + 1, by + sy + 1, 0xCCE6E6FF);
            }
        }
        int[] sun = onArc(tod), moon = onArc(tod + DAY / 2);
        int phase = TimeDial.moonPhase(shownTime());   // the day shown (a time just set may be another day's)
        sunOrMoon(ctx, true, phase, bx + sun[0], by + sun[1], 12);
        sunOrMoon(ctx, false, phase, bx + moon[0], by + moon[1], 12);
        float rain = world == null ? 0 : world.getRainGradient(0);
        if (rain > 0.2f) {
            long step = System.currentTimeMillis() / 60;
            for (int i = 0; i < 30; i++) {
                int rx = (int) Math.floorMod(i * 37 + step * 3 / 2 * (i % 3 + 1), (long) W);
                int ry = (int) Math.floorMod(i * 23 + step * (4 + i % 3), (long) (LOW * B));
                if (ry + 3 < surface(rx)) ctx.fill(bx + rx, by + ry, bx + rx + 1, by + ry + 3, 0x887AA6FF);
            }
        }
    }

    /** The land: the front layer of blocks; behind the cave's air, the back layer (darker) in the front's shadow, and the vines. */
    private void drawGround(OwoUIDrawContext ctx, int bx, int by) {
        float[] back = {0.42f, 0.42f, 0.42f};
        for (int c = 0; c < COLS; c++) {
            for (int r = 0; r < ROWS; r++) {
                String g = ground(c, r);
                if (g == null) continue;
                int px = bx + c * B, py = by + r * B;
                if (cave(c, r)) {
                    String b = r <= top(c) + 1 ? "dirt" : r < 16 ? "stone" : "deepslate";
                    block(ctx, b, px, py, back);
                    for (int k = 0; k < 4; k++) {   // where a block of the front layer meets it, its shadow
                        int a = (110 - k * 28) << 24;
                        if (solid(c, r - 1)) ctx.fill(px, py + k, px + B, py + k + 1, a);
                        if (solid(c - 1, r)) ctx.fill(px + k, py, px + k + 1, py + B, a);
                        if (solid(c + 1, r)) ctx.fill(px + B - 1 - k, py, px + B - k, py + B, a);
                    }
                    continue;
                }
                if (g.equals("grass_block_side")) {
                    block(ctx, "grass_block_side", px, py, ON);
                    block(ctx, "grass_block_side_overlay", px, py, GRASS);
                } else {
                    block(ctx, g, px, py, ON);
                }
            }
        }
        float[] vine = col("vines");
        float[] onWall = {FOLIAGE[0] * 0.72f * vine[0], FOLIAGE[1] * 0.72f * vine[1], FOLIAGE[2] * 0.72f * vine[2]};
        for (int[] v : VINES) block(ctx, "vine", bx + v[0] * B, by + v[1] * B, onWall);
    }

    /** What's in the picture, each at its cells, dimmed when its rule is off. */
    private void drawThings(OwoUIDrawContext ctx, int bx, int by) {
        // the sky: the HUD's hearts, the totem, the phantom
        float[] regen = col("regen");
        for (int k = 0; k < 4; k++) {
            gui(ctx, "hud/heart/container", bx + k * 8, by + B + 3, 9, 9, regen);
            gui(ctx, "hud/heart/full", bx + k * 8, by + B + 3, 9, 9, regen);
        }
        item(ctx, "totem_of_undying", bx + 2 * B, by + B, 16, col("invuln"));
        phantom(ctx, bx + 5 * B + 1, by + B + 4, col("insomnia"));
        // the plateau: water in the ground (and the air it takes), Steve, powder snow, fire, the feather of a fall
        float[] drown = mul(WATER, col("drown"));
        block(ctx, "blue_ice", bx, by + PLATEAU * B, drown);   // opaque backing block: water_still is translucent and would otherwise show the live world through the GUI
        block(ctx, "water_still", bx, by + PLATEAU * B, drown);
        gui(ctx, "hud/air", bx + 3, by + 3 * B + 3, 9, 9, col("drown"));
        steve(ctx, bx + B - 1, by + 2 * B - 2, ON);
        block(ctx, "powder_snow", bx + 2 * B, by + 3 * B, col("freeze"));
        block(ctx, "fire_0", bx + 3 * B, by + 3 * B, col("fire_dmg"));
        floating(ctx, "item/feather", bx + 3 * B, by + 2 * B, null, col("fall"));
        // the lowland: boots over wheat on farmland, a snow layer
        floating(ctx, "item/leather_boots", bx + 6 * B, by + 4 * B, LEATHER, col("trample"));
        block(ctx, "wheat_stage7", bx + 6 * B, by + 5 * B, ON);
        texture(ctx, "block/farmland_moist", bx + 6 * B, by + LOW * B, 16, 2, 0, 0, 16, 2, 16, 16, ON);   // the farmland's top
        texture(ctx, "block/snow", bx + 7 * B, by + LOW * B - 2, 16, 2, 0, 0, 16, 2, 16, 16, ON);
        // the cave by the plateau: dripstone over a lava pit, the campfire, the dead bush (and flint and steel)
        block(ctx, "lava_still", bx, by + 9 * B, col("lava"));
        block(ctx, "dripstone_block", bx, by + 6 * B, ON);
        block(ctx, "pointed_dripstone_down_tip", bx, by + 7 * B, ON);
        block(ctx, "campfire_fire", bx + 2 * B, by + 8 * B, ON);
        texture(ctx, "block/campfire_log", bx + 2 * B, by + 8 * B + 9, 16, 3, 0, 4, 16, 3, 16, 16, ON);
        texture(ctx, "block/campfire_log", bx + 2 * B, by + 8 * B + 12, 16, 4, 0, 0, 16, 4, 16, 16, ON);
        block(ctx, "dead_bush", bx + 3 * B, by + 8 * B, col("fire_tick"));
        floating(ctx, "item/flint_and_steel", bx + 3 * B, by + 7 * B, null, col("fire_tick"));
        // the nook: the chest, the bed (the ender pearl dropped on it)
        chest(ctx, bx + 5 * B + 1, by + 10 * B + 1, col("keep"));
        bed(ctx, bx + 6 * B, by + 11 * B - 9);
        // the ender pearl over the bed, inside its own cell (6, 9), its shadow on the blanket
        ctx.fill(bx + 6 * B + 3, by + 11 * B - 10, bx + 7 * B - 3, by + 11 * B - 9, 0x5A000000);
        itemDepth(ctx, "item/ender_pearl", bx + 6 * B + 2, by + 9 * B + 2, 12, null, col("pearl"));
        // the mine: falling sand from the ceiling's pocket, a breaking block and its drop, an arrow in stone, the
        // minecart on its rail, a water pit, the creeper and its crater, gunpowder in the dip
        block(ctx, "sand", bx + B, by + 11 * B, col("gravity"));
        block(ctx, "stone", bx + B, by + 14 * B, ON);
        texture(ctx, "block/destroy_stage_6", bx + B, by + 14 * B, 16, 16, 0, 0, 16, 16, 16, 16, ON);
        dropped(ctx, "block/cobblestone", bx + 2 * B, by + 15 * B, 8, col("drops"));
        block(ctx, "stone", bx + 3 * B, by + 14 * B, ON);
        itemDepth(ctx, "item/arrow", bx + 3 * B + 2, by + 13 * B + 7, 12, null, col("arrow"));
        rail(ctx, bx + 4 * B, by + 15 * B - 3);
        minecart(ctx, bx + 4 * B - 1, by + 15 * B - 3 - 9, col("cart"));
        float[] pool = mul(WATER, col("water"));
        // an opaque backing block in the same sprite layer: water_still is translucent and would otherwise show the live world through the GUI
        block(ctx, "blue_ice", bx + 5 * B, by + 15 * B, pool);
        block(ctx, "water_still", bx + 5 * B, by + 15 * B, pool);
        creeper(ctx, bx + 6 * B + 3, by + 15 * B - 28, col("creeper"));
        ctx.fill(bx + 6 * B, by + 15 * B, bx + 7 * B, by + 15 * B + 4, lit("grief") ? 0xFF100C08 : 0x66100C08);   // the crater
        dropped(ctx, "item/gunpowder", bx + 7 * B, by + 16 * B, 12, col("loot"));
        int mx = bx + 7 * B + 8, my = by + 12 * B + 5;   // the mob mark: a ▾ (the rest of the mob rules)
        ctx.fill(mx - 3, my, mx + 4, my + 1, 0xFFE8E8F0);
        ctx.fill(mx - 2, my + 1, mx + 3, my + 2, 0xFFE8E8F0);
        ctx.fill(mx - 1, my + 2, mx + 2, my + 3, 0xFFE8E8F0);
        ctx.fill(mx, my + 3, mx + 1, my + 4, 0xFFE8E8F0);
        // the deep chamber: the command block, the crafting table, the respawn anchor
        block(ctx, "command_block_front", bx + 2 * B, by + 18 * B, ON);
        block(ctx, "crafting_table_front", bx + 3 * B, by + 18 * B, col("craft"));
        block(ctx, "respawn_anchor_side4", bx + 4 * B, by + 18 * B, col("respawn"));
    }
}
