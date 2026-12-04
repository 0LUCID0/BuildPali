package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;
import dev.buildpali.core.logic.util.ThumbnailRaytracer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.FluidBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.fluid.Fluid;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.EmptyBlockView;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws blueprint previews in GUI panels from cached GPU meshes and captures their offscreen thumbnails.
 *
 * <p>Builds static {@link VertexBuffer}s (split into cutout-opaque, translucent glass/fluids,
 * and up to 128 entity-rendered blocks such as chests/skulls/beds/banners) with baked corner
 * ambient occlusion and seamless neighbor face culling.</p>
 * <p>Thumbnails are 2x-SSAA orthographic captures that include entity-rendered blocks and voxel AO.
 * <p>Parts: panel draw · offscreen thumbnail capture (shader lights, best view ray, pixel readback) · scene build
 * into vertex buffers · model quads with corner AO and fluid faces
 */
public final class BlueprintPreview3DRenderer {

    private static final int FULL_LIGHT = LightmapTextureManager.MAX_LIGHT_COORDINATE;
    private static final int[] FULL_LIGHTS = {FULL_LIGHT, FULL_LIGHT, FULL_LIGHT, FULL_LIGHT};
    private static final int MAX_ENTITY_BLOCKS = 128;
    private static final long MAX_PICK_CELLS = 4_000_000L;
    private static final Direction[] ALL_MODEL_DIRS = {
        Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, null
    };

    private record EntityBlockEntry(BlockPos pos, BlockState state) {}

    private static final class BuiltScene {
        final VertexBuffer opaqueBuffer;
        final VertexBuffer translucentBuffer;
        final List<EntityBlockEntry> entityBlocks;
        final int minX, minY, minZ, maxX, maxY, maxZ;
        final double centerX, centerY, centerZ;
        final double boundingRadius;

        BuiltScene(
            VertexBuffer opaqueBuffer,
            VertexBuffer translucentBuffer,
            List<EntityBlockEntry> entityBlocks,
            int minX, int minY, int minZ, int maxX, int maxY, int maxZ
        ) {
            this.opaqueBuffer = opaqueBuffer;
            this.translucentBuffer = translucentBuffer;
            this.entityBlocks = entityBlocks;
            this.minX = minX; this.minY = minY; this.minZ = minZ;
            this.maxX = maxX; this.maxY = maxY; this.maxZ = maxZ;
            this.centerX = (minX + maxX + 1) * 0.5;
            this.centerY = (minY + maxY + 1) * 0.5;
            this.centerZ = (minZ + maxZ + 1) * 0.5;
            double sx = maxX - minX + 1.0;
            double sy = maxY - minY + 1.0;
            double sz = maxZ - minZ + 1.0;
            this.boundingRadius = Math.max(0.866, 0.5 * Math.sqrt(sx * sx + sy * sy + sz * sz));
        }

        boolean hasGeometry() {
            return opaqueBuffer != null || translucentBuffer != null || !entityBlocks.isEmpty();
        }

        void closeBuffers() {
            if (opaqueBuffer != null) opaqueBuffer.close();
            if (translucentBuffer != null) translucentBuffer.close();
        }
    }

    private static Object cachedKey;
    private static BuiltScene cachedScene;

    private BlueprintPreview3DRenderer() {}

