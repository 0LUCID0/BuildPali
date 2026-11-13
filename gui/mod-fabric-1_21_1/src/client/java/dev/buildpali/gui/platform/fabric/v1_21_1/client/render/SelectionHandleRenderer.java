package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import org.joml.Matrix4f;

/**
 * Renders boxes, line segments, quads, face handles, and axis arrows in 3D world space.
 */
public final class SelectionHandleRenderer {

    private SelectionHandleRenderer() {}

    public static void renderBox(MatrixStack m, VertexConsumer lines,
                                 BlockPos a, BlockPos b,
                                 float r, float g, float bl, float al) {
        double x1 = Math.min(a.getX(), b.getX()), y1 = Math.min(a.getY(), b.getY()), z1 = Math.min(a.getZ(), b.getZ());
        double x2 = Math.max(a.getX(), b.getX()) + 1.0, y2 = Math.max(a.getY(), b.getY()) + 1.0, z2 = Math.max(a.getZ(), b.getZ()) + 1.0;
        WorldRenderer.drawBox(m, lines, x1, y1, z1, x2, y2, z2, r, g, bl, al);
    }

    public static void segment(MatrixStack m, VertexConsumer lines, double ax, double ay, double az,
                              double bx, double by, double bz, float r, float g, float b, float a) {
        float nx = (float) (bx - ax), ny = (float) (by - ay), nz = (float) (bz - az);
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-4f) return;
        nx /= len; ny /= len; nz /= len;
        var pos = m.peek().getPositionMatrix();
        lines.vertex(pos, (float) ax, (float) ay, (float) az).color(r, g, b, a).normal(m.peek(), nx, ny, nz);
        lines.vertex(pos, (float) bx, (float) by, (float) bz).color(r, g, b, a).normal(m.peek(), nx, ny, nz);
    }

    public static void quad(VertexConsumer q, Matrix4f m,
                            float ax, float ay, float az, float bx, float by, float bz,
                            float cx, float cy, float cz, float dx, float dy, float dz,
                            float r, float g, float b, float a) {
        q.vertex(m, ax, ay, az).color(r, g, b, a);
        q.vertex(m, bx, by, bz).color(r, g, b, a);
        q.vertex(m, cx, cy, cz).color(r, g, b, a);
        q.vertex(m, dx, dy, dz).color(r, g, b, a);
    }

    public static void shapeFace(VertexConsumer q, Matrix4f m,
                                SelectionShapeStore.Face face,
                                float r, float g, float b, float a) {
        final float e = 0.003f;
        float x0 = face.x() - e, y0 = face.y() - e, z0 = face.z() - e;
        float x1 = face.x() + 1 + e, y1 = face.y() + 1 + e, z1 = face.z() + 1 + e;
        switch (face.dir()) {
            case UP -> quad(q, m, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, r, g, b, a);
            case DOWN -> quad(q, m, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, a);
            case NORTH -> quad(q, m, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, r, g, b, a);
            case SOUTH -> quad(q, m, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, a);
            case WEST -> quad(q, m, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, a);
            case EAST -> quad(q, m, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, r, g, b, a);
        }
    }

    public static void drawAxisArrow(MatrixStack m, VertexConsumer lines,
                                     BlockPos origin, int dx, int dy, int dz,
                                     float r, float g, float b, float a) {
        double ox = origin.getX() + 0.5, oy = origin.getY() + 0.5, oz = origin.getZ() + 0.5;
        double tx = ox + dx, ty = oy + dy, tz = oz + dz;

        var pos = m.peek().getPositionMatrix();
        double ax = dx != 0 ? Math.signum(dx) : 0;
        double ay = dy != 0 ? Math.signum(dy) : 0;
        double az = dz != 0 ? Math.signum(dz) : 0;

        lines.vertex(pos, (float)ox, (float)oy, (float)oz).color(r, g, b, a).normal(m.peek(), (float)ax, (float)ay, (float)az);
        lines.vertex(pos, (float)tx, (float)ty, (float)tz).color(r, g, b, a).normal(m.peek(), (float)ax, (float)ay, (float)az);

        double hw = 0.4;
        lines.vertex(pos, (float)tx, (float)ty, (float)tz).color(r, g, b, a).normal(m.peek(), (float)ax, (float)ay, (float)az);
        lines.vertex(pos, (float)(tx - ax * 0.8 + (1-Math.abs(ax)) * hw),
                         (float)(ty - ay * 0.8 + (1-Math.abs(ay)) * hw),
                         (float)(tz - az * 0.8 + (1-Math.abs(az)) * hw))
             .color(r, g, b, a * 0.7f).normal(m.peek(), (float)ax, (float)ay, (float)az);
    }

    public static void renderFaceHandles(MatrixStack m, VertexConsumer lines,
                                         BlockPos p1, BlockPos p2) {
        double x1 = Math.min(p1.getX(), p2.getX()), y1 = Math.min(p1.getY(), p2.getY()), z1 = Math.min(p1.getZ(), p2.getZ());
        double x2 = Math.max(p1.getX(), p2.getX()) + 1.0, y2 = Math.max(p1.getY(), p2.getY()) + 1.0, z2 = Math.max(p1.getZ(), p2.getZ()) + 1.0;
        double mx = (x1 + x2) / 2, my = (y1 + y2) / 2, mz = (z1 + z2) / 2;
        double hs = 0.28;

        SelectionGrabHandler.Face hovered = SelectionGrabHandler.getHoveredFace();
        SelectionGrabHandler.Face grabbed = SelectionGrabHandler.getGrabbedFace();

        renderHandle(m, lines, SelectionGrabHandler.Face.X_MIN, hovered, grabbed, x1, my-hs, mz-hs, x1+hs*2, my+hs, mz+hs, 1f, 0.3f, 0.3f);
        renderHandle(m, lines, SelectionGrabHandler.Face.X_MAX, hovered, grabbed, x2-hs*2, my-hs, mz-hs, x2, my+hs, mz+hs, 0.8f, 0.2f, 0.2f);
        renderHandle(m, lines, SelectionGrabHandler.Face.Y_MIN, hovered, grabbed, mx-hs, y1, mz-hs, mx+hs, y1+hs*2, mz+hs, 0.3f, 1f, 0.3f);
        renderHandle(m, lines, SelectionGrabHandler.Face.Y_MAX, hovered, grabbed, mx-hs, y2-hs*2, mz-hs, mx+hs, y2, mz+hs, 0.2f, 0.8f, 0.2f);
        renderHandle(m, lines, SelectionGrabHandler.Face.Z_MIN, hovered, grabbed, mx-hs, my-hs, z1, mx+hs, my+hs, z1+hs*2, 0.3f, 0.3f, 1f);
        renderHandle(m, lines, SelectionGrabHandler.Face.Z_MAX, hovered, grabbed, mx-hs, my-hs, z2-hs*2, mx+hs, my+hs, z2, 0.2f, 0.2f, 0.8f);
    }

    private static void renderHandle(MatrixStack m, VertexConsumer lines,
                                     SelectionGrabHandler.Face face,
                                     SelectionGrabHandler.Face hovered,
                                     SelectionGrabHandler.Face grabbed,
                                     double x1, double y1, double z1,
                                     double x2, double y2, double z2,
                                     float r, float g, float b) {
        float alpha;
        if (face == grabbed) {
            alpha = 1.0f;
            WorldRenderer.drawBox(m, lines, x1 - 0.05, y1 - 0.05, z1 - 0.05, x2 + 0.05, y2 + 0.05, z2 + 0.05, 1f, 1f, 1f, 1f);
        } else if (face == hovered) {
            alpha = 1.0f;
        } else {
            alpha = 0.75f;
        }
        WorldRenderer.drawBox(m, lines, x1, y1, z1, x2, y2, z2, r, g, b, alpha);
    }
}
