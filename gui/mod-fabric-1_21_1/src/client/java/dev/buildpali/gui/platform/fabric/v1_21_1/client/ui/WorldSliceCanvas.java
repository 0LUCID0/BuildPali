package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.LongConsumer;
import java.util.function.Supplier;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.GameArt.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.SliceLayout.*;

/**
 * Pure {@link DrawContext} port of BuildPali's interactive World cross-section diorama ({@code WorldSlice}):
 * 8x20 block cross-section (128x320 px + 11 px caption) rendered using authentic Minecraft block/entity/HUD
 * art inside an offscreen framebuffer, with interactive hover, rule toggling, detail drawers, and sky/time drag.
 */
public final class WorldSliceCanvas {

    public static final int W = COLS * CELL;
    public static final int H = ROWS * CELL;
    public static final int TOTAL_H = H;
    private static final int DAY = 24000;
    public static final List<Spot> SPOTS = SliceLayout.SPOTS;
    private static final int ARC_CX = W / 2, ARC_CY = 92, ARC_RX = 58, ARC_RY = 84;

    private static final Map<String, String> OWN_RULES = Map.of(
        "buildpaliDoBlockGravity", "gui.panel.world.rule.gravity",
        "buildpaliDoTrampleFarmland", "gui.panel.world.rule.trample",
        "buildpaliPlayerInvulnerability", "gui.panel.world.rule.invulnerable"
    );

    private final Function<String, Boolean> ruleOn;
    private final Function<String, Integer> ruleNumber;
    private final BiConsumer<String, Boolean> setRule;
    private final Consumer<String> onDrawer;
    private final Supplier<String> openDrawer;
    private final LongConsumer onTime;
    private final Consumer<String> onWeather;
    private final Runnable onSky;
    private final BooleanSupplier dialOpen;

    private int dragging = -1;
    private long dragTime;
    private double dragLastTod;
    private boolean dragMoved;
    private long pendingTime = -1, pendingSince;
    private int focusedSpotIndex = -1;

    public void clearFocus() {
        focusedSpotIndex = -1;
    }

    public int focusedSpotIndex() {
        return focusedSpotIndex;
    }

    public void cycleFocus(int delta) {
        if (SPOTS.isEmpty()) return;
        if (focusedSpotIndex < 0 || focusedSpotIndex >= SPOTS.size()) {
            focusedSpotIndex = delta >= 0 ? 0 : SPOTS.size() - 1;
        } else {
            focusedSpotIndex = Math.floorMod(focusedSpotIndex + delta, SPOTS.size());
        }
    }

    public boolean activateFocused() {
        if (focusedSpotIndex < 0 || focusedSpotIndex >= SPOTS.size()) return false;
        Spot s = SPOTS.get(focusedSpotIndex);
        if (s.drawer()) onDrawer.accept(s.id());
        else setRule.accept(s.what(), !Boolean.TRUE.equals(ruleOn.apply(s.what())));
        return true;
    }

    public WorldSliceCanvas(
        Function<String, Boolean> ruleOn,
        Function<String, Integer> ruleNumber,
        BiConsumer<String, Boolean> setRule,
        Consumer<String> onDrawer,
        Supplier<String> openDrawer,
        LongConsumer onTime,
        Consumer<String> onWeather,
        Runnable onSky,
        BooleanSupplier dialOpen
    ) {
        this.ruleOn = ruleOn;
        this.ruleNumber = ruleNumber;
        this.setRule = setRule;
        this.onDrawer = onDrawer;
        this.openDrawer = openDrawer;
        this.onTime = onTime;
        this.onWeather = onWeather;
        this.onSky = onSky;
        this.dialOpen = dialOpen;
    }

    public static String labelKey(Spot s) {
        if (s.drawer()) return "gui.panel.world.slice." + s.id();
        return OWN_RULES.getOrDefault(s.what(), "gamerule." + s.what());
    }

    private boolean lit(String id) {
        for (Spot s : SPOTS) {
            if (s.id().equals(id)) {
                return s.drawer() || Boolean.TRUE.equals(ruleOn.apply(s.what()));
            }
        }
        return true;
    }

