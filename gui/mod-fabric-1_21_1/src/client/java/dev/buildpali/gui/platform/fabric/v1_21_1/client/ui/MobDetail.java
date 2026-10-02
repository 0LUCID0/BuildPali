package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import io.wispforest.owo.ui.core.OwoUIDrawContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * The mobs' detail screen: a dark cave with the creeper (mob spawning), its crater (mob griefing) and its gunpowder
 * (mob loot), drawn twice their size; how many mobs may crowd one place before they hurt (max entity cramming) as a
 * plate over a little crowd of heads; under the scene, a lever for each of the other spawning and explosion rules.
 */
public final class MobDetail extends DetailScreen {

    private static final int H = 150, FLOOR = 120;
    private static final List<Plate> PLATES = List.of(
        new Plate("maxEntityCramming", 104, 34, 22, "maxEntityCramming", 1000, 1, ""));
    private static final List<Toggle> TOGGLES = List.of(
        new Toggle("creeper", 58, FLOOR - 48, 10, 24, tex("creeper_on"), tex("creeper_off"), "doMobSpawning", 2),
        new Toggle("grief", 86, FLOOR, 14, 4, tex("grief_on"), tex("grief_off"), "mobGriefing", 2),
        new Toggle("loot", 28, FLOOR - 12, 7, 6, tex("loot_on"), tex("loot_off"), "doMobLoot", 2));
    private static final List<String> LEVERS = List.of("doPatrolSpawning", "doTraderSpawning", "doWardenSpawning",
        "disableRaids", "universalAnger", "forgiveDeadPlayers", "mobExplosionDropDecay", "tntExplosionDropDecay",
        "blockExplosionDropDecay");

    public MobDetail(Function<String, Integer> ruleNumber, Function<String, Boolean> ruleOn,
                     BiConsumer<String, String> setValue, Runnable onBack) {
        super(ruleNumber, ruleOn, setValue, onBack);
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
        return "gui.panel.world.slice.mobs";
    }

    @Override
    protected List<Plate> plates() {
        return PLATES;
    }

    @Override
    protected List<Toggle> toggles() {
        return TOGGLES;
    }

    @Override
    protected List<String> leverRules() {
        return LEVERS;
    }

    @Override
    protected void paintScene(OwoUIDrawContext ctx, int bx, int by, float partialTicks) {
        var font = MinecraftClient.getInstance().textRenderer;
        // the cave: dark air over a stone floor
        for (int r = HEADER; r < FLOOR; r++) {
            int c = ((r - HEADER) / 3) % 2 == 0 ? 0xFF24242A : 0xFF202026;
            ctx.fill(bx, by + r, bx + W, by + r + 1, c);
        }
        for (int r = FLOOR; r < H; r++) ctx.fill(bx, by + r, bx + W, by + r + 1, (r % 3 == 0) ? 0xFF6E6E6E : 0xFF7A7A7A);
        // max entity cramming: the label, and a crowd of heads, as many as the number (to 24; 0 = no limit)
        String label = Text.translatable("gamerule.maxEntityCramming").getString();
        ctx.drawText(font, font.trimToWidth(label, 92), bx + 6, by + 22, 0xFFDCDCE8, false);
        int n = number("maxEntityCramming", 24);
        int shown = Math.min(n, 24);
        for (int k = 0; k < shown; k++) {
            int hx = bx + 8 + (k % 8) * 5, hy = by + 36 + (k / 8) * 5;
            ctx.fill(hx, hy, hx + 4, hy + 4, k % 3 == 0 ? 0xFF5DAB45 : k % 3 == 1 ? 0xFF8A6A4A : 0xFFC8C8C8);
        }
        if (n == 0) ctx.drawText(font, "∞", bx + 18, by + 38, 0xFF8A8A9A, false);
    }
}
