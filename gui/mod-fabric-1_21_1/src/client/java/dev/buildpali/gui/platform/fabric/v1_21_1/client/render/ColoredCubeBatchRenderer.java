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
