package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.util.Identifier;

/**
 * The game's own art, drawn into the world panel's pictures (the cross-section and the dial): its blocks
 * from the block atlas (animated as the game animates them), its items with the thickness of a dropped item, its mobs
 * as little boxes from their skins, its HUD's sprites, the sun and the moon.
 */
final class GameArt {

    static final int B = 16;
    static final float[] ON = {1, 1, 1}, OFF = {0.5f, 0.5f, 0.56f};
    static final float[] GRASS = rgb(0x91BD59), WATER = rgb(0x3F76E4), FOLIAGE = rgb(0x48B518), LEATHER = rgb(0xA06540);

    private GameArt() {
    }

    static float[] tint(boolean on) {
        return on ? ON : OFF;
    }

    static void grass(DrawContext ctx, int x, int y, float[] c) {
        block(ctx, "grass_block_side", x, y, c);
        block(ctx, "grass_block_side_overlay", x, y, mul(GRASS, c));
    }

    static void backBlock(DrawContext ctx, String name, int x, int y) {
        block(ctx, name, x, y, new float[]{0.42f, 0.42f, 0.42f});
    }

    static void sunOrMoon(DrawContext ctx, boolean sun, int phase, int cx, int cy, int size) {
        int q = size * 2;
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        if (sun) texture(ctx, "environment/sun", cx - q / 2, cy - q / 2, q, q, 0, 0, 32, 32, 32, 32, ON);
        else texture(ctx, "environment/moon_phases", cx - q / 2, cy - q / 2, q, q, (phase % 4) * 32, (phase / 4) * 32, 32, 32, 128, 64, ON);
        RenderSystem.defaultBlendFunc();
    }

    static void blockSized(DrawContext ctx, String name, int x, int y, int size, float[] c) {
        sprite(ctx, "block/" + name, x, y, size, size, c);
    }

    static Identifier vanilla(String path) {
        return Identifier.ofVanilla(path);
    }

    static void sprite(DrawContext ctx, String name, int x, int y, int w, int h, float[] c) {
        var sprite = MinecraftClient.getInstance().getSpriteAtlas(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE).apply(vanilla(name));
        ctx.drawSprite(x, y, 0, w, h, sprite, c[0], c[1], c[2], 1f);
    }

    static void block(DrawContext ctx, String name, int x, int y, float[] c) {
        sprite(ctx, "block/" + name, x, y, B, B, c);
    }

    static void sealOpaqueAlpha(DrawContext ctx, int x0, int y0, int x1, int y1) {
        ctx.draw();
        RenderSystem.colorMask(false, false, false, true);
        ctx.fill(x0, y0, x1, y1, 0xFF000000);
        ctx.draw();
        RenderSystem.colorMask(true, true, true, true);
    }

