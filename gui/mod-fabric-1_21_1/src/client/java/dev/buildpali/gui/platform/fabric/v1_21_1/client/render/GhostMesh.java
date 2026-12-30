package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Ghost;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.TexturedRenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * A ghost's geometry, built once and kept on the GPU. The ghosts used to run every block's model through the block
 * renderer every frame (a 4096-block paste ghost took 46 ms of each frame); a mesh is built when what it shows changes
 * (its key: the cells and their blocks, the same objects while they're unchanged) and each frame is only drawn, moved
 * to where the ghost is.
 * <p>
 * Blocks are built as the game draws a block held or carried (its model at full light, tinted as its kind is) in the
 * ghost's alpha, bucketed by target texture atlas so {@code ENTITYBLOCK_ANIMATED} blocks (chests, beds, shulkers,
 * pots, signs, banners) sample their own atlases instead of {@code blocks.png}; outlines as a line box round each
 * cell. Coordinates are relative to the ghost's anchor.
 * <p>Parts: block meshes per texture atlas layer · semantic layers (colour, removal and skip pattern boxes) · outline
 * lines · region skin faces · prepared and uploaded GPU layers
 */
final class GhostMesh {

    private static final int FULL_LIGHT = LightmapTextureManager.MAX_LIGHT_COORDINATE;
    private static volatile Map<RenderLayer, RenderLayer> translucentMap;

    private final boolean lines;
    private List<UploadedLayer> uploadedLayers;
    private Object key;
    private boolean empty;

    private GhostMesh(boolean lines) {
        this.lines = lines;
    }

    /** A mesh of blocks (drawn in the matching entity-translucent atlas layers). */
    static GhostMesh blocks() {
        return new GhostMesh(false);
    }

    /** A mesh of cell outlines (drawn in the lines layer). */
    static GhostMesh outlines() {
        return new GhostMesh(true);
    }

    /** Whether it's built for {@code key} (the same object). */
    boolean builtFor(Object key) {
        return this.key == key && (empty || (uploadedLayers != null && !uploadedLayers.isEmpty()));
    }

    boolean isEmpty() {
        return empty || uploadedLayers == null || uploadedLayers.isEmpty();
    }

    /** Builds it from {@code cells} (relative position to block, null blocks skipped), in alpha {@code alpha}. */
    void buildBlocks(Object key, Map<BlockPos, BlockState> cells, float alpha) {
        buildBlocks(key, cells, null, alpha);
    }

    /** Builds it from {@code cells}, letting {@code skipped} override placement/removal (§7 state > placement). */
    void buildBlocks(Object key, Map<BlockPos, BlockState> cells, Set<BlockPos> skipped, float alpha) {
        upload(key, prepareBlocks(cells, skipped, alpha));
    }

    static Prepared prepareBlocks(Map<BlockPos, BlockState> cells, float alpha) {
        return prepareBlocks(cells, null, alpha);
    }