    private float[] col(String id) {
        return lit(id) ? ON : OFF;
    }

    private static long worldTime() {
        var mc = MinecraftClient.getInstance();
        var world = mc != null ? mc.world : null;
        return world == null ? 6000 : Math.max(0, world.getTimeOfDay());
    }

    public long shownTime() {
        long world = worldTime();
        if (dragging >= 0) return dragTime;
        if (pendingTime >= 0) {
            if (Math.abs(world - pendingTime) > 200 && System.currentTimeMillis() - pendingSince < 2000) return pendingTime;
            pendingTime = -1;
        }
        return world;
    }

    private static int[] onArc(double tod) {
        double a = (tod - 6000) / DAY * 2 * Math.PI;
        return new int[]{(int) Math.round(ARC_CX + ARC_RX * Math.sin(a)), (int) Math.round(ARC_CY - ARC_RY * Math.cos(a))};
    }

    private static int todAt(double px, double py) {
        double a = Math.atan2((px - ARC_CX) / ARC_RX, -(py - ARC_CY) / ARC_RY);
        int tod = (int) Math.round(a / (2 * Math.PI) * DAY + 6000);
        return Math.floorMod(Math.round(tod / 100f) * 100, DAY);
    }

    private static int surface(double px) {
        return (px < CLIFF * B ? PLATEAU : LOW) * B;
    }

    private static int[] weatherAt(int i) {
        int r = W - 2 - TimeDialCanvas.ICON / 2, step = TimeDialCanvas.ICON + 3;
        return switch (i) {
            case 0 -> new int[]{r - step, 2 + TimeDialCanvas.ICON / 2};
            case 1 -> new int[]{r, 2 + TimeDialCanvas.ICON / 2};
            default -> new int[]{r, 2 + TimeDialCanvas.ICON / 2 + step};
        };
    }

    private static int[] flowAt(int i) {
        return new int[]{2 + TimeDialCanvas.ICON / 2 + i * (TimeDialCanvas.ICON + 3), 2 + TimeDialCanvas.ICON / 2};
    }

    private static boolean near(double px, double py, int[] p, double r) {
        return Math.abs(px - p[0]) <= r && Math.abs(py - p[1]) <= r;
    }

    private String skyAt(double px, double py) {
        if (px < 0 || px >= W || py < 0 || py >= surface(px)) return null;
        if (!dialOpen.getAsBoolean()) {
            for (int i = 0; i < 3; i++) if (near(px, py, weatherAt(i), TimeDialCanvas.ICON / 2.0 + 1)) return "w" + i;
            for (int i = 0; i < 2; i++) if (near(px, py, flowAt(i), TimeDialCanvas.ICON / 2.0 + 1)) return "f" + i;
        }
        long tod = Math.floorMod(shownTime(), DAY);
        if (near(px, py, onArc(tod), 7)) return "sun";
        if (near(px, py, onArc(tod + DAY / 2.0), 7)) return "moon";
        return "sky";
    }

    private Spot spotAtPic(double px, double py) {
        Spot hit = null;
        for (Spot s : SPOTS) {
            if (px >= s.x() && px < s.x() + s.w() && py >= s.y() && py < s.y() + s.h()) hit = s;
        }
        return hit;
    }

    public boolean isDragging() {
        return dragging >= 0;
    }

    public boolean onMouseDown(double px, double py, int button) {
        if (button != 0) return false;
        String sky = skyAt(px, py);
        boolean skyThing = sky != null && !sky.equals("sky");
        Spot s = skyThing ? null : spotAtPic(px, py);
        if (s == null && sky == null) return false;
        if (s == null) {
            switch (sky) {
                case "sun", "moon" -> {
                    dragTime = shownTime();
                    dragLastTod = Math.floorMod(dragTime, DAY);
                    dragging = sky.equals("sun") ? 0 : 1;
                    dragMoved = false;
                }
                case "w0", "w1", "w2" -> {
                    if (onWeather != null) onWeather.accept(TimeDialCanvas.WEATHER[sky.charAt(1) - '0']);
                }
                case "f0", "f1" -> {
                    String rule = TimeDialCanvas.FLOW[sky.charAt(1) - '0'];
                    setRule.accept(rule, Boolean.FALSE.equals(ruleOn.apply(rule)));
                }
                default -> {
                    if (onSky != null) onSky.run();
                }
            }
            return true;
        }
        if (s.drawer()) onDrawer.accept(s.id());
        else setRule.accept(s.what(), !Boolean.TRUE.equals(ruleOn.apply(s.what())));
        return true;
    }

