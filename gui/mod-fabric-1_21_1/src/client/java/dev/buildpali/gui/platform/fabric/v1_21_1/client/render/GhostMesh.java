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
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.function.Function;

/**
 * A ghost's geometry, built once and kept on the GPU. The ghosts used to run every block's model through the block
 * renderer every frame (a 4096-block paste ghost took 46 ms of each frame); a mesh is built when what it shows changes
 * (its key: the cells and their blocks, the same objects while they're unchanged) and each frame is only drawn, moved
 * to where the ghost is.
 * <p>
 * Blocks are built as the game draws a block held or carried (its model at full light, tinted as its kind is) in the
 * ghost's alpha; outlines as a line box round each cell. Coordinates are relative to the ghost's anchor.
 */
final class GhostMesh {

    private static final int FULL_LIGHT = LightmapTextureManager.MAX_LIGHT_COORDINATE;

    private final boolean lines;
    private VertexBuffer buffer;
    private Object key;
    private boolean empty;

    private GhostMesh(boolean lines) {
        this.lines = lines;
    }

    /** A mesh of blocks (drawn in the entity-translucent layer). */
    static GhostMesh blocks() {
        return new GhostMesh(false);
    }

    /** A mesh of cell outlines (drawn in the lines layer). */
    static GhostMesh outlines() {
        return new GhostMesh(true);
    }

    /** Whether it's built for {@code key} (the same object). */
    boolean builtFor(Object key) {
        return this.key == key && (buffer != null || empty);
    }

    boolean isEmpty() {
        return empty || buffer == null;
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
        return prepare(false, cells.size() * 24 * 36 + 256, consumer -> {
            var brm = MinecraftClient.getInstance().getBlockRenderManager();
            VertexConsumer ghost = new AlphaOverrideVertexConsumer(consumer, alpha);
            VertexConsumerProvider provider = layer -> ghost;
            MatrixStack m = new MatrixStack();
            for (Map.Entry<BlockPos, BlockState> e : cells.entrySet()) {
                if (e.getValue() == null) continue;
                BlockPos p = e.getKey();
                m.push();
                m.translate(p.getX(), p.getY(), p.getZ());
                try {
                    brm.renderBlockAsEntity(e.getValue(), m, provider, FULL_LIGHT, OverlayTexture.DEFAULT_UV);
                } catch (Exception ignored) {
                }
                m.pop();
            }
            return null;
        });
    }

    /** Builds it as a line box round each of {@code cells} (relative positions), coloured as the ghosts are. */
    void buildOutlines(Object key, BlockPos[] cells, float r, float g, float b, float a) {
        build(key, cells.length * 24 * 28 + 256, consumer -> {
            MatrixStack m = new MatrixStack();
            for (BlockPos p : cells) {
                WorldRenderer.drawBox(m, consumer, p.getX(), p.getY(), p.getZ(), p.getX() + 1, p.getY() + 1, p.getZ() + 1, r, g, b, a);
            }
            return null;
        });
    }

    private void build(Object key, int bytes, Function<VertexConsumer, Void> fill) {
        upload(key, prepare(lines, bytes, fill));
    }

    /** Vertices built but not yet on the GPU: the memory they are in, freed by {@link #upload} or {@link #close}. */
    static final class Prepared implements AutoCloseable {
        private final BufferAllocator allocator;
        private BuiltBuffer built;

        private Prepared(BufferAllocator allocator, BuiltBuffer built) {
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

    private static Prepared prepare(boolean lines, int bytes, Function<VertexConsumer, Void> fill) {
        BufferAllocator allocator = new BufferAllocator(Math.max(256, bytes));
        try {
            BufferBuilder builder = lines
                ? new BufferBuilder(allocator, VertexFormat.DrawMode.LINES, VertexFormats.LINES)
                : new BufferBuilder(allocator, VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
            fill.apply(builder);
            return new Prepared(allocator, builder.endNullable());
        } catch (RuntimeException e) {
            allocator.close();
            throw e;
        }
    }

    /** Puts {@code prepared} on the GPU as this mesh for {@code key} (render thread), and frees its memory. */
    void upload(Object key, Prepared prepared) {
        close();
        this.key = key;
        try {
            if (prepared.built == null) {
                empty = true;
                return;
            }
            buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
            buffer.bind();
            buffer.upload(prepared.built);   // the upload closes the built buffer
            prepared.built = null;
            VertexBuffer.unbind();
        } finally {
            prepared.close();
        }
    }

    /** Draws it with its anchor at {@code anchor} (a world block position), seen from {@code cam}. */
    void draw(MatrixStack matrices, Vec3d cam, BlockPos anchor) {
        if (buffer == null || empty) return;
        RenderLayer layer = lines ? RenderLayer.getLines() : RenderLayer.getEntityTranslucent(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
        matrices.push();
        matrices.translate(anchor.getX() - cam.x, anchor.getY() - cam.y, anchor.getZ() - cam.z);
        Matrix4f view = new Matrix4f(matrices.peek().getPositionMatrix());
        matrices.pop();
        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        layer.startDrawing();
        buffer.bind();
        buffer.draw(view, RenderSystem.getProjectionMatrix(), RenderSystem.getShader());
        VertexBuffer.unbind();
        layer.endDrawing();
    }

    /** Frees its GPU buffer. */
    void close() {
        if (buffer != null) {
            buffer.close();
            buffer = null;
        }
        key = null;
        empty = false;
    }
}
