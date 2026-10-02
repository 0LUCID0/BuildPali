package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import io.wispforest.owo.ui.core.OwoUIDrawContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * The mobs' detail screen, in the game's textures: a cave with the creeper (mob spawning), its crater (mob griefing) and its gunpowder
 * (mob loot), drawn twice their size; how many mobs may crowd one place before they hurt (max entity cramming) as a
 * plate over a little crowd of heads; under the scene, a lever for each of the other spawning and explosion rules.
 */
public final class MobDetail extends DetailScreen {

    private static final int H = 152, FLOOR = 120;
    private static final List<Plate> PLATES = List.of(
        new Plate("maxEntityCramming", 104, 34, 22, "maxEntityCramming", 1000, 1, ""));
    private static final List<Toggle> TOGGLES = List.of(
        new Toggle("creeper", 56, FLOOR - 56, 10, 28, GameArt::creeper, "doMobSpawning", 2),
        new Toggle("grief", 88, FLOOR, 16, 8, MobDetail::crater, "mobGriefing", 2),
        new Toggle("loot", 24, FLOOR - 15, 13, 13,
            (ctx, x, y, c) -> GameArt.itemDepth(ctx, "item/gunpowder", x, y, 12, null, c), "doMobLoot"));
    /** The crowd's faces: zombie, creeper, skeleton (their textures, the face's 8 x 8 at (8, 8)). */
    private static final String[][] FACES = {{"entity/zombie/zombie", "64"}, {"entity/creeper/creeper", "32"},
        {"entity/skeleton/skeleton", "32"}};
    private static final List<String> LEVERS = List.of("doPatrolSpawning", "doTraderSpawning", "doWardenSpawning",
        "disableRaids", "universalAnger", "forgiveDeadPlayers", "mobExplosionDropDecay", "tntExplosionDropDecay",
        "blockExplosionDropDecay");

    public MobDetail(Function<String, Integer> ruleNumber, Function<String, Boolean> ruleOn,
                     BiConsumer<String, String> setValue, Runnable onBack) {
        super(ruleNumber, ruleOn, setValue, onBack);
    }

    /** A creeper's crater in the floor (16 x 8): the floor blown out to the darker rock behind, a few blocks dropped. */
    private static void crater(OwoUIDrawContext ctx, int x, int y, float[] c) {
        boolean on = c != GameArt.OFF;
        if (!on) {   // griefing off: the floor whole
            GameArt.texture(ctx, "block/stone", x, y, 16, 8, 0, 0, 16, 8, 16, 16, c);
            return;
        }
        GameArt.texture(ctx, "block/stone", x, y, 16, 8, 0, 0, 16, 8, 16, 16, new float[]{0.3f, 0.3f, 0.3f});
        for (int k = 0; k < 3; k++) ctx.fill(x, y + k, x + 16, y + k + 1, (90 - k * 30) << 24);   // its rim's shadow
        GameArt.texture(ctx, "block/cobblestone", x + 3, y + 5, 3, 3, 0, 0, 16, 16, 16, 16, GameArt.ON);
        GameArt.texture(ctx, "block/dirt", x + 10, y + 6, 2, 2, 0, 0, 16, 16, 16, 16, GameArt.ON);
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
        // the cave: its back wall (stone, darker) over a floor of stone blocks, deepslate under
        for (int r = HEADER; r < FLOOR; r += GameArt.B) {
            for (int c = 0; c * GameArt.B < W; c++) {
                int w = Math.min(GameArt.B, W - c * GameArt.B), h = Math.min(GameArt.B, FLOOR - r);
                GameArt.texture(ctx, "block/stone", bx + c * GameArt.B, by + r, w, h, 0, 0, w, h, 16, 16, new float[]{0.42f, 0.42f, 0.42f});
            }
        }
        for (int c = 0; c * GameArt.B < W; c++) {
            int w = Math.min(GameArt.B, W - c * GameArt.B);
            GameArt.texture(ctx, "block/stone", bx + c * GameArt.B, by + FLOOR, w, 16, 0, 0, w, 16, 16, 16, GameArt.ON);
            GameArt.texture(ctx, "block/deepslate", bx + c * GameArt.B, by + FLOOR + 16, w, H - FLOOR - 16, 0, 0, w, H - FLOOR - 16, 16, 16, GameArt.ON);
        }
        ctx.fill(bx, by + FLOOR, bx + W, by + FLOOR + 1, 0x50000000);   // the floor's edge, in the wall's shadow
        // max entity cramming: the label, and a crowd of heads, as many as the number (to 24; 0 = no limit)
        String label = Text.translatable("gamerule.maxEntityCramming").getString();
        ctx.drawText(font, font.trimToWidth(label, 92), bx + 6, by + 22, 0xFFDCDCE8, false);
        int n = number("maxEntityCramming", 24);
        int shown = Math.min(n, 24);
        for (int k = 0; k < shown; k++) {   // the mobs' own faces, 4 px each
            int hx = bx + 8 + (k % 8) * 5, hy = by + 36 + (k / 8) * 5;
            String[] face = FACES[k % 3];
            int th = Integer.parseInt(face[1]);
            GameArt.texture(ctx, face[0], hx, hy, 4, 4, 8, 8, 8, 8, 64, th, GameArt.ON);
        }
        if (n == 0) ctx.drawText(font, "∞", bx + 18, by + 38, 0xFF8A8A9A, false);
    }
}
