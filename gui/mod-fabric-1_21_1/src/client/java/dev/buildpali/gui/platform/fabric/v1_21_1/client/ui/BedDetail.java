package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import io.wispforest.owo.ui.core.OwoUIDrawContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

/**
 * The bed's detail screen, in the game's textures: a night sky (tonight's moon) over the ground, the bed with its spawn ring (as wide as the spawn radius),
 * the phantom (insomnia) in the sky and the respawn anchor (immediate respawn) by the bed; under the ground, the spawn
 * chunks (a little map, (2r+1)² chunks, spawn's lit) and the share of players who must sleep (four beds, as many
 * slept in as the share asks).
 */
public final class BedDetail extends DetailScreen {

    private static final int H = 196, GROUND = 98, CX = 68;
    private static final List<Plate> PLATES = List.of(
        new Plate("spawnRadius", CX - 9, GROUND - 32, 18, "spawnRadius", 64, 1, ""),
        new Plate("spawnChunkRadius", 96, 134, 18, "spawnChunkRadius", 32, 1, ""),
        new Plate("playersSleepingPercentage", 96, 168, 18, "playersSleepingPercentage", 100, 5, "%"));
    private static final List<Toggle> TOGGLES = List.of(
        new Toggle("insomnia", 8, 28, 31, 7, GameArt::phantom, "doInsomnia"),
        new Toggle("respawn", 112, GROUND - 16, 16, 16, (ctx, x, y, c) -> GameArt.block(ctx, "respawn_anchor_side4", x, y, c),
            "doImmediateRespawn"));

    public BedDetail(Function<String, Integer> ruleNumber, Function<String, Boolean> ruleOn,
                     BiConsumer<String, String> setValue, Runnable onBack) {
        super(ruleNumber, ruleOn, setValue, onBack);
    }

    @Override
    protected int sceneHeight() {
        return H;
    }

    @Override
    protected String titleKey() {
        return "gui.panel.world.slice.bed";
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
    protected void paintScene(OwoUIDrawContext ctx, int bx, int by, float partialTicks) {
        var font = MinecraftClient.getInstance().textRenderer;
        // the night sky and its stars, the moon
        for (int r = HEADER; r < GROUND; r++) {
            double t = (r - HEADER) / (double) (GROUND - HEADER);
            ctx.fill(bx, by + r, bx + W, by + r + 1, 0xFF000000 | mix(0x0C1030, 0x30386E, t));
        }
        for (int i = 0; i < 22; i++) {
            int sx = (i * 53 + 11) % W, sy = HEADER + 2 + (i * 31 + 7) % (GROUND - HEADER - 30);
            ctx.fill(bx + sx, by + sy, bx + sx + 1, by + sy + 1, 0xCCE6E6FF);
        }
        var world = MinecraftClient.getInstance().world;
        int phase = world == null ? 0 : (int) Math.floorMod(Math.floorDiv(world.getTimeOfDay(), 24000L), 8L);
        GameArt.sunOrMoon(ctx, false, phase, bx + 119, by + 25, 12);   // tonight's moon
        // the ground: grass blocks, then dirt down to the bottom; a dark panel for the lower numbers
        ground(ctx, bx, by + GROUND, by + H);
        ctx.fill(bx + 4, by + 112, bx + W - 4, by + H - 4, 0xEE18181E);
        // the spawn ring: as wide as the radius (drawn to scale up to the screen's width)
        int radius = number("spawnRadius", 10);
        int rx = Math.min(64, 8 + radius * 3), ry = Math.min(14, 3 + radius);
        ellipse(ctx, bx + CX, by + GROUND, rx, ry, 0xFFFFD84A);
        GameArt.bed(ctx, bx + CX - 16, by + GROUND - 9);
        String label = font.trimToWidth(Text.translatable("gamerule.spawnRadius").getString(), W - 8);
        ctx.drawText(font, label, bx + CX - font.getWidth(label) / 2, by + GROUND - 50, 0xFFFFE278, false);
        // the spawn chunks: (2r+1)² squares round the spawn's (lit), shrunk to fit
        int cr = number("spawnChunkRadius", 2);
        int n = Math.min(2 * cr + 1, 11), cell = n <= 5 ? 4 : n <= 7 ? 3 : 2;
        int gx = bx + 50 - n * cell / 2, gy = by + 140 - n * cell / 2;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                boolean spawn = i == n / 2 && j == n / 2;
                ctx.fill(gx + i * cell, gy + j * cell, gx + i * cell + cell - 1, gy + j * cell + cell - 1, spawn ? 0xFFFFD84A : 0xFF5A6E46);
            }
        }
        ctx.drawText(font, font.trimToWidth(Text.translatable("gamerule.spawnChunkRadius").getString(), W - 18), bx + 9, by + 116, 0xFFDCDCE8, false);
        // the share who must sleep: four beds, as many slept in as the share asks of four players
        int pct = number("playersSleepingPercentage", 100);
        int need = Math.max(1, (int) Math.ceil(4 * pct / 100.0));
        ctx.drawText(font, font.trimToWidth(Text.translatable("gamerule.playersSleepingPercentage").getString(), W - 18), bx + 9, by + 154, 0xFFDCDCE8, false);
        for (int k = 0; k < 4; k++) {
            int x = bx + 12 + k * 18, y = by + 174;
            boolean asleep = k < need;
            float[] c = GameArt.tint(asleep);   // a bed, small: the pillow, the blanket (slept in: as the game has it)
            GameArt.texture(ctx, "block/white_wool", x, y - 2, 4, 4, 0, 0, 4, 4, 16, 16, c);
            GameArt.texture(ctx, "block/red_wool", x + 4, y - 1, 10, 3, 0, 0, 10, 3, 16, 16, c);
            GameArt.texture(ctx, "block/oak_planks", x, y + 2, 14, 2, 0, 0, 14, 2, 16, 16, c);
            if (asleep) ctx.drawText(font, "z", x + 7, y - 9, 0xFFC8C8FF, false);
        }
        ctx.drawText(font, font.trimToWidth(GuiText.tr("gui.panel.world.bed.sleepers", need).getString(), W - 12),
            bx + 9, by + 184, 0xFF8A8A9A, false);
    }

    /** Grass blocks from {@code top} down, dirt under them, to {@code bottom} (the last row cut to fit). */
    static void ground(OwoUIDrawContext ctx, int bx, int top, int bottom) {
        for (int c = 0; c * GameArt.B < W; c++) {   // the screen isn't a whole number of blocks wide: the last cut
            int x = bx + c * GameArt.B, w = Math.min(GameArt.B, W - c * GameArt.B);
            GameArt.texture(ctx, "block/grass_block_side", x, top, w, GameArt.B, 0, 0, w, GameArt.B, 16, 16, GameArt.ON);
            GameArt.texture(ctx, "block/grass_block_side_overlay", x, top, w, GameArt.B, 0, 0, w, GameArt.B, 16, 16, GameArt.GRASS);
            for (int y = top + GameArt.B; y < bottom; y += GameArt.B) {
                int h = Math.min(GameArt.B, bottom - y);
                GameArt.texture(ctx, "block/dirt", x, y, w, h, 0, 0, w, h, 16, 16, GameArt.ON);
            }
        }
    }

    private static int mix(int a, int b, double t) {
        int r = (int) Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = (int) Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = (int) Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return (r << 16) | (g << 8) | bl;
    }
}