    /**
     * The vertices for {@link #buildBlocks}, worked out on any thread (the block models are read only, as the game's own
     * chunk builders read them); {@link #upload} puts them on the GPU on the render thread.
     */
    static Prepared prepareBlocks(Map<BlockPos, BlockState> cells, Set<BlockPos> skipped, float alpha) {
        RenderLayer blockLayer = RenderLayer.getEntityTranslucent(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
        Map<RenderLayer, LayerBuilder> buckets = new LinkedHashMap<>();
        List<PreparedLayer> ready = new ArrayList<>();
        try {
            var brm = MinecraftClient.getInstance().getBlockRenderManager();
            VertexConsumerProvider provider = requested -> {
                RenderLayer target = ghostLayerFor(requested);
                LayerBuilder bucket = buckets.get(target);
                if (bucket == null) {
                    int cap = target.equals(blockLayer) ? Math.max(256, cells.size() * 24 * 36 + 256) : 4096;
                    BufferAllocator allocator = new BufferAllocator(cap);
                    try {
                        BufferBuilder builder = new BufferBuilder(allocator, target.getDrawMode(), target.getVertexFormat());
                        bucket = new LayerBuilder(target, allocator, builder, new AlphaOverrideVertexConsumer(builder, alpha));
                        buckets.put(target, bucket);
                    } catch (RuntimeException e) {
                        allocator.close();
                        throw e;
                    }
                }
                return bucket.consumer;
            };
            MatrixStack m = new MatrixStack();
            List<BlockPos> removed = new ArrayList<>();
            List<BlockPos> skippedList = new ArrayList<>();
            for (Map.Entry<BlockPos, BlockState> e : cells.entrySet()) {
                BlockPos p = e.getKey();
                if (skipped != null && skipped.contains(p)) {
                    skippedList.add(p);
                    continue;
                }
                if (e.getValue() == null) continue;
                if (e.getValue().isAir()) {
                    // air: a block there now that the edit takes away (GhostRemovals puts these in), not nothing
                    removed.add(p);
                    continue;
                }
                m.push();
                m.translate(p.getX(), p.getY(), p.getZ());
                try {
                    brm.renderBlockAsEntity(e.getValue(), m, provider, FULL_LIGHT, OverlayTexture.DEFAULT_UV);
                } catch (Exception ignored) {
                }
                m.pop();
            }
            if (skipped != null) {
                for (BlockPos sp : skipped) {
                    if (!cells.containsKey(sp)) skippedList.add(sp);
                }
            }
            appendSemanticLayers(buckets, removed, skippedList);
            for (LayerBuilder bucket : buckets.values()) {
                BuiltBuffer built = bucket.builder.endNullable();
                if (built != null) {
                    ready.add(new PreparedLayer(bucket.layer, bucket.allocator, built));
                } else {
                    bucket.allocator.close();
                }
            }
            return new Prepared(ready);
        } catch (RuntimeException e) {
            for (LayerBuilder bucket : buckets.values()) {
                boolean transferred = false;
                for (PreparedLayer pl : ready) {
                    if (pl.allocator == bucket.allocator) {
                        transferred = true;
                        break;
                    }
                }
                if (!transferred) bucket.allocator.close();
            }
            for (PreparedLayer pl : ready) pl.close();
            throw e;
        }
    }

    private static void appendSemanticLayers(Map<RenderLayer, LayerBuilder> buckets,
                                             Collection<BlockPos> removed, Collection<BlockPos> skipped) {
        int remCount = removed != null ? removed.size() : 0;
        int skipCount = skipped != null ? skipped.size() : 0;
        if (remCount == 0 && skipCount == 0) return;

        RenderLayer quads = RenderLayer.getDebugQuads();
        BufferAllocator quadAlloc = new BufferAllocator((remCount + skipCount) * 24 * 16 + 256);
        BufferBuilder quadBuilder = new BufferBuilder(quadAlloc, quads.getDrawMode(), quads.getVertexFormat());
        buckets.put(quads, new LayerBuilder(quads, quadAlloc, quadBuilder, quadBuilder));
        if (remCount > 0) {
            for (BlockPos p : removed) colorBox(quadBuilder, p, Ghost.REMOVE_FILL, 0.004f);
        }
        if (skipCount > 0) {
            for (BlockPos p : skipped) colorBox(quadBuilder, p, Ghost.SKIP_FILL, 0.0045f);
        }

        RenderLayer linesLayer = RenderLayer.getLines();
        BufferAllocator lineAlloc = new BufferAllocator((remCount + skipCount) * 24 * 32 + 256);
        BufferBuilder lineBuilder = new BufferBuilder(lineAlloc, linesLayer.getDrawMode(), linesLayer.getVertexFormat());
        buckets.put(linesLayer, new LayerBuilder(linesLayer, lineAlloc, lineBuilder, lineBuilder));
        if (remCount > 0) {
            float rr = Ghost.r(Ghost.REMOVE_PATTERN), rg = Ghost.g(Ghost.REMOVE_PATTERN),
                rb = Ghost.b(Ghost.REMOVE_PATTERN), ra = Ghost.a(Ghost.REMOVE_PATTERN);
            for (BlockPos p : removed) removalPatternBox(lineBuilder, p, rr, rg, rb, ra);
        }
        if (skipCount > 0) {
            float sr = Ghost.r(Ghost.SKIP_PATTERN), sg = Ghost.g(Ghost.SKIP_PATTERN),
                sb = Ghost.b(Ghost.SKIP_PATTERN), sa = Ghost.a(Ghost.SKIP_PATTERN);
            for (BlockPos p : skipped) skipPatternBox(lineBuilder, p, sr, sg, sb, sa);
        }
    }

    /** Standalone semantic state mesh (removed red+X and/or protected-skip gray+hatch). */
    void buildSemanticCells(Object key, Collection<BlockPos> removed, Collection<BlockPos> skipped) {
        Map<RenderLayer, LayerBuilder> buckets = new LinkedHashMap<>();
        List<PreparedLayer> ready = new ArrayList<>();
        try {
            appendSemanticLayers(buckets, removed, skipped);
            for (LayerBuilder bucket : buckets.values()) {
                BuiltBuffer built = bucket.builder.endNullable();
                if (built != null) {
                    ready.add(new PreparedLayer(bucket.layer, bucket.allocator, built));
                } else {
                    bucket.allocator.close();
                }
            }
            upload(key, new Prepared(ready));
        } catch (RuntimeException e) {
            for (LayerBuilder bucket : buckets.values()) {
                boolean transferred = ready.stream().anyMatch(pl -> pl.allocator == bucket.allocator);
                if (!transferred) bucket.allocator.close();
            }
            for (PreparedLayer pl : ready) pl.close();
            throw e;
        }
    }

    /** Outset pale-yellow wireframe outlines for blocks that will overwrite existing non-air world blocks (§7). */
    void buildOverwriteOutlines(Object key, Collection<BlockPos> cells) {
        if (cells == null || cells.isEmpty()) {
            upload(key, new Prepared(List.of()));
            return;
        }
        float r = Ghost.r(Ghost.OVERWRITE_OUTLINE), g = Ghost.g(Ghost.OVERWRITE_OUTLINE),
            b = Ghost.b(Ghost.OVERWRITE_OUTLINE), a = Ghost.a(Ghost.OVERWRITE_OUTLINE);
        upload(key, prepareSingle(RenderLayer.getLines(), cells.size() * 24 * 28 + 256, consumer -> {
            MatrixStack m = new MatrixStack();
            float e = 0.005f;
            for (BlockPos p : cells) {
                WorldRenderer.drawBox(m, consumer,
                    p.getX() - e, p.getY() - e, p.getZ() - e,
                    p.getX() + 1 + e, p.getY() + 1 + e, p.getZ() + 1 + e,
                    r, g, b, a);
            }
            return null;
        }));
    }

    /**
     * Simplified large-ghost representation (§7): outer-surface solid translucent hull + outer bounding box outline,
     * keeping state overlays separate.
     */
    void buildLargeFallback(Object key, Collection<BlockPos> cells, int surfaceArgb,
                            float lineR, float lineG, float lineB, float lineA) {
        if (cells == null || cells.isEmpty()) {
            upload(key, new Prepared(List.of()));
            return;
        }
        it.unimi.dsi.fastutil.longs.LongOpenHashSet packed = new it.unimi.dsi.fastutil.longs.LongOpenHashSet(cells.size() * 2);
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos p : cells) {
            packed.add(p.asLong());
            minX = Math.min(minX, p.getX()); minY = Math.min(minY, p.getY()); minZ = Math.min(minZ, p.getZ());
            maxX = Math.max(maxX, p.getX()); maxY = Math.max(maxY, p.getY()); maxZ = Math.max(maxZ, p.getZ());
        }

        List<PreparedLayer> ready = new ArrayList<>(2);
        RenderLayer quads = RenderLayer.getDebugQuads();
        BufferAllocator quadAlloc = new BufferAllocator(Math.max(256, Math.min(cells.size(), 30_000) * 6 * 4 * 16 / 3 + 256));
        BufferBuilder quadBuilder = new BufferBuilder(quadAlloc, quads.getDrawMode(), quads.getVertexFormat());
        try {
            float e = 0.004f;
            int[][] dirs = { {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0} };
            it.unimi.dsi.fastutil.longs.LongIterator it = packed.iterator();
            while (it.hasNext()) {
                long l = it.nextLong();
                int x = BlockPos.unpackLongX(l), y = BlockPos.unpackLongY(l), z = BlockPos.unpackLongZ(l);
                float x0 = x - e, y0 = y - e, z0 = z - e, x1 = x + 1 + e, y1 = y + 1 + e, z1 = z + 1 + e;
                float[][] faces = {
                    {x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1}, {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0},
                    {x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0}, {x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1},
                    {x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0}, {x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1} };
                for (int f = 0; f < 6; f++) {
                    if (packed.contains(BlockPos.asLong(x + dirs[f][0], y + dirs[f][1], z + dirs[f][2]))) continue;
                    for (int i = 0; i < 12; i += 3) quadBuilder.vertex(faces[f][i], faces[f][i + 1], faces[f][i + 2]).color(surfaceArgb);
                }
            }
            BuiltBuffer quadBuilt = quadBuilder.endNullable();
            if (quadBuilt != null) {
                ready.add(new PreparedLayer(quads, quadAlloc, quadBuilt));
            } else {
                quadAlloc.close();
            }

            RenderLayer linesLayer = RenderLayer.getLines();
            BufferAllocator lineAlloc = new BufferAllocator(24 * 32 + 256);
            BufferBuilder lineBuilder = new BufferBuilder(lineAlloc, linesLayer.getDrawMode(), linesLayer.getVertexFormat());
            try {
                float be = 0.01f;
                WorldRenderer.drawBox(new MatrixStack(), lineBuilder,
                    minX - be, minY - be, minZ - be,
                    maxX + 1 + be, maxY + 1 + be, maxZ + 1 + be,
                    lineR, lineG, lineB, lineA);
                BuiltBuffer lineBuilt = lineBuilder.endNullable();
                if (lineBuilt != null) {
                    ready.add(new PreparedLayer(linesLayer, lineAlloc, lineBuilt));
                } else {
                    lineAlloc.close();
                }
            } catch (RuntimeException ex) {
                lineAlloc.close();
                throw ex;
            }
            upload(key, new Prepared(ready));
        } catch (RuntimeException ex) {
            if (ready.stream().noneMatch(pl -> pl.allocator == quadAlloc)) quadAlloc.close();
            for (PreparedLayer pl : ready) pl.close();
            throw ex;
        }
    }

