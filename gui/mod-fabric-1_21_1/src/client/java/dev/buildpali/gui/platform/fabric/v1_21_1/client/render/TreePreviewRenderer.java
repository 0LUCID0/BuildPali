package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.buildpali.core.logic.generator.tree.TreeShapeGenerator;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Renders tree silhouette previews deterministic with the server-side tree generator.
 */
public final class TreePreviewRenderer {

    private TreePreviewRenderer() {}

    public static void renderTreePreview(WorldRenderContext context, EditorState f) {
        MinecraftClient mc = MinecraftClient.getInstance();
        BlockHitResult bhr = ViewportRaycastManager.previewHit();
        if (mc == null || bhr == null) return;
        if (bhr.getType() != HitResult.Type.BLOCK) return;

        BlockPos base = bhr.getBlockPos().up();
        TreeShapeGenerator.Type type = TreeShapeGenerator.Type.from(f.treePlantType);
        TreeShapeGenerator.Shape shape = TreeShapeGenerator.generate(
                type, base.getX(), base.getY(), base.getZ(), f.treePlantSalt);

        MatrixStack matrices = context.matrixStack();
        if (matrices == null) return;
        Vec3d camPos = context.camera().getPos();

        RenderSystem.enableDepthTest();
        RenderSystem.enablePolygonOffset();
        RenderSystem.polygonOffset(-1.0f, -1.0f);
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

            for (int[] p : shape.trunk) {
                ColoredCubeBatchRenderer.renderCube(bb, matrix, p[0], p[1], p[2],
                        PreviewPalette.ghostR(), PreviewPalette.ghostG(), PreviewPalette.ghostB(), PreviewPalette.A_GHOST);
            }
            for (int[] p : shape.leaves) {
                ColoredCubeBatchRenderer.renderCube(bb, matrix, p[0], p[1], p[2],
                        PreviewPalette.ghostR(), PreviewPalette.ghostG(), PreviewPalette.ghostB(), PreviewPalette.A_FILL + 0.10f);
            }

            BuiltBuffer built = bb.end();
            BufferRenderer.drawWithGlobalProgram(built);
        } catch (Exception ignored) {}

        matrices.pop();
        RenderSystem.polygonOffset(0.0f, 0.0f);
        RenderSystem.disablePolygonOffset();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }
}