    public boolean onMouseDrag(double px, double py, int button) {
        if (button != 0 || dragging < 0) return false;
        int raw = todAt(px, py);
        double eff = dragging == 0 ? raw : Math.floorMod(raw + DAY / 2, DAY);
        double step = eff - dragLastTod;
        if (step > DAY / 2.0) step -= DAY;
        if (step < -DAY / 2.0) step += DAY;
        dragTime = Math.max(0, Math.min(TimeDialCanvas.MAX_TIME, dragTime + Math.round(step)));
        dragLastTod = eff;
        dragMoved = true;
        return true;
    }

    public boolean onMouseUp(int button) {
        if (button != 0 || dragging < 0) return false;
        boolean moved = dragMoved;
        dragging = -1;
        dragMoved = false;
        if (!moved) return true;
        long time = dragTime;
        pendingTime = time;
        pendingSince = System.currentTimeMillis();
        if (onTime != null) onTime.accept(time);
        return true;
    }

    public void draw(DrawContext ctx, int localPxX, int localPxY, boolean isHovered, float partialTicks) {
        long tod = Math.floorMod(shownTime(), DAY);
        Spot hovered = null;
        String skyHover = null;
        if (isHovered && localPxX >= 0 && localPxX < W && localPxY >= 0 && localPxY < H) {
            skyHover = skyAt(localPxX, localPxY);
            if (skyHover == null || skyHover.equals("sky")) hovered = spotAtPic(localPxX, localPxY);
            if (hovered != null) skyHover = null;
        }
        if (dragging >= 0) {
            skyHover = dragging == 0 ? "sun" : "moon";
            hovered = null;
        }

        ctx.fill(0, 0, W, TOTAL_H, EditorStyle.get(EditorStyle.Token.WINDOW_BG));
        ctx.fill(0, 0, W, H, 0xFF0E1433);
        drawSky(ctx, partialTicks);
        drawBodies(ctx, tod);
        drawGround(ctx);
        drawThings(ctx);

        String open = openDrawer != null ? openDrawer.get() : null;
        for (Spot s : SPOTS) {
            if (!s.drawer() && Boolean.FALSE.equals(ruleOn.apply(s.what()))) {
                ctx.fill(s.x(), s.y(), s.x() + s.w(), s.y() + s.h(), 0x8020242C);
                int len = Math.max(4, Math.min(s.w(), s.h()) - 2);
                int sx0 = s.x() + 1;
                int sy0 = s.y() + s.h() - 2;
                for (int k = 0; k < len; k++) {
                    int px = sx0 + k;
                    int py = sy0 - k;
                    if (px < s.x() + s.w() && py >= s.y()) {
                        ctx.fill(px, py + 1, px + 1, py + 2, 0xCC121418);
                        ctx.fill(px, py, px + 1, py + 1, 0xEEFF5C5C);
                    }
                }
            }
            if (!s.drawer() || s.id().equals("mobs") || s.id().equals("snow")) continue;
            int mx = s.x() + s.w() - 3, my = s.y() + 1;
            ctx.fill(mx - 2, my, mx + 3, my + 1, 0xFFE8E8F0);
            ctx.fill(mx - 1, my + 1, mx + 2, my + 2, 0xFFE8E8F0);
            ctx.fill(mx, my + 2, mx + 1, my + 3, 0xFFE8E8F0);
        }
        if (!dialOpen.getAsBoolean()) {
            var world = MinecraftClient.getInstance().world;
            int now = world == null ? 0 : world.isThundering() ? 2 : world.isRaining() ? 1 : 0;
            for (int i = 0; i < 3; i++) {
                int[] p = weatherAt(i);
                TimeDialRenderer.weatherIcon(ctx, i, p[0], p[1], i == now, ("w" + i).equals(skyHover));
            }
            for (int i = 0; i < 2; i++) {
                int[] p = flowAt(i);
                TimeDialRenderer.flowIcon(ctx, i, p[0], p[1], !Boolean.FALSE.equals(ruleOn.apply(TimeDialCanvas.FLOW[i])), ("f" + i).equals(skyHover));
            }
        }
        Spot focusSpot = hovered == null && focusedSpotIndex >= 0 && focusedSpotIndex < SPOTS.size()
            ? SPOTS.get(focusedSpotIndex) : null;
        Spot outlineSpot = hovered != null ? hovered : focusSpot;
        if (outlineSpot != null) {
            int colOutline = hovered != null ? 0xFFFFFFFF : 0xFF4A9EFF;
            int x0 = outlineSpot.x() - 1, y0 = outlineSpot.y() - 1, x1 = outlineSpot.x() + outlineSpot.w(), y1 = outlineSpot.y() + outlineSpot.h();
            ctx.fill(x0, y0, x1 + 1, y0 + 1, colOutline);
            ctx.fill(x0, y1, x1 + 1, y1 + 1, colOutline);
            ctx.fill(x0, y0, x0 + 1, y1, colOutline);
            ctx.fill(x1, y0, x1 + 1, y1, colOutline);
        }
        sealOpaqueAlpha(ctx, 0, 0, W, H);
    }