    static void texture(DrawContext ctx, String path, int x, int y, int w, int h, float u, float v,
                        int rw, int rh, int tw, int th, float[] c) {
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(c[0], c[1], c[2], 1f);
        ctx.drawTexture(vanilla("textures/" + path + ".png"), x, y, w, h, u, v, rw, rh, tw, th);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    static void gui(DrawContext ctx, String name, int x, int y, int w, int h, float[] c) {
        RenderSystem.setShaderColor(c[0], c[1], c[2], 1f);
        ctx.drawGuiTexture(vanilla(name), x, y, w, h);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    static void item(DrawContext ctx, String name, int x, int y, int size, float[] c) {
        sprite(ctx, "item/" + name, x, y, size, size, c);
    }

    static void itemDepth(DrawContext ctx, String name, int x, int y, int size, float[] tint, float[] c) {
        float[] t = tint == null ? c : mul(tint, c);
        sprite(ctx, name, x + 1, y + 1, size, size, new float[]{t[0] * 0.45f, t[1] * 0.45f, t[2] * 0.45f});
        sprite(ctx, name, x, y, size, size, t);
    }

    static void floating(DrawContext ctx, String name, int x, int y, float[] tint, float[] c) {
        itemDepth(ctx, name, x + 2, y + 2, 12, tint, c);
    }

    static void dropped(DrawContext ctx, String name, int x, int floorY, int size, float[] c) {
        int sx = x + (B - size) / 2;
        ctx.fill(sx + 1, floorY - 2, sx + size - 1, floorY - 1, 0x5A000000);
        ctx.fill(sx + 2, floorY - 1, sx + size - 2, floorY, 0x5A000000);
        itemDepth(ctx, name, sx, floorY - size - 4, size, null, c);
    }

    static void box(DrawContext ctx, String tex, int tw, int th, int x, int y, int d,
                    int fu, int fv, int fw, int fh, int su, int sv, int sw, int tu, int tv, int thh, float[] c) {
        float[] top = {Math.min(1, c[0] * 1.08f), Math.min(1, c[1] * 1.08f), Math.min(1, c[2] * 1.08f)};
        float[] side = {c[0] * 0.62f, c[1] * 0.62f, c[2] * 0.62f};
        float[] front = {c[0] * 0.92f, c[1] * 0.92f, c[2] * 0.92f};
        for (int j = 0; j < d; j++) {
            texture(ctx, tex, x + d - j, y + j, fw, 1, tu, tv + j * thh / (float) d, fw, Math.max(1, thh / d), tw, th, top);
        }
        for (int i = 0; i < d; i++) {
            texture(ctx, tex, x + fw + i, y + d - i - 1, 1, fh, su + i * sw / (float) d, sv, Math.max(1, sw / d), fh, tw, th, side);
        }
        texture(ctx, tex, x, y + d, fw, fh, fu, fv, fw, fh, tw, th, front);
    }

    static void steve(DrawContext ctx, int x, int y, float[] c) {
        String s = "entity/player/wide/steve";
        box(ctx, s, 64, 64, x + 4, y + 20, 2, 4, 20, 4, 12, 0, 20, 4, 4, 16, 4, c);
        box(ctx, s, 64, 64, x + 8, y + 20, 2, 20, 52, 4, 12, 16, 52, 4, 20, 48, 4, c);
        box(ctx, s, 64, 64, x, y + 8, 2, 44, 20, 4, 12, 40, 20, 4, 44, 16, 4, c);
        box(ctx, s, 64, 64, x + 4, y + 8, 2, 20, 20, 8, 12, 16, 20, 4, 20, 16, 4, c);
        box(ctx, s, 64, 64, x + 12, y + 8, 2, 36, 52, 4, 12, 32, 52, 4, 36, 48, 4, c);
        box(ctx, s, 64, 64, x + 4, y, 2, 8, 8, 8, 8, 0, 8, 8, 8, 0, 8, c);
        texture(ctx, s, x + 4, y + 2, 8, 8, 40, 8, 8, 8, 64, 64, c);
    }

    static void creeper(DrawContext ctx, int x, int y, float[] c) {
        String t = "entity/creeper/creeper";
        box(ctx, t, 64, 32, x, y + 20, 2, 4, 20, 4, 6, 0, 20, 4, 4, 16, 4, c);
        box(ctx, t, 64, 32, x + 4, y + 20, 2, 4, 20, 4, 6, 0, 20, 4, 4, 16, 4, c);
        box(ctx, t, 64, 32, x, y + 8, 2, 20, 20, 8, 12, 16, 20, 4, 20, 16, 4, c);
        box(ctx, t, 64, 32, x, y, 2, 8, 8, 8, 8, 0, 8, 8, 8, 0, 8, c);
    }

    static void phantom(DrawContext ctx, int x, int y, float[] c) {
        String t = "entity/phantom";
        texture(ctx, t, x, y, 12, 7, 25, 25, 12, 7, 64, 64, c);
        texture(ctx, t, x + 12, y + 2, 7, 3, 5, 5, 7, 3, 64, 64, c);
        texture(ctx, t, x + 19, y, 12, 7, 25, 25, 12, 7, 64, 64, c);
    }

    static void chest(DrawContext ctx, int x, int y, float[] c) {
        String t = "entity/chest/normal";
        texture(ctx, t, x, y, 14, 5, 14, 14, 14, 5, 64, 64, c);
        texture(ctx, t, x, y + 5, 14, 10, 14, 33, 14, 10, 64, 64, c);
        texture(ctx, t, x + 6, y + 3, 2, 4, 1, 1, 2, 4, 64, 64, c);
    }

    static void bed(DrawContext ctx, int x, int y) {
        bed(ctx, x, y, ON);
    }

    static void bed(DrawContext ctx, int x, int y, float[] c) {
        texture(ctx, "block/white_wool", x, y, 8, 6, 0, 0, 8, 6, 16, 16, c);
        texture(ctx, "block/red_wool", x + 8, y, 16, 6, 0, 0, 16, 6, 16, 16, c);
        texture(ctx, "block/red_wool", x + 24, y, 8, 6, 0, 0, 8, 6, 16, 16, c);
        texture(ctx, "block/oak_planks", x, y + 6, 16, 3, 0, 0, 16, 3, 16, 16, c);
        texture(ctx, "block/oak_planks", x + 16, y + 6, 16, 3, 0, 0, 16, 3, 16, 16, c);
    }

    static void rail(DrawContext ctx, int x, int y) {
        ctx.fill(x, y, x + B, y + 1, 0xFFA8A8A8);
        ctx.fill(x, y + 1, x + B, y + 2, 0xFF6E6E6E);
        for (int i = 0; i < B; i += 4) ctx.fill(x + i + 1, y + 2, x + i + 3, y + 3, 0xFF6B4F2E);
    }

    static void minecart(DrawContext ctx, int x, int y, float[] c) {
        String t = "entity/minecart";
        float[] side = {c[0] * 0.62f, c[1] * 0.62f, c[2] * 0.62f};
        for (int j = 0; j < 2; j++) ctx.fill(x + 2 - j, y + j, x + 18 - j, y + j + 1, 0xFF28282C);
        for (int i = 0; i < 2; i++) texture(ctx, t, x + 16 + i, y + 1 - i, 1, 8, i, 1, 1, 8, 64, 32, side);
        texture(ctx, t, x, y + 2, 16, 8, 2, 1, 16, 8, 64, 32, c);
    }

    static float[] rgb(int c) {
        return new float[]{((c >> 16) & 0xFF) / 255f, ((c >> 8) & 0xFF) / 255f, (c & 0xFF) / 255f};
    }

    static float[] mul(float[] a, float[] b) {
        return new float[]{a[0] * b[0], a[1] * b[1], a[2] * b[2]};
    }

    static int darker(int c) {
        return (((c >> 16) & 0xFF) * 11 / 20 << 16) | (((c >> 8) & 0xFF) * 11 / 20 << 8) | ((c & 0xFF) * 11 / 20);
    }
}
