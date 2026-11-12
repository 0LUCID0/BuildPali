package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.core.logic.util.ThumbnailRaytracer;
import dev.buildpali.core.logic.util.ThumbnailRaytracer.BlockGeometry;
import dev.buildpali.core.logic.util.ThumbnailRaytracer.RenderOptions;
import dev.buildpali.core.logic.util.ThumbnailRaytracer.Tri;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.accessor.SpriteContentsAccessor;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.Sprite;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.EmptyBlockView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The blueprint browser's picture drawn with the blocks' own textures and 3D models.
 *
 * <p>Evaluates the four diagonal corners to pick the most informative facade, casts slightly
 * tilted orthographic rays against each block's baked {@link BakedQuad} triangles (falling back
 * to {@code VoxelShape} bounding boxes for entity-rendered blocks such as chests and skulls),
 * applies smooth voxel ambient occlusion, and refines non-full/silhouette edges with adaptive
 * 2x2 supersampling.</p>
 *
 * <p>Render thread only (models and sprites).</p>
 */
public final class BlueprintTextureRenderer {

    /** Voxels at most; a larger box keeps the server's picture. */
    private static final long MAX_CELLS = 4_000_000L;
    /** Indexed identically to ThumbnailRaytracer.FACE_* (EAST=0, TOP=1, SOUTH=2, WEST=3, BOTTOM=4, NORTH=5). */
    private static final Direction[] FACE_DIRS = {
        Direction.EAST, Direction.UP, Direction.SOUTH,
        Direction.WEST, Direction.DOWN, Direction.NORTH
    };
    private static final Direction[] ALL_MODEL_DIRS = {
        Direction.DOWN, Direction.NORTH, Direction.WEST,
        Direction.UP, Direction.SOUTH, Direction.EAST, null
    };
    private static final float[] FACE_SHADE = {0.68f, 1.00f, 0.82f, 0.64f, 0.54f, 0.78f};
    private static final int ALPHA_CUTOFF = 16;

    /** A face's texture: the sprite's pixels, the RGB tint, and optional alpha multiplier (e.g. fluids). */
    private record FaceTexture(NativeImage image, int width, int height, int tint, float alphaScale) {}

    /** Per-palette-entry textures: 6 axis faces for fast full cubes or particle fallback for boxes. */
    private record PaletteEntry(BlockGeometry geometry, int[] boxTexIds) {}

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

        int[] gpuCaptured = BlueprintPreview3DRenderer.captureThumbnail(blocks, size);
        if (gpuCaptured != null) {
            return gpuCaptured;
        }

        int[] grid = new int[w * h * l]; // palette index; 0 = empty
        Map<Integer, Integer> rawToPalette = new HashMap<>();
        List<BlockState> states = new ArrayList<>();
        states.add(null);

        for (Map.Entry<BlockPos, Integer> e : blocks.entrySet()) {
            int rawId = e.getValue();
            Integer palIdx = rawToPalette.get(rawId);
            if (palIdx == null) {
                BlockState st = Block.STATE_IDS.get(rawId);
                if (st == null || st.isAir()
                    || (st.getRenderType() == BlockRenderType.INVISIBLE && st.getFluidState().isEmpty())) {
                    rawToPalette.put(rawId, 0);
                    continue;
                }
                palIdx = states.size();
                states.add(st);
                rawToPalette.put(rawId, palIdx);
            }
            if (palIdx == 0) continue;
            BlockPos p = e.getKey();
            grid[(p.getY() * l + p.getZ()) * w + p.getX()] = palIdx;
        }

        if (states.size() <= 1) {
            return null;
        }

        boolean[] fullCubePalette = new boolean[states.size()];
        for (int i = 1; i < states.size(); i++) {
            fullCubePalette[i] = states.get(i).isOpaqueFullCube(EmptyBlockView.INSTANCE, BlockPos.ORIGIN);
        }

