package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.accessor.SpriteContentsAccessor;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.Sprite;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The blueprint browser's picture drawn with the blocks' own textures. Same isometric view
 * as the server's map-colour picture (from above the south-east corner, rays along
 * -(1,1,1)), but each pixel samples the texel where its ray meets the face, tinted as the
 * game tints it (grass, leaves) and shaded top / south / east. Transparent texels let the
 * ray go on, so glass and leaf gaps show what is behind them.
 *
 * <p>Built from the blueprint's blocks in the paste preview, so it needs all of them: the
 * caller falls back to the server's picture when the preview was capped. Render thread only
 * (models and sprites).</p>
 */
public final class BlueprintTextureRenderer {

    /** Voxels at most; a larger box keeps the server's picture. */
    private static final long MAX_CELLS = 4_000_000L;
    private static final double INV_SQRT2 = 1 / Math.sqrt(2);
    private static final double INV_SQRT6 = 1 / Math.sqrt(6);
    private static final int FACE_EAST = 0, FACE_TOP = 1, FACE_SOUTH = 2;
    private static final Direction[] FACE_DIRS = {Direction.EAST, Direction.UP, Direction.SOUTH};
    private static final float[] FACE_SHADE = {0.64f, 1.0f, 0.8f};

    /** A face's texture: the sprite's pixels and the tint the game multiplies them by. */
    private record FaceTexture(NativeImage image, int width, int height, int tint) {}

    private BlueprintTextureRenderer() {}

    /**
     * @param blocks positions relative to the blueprint's minimum corner → raw block state ids
     * @return size*size ABGR pixels, or null when there is nothing to draw
     */
    public static int[] render(Map<BlockPos, Integer> blocks, int size) {
        if (blocks == null || blocks.isEmpty() || size <= 0) return null;
        int w = 0, h = 0, l = 0;
        for (BlockPos p : blocks.keySet()) {
            if (p.getX() < 0 || p.getY() < 0 || p.getZ() < 0) return null;
            w = Math.max(w, p.getX() + 1);
            h = Math.max(h, p.getY() + 1);
            l = Math.max(l, p.getZ() + 1);
        }
        if ((long) w * h * l > MAX_CELLS) return null;
        int[] grid = new int[w * h * l];   // state id + 1; 0 = empty
        for (Map.Entry<BlockPos, Integer> e : blocks.entrySet()) {
            BlockPos p = e.getKey();
            BlockState st = Block.STATE_IDS.get(e.getValue());
            if (st == null || st.isAir() || st.getRenderType() == BlockRenderType.INVISIBLE) continue;
            grid[(p.getY() * l + p.getZ()) * w + p.getX()] = e.getValue() + 1;
        }

        Map<Long, FaceTexture> faces = new HashMap<>();
        int[] out = new int[size * size];
        double cx = w / 2.0, cy = h / 2.0, cz = l / 2.0;
        double spanRight = (w + l) * INV_SQRT2, spanUp = (w + 2.0 * h + l) * INV_SQRT6;
        double scale = Math.max(spanRight, spanUp) / (size * 0.94);
        double reach = w + h + l;
        boolean any = false;
        for (int py = 0; py < size; py++) {
            for (int px = 0; px < size; px++) {
                double a = (px + 0.5 - size / 2.0) * scale;
                double b = (size / 2.0 - (py + 0.5)) * scale;
                double ox = cx + a * INV_SQRT2 - b * INV_SQRT6 + reach;
                double oy = cy + 2 * b * INV_SQRT6 + reach;
                double oz = cz - a * INV_SQRT2 - b * INV_SQRT6 + reach;
                int c = march(grid, w, h, l, ox, oy, oz, faces);
                if (c != 0) {
                    out[py * size + px] = c;
                    any = true;
                }
            }
        }
        return any ? out : null;
    }