    public String currentCaption(int localPxX, int localPxY, boolean isHovered) {
        Spot hovered = null;
        String skyHover = null;
        if (isHovered && localPxX >= 0 && localPxX < W && localPxY >= 0 && localPxY < H) {
            skyHover = skyAt(localPxX, localPxY);
            if (skyHover == null || skyHover.equals("sky")) hovered = spotAtPic(localPxX, localPxY);
            if (hovered != null) skyHover = null;
        }
        if (hovered == null && skyHover == null && focusedSpotIndex >= 0 && focusedSpotIndex < SPOTS.size()) {
            hovered = SPOTS.get(focusedSpotIndex);
        }
        if (dragging >= 0) {
            skyHover = dragging == 0 ? "sun" : "moon";
            hovered = null;
        }
        String open = openDrawer != null ? openDrawer.get() : null;
        return buildCaption(hovered, skyHover, open);
    }

    private String buildCaption(Spot hovered, String skyHover, String open) {
        if (hovered == null && skyHover != null) {
            return switch (skyHover) {
                case "sun", "moon" -> TimeDialCanvas.clock(shownTime()) + (dragging >= 0 ? ""
                    : " · " + Text.translatable("gui.panel.world.slice.drag_time").getString());
                case "w0", "w1", "w2" -> Text.translatable(TimeDialCanvas.WEATHER_KEYS[skyHover.charAt(1) - '0']).getString();
                case "f0", "f1" -> {
                    int i = skyHover.charAt(1) - '0';
                    yield Text.translatable(TimeDialCanvas.FLOW_KEYS[i]).getString() + " · " + Text.translatable(
                        !Boolean.FALSE.equals(ruleOn.apply(TimeDialCanvas.FLOW[i])) ? "gui.panel.world.dial.on" : "gui.panel.world.dial.off").getString();
                }
                default -> TimeDialCanvas.clock(shownTime()) + " · " + Text.translatable(dialOpen.getAsBoolean()
                    ? "gui.panel.world.slice.fold_dial" : "gui.panel.world.slice.unfold_dial").getString();
            };
        } else if (hovered == null) {
            return TimeDialCanvas.clock(shownTime()) + " · " + Text.translatable("gui.panel.world.slice.hint").getString();
        } else if (hovered.drawer()) {
            return Text.translatable(labelKey(hovered)).getString() + " · " + Text.translatable(
                hovered.id().equals(open) ? "gui.panel.world.slice.fold" : "gui.panel.world.slice.unfold").getString();
        } else {
            Boolean on = ruleOn.apply(hovered.what());
            Integer n = ruleNumber.apply(hovered.what());
            String state = on == null ? "…" : Text.translatable(on ? "gui.panel.world.dial.on" : "gui.panel.world.dial.off").getString();
            return Text.translatable(labelKey(hovered)).getString() + " · " + state + (n != null ? " (" + n + ")" : "");
        }
    }