        int bestCorner = ThumbnailRaytracer.pickBestCorner(grid, w, h, l, fullCubePalette);
        double[] ray = ThumbnailRaytracer.tiltedRayForCorner(bestCorner);

        List<BlockGeometry> geometries = new ArrayList<>(states.size());
        List<int[]> boxTexTable = new ArrayList<>(states.size());
        geometries.add(null);
        boxTexTable.add(null);

        List<FaceTexture> textures = new ArrayList<>();
        Map<Long, Integer> texKeyToId = new HashMap<>();
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean anyRenderable = false;

        for (int i = 1; i < states.size(); i++) {
            PaletteEntry entry = buildPaletteEntry(mc, states.get(i), ray[0], ray[1], ray[2], textures, texKeyToId);
            if (entry == null) {
                geometries.add(null);
                boxTexTable.add(null);
            } else {
                geometries.add(entry.geometry());
                boxTexTable.add(entry.boxTexIds());
                anyRenderable = true;
            }
        }

        if (!anyRenderable) {
            return null;
        }

        int[] out = ThumbnailRaytracer.render(
            grid, w, h, l, geometries,
            new ThumbnailRaytracer.Shader() {
                @Override
                public int sampleBoxFace(int palIdx, int face, double u, double v) {
                    int[] texIds = boxTexTable.get(palIdx);
                    if (texIds == null || face < 0 || face >= texIds.length) return 0;
                    int texId = texIds[face];
                    if (texId < 0 || texId >= textures.size()) return 0;
                    return sampleTexel(textures.get(texId), u, v, FACE_SHADE[face]);
                }

                @Override
                public int sampleTri(int palIdx, Tri tri, double u, double v) {
                    if (tri.texId < 0 || tri.texId >= textures.size()) return 0;
                    return sampleTexel(textures.get(tri.texId), u, v, tri.shade);
                }
            },
            size,
            RenderOptions.enhanced(ray[0], ray[1], ray[2])
        );

