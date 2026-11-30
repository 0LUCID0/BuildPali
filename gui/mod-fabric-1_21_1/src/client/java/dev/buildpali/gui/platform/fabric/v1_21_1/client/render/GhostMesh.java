package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
        upload(key, prepareBlocks(cells, alpha));
    }

    /**
     * The vertices for {@link #buildBlocks}, worked out on any thread (the block models are read only, as the game's own
     * chunk builders read them); {@link #upload} puts them on the GPU on the render thread.
     */
    static Prepared prepareBlocks(Map<BlockPos, BlockState> cells, float alpha) {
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
            for (Map.Entry<BlockPos, BlockState> e : cells.entrySet()) {
                if (e.getValue() == null) continue;
                if (e.getValue().isAir()) {
                    // air: a block there now that the edit takes away (GhostRemovals puts these in), not nothing
                    removed.add(e.getKey());
                    continue;
                }
                BlockPos p = e.getKey();
                m.push();
                m.translate(p.getX(), p.getY(), p.getZ());
                try {
                    brm.renderBlockAsEntity(e.getValue(), m, provider, FULL_LIGHT, OverlayTexture.DEFAULT_UV);
                } catch (Exception ignored) {
                }
                m.pop();
            }
            if (!removed.isEmpty()) {
                RenderLayer quads = RenderLayer.getDebugQuads();
                BufferAllocator allocator = new BufferAllocator(removed.size() * 24 * 16 + 256);
                BufferBuilder builder = new BufferBuilder(allocator, quads.getDrawMode(), quads.getVertexFormat());
                LayerBuilder bucket = new LayerBuilder(quads, allocator, builder, builder);
                buckets.put(quads, bucket);
                for (BlockPos p : removed) removalBox(builder, p);
            }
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

    /**
     * A removed block: a red see-through box a hair bigger than the block, so it shows on the block's faces (the block
     * is still there in the world) without flickering against them.
     */
    private static void removalBox(VertexConsumer c, BlockPos p) {
        float e = 0.004f;
        float x0 = p.getX() - e, y0 = p.getY() - e, z0 = p.getZ() - e, x1 = p.getX() + 1 + e, y1 = p.getY() + 1 + e, z1 = p.getZ() + 1 + e;
        int col = PreviewPalette.removalColor();
        float[][] faces = {
            {x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1}, {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0},
            {x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0}, {x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1},
            {x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0}, {x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1} };
        for (float[] f : faces) {
            for (int i = 0; i < 12; i += 3) c.vertex(f[i], f[i + 1], f[i + 2]).color(col);
        }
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
            RenderSystem.enableDepthTest();
            ul.layer.startDrawing();
            RenderSystem.enableBlend();
            ul.buffer.bind();
            ul.buffer.draw(view, RenderSystem.getProjectionMatrix(), RenderSystem.getShader());
            VertexBuffer.unbind();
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