    private static void colorBox(VertexConsumer c, BlockPos p, int col, float e) {
        float x0 = p.getX() - e, y0 = p.getY() - e, z0 = p.getZ() - e;
        float x1 = p.getX() + 1 + e, y1 = p.getY() + 1 + e, z1 = p.getZ() + 1 + e;
        float[][] faces = {
            {x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1}, {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0},
            {x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0}, {x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1},
            {x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0}, {x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1} };
        for (float[] f : faces) {
            for (int i = 0; i < 12; i += 3) c.vertex(f[i], f[i + 1], f[i + 2]).color(col);
        }
    }

    /** Colorblind X pattern drawn on all 6 faces of a removed block cell (§7). */
    private static void removalPatternBox(VertexConsumer c, BlockPos p, float r, float g, float b, float a) {
        float e = 0.006f;
        float x0 = p.getX() - e, y0 = p.getY() - e, z0 = p.getZ() - e;
        float x1 = p.getX() + 1 + e, y1 = p.getY() + 1 + e, z1 = p.getZ() + 1 + e;
        addLine(c, x0, y0, z0, x1, y0, z1, r, g, b, a); addLine(c, x1, y0, z0, x0, y0, z1, r, g, b, a);
        addLine(c, x0, y1, z0, x1, y1, z1, r, g, b, a); addLine(c, x1, y1, z0, x0, y1, z1, r, g, b, a);
        addLine(c, x0, y0, z0, x1, y1, z0, r, g, b, a); addLine(c, x1, y0, z0, x0, y1, z0, r, g, b, a);
        addLine(c, x0, y0, z1, x1, y1, z1, r, g, b, a); addLine(c, x1, y0, z1, x0, y1, z1, r, g, b, a);
        addLine(c, x0, y0, z0, x0, y1, z1, r, g, b, a); addLine(c, x0, y1, z0, x0, y0, z1, r, g, b, a);
        addLine(c, x1, y0, z0, x1, y1, z1, r, g, b, a); addLine(c, x1, y1, z0, x1, y0, z1, r, g, b, a);
    }