        for (int c : out) {
            if (c != 0) return out;
        }
        return null;
    }

    private static PaletteEntry buildPaletteEntry(
        MinecraftClient mc,
        BlockState state,
        double rayDx, double rayDy, double rayDz,
        List<FaceTexture> textures,
        Map<Long, Integer> texKeyToId
    ) {
        try {
            BakedModel model = mc.getBlockRenderManager().getModel(state);

            if (state.getRenderType() == BlockRenderType.INVISIBLE && !state.getFluidState().isEmpty()) {
                boolean isWater = state.getFluidState().isIn(FluidTags.WATER);
                int texId = isWater
                    ? registerWaterSprite(mc, state, 0.78f, textures, texKeyToId)
                    : registerSpriteWithTint(model.getParticleSprite(), -1, 1.0f, textures, texKeyToId);
                if (texId < 0) return null;
                double fluidH = Math.max(0.125, Math.min(1.0, state.getFluidState().getHeight()));
                int[] fluidTexIds = {texId, texId, texId, texId, texId, texId};
                return new PaletteEntry(
                    BlockGeometry.ofBoxes(new double[]{0.0, 0.0, 0.0, 1.0, fluidH, 1.0}, isWater),
                    fluidTexIds
                );
            }

            Random rand = Random.create(42L);

            // Fast path for plain opaque full cubes with exactly 1 quad per face and no un-culled overlays
            if (state.isOpaqueFullCube(EmptyBlockView.INSTANCE, BlockPos.ORIGIN)) {
                rand.setSeed(42L);
                List<BakedQuad> nullQuads = model.getQuads(state, null, rand);
                if (nullQuads.isEmpty()) {
                    BakedQuad[] faceQuads = new BakedQuad[FACE_DIRS.length];
                    boolean simpleCube = true;
                    for (int f = 0; f < FACE_DIRS.length; f++) {
                        rand.setSeed(42L);
                        List<BakedQuad> fq = model.getQuads(state, FACE_DIRS[f], rand);
                        if (fq.size() != 1) {
                            simpleCube = false;
                            break;
                        }
                        faceQuads[f] = fq.get(0);
                    }
                    if (simpleCube) {
                        int[] texIds = new int[FACE_DIRS.length];
                        for (int f = 0; f < FACE_DIRS.length; f++) {
                            texIds[f] = registerTexture(mc, state, faceQuads[f].getSprite(),
                                faceQuads[f].hasColor() ? faceQuads[f].getTintIndex() : -1, textures, texKeyToId);
                        }
                        return new PaletteEntry(BlockGeometry.fullCube(), texIds);
                    }
                }
            }

            // General triangle-soup extraction from all BakedQuads (handles stairs, slabs, fences, flowers, overlays, etc.)
            List<Tri> tris = new ArrayList<>();
            int quadOrder = 0;
            for (Direction dir : ALL_MODEL_DIRS) {
                rand.setSeed(42L);
                List<BakedQuad> quads = model.getQuads(state, dir, rand);
                for (BakedQuad q : quads) {
                    Sprite sprite = q.getSprite();
                    int texId = registerTexture(mc, state, sprite, q.hasColor() ? q.getTintIndex() : -1, textures, texKeyToId);
                    if (texId < 0) {
                        quadOrder++;
                        continue;
                    }
                    appendQuadTris(q, sprite, texId, quadOrder++, rayDx, rayDy, rayDz, tris);
                }
            }

            if (!tris.isEmpty()) {
                if (!state.getFluidState().isEmpty() && state.getFluidState().isIn(FluidTags.WATER)) {
                    int waterTexId = registerWaterSprite(mc, state, 0.72f, textures, texKeyToId);
                    if (waterTexId >= 0) {
                        float fluidH = Math.max(0.125f, Math.min(0.996f, state.getFluidState().getHeight()));
                        appendWaterBoxTris(waterTexId, fluidH, rayDx, rayDy, rayDz, tris);
                    }
                }
                return new PaletteEntry(BlockGeometry.ofTris(tris.toArray(Tri[]::new)), null);
            }

            // Fallback for builtin/entity blocks without baked quads (chests, skulls, banners, decorated pots, conduits)
            Sprite particle = model.getParticleSprite();
            int particleTexId = registerTexture(mc, state, particle, -1, textures, texKeyToId);
            if (particleTexId < 0) {
                return null;
            }
            int[] fallbackTexIds = {
                particleTexId, particleTexId, particleTexId,
                particleTexId, particleTexId, particleTexId
            };
            List<Box> boxes = state.getOutlineShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN).getBoundingBoxes();
            if (!boxes.isEmpty()) {
                List<double[]> raw = new ArrayList<>(boxes.size());
                for (Box box : boxes) {
                    raw.add(new double[]{box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ});
                }
                BlockGeometry geom = ThumbnailRaytracer.geometryFromBoxes(raw, false);
                if (geom != null) {
                    return new PaletteEntry(geom, fallbackTexIds);
                }
            }
            return new PaletteEntry(BlockGeometry.fullCube(), fallbackTexIds);
        } catch (Exception e) {
            return null;
        }
    }

    private static void appendQuadTris(
        BakedQuad q,
        Sprite sprite,
        int texId,
        int quadOrder,
        double rayDx, double rayDy, double rayDz,
        List<Tri> out
    ) {
        int[] v = q.getVertexData();
        int stride = v.length / 4;
        if (stride < 6) return;

        float u0 = sprite.getMinU(), u1 = sprite.getMaxU();
        float v0 = sprite.getMinV(), v1 = sprite.getMaxV();
        float du = u1 - u0, dv = v1 - v0;

        float x0 = Float.intBitsToFloat(v[0]), y0 = Float.intBitsToFloat(v[1]), z0 = Float.intBitsToFloat(v[2]);
        float tu0 = normUv(Float.intBitsToFloat(v[4]), u0, du);
        float tv0 = normUv(Float.intBitsToFloat(v[5]), v0, dv);

        int o1 = stride;
        float x1 = Float.intBitsToFloat(v[o1]), y1 = Float.intBitsToFloat(v[o1 + 1]), z1 = Float.intBitsToFloat(v[o1 + 2]);
        float tu1 = normUv(Float.intBitsToFloat(v[o1 + 4]), u0, du);
        float tv1 = normUv(Float.intBitsToFloat(v[o1 + 5]), v0, dv);

        int o2 = stride * 2;
        float x2 = Float.intBitsToFloat(v[o2]), y2 = Float.intBitsToFloat(v[o2 + 1]), z2 = Float.intBitsToFloat(v[o2 + 2]);
        float tu2 = normUv(Float.intBitsToFloat(v[o2 + 4]), u0, du);
        float tv2 = normUv(Float.intBitsToFloat(v[o2 + 5]), v0, dv);

        int o3 = stride * 3;
        float x3 = Float.intBitsToFloat(v[o3]), y3 = Float.intBitsToFloat(v[o3 + 1]), z3 = Float.intBitsToFloat(v[o3 + 2]);
        float tu3 = normUv(Float.intBitsToFloat(v[o3 + 4]), u0, du);
        float tv3 = normUv(Float.intBitsToFloat(v[o3 + 5]), v0, dv);

        emitQuadTris(x0, y0, z0, tu0, tv0, x1, y1, z1, tu1, tv1, x2, y2, z2, tu2, tv2, x3, y3, z3, tu3, tv3,
            rayDx, rayDy, rayDz, texId, quadOrder, out);
    }

    private static void emitQuadTris(
        float x0, float y0, float z0, float tu0, float tv0,
        float x1, float y1, float z1, float tu1, float tv1,
        float x2, float y2, float z2, float tu2, float tv2,
        float x3, float y3, float z3, float tu3, float tv3,
        double rayDx, double rayDy, double rayDz,
        int texId, int quadOrder,
        List<Tri> out
    ) {
        Tri t1 = Tri.createFrontFacing(x0, y0, z0, tu0, tv0, x1, y1, z1, tu1, tv1, x2, y2, z2, tu2, tv2, rayDx, rayDy, rayDz, texId, quadOrder);
        if (t1 != null) out.add(t1);
        Tri t2 = Tri.createFrontFacing(x0, y0, z0, tu0, tv0, x2, y2, z2, tu2, tv2, x3, y3, z3, tu3, tv3, rayDx, rayDy, rayDz, texId, quadOrder);
        if (t2 != null) out.add(t2);
    }

    private static void appendWaterBoxTris(
        int texId,
        float fluidH,
        double rayDx, double rayDy, double rayDz,
        List<Tri> out
    ) {
        float x0 = 0.002f, y0 = 0.002f, z0 = 0.002f;
        float x1 = 0.998f, y1 = fluidH, z1 = 0.998f;
        // +Y top, +X east, +Z south, -X west, -Y bottom, -Z north (outward CCW winding)
        emitQuadTris(x0, y1, z0, 0f, 0f, x0, y1, z1, 0f, 1f, x1, y1, z1, 1f, 1f, x1, y1, z0, 1f, 0f, rayDx, rayDy, rayDz, texId, -1, out);
        emitQuadTris(x1, y0, z0, 0f, 1f, x1, y1, z0, 0f, 0f, x1, y1, z1, 1f, 0f, x1, y0, z1, 1f, 1f, rayDx, rayDy, rayDz, texId, -1, out);
        emitQuadTris(x0, y0, z1, 0f, 1f, x1, y0, z1, 1f, 1f, x1, y1, z1, 1f, 0f, x0, y1, z1, 0f, 0f, rayDx, rayDy, rayDz, texId, -1, out);
        emitQuadTris(x0, y0, z0, 0f, 1f, x0, y0, z1, 1f, 1f, x0, y1, z1, 1f, 0f, x0, y1, z0, 0f, 0f, rayDx, rayDy, rayDz, texId, -1, out);
        emitQuadTris(x0, y0, z0, 0f, 0f, x1, y0, z0, 1f, 0f, x1, y0, z1, 1f, 1f, x0, y0, z1, 0f, 1f, rayDx, rayDy, rayDz, texId, -1, out);
        emitQuadTris(x0, y0, z0, 0f, 1f, x0, y1, z0, 0f, 0f, x1, y1, z0, 1f, 0f, x1, y0, z0, 1f, 1f, rayDx, rayDy, rayDz, texId, -1, out);
    }

    private static int registerWaterSprite(
        MinecraftClient mc,
        BlockState state,
        float alphaScale,
        List<FaceTexture> textures,
        Map<Long, Integer> texKeyToId
    ) {
        Sprite waterSprite = mc.getBlockRenderManager().getModel(state.getFluidState().getBlockState()).getParticleSprite();
        int tint = BlockTintHelper.resolveWaterTint(mc, state);
        return registerSpriteWithTint(waterSprite, tint, alphaScale, textures, texKeyToId);
    }

    private static float normUv(float raw, float min, float span) {
        return Math.abs(span) > 1e-7f ? (raw - min) / span : 0.0f;
    }

    private static int registerTexture(
        MinecraftClient mc,
        BlockState state,
        Sprite sprite,
        int tintIndex,
        List<FaceTexture> textures,
        Map<Long, Integer> texKeyToId
    ) {
        int tint = tintIndex >= 0 ? BlockTintHelper.resolveTint(mc, state, tintIndex) : -1;
        return registerSpriteWithTint(sprite, tint, 1.0f, textures, texKeyToId);
    }

    private static int registerSpriteWithTint(
        Sprite sprite,
        int tint,
        float alphaScale,
        List<FaceTexture> textures,
        Map<Long, Integer> texKeyToId
    ) {
        if (sprite == null) return -1;
        NativeImage image = ((SpriteContentsAccessor) sprite.getContents()).buildpali$getImage();
        if (image == null) return -1;
        long key = ((long) System.identityHashCode(sprite) << 32) ^ (tint & 0xFFFFFFFFL) ^ (Float.floatToRawIntBits(alphaScale) * 31L);
        Integer existing = texKeyToId.get(key);
        if (existing != null) {
            FaceTexture ft = textures.get(existing);
            if (ft.image() == image && ft.tint() == tint && Math.abs(ft.alphaScale() - alphaScale) < 1e-4f) {
                return existing;
            }
        }
        int id = textures.size();
        textures.add(new FaceTexture(image, sprite.getContents().getWidth(), sprite.getContents().getHeight(), tint, alphaScale));
        texKeyToId.putIfAbsent(key, id);
        return id;
    }

    private static int sampleTexel(FaceTexture tex, double u, double v, float shade) {
        double cu = u < 0.0 ? 0.0 : u > 1.0 ? 1.0 : u;
        double cv = v < 0.0 ? 0.0 : v > 1.0 ? 1.0 : v;
        int px = Math.min(tex.width() - 1, Math.max(0, (int) (cu * tex.width())));
        int py = Math.min(tex.height() - 1, Math.max(0, (int) (cv * tex.height())));
        int abgr = tex.image().getColor(px, py);
        int alpha = (abgr >>> 24) & 0xFF;
        if (tex.alphaScale() < 0.999f) {
            alpha = (int) (alpha * tex.alphaScale());
        }
        if (alpha < ALPHA_CUTOFF) return 0;
        int r = abgr & 0xFF, g = (abgr >> 8) & 0xFF, bl = (abgr >> 16) & 0xFF;
        if (tex.tint() != -1) {
            r = r * ((tex.tint() >> 16) & 0xFF) / 255;
            g = g * ((tex.tint() >> 8) & 0xFF) / 255;
            bl = bl * (tex.tint() & 0xFF) / 255;
        }
        r = (int) (r * shade);
        g = (int) (g * shade);
        bl = (int) (bl * shade);
        return (alpha << 24) | (bl << 16) | (g << 8) | r;
    }
}
