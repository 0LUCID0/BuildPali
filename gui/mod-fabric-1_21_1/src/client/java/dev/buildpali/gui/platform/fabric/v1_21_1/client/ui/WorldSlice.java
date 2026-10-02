package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Component.FocusSource;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The world panel's rules as one picture: a cross-section of a world, sky over a plateau (Steve) and a lowland
 * (farmland, the bed), a cave, a storage room, a mine and, deepest, the command block. Each game rule is a thing in
 * it (the pool Steve could drown in, the phantom in the night sky, the creeper's crater...): drawn in colour when the
 * rule is on and grey when off, flipped by a click. A few things open their detail screen in the picture's place
 * instead (Steve: the building aids; the bed: spawn and sleep; the farmland and the snow: what grows; the mob mark:
 * the rest of the mob rules; the command block: the server's rules).
 * The sky is the clock: drawn live, coloured by the world's time and weather as the time dial's ring is, with the
 * sun and the moon on an arc over the land where the time puts them (they set behind the hills), stars at night and
 * rain when it rains. Dragging the sun or the moon along the arc sets the time of day (sent when let go); the weather
 * icons and the time's and the weather's own switches sit in the sky's corners, as on the dial; a click on the open
 * sky unfolds the dial above the picture for the minute, the ticks and winding through days (its corners then
 * belong to the dial). Hovering a thing outlines it and names it, with where it stands, on the line under the
 * picture.
 */
public final class WorldSlice extends BaseComponent {

    public static final int W = 136, H = 196, CAPTION = 11;
    private static final int SKY_H = 70, PLATEAU = 46, LOW = 70, CLIFF = 62, DAY = 24000;
    /** The sun's and the moon's arc: an ellipse over the land, noon at its top, sunrise left, sunset right. */
    private static final int ARC_CX = 68, ARC_CY = 66, ARC_RX = 60, ARC_RY = 58;

    /** A thing in the picture: where (relative to the picture), and the game rule it flips or "@drawer" it opens. */
    public record Spot(String id, int x, int y, int w, int h, String what) {
        public boolean drawer() {
            return what.startsWith("@");
        }
    }

    /** Drawn in this order (later on top); made by the art script with the textures under textures/gui/world_slice. */
    public static final List<Spot> SPOTS = List.of(
        new Spot("drown", 4, 37, 7, 7, "drowningDamage"),
        new Spot("steve", 16, 14, 16, 32, "@steve"),
        new Spot("freeze", 35, 31, 7, 7, "freezeDamage"),
        new Spot("fire_dmg", 43, 42, 10, 4, "fireDamage"),
        new Spot("fall", 54, 37, 7, 7, "fallDamage"),
        new Spot("regen", 36, 18, 21, 6, "naturalRegeneration"),
        new Spot("invuln", 58, 18, 7, 7, "buildpaliPlayerInvulnerability"),
        new Spot("vines", 63, 52, 8, 8, "doVinesSpread"),
        new Spot("insomnia", 80, 30, 7, 6, "doInsomnia"),
        new Spot("ticks", 66, 61, 24, 14, "@ticks"),
        new Spot("trample", 70, 48, 8, 7, "buildpaliDoTrampleFarmland"),
        new Spot("snow", 93, 66, 8, 4, "@snow"),
        new Spot("bed", 104, 62, 18, 8, "@bed"),
        new Spot("respawn", 125, 63, 8, 7, "doImmediateRespawn"),
        new Spot("lava", 4, 84, 8, 8, "lavaSourceConversion"),
        new Spot("fire_tick", 32, 77, 8, 18, "doFireTick"),
        new Spot("water", 44, 88, 5, 7, "waterSourceConversion"),
        new Spot("keep", 68, 97, 14, 11, "keepInventory"),
        new Spot("pearl", 88, 92, 8, 8, "enderPearlsVanishOnDeath"),
        new Spot("craft", 110, 99, 10, 9, "doLimitedCrafting"),
        new Spot("drops", 8, 128, 6, 5, "doTileDrops"),
        new Spot("gravity", 24, 118, 8, 8, "buildpaliDoBlockGravity"),
        new Spot("arrow", 42, 126, 9, 8, "projectilesCanBreakBlocks"),
        new Spot("cart", 60, 135, 10, 5, "doEntityDrops"),
        new Spot("creeper", 92, 119, 10, 24, "doMobSpawning"),
        new Spot("grief", 90, 143, 14, 4, "mobGriefing"),
        new Spot("loot", 108, 137, 7, 6, "doMobLoot"),
        new Spot("mobs", 104, 116, 5, 3, "@mobs"),
        new Spot("server", 62, 170, 12, 10, "@server"));

    /** BuildPali's own rules, named by the panel's lang file; the game's are named by its own ("gamerule.<name>"). */
    private static final Map<String, String> OWN_RULES = Map.of(
        "buildpaliDoBlockGravity", "gui.panel.world.rule.gravity",
        "buildpaliDoTrampleFarmland", "gui.panel.world.rule.trample",
        "buildpaliPlayerInvulnerability", "gui.panel.world.rule.invulnerable");

    private final Function<String, Boolean> ruleOn;
    private final Function<String, Integer> ruleNumber;
    private final BiConsumer<String, Boolean> setRule;
    private final Consumer<String> onDrawer;
    private final Supplier<String> openDrawer;
    private final java.util.function.LongConsumer onTime;
    private final Consumer<String> onWeather;
    private final Runnable onSky;
    private final java.util.function.BooleanSupplier dialOpen;
    /** A drag of the sun (0) or the moon (1), or -1; the time of day it's at; a time just set, until the world shows it. */
    private int dragging = -1;
    private int dragTod;
    private long pendingTime = -1, pendingSince;

    /**
     * {@code ruleOn}: where a rule stands (null: not known yet); {@code ruleNumber}: a number rule's value;
     * {@code setRule} flips one; {@code onDrawer} gets the drawer a thing opens; {@code openDrawer} says which is open.
     */
    public WorldSlice(Function<String, Boolean> ruleOn, Function<String, Integer> ruleNumber, BiConsumer<String, Boolean> setRule,
                      Consumer<String> onDrawer, Supplier<String> openDrawer, java.util.function.LongConsumer onTime,
                      Consumer<String> onWeather, Runnable onSky, java.util.function.BooleanSupplier dialOpen) {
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

    /** The picture's left edge, relative to the component (it's centred). */
    private int left() {
        return Math.max(0, (width - W) / 2);
    }

    private static Identifier tex(String name) {
        return Identifier.of("buildpali", "textures/gui/world_slice/" + name + ".png");
    }

    /** The name a rule or a drawer goes by on the caption line. */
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
        return s == null ? null : new int[]{left() + s.x() + s.w() / 2, s.y() + s.h() / 2};
    }

    /** Where the rule thing {@code id} flips stands (null: not known, or a drawer). */
    public Boolean spotOn(String id) {
        Spot s = spot(id);
        return s == null || s.drawer() ? null : ruleOn.apply(s.what());
    }

    // ── the sky clock ──

    private static long worldTime() {
        var world = MinecraftClient.getInstance().world;
        return world == null ? 6000 : Math.max(0, world.getTimeOfDay());
    }

    /** The time the sky shows: a drag, a time just set (until the world has it, 2 s at most), else the world's. */
    public long shownTime() {
        long world = worldTime();
        if (dragging >= 0) return Math.floorDiv(world, DAY) * DAY + dragTod;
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
        return new int[]{left() + p[0], p[1]};
    }

    /** Where the sun is at time of day {@code tod}, relative to the component (for the harness). */
    public int[] sunPointAt(int tod) {
        int[] p = onArc(tod);
        return new int[]{left() + p[0], p[1]};
    }

    private static int surface(double px) {
        return px < CLIFF ? PLATEAU : LOW;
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
        return new int[]{left() + p[0], p[1]};
    }

    /** Switch {@code i}'s middle, relative to the component (for the harness). */
    public int[] flowPoint(int i) {
        int[] p = flowAt(i);
        return new int[]{left() + p[0], p[1]};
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
        if (near(px, py, onArc(tod), 6)) return "sun";
        if (near(px, py, onArc(tod + DAY / 2), 6)) return "moon";
        return "sky";
    }

    /** A point of open sky (nothing on it), relative to the component: a click there unfolds the dial. For the harness. */
    public int[] skyPoint() {
        for (int py = 4; py < 40; py += 3) {
            for (int px = 30; px < 110; px += 3) {
                if ("sky".equals(skyAt(px, py)) && spotAt(left() + px, py) == null
                        && !near(px, py, onArc(Math.floorMod(shownTime(), DAY)), 10)
                        && !near(px, py, onArc(Math.floorMod(shownTime() + DAY / 2, DAY)), 10)) {
                    return new int[]{left() + px, py};
                }
            }
        }
        return new int[]{left() + W / 2, 4};
    }

    /** Focus on click brings the drag and the release here (owo sends those to the focused component). */
    @Override
    public boolean canFocus(FocusSource source) {
        return source == FocusSource.MOUSE_CLICK;
    }

    /** The thing at a point relative to the component, or null: the last drawn wins, a pixel of slack round each. */
    private Spot spotAt(double mx, double my) {
        double px = mx - left(), py = my;
        Spot hit = null;
        for (Spot s : SPOTS) {
            if (px >= s.x() - 1 && px < s.x() + s.w() + 1 && py >= s.y() - 1 && py < s.y() + s.h() + 1) hit = s;
        }
        return hit;
    }

    @Override
    public boolean onMouseDown(double mouseX, double mouseY, int button) {
        super.onMouseDown(mouseX, mouseY, button);
        if (button != 0) return false;
        Spot s = spotAt(mouseX, mouseY);
        String sky = s == null ? skyAt(mouseX - left(), mouseY) : null;
        if (s == null && sky == null) return false;
        if (sky != null) {
            switch (sky) {
                case "sun", "moon" -> {
                    dragging = sky.equals("sun") ? 0 : 1;
                    dragTod = (int) Math.floorMod(shownTime(), DAY);
                }
                case "w0", "w1", "w2" -> onWeather.accept(TimeDial.WEATHER[sky.charAt(1) - '0']);
                case "f0", "f1" -> {
                    String rule = TimeDial.FLOW[sky.charAt(1) - '0'];
                    setRule.accept(rule, !Boolean.FALSE.equals(ruleOn.apply(rule)) ? false : true);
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
        int tod = todAt(mouseX - left(), mouseY);
        dragTod = dragging == 0 ? tod : Math.floorMod(tod + DAY / 2, DAY);   // the moon is half a day from the sun
        return true;
    }

    @Override
    public boolean onMouseUp(double mouseX, double mouseY, int button) {
        super.onMouseUp(mouseX, mouseY, button);
        if (dragging < 0) return false;
        long time = Math.floorDiv(worldTime(), DAY) * DAY + dragTod;   // that time of the day shown
        dragging = -1;
        pendingTime = time;
        pendingSince = System.currentTimeMillis();
        onTime.accept(time);
        return true;
    }

    @Override
    public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
        int bx = x + left(), by = y;
        drawSky(ctx, bx, by, partialTicks);
        long tod = Math.floorMod(shownTime(), DAY);
        drawBodies(ctx, bx, by, tod);
        ctx.drawTexture(tex("bg"), bx, by, 0, 0, W, H, W, H);
        Spot hovered = isInBoundingBox(mouseX, mouseY) ? spotAt(mouseX - x, mouseY - y) : null;
        String skyHover = hovered == null && isInBoundingBox(mouseX, mouseY) ? skyAt(mouseX - bx, mouseY - by) : null;
        if (dragging >= 0) skyHover = dragging == 0 ? "sun" : "moon";
        String open = openDrawer.get();
        for (Spot s : SPOTS) {
            boolean lit = s.drawer() || Boolean.TRUE.equals(ruleOn.apply(s.what()));
            ctx.drawTexture(tex(s.id() + (lit ? "_on" : "_off")), bx + s.x(), by + s.y(), 0, 0, s.w(), s.h(), s.w(), s.h());
            if (s.drawer() && !"mobs".equals(s.id())) {   // a drawer's mark: a small ▾ by its top right
                int mx = bx + s.x() + s.w(), my = by + s.y() - 1;
                ctx.fill(mx - 2, my, mx + 3, my + 1, 0xFFE8E8F0);
                ctx.fill(mx - 1, my + 1, mx + 2, my + 2, 0xFFE8E8F0);
                ctx.fill(mx, my + 2, mx + 1, my + 3, 0xFFE8E8F0);
            }
            if (s.id().equals(open)) ctx.fill(bx + s.x(), by + s.y() + s.h() + 1, bx + s.x() + s.w(), by + s.y() + s.h() + 2, 0xFFFFD84A);
        }
        if (!dialOpen.getAsBoolean()) {   // the sky's corners: the weather, and the time's and the weather's own switches
            var world = MinecraftClient.getInstance().world;
            int now = world == null ? 0 : world.isThundering() ? 2 : world.isRaining() ? 1 : 0;
            for (int i = 0; i < 3; i++) {
                int[] p = weatherAt(i);
                TimeDial.weatherIcon(ctx, i, bx + p[0], by + p[1], i == now, ("w" + i).equals(skyHover));
            }
            for (int i = 0; i < 2; i++) {
                int[] p = flowAt(i);
                TimeDial.flowIcon(ctx, i, bx + p[0], by + p[1], !Boolean.FALSE.equals(ruleOn.apply(TimeDial.FLOW[i])), ("f" + i).equals(skyHover));
            }
        }
        if (hovered != null) {   // a white outline, a pixel out
            int x0 = bx + hovered.x() - 2, y0 = by + hovered.y() - 2, x1 = bx + hovered.x() + hovered.w() + 1, y1 = by + hovered.y() + hovered.h() + 1;
            ctx.fill(x0, y0, x1 + 1, y0 + 1, 0xFFFFFFFF);
            ctx.fill(x0, y1, x1 + 1, y1 + 1, 0xFFFFFFFF);
            ctx.fill(x0, y0, x0 + 1, y1, 0xFFFFFFFF);
            ctx.fill(x1, y0, x1 + 1, y1, 0xFFFFFFFF);
        }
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
        ctx.drawText(font, font.trimToWidth(line, width), x + left(), by + H + 2, color, false);
    }

    /**
     * The sun and the moon on their arc, drawn before the land so they set behind the hills; stars while the moon is
     * up and the sky is dark; rain streaks while it rains.
     */
    private void drawBodies(OwoUIDrawContext ctx, int bx, int by, long tod) {
        var world = MinecraftClient.getInstance().world;
        boolean night = tod > 12800 && tod < 23200;
        if (night) {
            for (int i = 0; i < 18; i++) {   // the same stars every frame
                int sx = (i * 53 + 17) % W, sy = (i * 29 + 5) % (SKY_H - 10);
                if (sy < surface(sx) - 3) ctx.fill(bx + sx, by + sy, bx + sx + 1, by + sy + 1, 0xCCE6E6FF);
            }
        }
        int[] sun = onArc(tod), moon = onArc(tod + DAY / 2);
        disc(ctx, bx + sun[0], by + sun[1], 5, 0x55FFE070);
        disc(ctx, bx + sun[0], by + sun[1], 3, 0xFFFFD84A);
        disc(ctx, bx + sun[0], by + sun[1], 1, 0xFFFFF4B8);
        disc(ctx, bx + moon[0], by + moon[1], 3, 0xFFE8ECF5);
        disc(ctx, bx + moon[0] + 2, by + moon[1] - 1, 2, 0xFF000000 | TimeDial.skyColorAt(tod, 0, 0, 0));   // a crescent
        float rain = world == null ? 0 : world.getRainGradient(0);
        if (rain > 0.2f) {
            long step = System.currentTimeMillis() / 60;
            for (int i = 0; i < 26; i++) {
                int rx = (int) Math.floorMod(i * 37 + step * 3 / 2 * (i % 3 + 1), (long) W);
                int ry = (int) Math.floorMod(i * 23 + step * (4 + i % 3), (long) SKY_H);
                if (ry + 3 < surface(rx)) ctx.fill(bx + rx, by + ry, bx + rx + 1, by + ry + 3, 0x887AA6FF);
            }
        }
    }

    private static void disc(OwoUIDrawContext ctx, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int hw = (int) Math.floor(Math.sqrt(r * r - dy * dy + 0.5));
            ctx.fill(cx - hw, cy + dy, cx + hw + 1, cy + dy + 1, color);
        }
    }

    /** The sky behind the picture, as the time dial colours its ring for the world's time and weather now. */
    private void drawSky(OwoUIDrawContext ctx, int bx, int by, float partialTicks) {
        var world = MinecraftClient.getInstance().world;
        long time = shownTime();
        float rain = world == null ? 0 : world.getRainGradient(partialTicks);
        float thunder = world == null ? 0 : world.getThunderGradient(partialTicks);
        float flash = world != null && world.getLightningTicksLeft() > 0 ? 1 : 0;
        int horizon = TimeDial.skyColorAt(time, rain, thunder, flash);
        for (int r = 0; r < SKY_H; r++) {
            double t = r / (double) (SKY_H - 1);
            ctx.fill(bx, by + r, bx + W, by + r + 1, 0xFF000000 | mix(darker(horizon), horizon, t));
        }
    }

    private static int darker(int c) {
        return (((c >> 16) & 0xFF) * 11 / 20 << 16) | (((c >> 8) & 0xFF) * 11 / 20 << 8) | ((c & 0xFF) * 11 / 20);
    }

    private static int mix(int a, int b, double t) {
        int r = (int) Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = (int) Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = (int) Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return (r << 16) | (g << 8) | bl;
    }
}