    /** Colorblind diagonal hatch pattern drawn on all 6 faces of a protected/skipped block cell (§7). */
    private static void skipPatternBox(VertexConsumer c, BlockPos p, float r, float g, float b, float a) {
        float e = 0.0065f;
        float x0 = p.getX() - e, y0 = p.getY() - e, z0 = p.getZ() - e;
        float x1 = p.getX() + 1 + e, y1 = p.getY() + 1 + e, z1 = p.getZ() + 1 + e;
        float xm = (x0 + x1) * 0.5f, ym = (y0 + y1) * 0.5f, zm = (z0 + z1) * 0.5f;
        addLine(c, x0, y0, zm, xm, y0, z1, r, g, b, a); addLine(c, xm, y0, z0, x1, y0, zm, r, g, b, a);
        addLine(c, x0, y1, zm, xm, y1, z1, r, g, b, a); addLine(c, xm, y1, z0, x1, y1, zm, r, g, b, a);
        addLine(c, x0, ym, z0, xm, y1, z0, r, g, b, a); addLine(c, xm, y0, z0, x1, ym, z0, r, g, b, a);
        addLine(c, x0, ym, z1, xm, y1, z1, r, g, b, a); addLine(c, xm, y0, z1, x1, ym, z1, r, g, b, a);
        addLine(c, x0, ym, z0, x0, y1, zm, r, g, b, a); addLine(c, x0, y0, zm, x0, ym, z1, r, g, b, a);
        addLine(c, x1, ym, z0, x1, y1, zm, r, g, b, a); addLine(c, x1, y0, zm, x1, ym, z1, r, g, b, a);
    }

    private static void addLine(VertexConsumer c, float x0, float y0, float z0, float x1, float y1, float z1,
                                float r, float g, float b, float a) {
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        float nx = len > 1e-6f ? dx / len : 0f;
        float ny = len > 1e-6f ? dy / len : 1f;
        float nz = len > 1e-6f ? dz / len : 0f;
        c.vertex(x0, y0, z0).color(r, g, b, a).normal(nx, ny, nz);
        c.vertex(x1, y1, z1).color(r, g, b, a).normal(nx, ny, nz);
    }

