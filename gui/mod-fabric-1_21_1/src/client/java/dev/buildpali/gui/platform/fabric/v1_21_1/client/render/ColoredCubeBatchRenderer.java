package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Low-level OpenGL/Tessellator utility for batching and rendering colored cubes in 3D world space.
 */
public final class ColoredCubeBatchRenderer {

    private ColoredCubeBatchRenderer() {}

    public static void renderColoredCubes(
            MatrixStack matrices,
            Vec3d camPos,
            BlockPos center,
            BlockPos[] positions,
            String materialId
    ) {
        int colorInt = BlockColorHelper.getColor(materialId);
        float r = ((colorInt >> 16) & 0xFF) / 255f;
        float g = ((colorInt >>  8) & 0xFF) / 255f;
        float b = (colorInt         & 0xFF) / 255f;
        float a = 0.28f;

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
            Tessellator tessellator = Tessellator.getInstance();
            BufferBuilder builder = tessellator.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);

            int cx = center.getX(), cy = center.getY(), cz = center.getZ();
            for (BlockPos offset : positions) {
                renderCube(builder, matrix, cx + offset.getX(), cy + offset.getY(), cz + offset.getZ(), r, g, b, a);
            }

            BuiltBuffer built = builder.end();
            BufferRenderer.drawWithGlobalProgram(built);
        } catch (Exception ignored) {}

        matrices.pop();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    public static void renderCube(
            BufferBuilder bb, Matrix4f m,
            int bx, int by, int bz,
            float r, float g, float bl, float a
    ) {
        float x1 = bx, y1 = by, z1 = bz;
        float x2 = bx + 1f, y2 = by + 1f, z2 = bz + 1f;

        // Bottom
        bb.vertex(m, x1, y1, z1).color(r, g, bl, a); bb.vertex(m, x1, y1, z2).color(r, g, bl, a);
        bb.vertex(m, x2, y1, z2).color(r, g, bl, a); bb.vertex(m, x2, y1, z1).color(r, g, bl, a);
        // Top
        bb.vertex(m, x1, y2, z1).color(r, g, bl, a); bb.vertex(m, x2, y2, z1).color(r, g, bl, a);
        bb.vertex(m, x2, y2, z2).color(r, g, bl, a); bb.vertex(m, x1, y2, z2).color(r, g, bl, a);
        // North/South
        bb.vertex(m, x2, y1, z1).color(r, g, bl, a * .85f); bb.vertex(m, x1, y1, z1).color(r, g, bl, a * .85f);
        bb.vertex(m, x1, y2, z1).color(r, g, bl, a * .85f); bb.vertex(m, x2, y2, z1).color(r, g, bl, a * .85f);
        bb.vertex(m, x1, y1, z2).color(r, g, bl, a * .85f); bb.vertex(m, x2, y1, z2).color(r, g, bl, a * .85f);
        bb.vertex(m, x2, y2, z2).color(r, g, bl, a * .85f); bb.vertex(m, x1, y2, z2).color(r, g, bl, a * .85f);
        // West/East
        bb.vertex(m, x1, y1, z1).color(r, g, bl, a * .75f); bb.vertex(m, x1, y2, z1).color(r, g, bl, a * .75f);
        bb.vertex(m, x1, y2, z2).color(r, g, bl, a * .75f); bb.vertex(m, x1, y1, z2).color(r, g, bl, a * .75f);
        bb.vertex(m, x2, y1, z2).color(r, g, bl, a * .75f); bb.vertex(m, x2, y2, z2).color(r, g, bl, a * .75f);
        bb.vertex(m, x2, y2, z1).color(r, g, bl, a * .75f); bb.vertex(m, x2, y1, z1).color(r, g, bl, a * .75f);
    }
}