    /** First opaque texel along (-1,-1,-1) from (ox,oy,oz), as ABGR; 0 on a miss. */
    private static int march(int[] grid, int w, int h, int l, double ox, double oy, double oz,
                             Map<Long, FaceTexture> faces) {
        double tx = ox - w, ty = oy - h, tz = oz - l;
        double t = Math.max(tx, Math.max(ty, tz));
        double tExit = Math.min(ox, Math.min(oy, oz));
        if (t >= tExit) return 0;
        int face = t == ty ? FACE_TOP : t == tx ? FACE_EAST : FACE_SOUTH;
        int x = clamp((int) Math.floor(ox - t - 1e-9), w), y = clamp((int) Math.floor(oy - t - 1e-9), h),
            z = clamp((int) Math.floor(oz - t - 1e-9), l);
        double nextX = ox - x, nextY = oy - y, nextZ = oz - z;
        while (true) {
            int v = grid[(y * l + z) * w + x];
            if (v != 0) {
                // where the ray meets this face, in the face's own 0..1 coordinates
                double fx = ox - t - x, fy = oy - t - y, fz = oz - t - z;
                double u, vv;
                if (face == FACE_TOP) { u = fx; vv = fz; }
                else if (face == FACE_SOUTH) { u = fx; vv = 1 - fy; }
                else { u = 1 - fz; vv = 1 - fy; }
                int c = texel(v - 1, face, u, vv, faces);
                if (c != 0) return c;
                // a transparent texel: look through to what is behind
            }
            if (nextY <= nextX && nextY <= nextZ) {
                if (--y < 0) return 0;
                t = nextY; nextY += 1; face = FACE_TOP;
            } else if (nextX <= nextZ) {
                if (--x < 0) return 0;
                t = nextX; nextX += 1; face = FACE_EAST;
            } else {
                if (--z < 0) return 0;
                t = nextZ; nextZ += 1; face = FACE_SOUTH;
            }
        }
    }

    /** The shaded, tinted texel of state {@code id}'s {@code face} at (u, v); 0 if transparent. */
    private static int texel(int id, int face, double u, double v, Map<Long, FaceTexture> faces) {
        FaceTexture tex = faces.computeIfAbsent(((long) id << 2) | face, k -> faceTexture(id, face));
        if (tex == null) return 0;
        int px = Math.min(tex.width() - 1, Math.max(0, (int) (u * tex.width())));
        int py = Math.min(tex.height() - 1, Math.max(0, (int) (v * tex.height())));
        int abgr = tex.image().getColor(px, py);
        if ((abgr >>> 24) < 128) return 0;
        int r = abgr & 0xFF, g = (abgr >> 8) & 0xFF, bl = (abgr >> 16) & 0xFF;
        if (tex.tint() != -1) {
            r = r * ((tex.tint() >> 16) & 0xFF) / 255;
            g = g * ((tex.tint() >> 8) & 0xFF) / 255;
            bl = bl * (tex.tint() & 0xFF) / 255;
        }
        float s = FACE_SHADE[face];
        r = (int) (r * s); g = (int) (g * s); bl = (int) (bl * s);
        return 0xFF000000 | (bl << 16) | (g << 8) | r;
    }

    private static FaceTexture faceTexture(int id, int face) {
        try {
            BlockState state = Block.STATE_IDS.get(id);
            if (state == null) return null;
            MinecraftClient mc = MinecraftClient.getInstance();
            BakedModel model = mc.getBlockRenderManager().getModel(state);
            Direction dir = FACE_DIRS[face];
            BakedQuad quad = pick(model.getQuads(state, dir, Random.create(42L)), dir);
            if (quad == null) quad = pick(model.getQuads(state, null, Random.create(42L)), dir);
            Sprite sprite = quad != null ? quad.getSprite() : model.getParticleSprite();
            NativeImage image = ((SpriteContentsAccessor) sprite.getContents()).buildpali$getImage();
            if (image == null) return null;
            int tint = -1;
            if (quad != null && quad.hasColor()) {
                tint = mc.getBlockColors().getColor(state, null, null, quad.getColorIndex());
                if (tint == -1 && !state.getFluidState().isEmpty()) tint = 0x3F76E4;   // water without a biome
            }
            return new FaceTexture(image, sprite.getContents().getWidth(), sprite.getContents().getHeight(), tint);
        } catch (Exception e) {
            return null;
        }
    }

    /** The quad facing {@code dir}, else the first; null if none. */
    private static BakedQuad pick(List<BakedQuad> quads, Direction dir) {
        if (quads == null || quads.isEmpty()) return null;
        for (BakedQuad q : quads) if (q.getFace() == dir) return q;
        return quads.get(0);
    }

    private static int clamp(int v, int n) {
        return v < 0 ? 0 : v >= n ? n - 1 : v;
    }
}