    /**
     * Builds it as the outer skin of {@code cells} (relative positions packed with {@link BlockPos#asLong}): each face
     * with no cell beyond it, in see-through {@code argb}. A region of many blocks (what a magic select would take)
     * reads as one body, and costs its surface, not its volume.
     */
    void buildHull(Object key, it.unimi.dsi.fastutil.longs.LongSet cells, int argb) {
        RenderLayer quads = RenderLayer.getDebugQuads();
        upload(key, prepareSingle(quads, Math.max(256, cells.size() * 6 * 4 * 16 / 3), c -> {
            float e = 0.004f;
            int[][] dirs = { {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0} };
            it.unimi.dsi.fastutil.longs.LongIterator it = cells.iterator();
            while (it.hasNext()) {
                long l = it.nextLong();
                int x = BlockPos.unpackLongX(l), y = BlockPos.unpackLongY(l), z = BlockPos.unpackLongZ(l);
                float x0 = x - e, y0 = y - e, z0 = z - e, x1 = x + 1 + e, y1 = y + 1 + e, z1 = z + 1 + e;
                float[][] faces = {
                    {x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1}, {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0},
                    {x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0}, {x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1},
                    {x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0}, {x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1} };
                for (int f = 0; f < 6; f++) {
                    if (cells.contains(BlockPos.asLong(x + dirs[f][0], y + dirs[f][1], z + dirs[f][2]))) continue;
                    for (int i = 0; i < 12; i += 3) c.vertex(faces[f][i], faces[f][i + 1], faces[f][i + 2]).color(argb);
                }
            }
            return null;
        }));
    }

    /**
     * The outer block faces of {@code region} (each face of a cell in it whose neighbour is not), relative to
     * {@code origin}, in see-through {@code argb}: a shape drawn as Minecraft draws blocks, at any size. Worked out on
     * any thread; null when it has more than {@code maxFaces} faces (it stops there).
     */
    static Prepared prepareRegionSkin(dev.buildpali.api.region.Region region, BlockPos origin, int argb, int maxFaces) {
        dev.buildpali.api.world.BlockPos3i lo = region.getMinimumPoint(), hi = region.getMaximumPoint();
        int[][] dirs = { {0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0} };
        // the faces by plane (direction and where along its axis), each plane's faces as (u, v) cells
        java.util.Map<Long, it.unimi.dsi.fastutil.longs.LongOpenHashSet> planes = new java.util.HashMap<>();
        int faces = 0;
        for (int x = lo.getX(); x <= hi.getX(); x++)
            for (int y = lo.getY(); y <= hi.getY(); y++)
                for (int z = lo.getZ(); z <= hi.getZ(); z++) {
                    if (!region.contains(dev.buildpali.api.world.BlockPos3i.of(x, y, z))) continue;
                    for (int d = 0; d < 6; d++) {
                        if (region.contains(dev.buildpali.api.world.BlockPos3i.of(x + dirs[d][0], y + dirs[d][1], z + dirs[d][2]))) continue;
                        if (++faces > maxFaces) return null;
                        int rx = x - origin.getX(), ry = y - origin.getY(), rz = z - origin.getZ();
                        int plane, u, v;
                        if (d < 2) { plane = ry + (d == 1 ? 1 : 0); u = rx; v = rz; }
                        else if (d < 4) { plane = rz + (d == 3 ? 1 : 0); u = rx; v = ry; }
                        else { plane = rx + (d == 5 ? 1 : 0); u = rz; v = ry; }
                        planes.computeIfAbsent(planeKey(d, plane), k -> new it.unimi.dsi.fastutil.longs.LongOpenHashSet())
                            .add(uv(u, v));
                    }
                }
        // each plane's faces merged into as few rectangles as cover them (a plane of 100 x 100 faces is one quad): the
        // quads a face each overlapped at their seams, drawn twice there, and the seams shimmered as a grid
        RenderLayer quads = RenderLayer.getDebugQuads();
        BufferAllocator allocator = new BufferAllocator(1 << 18);
        try {
            BufferBuilder c = new BufferBuilder(allocator, quads.getDrawMode(), quads.getVertexFormat());
            for (var entry : planes.entrySet()) {
                int d = (int) (entry.getKey() >>> 40);
                int plane = (int) (entry.getKey() & 0xFFFFFFFFL);
                it.unimi.dsi.fastutil.longs.LongOpenHashSet cells = entry.getValue();
                long[] sorted = cells.toLongArray();
                java.util.Arrays.sort(sorted);
                for (long cell : sorted) {
                    if (!cells.contains(cell)) continue;   // taken by a rectangle already
                    int u0 = (int) (cell >> 32), v0 = (int) cell;
                    int u1 = u0 + 1;
                    while (cells.contains(uv(u1, v0))) u1++;
                    int v1 = v0 + 1;
                    grow:
                    while (true) {
                        for (int uu = u0; uu < u1; uu++) if (!cells.contains(uv(uu, v1))) break grow;
                        v1++;
                    }
                    for (int vv = v0; vv < v1; vv++) for (int uu = u0; uu < u1; uu++) cells.remove(uv(uu, vv));
                    rect(c, d, plane, u0, v0, u1, v1, argb);
                }
            }
            BuiltBuffer built = c.endNullable();
            if (built == null) {
                allocator.close();
                return new Prepared(List.of());
            }
            return new Prepared(List.of(new PreparedLayer(quads, allocator, built)));
        } catch (RuntimeException ex) {
            allocator.close();
            throw ex;
        }
    }

