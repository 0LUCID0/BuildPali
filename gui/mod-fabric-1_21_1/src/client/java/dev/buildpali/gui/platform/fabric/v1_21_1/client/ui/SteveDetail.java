package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Steve's detail screen: Steve twice his size on the plateau, with what can hurt him round him, each a thing to switch
 * (the pool he could drown in, powder snow, a fire patch, the feather of a fall), the hearts that come back
 * (natural regeneration) and the shield (invulnerability); under the scene, the building aids.
 */
public final class SteveDetail extends DetailScreen {

    private static final int H = 112, GROUND = 98;
    private static final List<Toggle> TOGGLES = List.of(
        new Toggle("regen", 6, 20, 21, 6, tex("regen_on"), tex("regen_off"), "naturalRegeneration", 2),
        new Toggle("invuln", 112, 18, 7, 7, tex("invuln_on"), tex("invuln_off"), "buildpaliPlayerInvulnerability", 2),
        new Toggle("fall", 14, 50, 7, 7, tex("fall_on"), tex("fall_off"), "fallDamage", 2),
        new Toggle("drown", 14, 80, 7, 7, tex("drown_on"), tex("drown_off"), "drowningDamage", 2),
        new Toggle("freeze", 106, 52, 7, 7, tex("freeze_on"), tex("freeze_off"), "freezeDamage", 2),
        new Toggle("fire_dmg", 98, GROUND - 8, 10, 4, tex("fire_dmg_on"), tex("fire_dmg_off"), "fireDamage", 2));
    private static final Identifier STEVE = tex("steve_on");

    private final List<Component> extras;

    /** {@code aids}: the building aids' tiles, shown under the scene. */
    public SteveDetail(Function<String, Integer> ruleNumber, Function<String, Boolean> ruleOn,
                       BiConsumer<String, String> setValue, Runnable onBack, Component aids) {
        super(ruleNumber, ruleOn, setValue, onBack);
        this.extras = List.of(aids);
    }

    private static Identifier tex(String name) {
        return Identifier.of("buildpali", "textures/gui/world_slice/" + name + ".png");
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
        // the day sky, the ground; the pool by him and the powder snow on the other side
        for (int r = HEADER; r < GROUND; r++) {
            double t = (r - HEADER) / (double) (GROUND - HEADER);
            int c = (int) Math.round(0x6F + (0xBC - 0x6F) * t) << 16 | (int) Math.round(0xA0 + (0xD6 - 0xA0) * t) << 8 | 0xF0 + (int) Math.round(15 * t);
            ctx.fill(bx, by + r, bx + W, by + r + 1, 0xFF000000 | c);
        }
        ctx.fill(bx, by + GROUND, bx + W, by + GROUND + 2, 0xFF5DAB45);
        for (int r = GROUND + 2; r < H; r++) ctx.fill(bx, by + r, bx + W, by + r + 1, (r % 3 == 0) ? 0xFF6A4A32 : 0xFF79553A);
        ctx.fill(bx + 6, by + GROUND - 1, bx + 36, by + GROUND + 10, 0xFF2F5AB8);   // the pool, cut into the grass
        ctx.fill(bx + 7, by + GROUND, bx + 35, by + GROUND + 9, 0xFF3F76E4);
        ctx.fill(bx + 7, by + GROUND, bx + 35, by + GROUND + 1, 0xFF8AB4FF);
        ctx.fill(bx + 104, by + GROUND - 14, bx + 120, by + GROUND, 0xFFE8EEF4);
        ctx.fill(bx + 104, by + GROUND - 14, bx + 120, by + GROUND - 13, 0xFFFFFFFF);
        ctx.drawTexture(STEVE, bx + W / 2 - 16, by + GROUND - 64, 32, 64, 0, 0, 16, 32, 16, 32);
    }
}