    private void drawSky(DrawContext ctx, float partialTicks) {
        var world = MinecraftClient.getInstance().world;
        long time = shownTime();
        float rain = world == null ? 0 : world.getRainGradient(partialTicks);
        float thunder = world == null ? 0 : world.getThunderGradient(partialTicks);
        float flash = world != null && world.getLightningTicksLeft() > 0 ? 1 : 0;
        int horizon = TimeDialCanvas.skyColorAt(time, rain, thunder, flash);
        int skyH = LOW * B;
        ctx.fillGradient(0, 0, W, skyH, 0xFF000000 | darker(horizon), 0xFF000000 | horizon);
    }

    private void drawBodies(DrawContext ctx, long tod) {
        var world = MinecraftClient.getInstance().world;
        if (tod > 12800 && tod < 23200) {
            for (int i = 0; i < 22; i++) {
                int sx = (i * 53 + 17) % W, sy = (i * 29 + 5) % (LOW * B - 10);
                if (sy < surface(sx) - 3) ctx.fill(sx, sy, sx + 1, sy + 1, 0xCCE6E6FF);
            }
        }
        int[] sun = onArc(tod), moon = onArc(tod + DAY / 2.0);
        int phase = TimeDialCanvas.moonPhase(shownTime());
        sunOrMoon(ctx, true, phase, sun[0], sun[1], 12);
        sunOrMoon(ctx, false, phase, moon[0], moon[1], 12);
        float rain = world == null ? 0 : world.getRainGradient(0);
        if (rain > 0.2f) {
            long step = System.currentTimeMillis() / 60;
            for (int i = 0; i < 30; i++) {
                int rx = (int) Math.floorMod(i * 37 + step * 3 / 2 * (i % 3 + 1), (long) W);
                int ry = (int) Math.floorMod(i * 23 + step * (4 + i % 3), (long) (LOW * B));
                if (ry + 3 < surface(rx)) ctx.fill(rx, ry, rx + 1, ry + 3, 0x887AA6FF);
            }
        }
    }

