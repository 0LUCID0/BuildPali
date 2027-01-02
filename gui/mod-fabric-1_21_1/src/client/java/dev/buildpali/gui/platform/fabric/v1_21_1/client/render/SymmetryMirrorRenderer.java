package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import org.joml.Matrix4f;

/**
 * Renders symmetry mirror planes, the rotation axis with the borders of its slices, and mirror origin markers.
 */
public final class SymmetryMirrorRenderer {

    private static final float MIRROR_EXTENT = 16f;

    private SymmetryMirrorRenderer() {}

    public static void renderMirrorPlanes(
            MatrixStack matrices, VertexConsumerProvider consumers,
            BlockPos o, boolean x, boolean y, boolean z, int rotation
    ) {
        float cx = o.getX() + 0.5f, cy = o.getY() + 0.5f, cz = o.getZ() + 0.5f, e = MIRROR_EXTENT;
        Matrix4f m = matrices.peek().getPositionMatrix();
        VertexConsumer quads = consumers.getBuffer(RenderLayer.getDebugQuads());

        // both windings: seen from either side
        if (x) {
            SelectionHandleRenderer.quad(quads, m, cx, cy - e, cz - e, cx, cy + e, cz - e, cx, cy + e, cz + e, cx, cy - e, cz + e, 1f, 0.3f, 0.3f, 0.12f);
            SelectionHandleRenderer.quad(quads, m, cx, cy - e, cz + e, cx, cy + e, cz + e, cx, cy + e, cz - e, cx, cy - e, cz - e, 1f, 0.3f, 0.3f, 0.12f);
        }
        if (y) {
            SelectionHandleRenderer.quad(quads, m, cx - e, cy, cz - e, cx + e, cy, cz - e, cx + e, cy, cz + e, cx - e, cy, cz + e, 0.3f, 1f, 0.3f, 0.12f);
            SelectionHandleRenderer.quad(quads, m, cx - e, cy, cz + e, cx + e, cy, cz + e, cx + e, cy, cz - e, cx - e, cy, cz - e, 0.3f, 1f, 0.3f, 0.12f);
        }
        if (z) {
            SelectionHandleRenderer.quad(quads, m, cx - e, cy - e, cz, cx + e, cy - e, cz, cx + e, cy + e, cz, cx - e, cy + e, cz, 0.3f, 0.5f, 1f, 0.12f);
            SelectionHandleRenderer.quad(quads, m, cx - e, cy + e, cz, cx + e, cy + e, cz, cx + e, cy - e, cz, cx - e, cy - e, cz, 0.3f, 0.5f, 1f, 0.12f);
        }
        VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
        if (x) WorldRenderer.drawBox(matrices, lines, cx, cy - e, cz - e, cx, cy + e, cz + e, 1f, 0.3f, 0.3f, 0.8f);
        if (y) WorldRenderer.drawBox(matrices, lines, cx - e, cy, cz - e, cx + e, cy, cz + e, 0.3f, 1f, 0.3f, 0.8f);
        if (z) WorldRenderer.drawBox(matrices, lines, cx - e, cy - e, cz, cx + e, cy + e, cz, 0.3f, 0.5f, 1f, 0.8f);
        if (rotation > 1) {
            SelectionHandleRenderer.segment(matrices, lines, cx, cy - e, cz, cx, cy + e, cz, 1f, 0.85f, 0.2f, 1f);
            // the slices' borders, faint, on the ground the middle block stands on
            double floor = o.getY() + 0.02;
            for (int i = 0; i < rotation; i++) {
                double angle = 2 * Math.PI * i / rotation;
                SelectionHandleRenderer.segment(matrices, lines, cx, floor, cz, cx + e * Math.cos(angle), floor, cz + e * Math.sin(angle),
                    1f, 0.85f, 0.2f, 0.35f);
            }
        }
        SelectionHandleRenderer.renderBox(matrices, lines, o, o, 1f, 1f, 1f, 0.9f);
    }
}
