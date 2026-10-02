package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import io.wispforest.owo.ui.core.OwoUIDrawContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * The bed's detail screen: a night sky over the ground, the bed with its spawn ring (as wide as the spawn radius),
 * the phantom (insomnia) in the sky and the respawn anchor (immediate respawn) by the bed; under the ground, the spawn
 * chunks (a little map, (2r+1)² chunks, spawn's lit) and the share of players who must sleep (four beds, as many
 * slept in as the share asks).
 */
public final class BedDetail extends DetailScreen {

    private static final int H = 196, GROUND = 98, CX = 68;
    private static final List<Plate> PLATES = List.of(
        new Plate("spawnRadius", CX - 9, GROUND - 32, 18, "spawnRadius", 64, 1, ""),
        new Plate("spawnChunkRadius", 96, 120, 18, "spawnChunkRadius", 32, 1, ""),
        new Plate("playersSleepingPercentage", 96, 154, 18, "playersSleepingPercentage", 100, 5, "%"));
    private static final List<Toggle> TOGGLES = List.of(
        new Toggle("insomnia", 14, 30, 7, 6, tex("insomnia_on"), tex("insomnia_off"), "doInsomnia"),
        new Toggle("respawn", 112, GROUND - 7, 8, 7, tex("respawn_on"), tex("respawn_off"), "doImmediateRespawn"));
    private static final Identifier BED = tex("bed_on");

    public BedDetail(Function<String, Integer> ruleNumber, Function<String, Boolean> ruleOn,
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
        ctx.fill(bx + 118, by + 18, bx + 124, by + 24, 0xFFF0F0E0);
        // the ground: grass, then dirt, down to the bottom; a dark panel for the lower numbers
        ctx.fill(bx, by + GROUND, bx + W, by + GROUND + 2, 0xFF5DAB45);
        for (int r = GROUND + 2; r < H; r++) ctx.fill(bx, by + r, bx + W, by + r + 1, (r % 3 == 0) ? 0xFF6A4A32 : 0xFF79553A);
        ctx.fill(bx + 4, by + 112, bx + W - 4, by + H - 4, 0xEE18181E);
        // the spawn ring: as wide as the radius (drawn to scale up to the screen's width)
        int radius = number("spawnRadius", 10);
        int rx = Math.min(64, 8 + radius * 3), ry = Math.min(14, 3 + radius);
        ellipse(ctx, bx + CX, by + GROUND, rx, ry, 0xFFFFD84A);
        ctx.drawTexture(BED, bx + CX - 9, by + GROUND - 8, 0, 0, 18, 8, 18, 8);
        String label = Text.translatable("gamerule.spawnRadius").getString();
        ctx.drawText(font, font.trimToWidth(label, CX - 16), bx + CX - 13 - Math.min(font.getWidth(label), CX - 16), by + GROUND - 31, 0xFFFFE278, false);
        // the spawn chunks: (2r+1)² squares round the spawn's (lit), shrunk to fit
        int cr = number("spawnChunkRadius", 2);
        int n = Math.min(2 * cr + 1, 11), cell = n <= 5 ? 4 : n <= 7 ? 3 : 2;
        int gx = bx + 70 - n * cell / 2, gy = by + 124 - n * cell / 2;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                boolean spawn = i == n / 2 && j == n / 2;
                ctx.fill(gx + i * cell, gy + j * cell, gx + i * cell + cell - 1, gy + j * cell + cell - 1, spawn ? 0xFFFFD84A : 0xFF5A6E46);
            }
        }
        ctx.drawText(font, font.trimToWidth(Text.translatable("gamerule.spawnChunkRadius").getString(), 50), bx + 9, by + 121, 0xFFDCDCE8, false);
        // the share who must sleep: four beds, as many slept in as the share asks of four players
        int pct = number("playersSleepingPercentage", 100);
        int need = Math.max(1, (int) Math.ceil(4 * pct / 100.0));
        ctx.drawText(font, font.trimToWidth(Text.translatable("gamerule.playersSleepingPercentage").getString(), 82), bx + 9, by + 155, 0xFFDCDCE8, false);
        for (int k = 0; k < 4; k++) {
            int x = bx + 12 + k * 18, y = by + 172;
            boolean asleep = k < need;
            ctx.fill(x, y, x + 12, y + 4, asleep ? 0xFFB02E26 : 0xFF46282A);
            ctx.fill(x, y - 2, x + 4, y + 2, asleep ? 0xFFE8E8E8 : 0xFF8A8A8A);
            if (asleep) ctx.drawText(font, "z", x + 7, y - 9, 0xFFC8C8FF, false);
        }
        ctx.drawText(font, font.trimToWidth(dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText.tr("gui.panel.world.bed.sleepers", need).getString(), W - 12),
            bx + 9, by + 183, 0xFF8A8A9A, false);
    }

    private static int mix(int a, int b, double t) {
        int r = (int) Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = (int) Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = (int) Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return (r << 16) | (g << 8) | bl;
    }
}
