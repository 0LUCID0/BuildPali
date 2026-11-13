package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import io.wispforest.owo.ui.core.OwoUIDrawContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

/**
 * The farmland's detail screen, in the game's textures: a field of six wheat crops on farmland under the sky, growing a stage whenever a random
 * tick lands on one (as wheat does: ripe, it's harvested back to a sprout), as often as the random tick speed says;
 * a post with vines (vines spread) and a boot over the field (trampling). Under the ground, how high snow piles: a
 * column of eight layers filled to the number.
 */
public final class FarmDetail extends DetailScreen {

    private static final int H = 196, GROUND = 96, CX = 68, COLS = 6, FIELD_X = 22;
    private static final List<Plate> PLATES = List.of(
        new Plate("randomTickSpeed", CX - 12, 44, 24, "randomTickSpeed", 9999, 1, ""),
        new Plate("snowAccumulationHeight", 100, 138, 14, "snowAccumulationHeight", 8, 1, ""));
    private static final List<Toggle> TOGGLES = List.of(
        new Toggle("vines", 3, GROUND - 32, 16, 32, (ctx, x, y, c) -> {   // on the post's two logs
            GameArt.block(ctx, "vine", x, y, GameArt.mul(GameArt.FOLIAGE, c));
            GameArt.block(ctx, "vine", x, y + GameArt.B, GameArt.mul(GameArt.FOLIAGE, c));
        }, "doVinesSpread"),
        new Toggle("trample", 120, 66, 13, 13,
            (ctx, x, y, c) -> GameArt.itemDepth(ctx, "item/leather_boots", x, y, 12, GameArt.LEATHER, c), "buildpaliDoTrampleFarmland"));

    /** Each column's growth stage (0 sprout .. 7 ripe) and how long it has stood ripe; the step they were last moved at. */
    private final int[] stage = new int[COLS], ripeFor = new int[COLS];
    private long lastStep = -1;

    public FarmDetail(Function<String, Integer> ruleNumber, Function<String, Boolean> ruleOn,
                      BiConsumer<String, String> setValue, Runnable onBack) {
        super(ruleNumber, ruleOn, setValue, onBack);
        for (int i = 0; i < COLS; i++) stage[i] = (i * 5) % 8;   // a field at all stages, to start
    }

    @Override
    protected int sceneHeight() {
        return H;
    }