    private static long planeKey(int d, int plane) {
        return ((long) d << 40) | (plane & 0xFFFFFFFFL);
    }

    /** A plane's cell, its v sign-safe in the low 32 bits (so sorting runs along u, then v). */
    private static long uv(int u, int v) {
        return ((long) u << 32) | (v & 0xFFFFFFFFL);
    }

    /**
     * The rectangle u0..u1 x v0..v1 on plane {@code plane} of direction {@code d}, lifted off the blocks along its
     * normal (not grown sideways: grown, neighbouring quads overlapped) far enough not to flicker against them.
     */
    private static void rect(VertexConsumer c, int d, int plane, int u0, int v0, int u1, int v1, int argb) {
        float off = (d % 2 == 0 ? -1 : 1) * 0.01f;
        float p = plane + off;
        if (d < 2) {        // y plane: u = x, v = z
            c.vertex(u0, p, v0).color(argb); c.vertex(u1, p, v0).color(argb); c.vertex(u1, p, v1).color(argb); c.vertex(u0, p, v1).color(argb);
        } else if (d < 4) { // z plane: u = x, v = y
            c.vertex(u0, v0, p).color(argb); c.vertex(u0, v1, p).color(argb); c.vertex(u1, v1, p).color(argb); c.vertex(u1, v0, p).color(argb);
        } else {            // x plane: u = z, v = y
            c.vertex(p, v0, u0).color(argb); c.vertex(p, v1, u0).color(argb); c.vertex(p, v1, u1).color(argb); c.vertex(p, v0, u1).color(argb);
        }
    }

    /** One face of the box x0..x1 (0 down, 1 up, 2 north, 3 south, 4 west, 5 east) as a quad. */
    private static void face(VertexConsumer c, int d, float x0, float y0, float z0, float x1, float y1, float z1, int argb) {
        switch (d) {
            case 0 -> { c.vertex(x0, y0, z0).color(argb); c.vertex(x1, y0, z0).color(argb); c.vertex(x1, y0, z1).color(argb); c.vertex(x0, y0, z1).color(argb); }
            case 1 -> { c.vertex(x0, y1, z0).color(argb); c.vertex(x0, y1, z1).color(argb); c.vertex(x1, y1, z1).color(argb); c.vertex(x1, y1, z0).color(argb); }
            case 2 -> { c.vertex(x0, y0, z0).color(argb); c.vertex(x0, y1, z0).color(argb); c.vertex(x1, y1, z0).color(argb); c.vertex(x1, y0, z0).color(argb); }
            case 3 -> { c.vertex(x0, y0, z1).color(argb); c.vertex(x1, y0, z1).color(argb); c.vertex(x1, y1, z1).color(argb); c.vertex(x0, y1, z1).color(argb); }
            case 4 -> { c.vertex(x0, y0, z0).color(argb); c.vertex(x0, y0, z1).color(argb); c.vertex(x0, y1, z1).color(argb); c.vertex(x0, y1, z0).color(argb); }
            default -> { c.vertex(x1, y0, z0).color(argb); c.vertex(x1, y1, z0).color(argb); c.vertex(x1, y1, z1).color(argb); c.vertex(x1, y0, z1).color(argb); }
        }
    }

    /** Builds it as one line box {@code w} x {@code h} x {@code d} blocks from its anchor. */
    void buildBox(Object key, int w, int h, int d, float r, float g, float b, float a) {
        upload(key, prepareSingle(RenderLayer.getLines(), 24 * 28 + 256, consumer -> {
            WorldRenderer.drawBox(new MatrixStack(), consumer, 0, 0, 0, w, h, d, r, g, b, a);
            return null;
        }));
    }