    /**
     * Draws {@code blocks} rotated by {@code yawDeg}/{@code pitchDeg} inside GUI rectangle
     * {@code [x, y, w, h]}. Returns {@code false} if nothing renderable is loaded yet.
     */
    public static boolean draw(
        DrawContext ctx,
        Map<BlockPos, Integer> blocks,
        int x,
        int y,
        int w,
        int h,
        float yawDeg,
        float pitchDeg,
        float zoom
    ) {
        if (ctx == null || blocks == null || blocks.isEmpty() || w <= 2 || h <= 2) {
            return false;
        }
        ensureBuilt(blocks);
        if (cachedScene == null || !cachedScene.hasGeometry()) {
            return false;
        }

        ctx.draw();
        ctx.enableScissor(x, y, x + w, y + h);

        MatrixStack matrices = ctx.getMatrices();
        matrices.push();
        matrices.translate(x + w * 0.5, y + h * 0.5, 220.0);
        double fitScale = (Math.min(w, h) * 0.41 / Math.max(0.866, cachedScene.boundingRadius)) * zoom;
        matrices.scale((float) fitScale, (float) -fitScale, (float) fitScale);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitchDeg));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yawDeg));
        matrices.translate(-cachedScene.centerX, -cachedScene.centerY, -cachedScene.centerZ);

        Matrix4f modelView = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(matrices.peek().getPositionMatrix());

        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(true);
        double radYaw = Math.toRadians(yawDeg);
        applyThumbnailShaderLights(Math.sin(radYaw), -Math.cos(radYaw));

        try {
            drawScene(cachedScene, modelView, RenderSystem.getProjectionMatrix(), matrices);
        } finally {
            matrices.pop();
            RenderSystem.depthMask(true);
            RenderSystem.disableDepthTest();
            DiffuseLighting.enableGuiDepthLighting();
            ctx.disableScissor();
        }
        return true;
    }

    /**
     * Captures a high-accuracy orthographic 2D thumbnail with 2x SSAA, baked Voxel AO,
     * seamless translucent/fluid culling, and real entity-rendered blocks (chests, skulls,
     * beds, banners, conduits, etc.) onto an offscreen framebuffer.
     *
     * <p>Returns {@code null} if not on the render thread or GL context is unavailable so
     * callers can fall back seamlessly to the CPU raytracer.</p>
     */
    public static int[] captureThumbnail(Map<BlockPos, Integer> blocks, int size) {
        if (blocks == null || blocks.isEmpty() || size <= 0 || !RenderSystem.isOnRenderThread()) {
            return null;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getFramebuffer() == null) {
            return null;
        }

        double[] ray = pickBestRay(blocks);
        BuiltScene scene = buildScene(blocks, ray);
        if (scene == null || !scene.hasGeometry()) {
            if (scene != null) scene.closeBuffers();
            return null;
        }

        int ssFactor = size <= 256 ? 2 : 1;
        int ssSize = size * ssFactor;
        SimpleFramebuffer fbo = null;
        ByteBuffer rawBuf = null;
        boolean projBackedUp = false;
        boolean mvPushed = false;

        try {
            fbo = new SimpleFramebuffer(ssSize, ssSize, true, MinecraftClient.IS_SYSTEM_MAC);
            fbo.setClearColor(0f, 0f, 0f, 0f);
            fbo.clear(MinecraftClient.IS_SYSTEM_MAC);
            fbo.beginWrite(true);

            // Compute exact camera basis & tight orthographic extent covering all 8 AABB corners
            float cx = (float) scene.centerX;
            float cy = (float) scene.centerY;
            float cz = (float) scene.centerZ;
            float camDist = (float) (scene.boundingRadius * 3.0 + 4.0);
            float eyeX = cx - (float) ray[0] * camDist;
            float eyeY = cy - (float) ray[1] * camDist;
            float eyeZ = cz - (float) ray[2] * camDist;

            Matrix4f viewMat = new Matrix4f().lookAt(eyeX, eyeY, eyeZ, cx, cy, cz, 0f, 1f, 0f);

            float maxSpanX = 0f, maxSpanY = 0f;
            float[] xs = {scene.minX, scene.maxX + 1};
            float[] ys = {scene.minY, scene.maxY + 1};
            float[] zs = {scene.minZ, scene.maxZ + 1};
            Vector3f tmp = new Vector3f();
            for (float vx : xs) {
                for (float vy : ys) {
                    for (float vz : zs) {
                        viewMat.transformPosition(vx, vy, vz, tmp);
                        maxSpanX = Math.max(maxSpanX, Math.abs(tmp.x));
                        maxSpanY = Math.max(maxSpanY, Math.abs(tmp.y));
                    }
                }
            }
            float halfSpan = Math.max(0.5f, Math.max(maxSpanX, maxSpanY) / 0.94f);
            float farDist = camDist * 2.5f + 16.0f;
            Matrix4f orthoProj = new Matrix4f().setOrtho(-halfSpan, halfSpan, -halfSpan, halfSpan, 0.1f, farDist);

            RenderSystem.backupProjectionMatrix();
            projBackedUp = true;
            RenderSystem.setProjectionMatrix(orthoProj, VertexSorter.BY_Z);

            var mvStack = RenderSystem.getModelViewStack();
            mvStack.pushMatrix();
            mvPushed = true;
            mvStack.identity();
            mvStack.mul(viewMat);
            RenderSystem.applyModelViewMatrix();

            RenderSystem.disableScissor();
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            applyThumbnailShaderLights(ray[0], ray[2]);

            drawScene(scene, viewMat, orthoProj, new MatrixStack());

            rawBuf = MemoryUtil.memAlloc(ssSize * ssSize * 4);
            GlStateManager._glBindFramebuffer(GL30C.GL_FRAMEBUFFER, fbo.fbo);
            RenderSystem.pixelStore(GL11C.GL_PACK_ALIGNMENT, 4);
            GL11C.glReadPixels(0, 0, ssSize, ssSize, GL11C.GL_RGBA, GL11C.GL_UNSIGNED_BYTE, rawBuf);

            return resolveCapturedPixels(rawBuf, size, ssFactor);
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (mvPushed) {
                RenderSystem.getModelViewStack().popMatrix();
                RenderSystem.applyModelViewMatrix();
            }
            if (projBackedUp) {
                RenderSystem.restoreProjectionMatrix();
            }
            RenderSystem.depthMask(true);
            RenderSystem.disableDepthTest();
            DiffuseLighting.enableGuiDepthLighting();
            mc.getFramebuffer().beginWrite(true);
            if (rawBuf != null) {
                MemoryUtil.memFree(rawBuf);
            }
            if (fbo != null) {
                fbo.delete();
            }
            scene.closeBuffers();
        }
    }

    /**
     * Configures world-space directional shader lights tailored to the camera's horizontal ray
     * {@code (rayDx, rayDz)} so top faces receive full daylight ({@code ~1.0}) while left and
     * right visible facades show distinct crisp relief regardless of which corner is chosen.
     */
    private static void applyThumbnailShaderLights(double rayDx, double rayDz) {
        double hLen = Math.hypot(rayDx, rayDz);
        float fx = hLen > 1e-5 ? (float) (-rayDx / hLen) : 0.7071f; // Toward viewer
        float fz = hLen > 1e-5 ? (float) (-rayDz / hLen) : 0.7071f;
        float rx = fz;  // Camera right (-fx x UP = (fz, 0, -fx))
        float rz = -fx;
        Vector3f key = new Vector3f(-rx * 0.48f + fx * 0.25f, 1.0f, -rz * 0.48f + fz * 0.25f).normalize();
        Vector3f fill = new Vector3f(rx * 0.12f + fx * 0.42f, 0.85f, rz * 0.12f + fz * 0.42f).normalize();
        RenderSystem.setShaderLights(key, fill);
    }

    private static void drawScene(
        BuiltScene scene,
        Matrix4f modelView,
        Matrix4f projMatrix,
        MatrixStack entityMatrices
    ) {
        if (scene.opaqueBuffer != null) {
            RenderLayer layer = RenderLayer.getEntityCutoutNoCull(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
            layer.startDrawing();
            scene.opaqueBuffer.bind();
            scene.opaqueBuffer.draw(modelView, projMatrix, RenderSystem.getShader());
            VertexBuffer.unbind();
            layer.endDrawing();
        }

        if (!scene.entityBlocks.isEmpty()) {
            MinecraftClient mc = MinecraftClient.getInstance();
            BlockRenderManager brm = mc.getBlockRenderManager();
            VertexConsumerProvider.Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();
            for (EntityBlockEntry entry : scene.entityBlocks) {
                entityMatrices.push();
                entityMatrices.translate(entry.pos().getX(), entry.pos().getY(), entry.pos().getZ());
                try {
                    brm.renderBlockAsEntity(entry.state(), entityMatrices, immediate, FULL_LIGHT, OverlayTexture.DEFAULT_UV);
                } catch (Exception ignored) {
                }
                entityMatrices.pop();
            }
            immediate.draw();
        }

        if (scene.translucentBuffer != null) {
            RenderSystem.depthMask(false);
            RenderLayer layer = RenderLayer.getEntityTranslucent(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
            layer.startDrawing();
            scene.translucentBuffer.bind();
            scene.translucentBuffer.draw(modelView, projMatrix, RenderSystem.getShader());
            VertexBuffer.unbind();
            layer.endDrawing();
            RenderSystem.depthMask(true);
        }
    }

    private static double[] pickBestRay(Map<BlockPos, Integer> blocks) {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos p : blocks.keySet()) {
            minX = Math.min(minX, p.getX()); maxX = Math.max(maxX, p.getX());
            minY = Math.min(minY, p.getY()); maxY = Math.max(maxY, p.getY());
            minZ = Math.min(minZ, p.getZ()); maxZ = Math.max(maxZ, p.getZ());
        }
        int gw = maxX - minX + 1, gh = maxY - minY + 1, gl = maxZ - minZ + 1;
        if (gw <= 0 || gh <= 0 || gl <= 0 || (long) gw * gh * gl > MAX_PICK_CELLS) {
            return ThumbnailRaytracer.tiltedRayForCorner(0);
        }
        int[] grid = new int[gw * gh * gl];
        Map<Integer, Integer> rawToPal = new HashMap<>();
        List<Boolean> fullCube = new ArrayList<>();
        fullCube.add(false);
        for (Map.Entry<BlockPos, Integer> e : blocks.entrySet()) {
            int rawId = e.getValue();
            Integer pal = rawToPal.get(rawId);
            if (pal == null) {
                BlockState st = ClipboardGhostStore.resolveState(rawId);
                if (st == null || st.isAir()) {
                    rawToPal.put(rawId, 0);
                    continue;
                }
                pal = fullCube.size();
                fullCube.add(st.isOpaqueFullCube(EmptyBlockView.INSTANCE, BlockPos.ORIGIN));
                rawToPal.put(rawId, pal);
            }
            if (pal == 0) continue;
            BlockPos p = e.getKey();
            grid[((p.getY() - minY) * gl + (p.getZ() - minZ)) * gw + (p.getX() - minX)] = pal;
        }
        boolean[] fullArr = new boolean[fullCube.size()];
        for (int i = 0; i < fullArr.length; i++) fullArr[i] = fullCube.get(i);
        return ThumbnailRaytracer.tiltedRayForCorner(ThumbnailRaytracer.pickBestCorner(grid, gw, gh, gl, fullArr));
    }

    private static int[] resolveCapturedPixels(ByteBuffer rgbaBuf, int size, int ssFactor) {
        int ssSize = size * ssFactor;
        int[] out = new int[size * size];
        boolean anyVisible = false;
        for (int dstY = 0; dstY < size; dstY++) {
            for (int dstX = 0; dstX < size; dstX++) {
                int rSum = 0, gSum = 0, bSum = 0, aSum = 0;
                for (int sy = 0; sy < ssFactor; sy++) {
                    int glY = ssSize - 1 - (dstY * ssFactor + sy);
                    for (int sx = 0; sx < ssFactor; sx++) {
                        int glX = dstX * ssFactor + sx;
                        int off = (glY * ssSize + glX) * 4;
                        int a = rgbaBuf.get(off + 3) & 0xFF;
                        if (a == 0) continue;
                        rSum += rgbaBuf.get(off) & 0xFF;
                        gSum += rgbaBuf.get(off + 1) & 0xFF;
                        bSum += rgbaBuf.get(off + 2) & 0xFF;
                        aSum += a;
                    }
                }
                int samples = ssFactor * ssFactor;
                int avgA = (aSum + (samples >> 1)) / samples;
                if (avgA < 4) {
                    continue;
                }
                // FBO color buffer contains premultiplied RGB from SRC_ALPHA / ONE_MINUS_SRC_ALPHA over (0,0,0,0)
                int r = Math.min(255, (rSum * 255 + (aSum >> 1)) / aSum);
                int g = Math.min(255, (gSum * 255 + (aSum >> 1)) / aSum);
                int b = Math.min(255, (bSum * 255 + (aSum >> 1)) / aSum);
                out[dstY * size + dstX] = (avgA << 24) | (b << 16) | (g << 8) | r;
                anyVisible = true;
            }
        }
        return anyVisible ? out : null;
    }

    /** Clears GPU buffers if the active blueprint was deselected/unloaded. */
    public static void clear() {
        if (cachedKey == null && cachedScene == null) {
            return;
        }
        if (cachedScene != null) {
            cachedScene.closeBuffers();
            cachedScene = null;
        }
        cachedKey = null;
    }

    private static void ensureBuilt(Map<BlockPos, Integer> blocks) {
        if (cachedKey == blocks) {
            return;
        }
        clear();
        cachedKey = blocks;
        cachedScene = buildScene(blocks, null);
    }

    private static BuiltScene buildScene(Map<BlockPos, Integer> blocks, double[] sortRay) {
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        Map<BlockPos, BlockState> resolvedStates = new HashMap<>(blocks.size() * 2);
        for (Map.Entry<BlockPos, Integer> e : blocks.entrySet()) {
            BlockState st = ClipboardGhostStore.resolveState(e.getValue());
            if (st == null) continue;
            BlockPos p = e.getKey();
            resolvedStates.put(p, st);
            minX = Math.min(minX, p.getX()); maxX = Math.max(maxX, p.getX());
            minY = Math.min(minY, p.getY()); maxY = Math.max(maxY, p.getY());
            minZ = Math.min(minZ, p.getZ()); maxZ = Math.max(maxZ, p.getZ());
        }
        int modelCount = resolvedStates.size();
        if (modelCount == 0) {
            return null;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        BlockRenderManager brm = mc.getBlockRenderManager();

        int initBytes = Math.min(1 << 20, Math.max(4096, modelCount * 384));
        try (
            BufferAllocator opaqueAlloc = new BufferAllocator(initBytes);
            BufferAllocator transAlloc = new BufferAllocator(Math.max(4096, initBytes / 4))
        ) {
            BufferBuilder opaqueBuilder = new BufferBuilder(
                opaqueAlloc, VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL
            );
            BufferBuilder transBuilder = new BufferBuilder(
                transAlloc, VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL
            );
            MatrixStack m = new MatrixStack();
            Random rand = Random.create(42L);
            List<EntityBlockEntry> entityBlocks = new ArrayList<>();
            List<Map.Entry<BlockPos, BlockState>> deferredTranslucent = new ArrayList<>();
            boolean anyOpaque = false;
            boolean anyTrans = false;

            for (Map.Entry<BlockPos, BlockState> e : resolvedStates.entrySet()) {
                BlockPos p = e.getKey();
                BlockState st = e.getValue();

                boolean isWaterlogged = !st.getFluidState().isEmpty() && st.getFluidState().isIn(FluidTags.WATER);
                if (st.getRenderType() == BlockRenderType.ENTITYBLOCK_ANIMATED) {
                    if (entityBlocks.size() < MAX_ENTITY_BLOCKS) {
                        entityBlocks.add(new EntityBlockEntry(p, st));
                    }
                    if (isWaterlogged) {
                        deferredTranslucent.add(e);
                    }
                    continue;
                }

                if (st.getRenderType() == BlockRenderType.INVISIBLE) {
                    if (!st.getFluidState().isEmpty()) {
                        if (st.getFluidState().isIn(FluidTags.WATER)) {
                            deferredTranslucent.add(e);
                        } else {
                            emitFluidBlock(opaqueBuilder, brm, mc, p, st, resolvedStates, 1.0f);
                            anyOpaque = true;
                        }
                    }
                    continue;
                }

                BakedModel model = brm.getModel(st);
                boolean translucent = RenderLayers.getBlockLayer(st) == RenderLayer.getTranslucent();
                if (translucent) {
                    deferredTranslucent.add(e);
                } else {
                    m.push();
                    m.translate(p.getX(), p.getY(), p.getZ());
                    try {
                        if (emitModelQuads(mc, m.peek(), opaqueBuilder, model, st, p, resolvedStates, rand)) {
                            anyOpaque = true;
                        }
                    } catch (Exception ignored) {
                    }
                    m.pop();
                    if (isWaterlogged) {
                        deferredTranslucent.add(e);
                    }
                }
            }

            if (!deferredTranslucent.isEmpty()) {
                if (sortRay != null) {
                    final double rx = sortRay[0], ry = sortRay[1], rz = sortRay[2];
                    deferredTranslucent.sort((a, b) -> {
                        BlockPos pa = a.getKey();
                        BlockPos pb = b.getKey();
                        double da = pa.getX() * rx + pa.getY() * ry + pa.getZ() * rz;
                        double db = pb.getX() * rx + pb.getY() * ry + pb.getZ() * rz;
                        return Double.compare(db, da); // Farthest along camera ray first
                    });
                }
                for (Map.Entry<BlockPos, BlockState> e : deferredTranslucent) {
                    BlockPos p = e.getKey();
                    BlockState st = e.getValue();
                    if (st.getRenderType() == BlockRenderType.MODEL
                        && RenderLayers.getBlockLayer(st) == RenderLayer.getTranslucent()) {
                        BakedModel model = brm.getModel(st);
                        m.push();
                        m.translate(p.getX(), p.getY(), p.getZ());
                        try {
                            if (emitModelQuads(mc, m.peek(), transBuilder, model, st, p, resolvedStates, rand)) {
                                anyTrans = true;
                            }
                        } catch (Exception ignored) {
                        }
                        m.pop();
                    }
                    if (!st.getFluidState().isEmpty() && st.getFluidState().isIn(FluidTags.WATER)) {
                        float alpha = st.getRenderType() == BlockRenderType.INVISIBLE ? 0.78f : 0.72f;
                        if (emitFluidBlock(transBuilder, brm, mc, p, st, resolvedStates, alpha)) {
                            anyTrans = true;
                        }
                    }
                }
            }

            VertexBuffer opaqueBuf = null;
            VertexBuffer transBuf = null;
            if (anyOpaque) {
                BuiltBuffer builtOpaque = opaqueBuilder.endNullable();
                if (builtOpaque != null) {
                    opaqueBuf = new VertexBuffer(VertexBuffer.Usage.STATIC);
                    opaqueBuf.bind();
                    opaqueBuf.upload(builtOpaque);
                    VertexBuffer.unbind();
                }
            }
            if (anyTrans) {
                BuiltBuffer builtTrans = transBuilder.endNullable();
                if (builtTrans != null) {
                    transBuf = new VertexBuffer(VertexBuffer.Usage.STATIC);
                    transBuf.bind();
                    transBuf.upload(builtTrans);
                    VertexBuffer.unbind();
                }
            }
            return new BuiltScene(opaqueBuf, transBuf, entityBlocks, minX, minY, minZ, maxX, maxY, maxZ);
        }
    }

    private static boolean emitFluidBlock(
        VertexConsumer vc,
        BlockRenderManager brm,
        MinecraftClient mc,
        BlockPos p,
        BlockState st,
        Map<BlockPos, BlockState> resolvedStates,
        float alpha
    ) {
        boolean isWater = st.getFluidState().isIn(FluidTags.WATER);
        float maxH = st.getRenderType() == BlockRenderType.INVISIBLE ? 1.0f : 0.996f;
        float fluidH = Math.max(0.125f, Math.min(maxH, st.getFluidState().getHeight()));
        Sprite sprite = isWater
            ? brm.getModel(st.getFluidState().getBlockState()).getParticleSprite()
            : brm.getModel(st).getParticleSprite();
        int tint = isWater ? BlockTintHelper.resolveWaterTint(mc, st) : -1;
        return emitFluidBox(vc, p, st, fluidH, sprite, tint, alpha, resolvedStates);
    }

    private static boolean emitModelQuads(
        MinecraftClient mc,
        MatrixStack.Entry entry,
        VertexConsumer vc,
        BakedModel model,
        BlockState state,
        BlockPos pos,
        Map<BlockPos, BlockState> resolvedStates,
        Random rand
    ) {
        boolean emitted = false;
        boolean selfOpaque = state.isOpaqueFullCube(EmptyBlockView.INSTANCE, BlockPos.ORIGIN);
        float[] ao = new float[4];
        for (Direction dir : ALL_MODEL_DIRS) {
            if (dir != null) {
                BlockState neighbor = resolvedStates.get(pos.offset(dir));
                if (neighbor != null) {
                    if (selfOpaque && neighbor.isOpaqueFullCube(EmptyBlockView.INSTANCE, BlockPos.ORIGIN)) {
                        continue;
                    }
                    if (!selfOpaque && state.isSideInvisible(neighbor, dir)) {
                        continue;
                    }
                }
            }
            rand.setSeed(42L);
            List<BakedQuad> quads = model.getQuads(state, dir, rand);
            for (BakedQuad q : quads) {
                float r = 1.0f, g = 1.0f, b = 1.0f;
                if (q.hasColor()) {
                    int tint = BlockTintHelper.resolveTint(mc, state, q.getTintIndex());
                    if (tint != -1) {
                        r = ((tint >> 16) & 0xFF) / 255.0f;
                        g = ((tint >> 8) & 0xFF) / 255.0f;
                        b = (tint & 0xFF) / 255.0f;
                    }
                }
                if (selfOpaque || RenderLayers.getBlockLayer(state) != RenderLayer.getTranslucent()) {
                    computeQuadAo(resolvedStates, pos, q, ao);
                    vc.quad(entry, q, ao, r, g, b, 1.0f, FULL_LIGHTS, OverlayTexture.DEFAULT_UV, false);
                } else {
                    vc.quad(entry, q, r, g, b, 1.0f, FULL_LIGHT, OverlayTexture.DEFAULT_UV);
                }
                emitted = true;
            }
        }
        return emitted;
    }

    private static void computeQuadAo(
        Map<BlockPos, BlockState> resolvedStates,
        BlockPos pos,
        BakedQuad q,
        float[] aoOut
    ) {
        Direction face = q.getFace();
        int[] vd = q.getVertexData();
        int stride = vd.length / 4;
        if (face == null || stride < 3) {
            aoOut[0] = aoOut[1] = aoOut[2] = aoOut[3] = 1.0f;
            return;
        }
        int nx = face.getOffsetX(), ny = face.getOffsetY(), nz = face.getOffsetZ();
        for (int k = 0; k < 4; k++) {
            int off = k * stride;
            float vx = Float.intBitsToFloat(vd[off]);
            float vy = Float.intBitsToFloat(vd[off + 1]);
            float vz = Float.intBitsToFloat(vd[off + 2]);

            float normCoord = nx != 0 ? (nx > 0 ? vx : 1f - vx)
                : (ny != 0 ? (ny > 0 ? vy : 1f - vy) : (nz > 0 ? vz : 1f - vz));
            int ax = pos.getX() + (normCoord >= 0.85f ? nx : 0);
            int ay = pos.getY() + (normCoord >= 0.85f ? ny : 0);
            int az = pos.getZ() + (normCoord >= 0.85f ? nz : 0);

            int sx = nx != 0 ? 0 : axisSide(vx);
            int sy = ny != 0 ? 0 : axisSide(vy);
            int sz = nz != 0 ? 0 : axisSide(vz);

            boolean s1 = false, s2 = false, corner = false;
            if (nx != 0) {
                s1 = sy != 0 && isOpaqueOccluding(resolvedStates, ax, ay + sy, az);
                s2 = sz != 0 && isOpaqueOccluding(resolvedStates, ax, ay, az + sz);
                corner = sy != 0 && sz != 0 && isOpaqueOccluding(resolvedStates, ax, ay + sy, az + sz);
            } else if (ny != 0) {
                s1 = sx != 0 && isOpaqueOccluding(resolvedStates, ax + sx, ay, az);
                s2 = sz != 0 && isOpaqueOccluding(resolvedStates, ax, ay, az + sz);
                corner = sx != 0 && sz != 0 && isOpaqueOccluding(resolvedStates, ax + sx, ay, az + sz);
            } else {
                s1 = sx != 0 && isOpaqueOccluding(resolvedStates, ax + sx, ay, az);
                s2 = sy != 0 && isOpaqueOccluding(resolvedStates, ax, ay + sy, az);
                corner = sx != 0 && sy != 0 && isOpaqueOccluding(resolvedStates, ax + sx, ay + sy, az);
            }
            int occ = (s1 ? 1 : 0) + (s2 ? 1 : 0) + ((s1 && s2) || corner ? 1 : 0);
            aoOut[k] = switch (occ) {
                case 0 -> 1.0f;
                case 1 -> 0.88f;
                case 2 -> 0.76f;
                default -> 0.64f;
            };
        }
    }

    private static int axisSide(float c) {
        if (c < 0.30f) return -1;
        if (c > 0.70f) return 1;
        return 0;
    }

    private static boolean isOpaqueOccluding(Map<BlockPos, BlockState> resolvedStates, int x, int y, int z) {
        BlockState nb = resolvedStates.get(new BlockPos(x, y, z));
        return nb != null && nb.isOpaqueFullCube(EmptyBlockView.INSTANCE, BlockPos.ORIGIN);
    }

    private static boolean emitFluidBox(
        VertexConsumer vc,
        BlockPos p,
        BlockState selfState,
        float h,
        Sprite sprite,
        int rgb,
        float a,
        Map<BlockPos, BlockState> resolvedStates
    ) {
        if (sprite == null) return false;
        Fluid selfFluid = selfState.getFluidState().getFluid();
        // Inset waterlogged non-fluid blocks slightly inside [0, 1] to avoid coplanar Z-fighting
        // against solid faces such as stairs or slabs.
        float inset = selfState.getBlock() instanceof FluidBlock ? 0.0f : 0.002f;
        float x0 = p.getX() + inset, y0 = p.getY() + inset, z0 = p.getZ() + inset;
        float x1 = p.getX() + 1.0f - inset, y1 = p.getY() + h, z1 = p.getZ() + 1.0f - inset;
        float u0 = sprite.getMinU(), u1 = sprite.getMaxU();
        float v0 = sprite.getMinV(), v1 = sprite.getMaxV();
        float r = rgb == -1 ? 1.0f : ((rgb >> 16) & 0xFF) / 255.0f;
        float g = rgb == -1 ? 1.0f : ((rgb >> 8) & 0xFF) / 255.0f;
        float b = rgb == -1 ? 1.0f : (rgb & 0xFF) / 255.0f;
        boolean emitted = false;

        if (!isFluidFaceHidden(resolvedStates, p, Direction.UP, selfFluid, h)) {
            v(vc, x0, y1, z0, r, g, b, a, u0, v0, 0, 1, 0);
            v(vc, x0, y1, z1, r, g, b, a, u0, v1, 0, 1, 0);
            v(vc, x1, y1, z1, r, g, b, a, u1, v1, 0, 1, 0);
            v(vc, x1, y1, z0, r, g, b, a, u1, v0, 0, 1, 0);
            emitted = true;
        }
        if (!isFluidFaceHidden(resolvedStates, p, Direction.DOWN, selfFluid, h)) {
            v(vc, x0, y0, z1, r, g, b, a, u0, v1, 0, -1, 0);
            v(vc, x0, y0, z0, r, g, b, a, u0, v0, 0, -1, 0);
            v(vc, x1, y0, z0, r, g, b, a, u1, v0, 0, -1, 0);
            v(vc, x1, y0, z1, r, g, b, a, u1, v1, 0, -1, 0);
            emitted = true;
        }
        if (!isFluidFaceHidden(resolvedStates, p, Direction.NORTH, selfFluid, h)) {
            v(vc, x1, y1, z0, r, g, b, a, u0, v0, 0, 0, -1);
            v(vc, x1, y0, z0, r, g, b, a, u0, v1, 0, 0, -1);
            v(vc, x0, y0, z0, r, g, b, a, u1, v1, 0, 0, -1);
            v(vc, x0, y1, z0, r, g, b, a, u1, v0, 0, 0, -1);
            emitted = true;
        }
        if (!isFluidFaceHidden(resolvedStates, p, Direction.SOUTH, selfFluid, h)) {
            v(vc, x0, y1, z1, r, g, b, a, u0, v0, 0, 0, 1);
            v(vc, x0, y0, z1, r, g, b, a, u0, v1, 0, 0, 1);
            v(vc, x1, y0, z1, r, g, b, a, u1, v1, 0, 0, 1);
            v(vc, x1, y1, z1, r, g, b, a, u1, v0, 0, 0, 1);
            emitted = true;
        }
        if (!isFluidFaceHidden(resolvedStates, p, Direction.WEST, selfFluid, h)) {
            v(vc, x0, y1, z0, r, g, b, a, u0, v0, -1, 0, 0);
            v(vc, x0, y0, z0, r, g, b, a, u0, v1, -1, 0, 0);
            v(vc, x0, y0, z1, r, g, b, a, u1, v1, -1, 0, 0);
            v(vc, x0, y1, z1, r, g, b, a, u1, v0, -1, 0, 0);
            emitted = true;
        }
        if (!isFluidFaceHidden(resolvedStates, p, Direction.EAST, selfFluid, h)) {
            v(vc, x1, y1, z1, r, g, b, a, u0, v0, 1, 0, 0);
            v(vc, x1, y0, z1, r, g, b, a, u0, v1, 1, 0, 0);
            v(vc, x1, y0, z0, r, g, b, a, u1, v1, 1, 0, 0);
            v(vc, x1, y1, z0, r, g, b, a, u1, v0, 1, 0, 0);
            emitted = true;
        }
        return emitted;
    }

    private static boolean isFluidFaceHidden(
        Map<BlockPos, BlockState> resolvedStates,
        BlockPos p,
        Direction dir,
        Fluid selfFluid,
        float selfHeight
    ) {
        BlockState nb = resolvedStates.get(p.offset(dir));
        if (nb == null) return false;
        if (nb.isOpaqueFullCube(EmptyBlockView.INSTANCE, BlockPos.ORIGIN)) {
            return dir != Direction.UP || selfHeight >= 0.995f;
        }
        if (!nb.getFluidState().isEmpty() && nb.getFluidState().getFluid().matchesType(selfFluid)) {
            if (dir == Direction.UP || dir == Direction.DOWN) return true;
            return nb.getFluidState().getHeight() >= selfHeight - 1e-4f;
        }
        return false;
    }

    private static void v(
        VertexConsumer vc,
        float x, float y, float z,
        float r, float g, float b, float a,
        float u, float v,
        float nx, float ny, float nz
    ) {
        vc.vertex(x, y, z)
            .color(r, g, b, a)
            .texture(u, v)
            .overlay(OverlayTexture.DEFAULT_UV)
            .light(FULL_LIGHT)
            .normal(nx, ny, nz);
    }
}
