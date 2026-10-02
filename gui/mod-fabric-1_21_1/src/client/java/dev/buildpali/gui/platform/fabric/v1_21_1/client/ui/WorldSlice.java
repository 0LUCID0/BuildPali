package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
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
 * rule is on and grey when off, flipped by a click. A few things open a drawer under the picture instead (Steve's
 * building aids, the bed's spawn numbers, the snow's height, the rest of the mob rules, the server's rules).
 * The sky is drawn live, coloured by the world's time and weather as the time dial's ring is. Hovering a thing
 * outlines it and names it, with where it stands, on the line under the picture.
 */
public final class WorldSlice extends BaseComponent {

    public static final int W = 136, H = 196, CAPTION = 11;
    private static final int SKY_H = 70;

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
        new Spot("ticks", 66, 61, 24, 14, "randomTickSpeed"),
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

    /**
     * {@code ruleOn}: where a rule stands (null: not known yet); {@code ruleNumber}: a number rule's value;
     * {@code setRule} flips one; {@code onDrawer} gets the drawer a thing opens; {@code openDrawer} says which is open.
     */
    public WorldSlice(Function<String, Boolean> ruleOn, Function<String, Integer> ruleNumber, BiConsumer<String, Boolean> setRule,
                      Consumer<String> onDrawer, Supplier<String> openDrawer) {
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
        if (s == null) return false;
        if (s.drawer()) onDrawer.accept(s.id());
        else setRule.accept(s.what(), !Boolean.TRUE.equals(ruleOn.apply(s.what())));
        return true;
    }

    @Override
    public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
        int bx = x + left(), by = y;
        drawSky(ctx, bx, by, partialTicks);
        ctx.drawTexture(tex("bg"), bx, by, 0, 0, W, H, W, H);
        Spot hovered = isInBoundingBox(mouseX, mouseY) ? spotAt(mouseX - x, mouseY - y) : null;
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
        if (hovered == null) {
            line = Text.translatable("gui.panel.world.slice.hint").getString();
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

    /** The sky behind the picture, as the time dial colours its ring for the world's time and weather now. */
    private void drawSky(OwoUIDrawContext ctx, int bx, int by, float partialTicks) {
        var world = MinecraftClient.getInstance().world;
        long time = world == null ? 6000 : world.getTimeOfDay();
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