    @Override
    protected String titleKey() {
        return "gui.panel.world.slice.ticks";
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
    protected String ruleLabel(String rule) {
        return "buildpaliDoTrampleFarmland".equals(rule) ? Text.translatable("gui.panel.world.rule.trample").getString()
            : super.ruleLabel(rule);
    }

    /**
     * The chance (in 1000) a column grows in a step (140 ms, ~2.8 ticks) at random tick speed {@code speed}: a column
     * stands for a patch of ~20 blocks hit at the game's rate (speed/4096 a block a tick), so 1 - e^(-speed x 0.0137)
     * - in proportion while the speed is low (3: ~4 %), filling up as patches get hit more than once.
     */
    static int growChance(int speed) {
        return speed <= 0 ? 0 : (int) Math.min(950, Math.round(1000 * (1 - Math.exp(-speed * 0.0137))));
    }

    /** Moves the field on to the step now: each column grows on its chance; a ripe one is harvested after a while. */
    private void grow(int speed) {
        long step = System.currentTimeMillis() / 140;
        if (lastStep < 0 || step - lastStep > 50) lastStep = step;   // not the whole time the screen was shut
        int chance = growChance(speed);
        for (; lastStep < step; lastStep++) {
            for (int i = 0; i < COLS; i++) {
                if (stage[i] >= 7) {
                    if (++ripeFor[i] > 20) {   // harvested, a sprout again
                        stage[i] = 0;
                        ripeFor[i] = 0;
                    }
                } else if (roll(i, lastStep) < chance) {
                    stage[i]++;
                }
            }
        }
    }

    private static int roll(int i, long step) {
        long h = (i + 1) * 0x9E3779B97F4A7C15L ^ step * 0xC2B2AE3D27D4EB4FL;
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 32;
        return (int) Math.floorMod(h, 1000L);
    }

    @Override
    protected void paintScene(OwoUIDrawContext ctx, int bx, int by, float partialTicks) {
        var font = MinecraftClient.getInstance().textRenderer;
        // the day sky, the sun
        for (int r = HEADER; r < GROUND; r++) {
            double t = (r - HEADER) / (double) (GROUND - HEADER);
            ctx.fill(bx, by + r, bx + W, by + r + 1, 0xFF000000 | mix(0x6FA0F0, 0xBCD6FF, t));
        }
        GameArt.sunOrMoon(ctx, true, 0, bx + W - 16, by + HEADER + 12, 10);
        // the ground: grass blocks and dirt (the field's blocks tilled), a dark panel under it
        BedDetail.ground(ctx, bx, by + GROUND, by + H);
        int fx0 = bx + FIELD_X;
        for (int i = 0; i < COLS; i++) {   // farmland: a pixel lower than a full block, its wet top
            int x = fx0 + i * GameArt.B;
            ctx.fill(x, by + GROUND, x + GameArt.B, by + GROUND + 1, 0xFF000000 | mix(0x6FA0F0, 0xBCD6FF, 1));
            GameArt.texture(ctx, "block/dirt", x, by + GROUND + 1, GameArt.B, 15, 0, 1, GameArt.B, 15, 16, 16, GameArt.ON);
            GameArt.texture(ctx, "block/farmland_moist", x, by + GROUND + 1, GameArt.B, 2, 0, 0, GameArt.B, 2, 16, 16, GameArt.ON);
        }
        // the post the vines grow on: two oak logs
        GameArt.block(ctx, "oak_log", bx + 3, by + GROUND - 32, GameArt.ON);
        GameArt.block(ctx, "oak_log", bx + 3, by + GROUND - 16, GameArt.ON);
        // the label and the field: wheat at each column's stage, as the game draws it
        String label = Text.translatable("gamerule.randomTickSpeed").getString();
        ctx.drawText(font, font.trimToWidth(label, W - 8), bx + CX - Math.min(font.getWidth(label), W - 8) / 2, by + 24, 0xFF1E2A40, false);
        int speed = number("randomTickSpeed", 3);
        grow(speed);
        for (int i = 0; i < COLS; i++) {
            GameArt.block(ctx, "wheat_stage" + stage[i], fx0 + i * GameArt.B, by + GROUND - GameArt.B + 1, GameArt.ON);
        }
        // the lower panel: how high snow piles - eight layers on a grass block, as many as the number
        ctx.fill(bx + 4, by + 112, bx + W - 4, by + H - 4, 0xEE18181E);
        ctx.drawText(font, font.trimToWidth(Text.translatable("gamerule.snowAccumulationHeight").getString(), W - 18), bx + 9, by + 118, 0xFFDCDCE8, false);
        int snow = Math.max(0, Math.min(8, number("snowAccumulationHeight", 1)));
        int sx = bx + 68, sy = by + 150;
        GameArt.grass(ctx, sx, sy, GameArt.ON);
        for (int k = 0; k < 8; k++) {   // bottom up, 2 px a layer (a snow layer is 2 px of a block)
            int y = sy - (k + 1) * 2;
            if (k < snow) GameArt.texture(ctx, "block/snow", sx, y, GameArt.B, 2, 0, 14 - 2 * k, GameArt.B, 2, 16, 16, GameArt.ON);
            else ctx.fill(sx, y + 1, sx + GameArt.B, y + 2, 0xFF2A2A34);
        }
        ctx.drawText(font, font.trimToWidth(GuiText.tr(
            "gui.panel.world.farm.growth", speed, growChance(speed) / 10.0).getString(), W - 14), bx + 9, by + 176, 0xFF8A8A9A, false);
    }

    private static int mix(int a, int b, double t) {
        int r = (int) Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = (int) Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = (int) Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return (r << 16) | (g << 8) | bl;
    }
}
