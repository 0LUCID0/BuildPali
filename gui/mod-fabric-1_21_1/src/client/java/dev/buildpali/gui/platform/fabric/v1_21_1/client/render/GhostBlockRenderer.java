package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Translucent ghost block render coordinator.
 * Manages shape previews, clipboard paste ghosts, tree placement silhouettes, and builder drag ghosts.
 *
 * Delegated components:
 * - {@link ColoredCubeBatchRenderer}: Low-level OpenGL/Tessellator batching of colored cubes.
 * - {@link TreePreviewRenderer}: Deterministic tree silhouette generation and rendering.
 * - {@link ClipboardGhostBlockRenderer}: Actual block texture rendering with alpha override.
 * - {@link ClipboardPasteGhostRenderer}: Bounding box and fallback paste region visualization.
 */
public final class GhostBlockRenderer {

    private GhostBlockRenderer() {}

    public static void register() {
        WorldRenderEvents.LAST.register(GhostBlockRenderer::render);
    }

    public static BlockPos pasteAnchor() {
        BlockHitResult bhr = ViewportRaycastManager.previewHit();
        return bhr == null ? null : bhr.getBlockPos().offset(bhr.getSide());
    }

    private static void render(WorldRenderContext context) {
        EditorState f = EditorState.get();
        if (!f.ghostPreview) return;

        // 1. Shape / Brush preview
        boolean brushSphere = "left_brush".equals(f.activeTool)
                && ("sphere".equals(f.brushType) || "replace".equals(f.brushType) || "pattern".equals(f.brushType));
        if (f.shapePreviewActive || brushSphere) {
            BlockPos[] positions = GhostPreviewRenderer.getCachedPositions();
            if (positions != null && positions.length > 0) {
                renderShapePreview(context, positions, f, brushSphere);
            }
        }

        // 2. Clipboard paste preview
        if (f.clipboardPreviewActive && f.clipboardW > 0 && f.clipboardH > 0 && f.clipboardD > 0) {
            boolean rendered = false;
            try {
                var blocks = ClipboardGhostStore.getBlocks();
                if (!blocks.isEmpty()) {
                    rendered = ClipboardGhostBlockRenderer.renderActualClipboardBlocks(context, blocks, pasteAnchor());
                }
            } catch (Exception ignored) {}
            if (!rendered) {
                ClipboardPasteGhostRenderer.renderPastePreview(context, f, pasteAnchor());
            }
        }

        // 3. Selection Pos preview (AXIOM style)
        if (f.selectionPosToolActive) {
            renderSelectionPosPreview(context, f);
        }

        // 4. Tree planting preview (deterministic server sync)
        if (f.treePlantToolActive) {
            TreePreviewRenderer.renderTreePreview(context, f);
        }

        // 5. Builder Move/Clone ghost drag preview
        int[] builderOffset = SelectionGrabHandler.builderGhostOffset();
        if (builderOffset != null && f.selectionPos1 != null && f.selectionPos2 != null) {
            ClipboardGhostBlockRenderer.renderBuilderDragGhost(context, f, builderOffset);
        }
    }

    private static void renderShapePreview(WorldRenderContext context, BlockPos[] positions, EditorState f, boolean brushCentered) {
        MinecraftClient mc = MinecraftClient.getInstance();
        BlockHitResult blockHit = ViewportRaycastManager.previewHit();
        if (mc == null || blockHit == null) return;
        BlockPos center = brushCentered ? blockHit.getBlockPos() : blockHit.getBlockPos().offset(blockHit.getSide());

        MatrixStack matrices = context.matrixStack();
        if (matrices == null) return;
        Vec3d camPos = context.camera().getPos();

        boolean textureSuccess = tryRenderWithTexture(mc, matrices, camPos, center, positions, f);
        if (!textureSuccess) {
            ColoredCubeBatchRenderer.renderColoredCubes(matrices, camPos, center, positions, f.shapePreviewMaterial);
        }
    }

    private static boolean tryRenderWithTexture(
            MinecraftClient mc, MatrixStack matrices, Vec3d camPos,
            BlockPos center, BlockPos[] positions, EditorState f
    ) {
        try {
            BlockRenderManager brm = mc.getBlockRenderManager();
            if (brm == null || mc.world == null) return false;

            String matId = f.shapePreviewMaterial;
            BlockState state = Registries.BLOCK.get(Identifier.of(matId)).getDefaultState();

            VertexConsumerProvider.Immediate immediate = mc.getBufferBuilders().getEntityVertexConsumers();
            VertexConsumer rawVc = immediate.getBuffer(RenderLayer.getTranslucent());
            AlphaOverrideVertexConsumer ghostVc = new AlphaOverrideVertexConsumer(rawVc, 0.35f);

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();

            matrices.push();
            matrices.translate(-camPos.x, -camPos.y, -camPos.z);

            BlockPos.Mutable mutablePos = new BlockPos.Mutable();
            int cx = center.getX(), cy = center.getY(), cz = center.getZ();
            for (BlockPos offset : positions) {
                mutablePos.set(cx + offset.getX(), cy + offset.getY(), cz + offset.getZ());
                matrices.push();
                matrices.translate(mutablePos.getX(), mutablePos.getY(), mutablePos.getZ());
                try {
                    brm.renderBlock(state, mutablePos, mc.world, matrices, ghostVc, false, mc.world.getRandom());
                } catch (Exception ignored) { }
                matrices.pop();
            }

            matrices.pop();
            immediate.draw(RenderLayer.getTranslucent());
            RenderSystem.disableBlend();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static void renderSelectionPosPreview(WorldRenderContext context, EditorState f) {
        MinecraftClient mc = MinecraftClient.getInstance();
        BlockHitResult bhr = ViewportRaycastManager.previewHit();
        if (mc == null || bhr == null || bhr.getType() != HitResult.Type.BLOCK) return;
        BlockPos target = bhr.getBlockPos();

        MatrixStack matrices = context.matrixStack();
        if (matrices == null) return;
        Vec3d camPos = context.camera().getPos();

        float r = PreviewPalette.ghostR(), g = PreviewPalette.ghostG(), b = PreviewPalette.ghostB();
        float a = PreviewPalette.A_GHOST;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);

        try {
            RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        } catch (Exception e) {
            RenderSystem.disableBlend();
            return;
        }

        matrices.push();
        matrices.translate(-camPos.x, -camPos.y, -camPos.z);
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        try {
            Tessellator tess = Tessellator.getInstance();
            BufferBuilder bb = tess.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            ColoredCubeBatchRenderer.renderCube(bb, matrix, target.getX(), target.getY(), target.getZ(), r, g, b, a);
            BuiltBuffer built = bb.end();
            BufferRenderer.drawWithGlobalProgram(built);
        } catch (Exception ignored) {}

        matrices.pop();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }
}
