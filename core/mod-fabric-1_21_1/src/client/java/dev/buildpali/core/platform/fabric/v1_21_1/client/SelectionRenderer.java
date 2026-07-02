package dev.buildpali.core.platform.fabric.v1_21_1.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Fallback selection box renderer for the core module.
 *
 * <p>Draws a cyan wireframe around the current selection using
 * {@link VertexFormat.DrawMode#DEBUG_LINES} + {@link VertexFormats#POSITION_COLOR}.
 * This renderer is active even when the GUI module is not installed.</p>
 *
 * <p>When the GUI module IS loaded, its {@code SelectionBoxRenderer} provides
 * richer rendering (face handles, gizmo arrows, shape previews).  Both
 * renderers coexist safely — the GUI one draws on top.</p>
 */
public final class SelectionRenderer {
    private SelectionRenderer() {}

    public static void render(WorldRenderContext context,
                              VisualizerClientInit.SelectionRendererState state) {
        if (state == null) return;
        BlockPos p1 = state.pos1;
        BlockPos p2 = state.pos2;
        if (p1 == null || p2 == null) return;

        try {
            Vec3d cam = context.camera().getPos();
            MatrixStack matrices = context.matrixStack();
            if (matrices == null) return;

            double x1 = Math.min(p1.getX(), p2.getX()) - cam.x;
            double y1 = Math.min(p1.getY(), p2.getY()) - cam.y;
            double z1 = Math.min(p1.getZ(), p2.getZ()) - cam.z;
            double x2 = Math.max(p1.getX(), p2.getX()) + 1 - cam.x;
            double y2 = Math.max(p1.getY(), p2.getY()) + 1 - cam.y;
            double z2 = Math.max(p1.getZ(), p2.getZ()) + 1 - cam.z;

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableDepthTest();
            try {
                RenderSystem.setShader(GameRenderer::getPositionColorProgram);
            } catch (Exception e) {
                RenderSystem.enableDepthTest();
                RenderSystem.disableBlend();
                return;
            }

            matrices.push();
            Matrix4f mat = matrices.peek().getPositionMatrix();

            Tessellator tess = Tessellator.getInstance();
            BufferBuilder bb = tess.begin(
                VertexFormat.DrawMode.DEBUG_LINES,
                VertexFormats.POSITION_COLOR);

            // Cyan selection box
            float r = 0.28f, g = 0.62f, b = 1.0f, a = 0.9f;

            // Bottom face
            bb.vertex(mat,(float)x1,(float)y1,(float)z1).color(r,g,b,a);
            bb.vertex(mat,(float)x2,(float)y1,(float)z1).color(r,g,b,a);
            bb.vertex(mat,(float)x2,(float)y1,(float)z1).color(r,g,b,a);
            bb.vertex(mat,(float)x2,(float)y1,(float)z2).color(r,g,b,a);
            bb.vertex(mat,(float)x2,(float)y1,(float)z2).color(r,g,b,a);
            bb.vertex(mat,(float)x1,(float)y1,(float)z2).color(r,g,b,a);
            bb.vertex(mat,(float)x1,(float)y1,(float)z2).color(r,g,b,a);
            bb.vertex(mat,(float)x1,(float)y1,(float)z1).color(r,g,b,a);
            // Top face
            bb.vertex(mat,(float)x1,(float)y2,(float)z1).color(r,g,b,a);
            bb.vertex(mat,(float)x2,(float)y2,(float)z1).color(r,g,b,a);
            bb.vertex(mat,(float)x2,(float)y2,(float)z1).color(r,g,b,a);
            bb.vertex(mat,(float)x2,(float)y2,(float)z2).color(r,g,b,a);
            bb.vertex(mat,(float)x2,(float)y2,(float)z2).color(r,g,b,a);
            bb.vertex(mat,(float)x1,(float)y2,(float)z2).color(r,g,b,a);
            bb.vertex(mat,(float)x1,(float)y2,(float)z2).color(r,g,b,a);
            bb.vertex(mat,(float)x1,(float)y2,(float)z1).color(r,g,b,a);
            // Vertical edges
            bb.vertex(mat,(float)x1,(float)y1,(float)z1).color(r,g,b,a);
            bb.vertex(mat,(float)x1,(float)y2,(float)z1).color(r,g,b,a);
            bb.vertex(mat,(float)x2,(float)y1,(float)z1).color(r,g,b,a);
            bb.vertex(mat,(float)x2,(float)y2,(float)z1).color(r,g,b,a);
            bb.vertex(mat,(float)x2,(float)y1,(float)z2).color(r,g,b,a);
            bb.vertex(mat,(float)x2,(float)y2,(float)z2).color(r,g,b,a);
            bb.vertex(mat,(float)x1,(float)y1,(float)z2).color(r,g,b,a);
            bb.vertex(mat,(float)x1,(float)y2,(float)z2).color(r,g,b,a);

            try {
                BuiltBuffer built = bb.end();
                BufferRenderer.drawWithGlobalProgram(built);
                built.close();
            } catch (Exception ignored) {}

            matrices.pop();
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
        } catch (Exception ignored) {
            // Never crash the render thread
        }
    }
}