    /** Builds it as a line box round each of {@code cells} (relative positions), coloured as the ghosts are. */
    void buildOutlines(Object key, BlockPos[] cells, float r, float g, float b, float a) {
        upload(key, prepareSingle(RenderLayer.getLines(), cells.length * 24 * 28 + 256, consumer -> {
            MatrixStack m = new MatrixStack();
            for (BlockPos p : cells) {
                WorldRenderer.drawBox(m, consumer, p.getX(), p.getY(), p.getZ(), p.getX() + 1, p.getY() + 1, p.getZ() + 1, r, g, b, a);
            }
            return null;
        }));
    }

    private static Prepared prepareSingle(RenderLayer layer, int bytes, Function<VertexConsumer, Void> fill) {
        BufferAllocator allocator = new BufferAllocator(Math.max(256, bytes));
        try {
            BufferBuilder builder = new BufferBuilder(allocator, layer.getDrawMode(), layer.getVertexFormat());
            fill.apply(builder);
            BuiltBuffer built = builder.endNullable();
            if (built == null) {
                allocator.close();
                return new Prepared(List.of());
            }
            return new Prepared(List.of(new PreparedLayer(layer, allocator, built)));
        } catch (RuntimeException e) {
            allocator.close();
            throw e;
        }
    }

    static RenderLayer ghostLayerFor(RenderLayer requested) {
        if (requested == null) {
            return RenderLayer.getEntityTranslucent(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
        }
        Map<RenderLayer, RenderLayer> map = translucentMap;
        if (map == null) {
            map = buildTranslucentMap();
            translucentMap = map;
        }
        return map.getOrDefault(requested, requested);
    }

    private static Map<RenderLayer, RenderLayer> buildTranslucentMap() {
        Map<RenderLayer, RenderLayer> map = new HashMap<>();
        addAtlasLayers(map, SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
        addAtlasLayers(map, TexturedRenderLayers.CHEST_ATLAS_TEXTURE);
        addAtlasLayers(map, TexturedRenderLayers.BEDS_ATLAS_TEXTURE);
        addAtlasLayers(map, TexturedRenderLayers.SHULKER_BOXES_ATLAS_TEXTURE);
        addAtlasLayers(map, TexturedRenderLayers.DECORATED_POT_ATLAS_TEXTURE);
        addAtlasLayers(map, TexturedRenderLayers.SIGNS_ATLAS_TEXTURE);
        addAtlasLayers(map, TexturedRenderLayers.BANNER_PATTERNS_ATLAS_TEXTURE);
        addAtlasLayers(map, TexturedRenderLayers.SHIELD_PATTERNS_ATLAS_TEXTURE);

        RenderLayer blocksTranslucent = RenderLayer.getEntityTranslucent(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
        map.put(RenderLayer.getSolid(), blocksTranslucent);
        map.put(RenderLayer.getCutout(), blocksTranslucent);
        map.put(RenderLayer.getCutoutMipped(), blocksTranslucent);
        map.put(RenderLayer.getTranslucent(), blocksTranslucent);
        map.put(RenderLayer.getTranslucentMovingBlock(), blocksTranslucent);
        map.put(RenderLayer.getTripwire(), blocksTranslucent);
        map.put(TexturedRenderLayers.getEntitySolid(), blocksTranslucent);
        map.put(TexturedRenderLayers.getEntityCutout(), blocksTranslucent);
        map.put(TexturedRenderLayers.getEntityTranslucentCull(), blocksTranslucent);
        map.put(TexturedRenderLayers.getItemEntityTranslucentCull(), blocksTranslucent);

        map.put(TexturedRenderLayers.getChest(), RenderLayer.getEntityTranslucent(TexturedRenderLayers.CHEST_ATLAS_TEXTURE));
        map.put(TexturedRenderLayers.getBeds(), RenderLayer.getEntityTranslucent(TexturedRenderLayers.BEDS_ATLAS_TEXTURE));
        map.put(TexturedRenderLayers.getShulkerBoxes(), RenderLayer.getEntityTranslucent(TexturedRenderLayers.SHULKER_BOXES_ATLAS_TEXTURE));
        RenderLayer signsTranslucent = RenderLayer.getEntityTranslucent(TexturedRenderLayers.SIGNS_ATLAS_TEXTURE);
        map.put(TexturedRenderLayers.getSign(), signsTranslucent);
        map.put(TexturedRenderLayers.getHangingSign(), signsTranslucent);
        map.put(TexturedRenderLayers.getBannerPatterns(), RenderLayer.getEntityTranslucent(TexturedRenderLayers.BANNER_PATTERNS_ATLAS_TEXTURE));
        map.put(TexturedRenderLayers.getShieldPatterns(), RenderLayer.getEntityTranslucent(TexturedRenderLayers.SHIELD_PATTERNS_ATLAS_TEXTURE));
        return Map.copyOf(map);
    }

    private static void addAtlasLayers(Map<RenderLayer, RenderLayer> map, Identifier atlas) {
        RenderLayer translucent = RenderLayer.getEntityTranslucent(atlas);
        map.put(RenderLayer.getEntitySolid(atlas), translucent);
        map.put(RenderLayer.getEntityCutout(atlas), translucent);
        map.put(RenderLayer.getEntityCutoutNoCull(atlas), translucent);
        map.put(RenderLayer.getEntityCutoutNoCullZOffset(atlas), translucent);
        map.put(RenderLayer.getEntityTranslucentCull(atlas), translucent);
        map.put(RenderLayer.getEntityNoOutline(atlas), translucent);
        map.put(RenderLayer.getItemEntityTranslucentCull(atlas), translucent);
        map.put(translucent, translucent);
    }

    private record LayerBuilder(RenderLayer layer, BufferAllocator allocator, BufferBuilder builder, VertexConsumer consumer) {}

    private static final class PreparedLayer implements AutoCloseable {
        final RenderLayer layer;
        final BufferAllocator allocator;
        BuiltBuffer built;

        PreparedLayer(RenderLayer layer, BufferAllocator allocator, BuiltBuffer built) {
            this.layer = layer;
            this.allocator = allocator;
            this.built = built;
        }

        @Override
        public void close() {
            if (built != null) built.close();
            built = null;
            allocator.close();
        }
    }

    private static final class UploadedLayer implements AutoCloseable {
        final RenderLayer layer;
        final VertexBuffer buffer;

        UploadedLayer(RenderLayer layer, VertexBuffer buffer) {
            this.layer = layer;
            this.buffer = buffer;
        }

        @Override
        public void close() {
            buffer.close();
        }
    }

    /** Vertices built but not yet on the GPU: the memory they are in, freed by {@link #upload} or {@link #close}. */
    static final class Prepared implements AutoCloseable {
        private final List<PreparedLayer> layers;

        private Prepared(List<PreparedLayer> layers) {
            this.layers = layers;
        }

        @Override
        public void close() {
            for (PreparedLayer layer : layers) {
                layer.close();
            }
        }
    }

    /** Puts {@code prepared} on the GPU as this mesh for {@code key} (render thread), and frees its memory. */
    void upload(Object key, Prepared prepared) {
        close();
        this.key = key;
        try {
            List<UploadedLayer> uploaded = new ArrayList<>(prepared.layers.size());
            for (PreparedLayer pl : prepared.layers) {
                if (pl.built == null) continue;
                VertexBuffer vb = new VertexBuffer(VertexBuffer.Usage.STATIC);
                try {
                    vb.bind();
                    vb.upload(pl.built); // the upload closes the built buffer
                    pl.built = null;
                    VertexBuffer.unbind();
                    uploaded.add(new UploadedLayer(pl.layer, vb));
                } catch (RuntimeException e) {
                    vb.close();
                    for (UploadedLayer u : uploaded) u.close();
                    throw e;
                }
            }
            this.uploadedLayers = uploaded;
            this.empty = uploaded.isEmpty();
        } finally {
            prepared.close();
        }
    }

    /** Draws it with its anchor at {@code anchor} (a world block position), seen from {@code cam}. */
    void draw(MatrixStack matrices, Vec3d cam, BlockPos anchor) {
        if (empty || uploadedLayers == null || uploadedLayers.isEmpty()) return;
        matrices.push();
        matrices.translate(anchor.getX() - cam.x, anchor.getY() - cam.y, anchor.getZ() - cam.z);
        Matrix4f view = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(matrices.peek().getPositionMatrix());
        matrices.pop();
        for (UploadedLayer ul : uploadedLayers) {
            ul.layer.startDrawing();
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.enablePolygonOffset();
            RenderSystem.polygonOffset(-1.0f, -1.0f);
            RenderSystem.enableBlend();
            ul.buffer.bind();
            ul.buffer.draw(view, RenderSystem.getProjectionMatrix(), RenderSystem.getShader());
            VertexBuffer.unbind();
            RenderSystem.polygonOffset(0.0f, 0.0f);
            RenderSystem.disablePolygonOffset();
            RenderSystem.depthMask(true);
            ul.layer.endDrawing();
        }
    }

    /** Frees its GPU buffer. */
    void close() {
        if (uploadedLayers != null) {
            for (UploadedLayer ul : uploadedLayers) {
                ul.close();
            }
            uploadedLayers = null;
        }
        key = null;
        empty = false;
    }
}