    private void drawGround(DrawContext ctx) {
        float[] back = {0.42f, 0.42f, 0.42f};
        for (int c = 0; c < COLS; c++) {
            for (int r = 0; r < ROWS; r++) {
                String g = ground(c, r);
                if (g == null) continue;
                int px = c * B, py = r * B;
                if (cave(c, r)) {
                    String b = r <= top(c) + 1 ? "dirt" : r < 16 ? "stone" : "deepslate";
                    block(ctx, b, px, py, back);
                    for (int k = 0; k < 4; k++) {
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
        for (int[] v : VINES) block(ctx, "vine", v[0] * B, v[1] * B, onWall);
    }

    private void drawThings(DrawContext ctx) {
        float[] regen = col("regen");
        for (int k = 0; k < 4; k++) {
            gui(ctx, "hud/heart/container", k * 8, B + 3, 9, 9, regen);
            gui(ctx, "hud/heart/full", k * 8, B + 3, 9, 9, regen);
        }
        item(ctx, "totem_of_undying", 2 * B, B, 16, col("invuln"));
        phantom(ctx, 5 * B + 1, B + 4, col("insomnia"));

        float[] drown = mul(WATER, col("drown"));
        block(ctx, "blue_ice", 0, PLATEAU * B, drown);
        block(ctx, "water_still", 0, PLATEAU * B, drown);
        gui(ctx, "hud/air", 3, 3 * B + 3, 9, 9, col("drown"));
        steve(ctx, B - 1, 2 * B - 2, ON);
        block(ctx, "powder_snow", 2 * B, 3 * B, col("freeze"));
        block(ctx, "fire_0", 3 * B, 3 * B, col("fire_dmg"));
        floating(ctx, "item/feather", 3 * B, 2 * B, null, col("fall"));

        floating(ctx, "item/leather_boots", 6 * B, 4 * B, LEATHER, col("trample"));
        block(ctx, "wheat_stage7", 6 * B, 5 * B, ON);
        texture(ctx, "block/farmland_moist", 6 * B, LOW * B, 16, 2, 0, 0, 16, 2, 16, 16, ON);
        texture(ctx, "block/snow", 7 * B, LOW * B - 2, 16, 2, 0, 0, 16, 2, 16, 16, ON);

        block(ctx, "lava_still", 0, 9 * B, col("lava"));
        block(ctx, "dripstone_block", 0, 6 * B, ON);
        block(ctx, "pointed_dripstone_down_tip", 0, 7 * B, ON);
        block(ctx, "campfire_fire", 2 * B, 8 * B, ON);
        texture(ctx, "block/campfire_log", 2 * B, 8 * B + 9, 16, 3, 0, 4, 16, 3, 16, 16, ON);
        texture(ctx, "block/campfire_log", 2 * B, 8 * B + 12, 16, 4, 0, 0, 16, 4, 16, 16, ON);
        block(ctx, "dead_bush", 3 * B, 8 * B, col("fire_tick"));
        floating(ctx, "item/flint_and_steel", 3 * B, 7 * B, null, col("fire_tick"));

        chest(ctx, 5 * B + 1, 10 * B + 1, col("keep"));
        bed(ctx, 6 * B, 11 * B - 9);
        ctx.fill(6 * B + 3, 11 * B - 10, 7 * B - 3, 11 * B - 9, 0x5A000000);
        itemDepth(ctx, "item/ender_pearl", 6 * B + 2, 9 * B + 2, 12, null, col("pearl"));

        block(ctx, "sand", B, 11 * B, col("gravity"));
        block(ctx, "stone", B, 14 * B, ON);
        texture(ctx, "block/destroy_stage_6", B, 14 * B, 16, 16, 0, 0, 16, 16, 16, 16, ON);
        dropped(ctx, "block/cobblestone", 2 * B, 15 * B, 8, col("drops"));
        block(ctx, "stone", 3 * B, 14 * B, ON);
        itemDepth(ctx, "item/arrow", 3 * B + 2, 13 * B + 7, 12, null, col("arrow"));
        rail(ctx, 4 * B, 15 * B - 3);
        minecart(ctx, 4 * B - 1, 15 * B - 3 - 9, col("cart"));
        float[] pool = mul(WATER, col("water"));
        block(ctx, "blue_ice", 5 * B, 15 * B, pool);
        block(ctx, "water_still", 5 * B, 15 * B, pool);
        creeper(ctx, 6 * B + 3, 15 * B - 28, col("creeper"));
        ctx.fill(6 * B, 15 * B, 7 * B, 15 * B + 4, lit("grief") ? 0xFF100C08 : 0x66100C08);
        dropped(ctx, "item/gunpowder", 7 * B, 16 * B, 12, col("loot"));
        int mx = 7 * B + 8, my = 12 * B + 5;
        ctx.fill(mx - 3, my, mx + 4, my + 1, 0xFFE8E8F0);
        ctx.fill(mx - 2, my + 1, mx + 3, my + 2, 0xFFE8E8F0);
        ctx.fill(mx - 1, my + 2, mx + 2, my + 3, 0xFFE8E8F0);
        ctx.fill(mx, my + 3, mx + 1, my + 4, 0xFFE8E8F0);

        block(ctx, "command_block_front", 2 * B, 18 * B, ON);
        block(ctx, "crafting_table_front", 3 * B, 18 * B, col("craft"));
        block(ctx, "respawn_anchor_side4", 4 * B, 18 * B, col("respawn"));
    }
}
