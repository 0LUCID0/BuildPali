package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import net.minecraft.text.Text;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Steve's detail screen, in the game's textures: Steve twice his size (as boxes, from his skin) on the plateau, with what can hurt him round him, each a thing to switch
 * (the pool he could drown in, powder snow, a fire patch, the feather of a fall), the hearts that come back
 * (natural regeneration) and the shield (invulnerability); under the scene, the building aids.
 */
public final class SteveDetail extends DetailScreen {

    private static final int H = 114, GROUND = 98;
    private static final List<Toggle> TOGGLES = List.of(
        new Toggle("regen", 4, 18, 49, 13, (ctx, x, y, c) -> {   // the HUD's hearts, bigger
            for (int k = 0; k < 4; k++) {
                GameArt.gui(ctx, "hud/heart/container", x + k * 12, y, 13, 13, c);
                GameArt.gui(ctx, "hud/heart/full", x + k * 12, y, 13, 13, c);
            }
        }, "naturalRegeneration"),
        new Toggle("invuln", 112, 16, 16, 16, (ctx, x, y, c) -> GameArt.item(ctx, "totem_of_undying", x, y, 16, c),
            "buildpaliPlayerInvulnerability"),
        new Toggle("fall", 14, 44, 13, 13, (ctx, x, y, c) -> GameArt.itemDepth(ctx, "item/feather", x, y, 12, null, c), "fallDamage"),
        new Toggle("drown", 6, 80, 29, 9, (ctx, x, y, c) -> {   // the HUD's air bubbles, over the pool
            for (int k = 0; k < 3; k++) GameArt.gui(ctx, "hud/air", x + k * 10, y, 9, 9, c);
        }, "drowningDamage"),
        new Toggle("freeze", 96, GROUND - 16, 16, 16, (ctx, x, y, c) -> GameArt.block(ctx, "powder_snow", x, y, c), "freezeDamage"),
        new Toggle("fire_dmg", 116, GROUND - 16, 16, 16, (ctx, x, y, c) -> GameArt.block(ctx, "fire_0", x, y, c), "fireDamage"));

    private final List<Component> extras;

    /** {@code aids}: the building aids' tiles, shown under the scene. */
    public SteveDetail(Function<String, Integer> ruleNumber, Function<String, Boolean> ruleOn,
                       BiConsumer<String, String> setValue, Runnable onBack, Component aids) {
        super(ruleNumber, ruleOn, setValue, onBack);
        this.extras = List.of(aids);
    }

    @Override
    protected int sceneHeight() {
        return H;
    }

    @Override
    protected String titleKey() {
        return "gui.panel.world.slice.steve";
    }

    @Override
    protected List<Plate> plates() {
        return List.of();
    }

    @Override
    protected List<Toggle> toggles() {
        return TOGGLES;
    }

    @Override
    protected List<Component> extras() {
        return extras;
    }

    @Override
    protected String ruleLabel(String rule) {
        return "buildpaliPlayerInvulnerability".equals(rule) ? Text.translatable("gui.panel.world.rule.invulnerable").getString()
            : super.ruleLabel(rule);
    }

    @Override
    protected void paintScene(OwoUIDrawContext ctx, int bx, int by, float partialTicks) {
        // the day sky; grass blocks with a pool (two water sources) cut into them; Steve, twice his size, as boxes
        for (int r = HEADER; r < GROUND; r++) {
            double t = (r - HEADER) / (double) (GROUND - HEADER);
            int c = (int) Math.round(0x6F + (0xBC - 0x6F) * t) << 16 | (int) Math.round(0xA0 + (0xD6 - 0xA0) * t) << 8 | 0xF0 + (int) Math.round(15 * t);
            ctx.fill(bx, by + r, bx + W, by + r + 1, 0xFF000000 | c);
        }
        BedDetail.ground(ctx, bx, by + GROUND, by + H);
        GameArt.block(ctx, "blue_ice", bx, by + GROUND, GameArt.WATER);          // opaque backing: water_still is translucent and would show the live world through the GUI
        GameArt.block(ctx, "water_still", bx, by + GROUND, GameArt.WATER);
        GameArt.block(ctx, "blue_ice", bx + 16, by + GROUND, GameArt.WATER);
        GameArt.block(ctx, "water_still", bx + 16, by + GROUND, GameArt.WATER);
        var m = ctx.getMatrices();
        m.push();
        m.translate(bx + W / 2f - 18, by + GROUND - 68, 0);
        m.scale(2, 2, 1);
        GameArt.steve(ctx, 0, 0, GameArt.ON);
        m.pop();
    }
}
