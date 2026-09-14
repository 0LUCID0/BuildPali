package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * 3D Selection Gizmo Renderer.
 *
 * <p>Draws visual transform handles at the corners and faces of the current
 * selection box, similar to Axiom's gizmo system:</p>
 * <ul>
 *   <li>§c Red arrow   → +X face handle</li>
 *   <li>§a Green arrow → +Y face handle</li>
 *   <li>§9 Blue arrow  → +Z face handle</li>
 *   <li>§e Yellow corners → selection corners</li>
 * </ul>
 *
 * <p>The gizmo is purely visual; use {@code /bp sel expand|shift} or
 * the GUI to interact with it. Future work: click-to-drag via mouse.</p>
 */
public final class SelectionGizmoRenderer {

    private SelectionGizmoRenderer() {}

    public static void register() {
        WorldRenderEvents.LAST.register(SelectionGizmoRenderer::render);
    }

    private static void render(WorldRenderContext context) {
        EditorState f = EditorState.get();
        if (!f.showGizmo || f.selectionPos1 == null || f.selectionPos2 == null) return;
        if (f.gizmoRenderStyle == EditorState.GizmoRenderStyle.VOXEL) {
            VoxelGizmoRenderer.renderStyle(context);
            return;
        }

        SelectionGrabHandler.Face hovered = SelectionGrabHandler.getHoveredFace();
        SelectionGrabHandler.Face grabbed = SelectionGrabHandler.getGrabbedFace();
        SelectionGrabHandler.Axis hoveredAxis = SelectionGrabHandler.getHoveredAxis();
        SelectionGrabHandler.Axis grabbedAxis = SelectionGrabHandler.getGrabbedAxis();

        MatrixStack matrices = context.matrixStack();
        if (matrices == null) return;
        Vec3d cam = context.camera().getPos();

        BlockPos p1 = SelectionGrabHandler.getRenderPos1(f);
        BlockPos p2 = SelectionGrabHandler.getRenderPos2(f);
        if (p1 == null || p2 == null) return;
        int minX = Math.min(p1.getX(), p2.getX()), maxX = Math.max(p1.getX(), p2.getX()) + 1;
        int minY = Math.min(p1.getY(), p2.getY()), maxY = Math.max(p1.getY(), p2.getY()) + 1;
        int minZ = Math.min(p1.getZ(), p2.getZ()), maxZ = Math.max(p1.getZ(), p2.getZ()) + 1;

        double cx = (minX + maxX) / 2.0;
        double cy = (minY + maxY) / 2.0;
        double cz = (minZ + maxZ) / 2.0;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        try { RenderSystem.setShader(GameRenderer::getPositionColorProgram); }
        catch (Exception e) { RenderSystem.disableBlend(); return; }

        matrices.push();
        matrices.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = matrices.peek().getPositionMatrix();

        try {
            Tessellator tess = Tessellator.getInstance();

            // ── Corner markers (yellow small cubes) ──────────────────────
            BufferBuilder bb = tess.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            float yr = 1f, yg = 0.85f, yb = 0f, ya = 0.9f;
            float cs = 0.2f; // corner size
            drawCornerCube(bb, m, minX, minY, minZ, cs, yr, yg, yb, ya);
            drawCornerCube(bb, m, maxX, minY, minZ, cs, yr, yg, yb, ya);
            drawCornerCube(bb, m, minX, maxY, minZ, cs, yr, yg, yb, ya);
            drawCornerCube(bb, m, maxX, maxY, minZ, cs, yr, yg, yb, ya);
            drawCornerCube(bb, m, minX, minY, maxZ, cs, yr, yg, yb, ya);
            drawCornerCube(bb, m, maxX, minY, maxZ, cs, yr, yg, yb, ya);
            drawCornerCube(bb, m, minX, maxY, maxZ, cs, yr, yg, yb, ya);
            drawCornerCube(bb, m, maxX, maxY, maxZ, cs, yr, yg, yb, ya);
            BufferRenderer.drawWithGlobalProgram(bb.end());

            // ── Face handle arrows ────────────────────────────────────────
            BufferBuilder bb2 = tess.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            float hs = 0.4f; // handle size
            // +X red
            float xMaxBright = isFaceActive(SelectionGrabHandler.Face.X_MAX, hovered, grabbed) ? 1.3f : 1.0f;
            float xMinBright = isFaceActive(SelectionGrabHandler.Face.X_MIN, hovered, grabbed) ? 1.3f : 1.0f;
            float yMaxBright = isFaceActive(SelectionGrabHandler.Face.Y_MAX, hovered, grabbed) ? 1.3f : 1.0f;
            float yMinBright = isFaceActive(SelectionGrabHandler.Face.Y_MIN, hovered, grabbed) ? 1.3f : 1.0f;
            float zMaxBright = isFaceActive(SelectionGrabHandler.Face.Z_MAX, hovered, grabbed) ? 1.3f : 1.0f;
            float zMinBright = isFaceActive(SelectionGrabHandler.Face.Z_MIN, hovered, grabbed) ? 1.3f : 1.0f;
            float grabA = grabbed != SelectionGrabHandler.Face.NONE ? 1.0f : 0.85f;
            drawArrow(bb2, m, maxX, (float)cy, (float)cz, hs, 0, Math.min(1f,1f*xMaxBright), 0.1f, 0.1f, grabA);
            drawArrow(bb2, m, minX, (float)cy, (float)cz, hs, 0, Math.min(1f,0.6f*xMinBright), 0.1f, 0.1f, grabA);
            drawArrow(bb2, m, (float)cx, maxY, (float)cz, hs, 1, 0.1f, Math.min(1f,1f*yMaxBright), 0.1f, grabA);
            drawArrow(bb2, m, (float)cx, minY, (float)cz, hs, 1, 0.1f, Math.min(1f,0.6f*yMinBright), 0.1f, grabA);
            drawArrow(bb2, m, (float)cx, (float)cy, maxZ, hs, 2, 0.1f, 0.1f, Math.min(1f,1f*zMaxBright), grabA);
            drawArrow(bb2, m, (float)cx, (float)cy, minZ, hs, 2, 0.1f, 0.1f, Math.min(1f,0.6f*zMinBright), grabA);

            float axisLenX = (float) Math.max(1.2, ((maxX - minX) / 2.0) + 0.8);
            float axisLenY = (float) Math.max(1.2, ((maxY - minY) / 2.0) + 0.8);
            float axisLenZ = (float) Math.max(1.2, ((maxZ - minZ) / 2.0) + 0.8);
            float axisHandleSize = 0.22f;

            // ── Axis stems (connecting center to axis handles) ───────────
            float stemThickness = 0.035f;
            drawStemLine(bb2, m, (float)cx, (float)cy, (float)cz, (float)cx + axisLenX, (float)cy, (float)cz, stemThickness, 1.0f, 0.2f, 0.2f, 0.75f);
            drawStemLine(bb2, m, (float)cx, (float)cy, (float)cz, (float)cx, (float)cy + axisLenY, (float)cz, stemThickness, 0.2f, 1.0f, 0.2f, 0.75f);
            drawStemLine(bb2, m, (float)cx, (float)cy, (float)cz, (float)cx, (float)cy, (float)cz + axisLenZ, stemThickness, 0.2f, 0.2f, 1.0f, 0.75f);

            // ── Axis handles ──────────────────────────────────────────────
            drawAxisHandle(
                    bb2, m,
                    (float) cx + axisLenX, (float) cy, (float) cz, axisHandleSize,
                    1.0f, 0.2f, 0.2f,
                    hoveredAxis == SelectionGrabHandler.Axis.X || grabbedAxis == SelectionGrabHandler.Axis.X
            );
            drawAxisHandle(
                    bb2, m,
                    (float) cx, (float) cy + axisLenY, (float) cz, axisHandleSize,
                    0.2f, 1.0f, 0.2f,
                    hoveredAxis == SelectionGrabHandler.Axis.Y || grabbedAxis == SelectionGrabHandler.Axis.Y
            );
            drawAxisHandle(
                    bb2, m,
                    (float) cx, (float) cy, (float) cz + axisLenZ, axisHandleSize,
                    0.2f, 0.2f, 1.0f,
                    hoveredAxis == SelectionGrabHandler.Axis.Z || grabbedAxis == SelectionGrabHandler.Axis.Z
            );

            // ── Rotation Rings (회전 모드 시 3축 링 렌더링) ────────────────
            String bt = f.builderTool;
            boolean showRings = "rotate".equals(bt) || "flip".equals(bt);
            if (showRings) {
                float ringRadius = (float) Math.max(1.8, Math.max(axisLenX, Math.max(axisLenY, axisLenZ)) * 0.75);
                float ringThickness = 0.04f;
                // X축 회전 링 (YZ 평면 - 빨강)
                drawRotationRing(bb2, m, (float)cx, (float)cy, (float)cz, ringRadius, ringThickness, 0,
                        1.0f, 0.25f, 0.25f, (hoveredAxis == SelectionGrabHandler.Axis.X || grabbedAxis == SelectionGrabHandler.Axis.X) ? 1.0f : 0.65f);
                // Y축 회전 링 (XZ 평면 - 초록)
                drawRotationRing(bb2, m, (float)cx, (float)cy, (float)cz, ringRadius, ringThickness, 1,
                        0.25f, 1.0f, 0.25f, (hoveredAxis == SelectionGrabHandler.Axis.Y || grabbedAxis == SelectionGrabHandler.Axis.Y) ? 1.0f : 0.65f);
                // Z축 회전 링 (XY 평면 - 파랑)
                drawRotationRing(bb2, m, (float)cx, (float)cy, (float)cz, ringRadius, ringThickness, 2,
                        0.25f, 0.45f, 1.0f, (hoveredAxis == SelectionGrabHandler.Axis.Z || grabbedAxis == SelectionGrabHandler.Axis.Z) ? 1.0f : 0.65f);
            }
            BufferRenderer.drawWithGlobalProgram(bb2.end());

            // ── Center marker (white) ─────────────────────────────────────
            BufferBuilder bb3 = tess.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            float ws = 0.15f;
            drawCornerCube(bb3, m, (float)cx, (float)cy, (float)cz, ws, 1f, 1f, 1f, 0.9f);
            BufferRenderer.drawWithGlobalProgram(bb3.end());

        } catch (Exception ignored) {
        } finally {
            matrices.pop();
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
        }
    }


    /** Returns true if a face should be highlighted (hovered OR grabbed). */
    private static boolean isFaceActive(SelectionGrabHandler.Face face,
                                         SelectionGrabHandler.Face hovered,
                                         SelectionGrabHandler.Face grabbed) {
        return face == hovered || face == grabbed;
    }

    /** Renders a small cube centered at (x, y, z) with half-size s. */
    private static void drawCornerCube(BufferBuilder bb, Matrix4f m,
                                        float x, float y, float z, float s,
                                        float r, float g, float b, float a) {
        float x1 = x-s, y1 = y-s, z1 = z-s;
        float x2 = x+s, y2 = y+s, z2 = z+s;
        // Bottom
        bb.vertex(m,x1,y1,z1).color(r,g,b,a); bb.vertex(m,x1,y1,z2).color(r,g,b,a);
        bb.vertex(m,x2,y1,z2).color(r,g,b,a); bb.vertex(m,x2,y1,z1).color(r,g,b,a);
        // Top
        bb.vertex(m,x1,y2,z1).color(r,g,b,a); bb.vertex(m,x2,y2,z1).color(r,g,b,a);
        bb.vertex(m,x2,y2,z2).color(r,g,b,a); bb.vertex(m,x1,y2,z2).color(r,g,b,a);
        // Sides
        for (int i = 0; i < 4; i++) {
            float ax = i==0?x1:i==1?x2:i==2?x1:x2;
            float bx = i==0?x1:i==1?x2:i==2?x2:x1;
            float az = i==0?z2:i==1?z1:i==2?z1:z2;
            float bz2 = i==0?z2:i==1?z1:i==2?z2:z1; // bz2 to avoid conflict
            bb.vertex(m,ax,y1,az).color(r,g,b,a*0.85f); bb.vertex(m,ax,y2,az).color(r,g,b,a*0.85f);
            bb.vertex(m,bx,y2,bz2).color(r,g,b,a*0.85f); bb.vertex(m,bx,y1,bz2).color(r,g,b,a*0.85f);
        }
    }

    /**
     * Draws a flat diamond/arrow handle at (x,y,z).
     * axis: 0=X, 1=Y, 2=Z
     */
    private static void drawArrow(BufferBuilder bb, Matrix4f m,
                                   float x, float y, float z, float s,
                                   int axis, float r, float g, float b, float a) {
        if (axis == 0) { // X-facing diamond
            bb.vertex(m,x,  y-s,z  ).color(r,g,b,a); bb.vertex(m,x+s,y,  z  ).color(r,g,b,a);
            bb.vertex(m,x,  y+s,z  ).color(r,g,b,a); bb.vertex(m,x-s,y,  z  ).color(r,g,b,a);
            bb.vertex(m,x,  y,  z-s).color(r,g,b,a); bb.vertex(m,x+s,y,  z  ).color(r,g,b,a);
            bb.vertex(m,x,  y,  z+s).color(r,g,b,a); bb.vertex(m,x-s,y,  z  ).color(r,g,b,a);
        } else if (axis == 1) { // Y-facing diamond
            bb.vertex(m,x-s,y,  z  ).color(r,g,b,a); bb.vertex(m,x,  y+s,z  ).color(r,g,b,a);
            bb.vertex(m,x+s,y,  z  ).color(r,g,b,a); bb.vertex(m,x,  y-s,z  ).color(r,g,b,a);
            bb.vertex(m,x,  y,  z-s).color(r,g,b,a); bb.vertex(m,x,  y+s,z  ).color(r,g,b,a);
            bb.vertex(m,x,  y,  z+s).color(r,g,b,a); bb.vertex(m,x,  y-s,z  ).color(r,g,b,a);
        } else { // Z-facing diamond
            bb.vertex(m,x-s,y,  z  ).color(r,g,b,a); bb.vertex(m,x,  y,  z+s).color(r,g,b,a);
            bb.vertex(m,x+s,y,  z  ).color(r,g,b,a); bb.vertex(m,x,  y,  z-s).color(r,g,b,a);
            bb.vertex(m,x,  y-s,z  ).color(r,g,b,a); bb.vertex(m,x,  y,  z+s).color(r,g,b,a);
            bb.vertex(m,x,  y+s,z  ).color(r,g,b,a); bb.vertex(m,x,  y,  z-s).color(r,g,b,a);
        }
    }

    private static void drawAxisHandle(BufferBuilder bb, Matrix4f m, float x, float y, float z, float s,
                                       float r, float g, float b, boolean active) {
        float alpha = active ? 1.0f : 0.75f;
        float boost = active ? 1.0f : 0.85f;
        drawCornerCube(bb, m, x, y, z, s, r * boost, g * boost, b * boost, alpha);
    }

    /** Draws a thick line stem between two points along an axis. */
    private static void drawStemLine(BufferBuilder bb, Matrix4f m,
                                     float x1, float y1, float z1,
                                     float x2, float y2, float z2,
                                     float th, float r, float g, float b, float a) {
        float cx = (x1 + x2) / 2.0f;
        float cy = (y1 + y2) / 2.0f;
        float cz = (z1 + z2) / 2.0f;
        float hx = Math.max(th, Math.abs(x2 - x1) / 2.0f);
        float hy = Math.max(th, Math.abs(y2 - y1) / 2.0f);
        float hz = Math.max(th, Math.abs(z2 - z1) / 2.0f);

        float minX = cx - hx, maxX = cx + hx;
        float minY = cy - hy, maxY = cy + hy;
        float minZ = cz - hz, maxZ = cz + hz;

        // Bottom
        bb.vertex(m, minX, minY, minZ).color(r, g, b, a);
        bb.vertex(m, minX, minY, maxZ).color(r, g, b, a);
        bb.vertex(m, maxX, minY, maxZ).color(r, g, b, a);
        bb.vertex(m, maxX, minY, minZ).color(r, g, b, a);
        // Top
        bb.vertex(m, minX, maxY, minZ).color(r, g, b, a);
        bb.vertex(m, maxX, maxY, minZ).color(r, g, b, a);
        bb.vertex(m, maxX, maxY, maxZ).color(r, g, b, a);
        bb.vertex(m, minX, maxY, maxZ).color(r, g, b, a);
        // Sides
        bb.vertex(m, minX, minY, minZ).color(r, g, b, a * 0.9f);
        bb.vertex(m, minX, maxY, minZ).color(r, g, b, a * 0.9f);
        bb.vertex(m, maxX, maxY, minZ).color(r, g, b, a * 0.9f);
        bb.vertex(m, maxX, minY, minZ).color(r, g, b, a * 0.9f);

        bb.vertex(m, minX, minY, maxZ).color(r, g, b, a * 0.9f);
        bb.vertex(m, maxX, minY, maxZ).color(r, g, b, a * 0.9f);
        bb.vertex(m, maxX, maxY, maxZ).color(r, g, b, a * 0.9f);
        bb.vertex(m, minX, maxY, maxZ).color(r, g, b, a * 0.9f);

        bb.vertex(m, minX, minY, minZ).color(r, g, b, a * 0.85f);
        bb.vertex(m, minX, minY, maxZ).color(r, g, b, a * 0.85f);
        bb.vertex(m, minX, maxY, maxZ).color(r, g, b, a * 0.85f);
        bb.vertex(m, minX, maxY, minZ).color(r, g, b, a * 0.85f);

        bb.vertex(m, maxX, minY, minZ).color(r, g, b, a * 0.85f);
        bb.vertex(m, maxX, maxY, minZ).color(r, g, b, a * 0.85f);
        bb.vertex(m, maxX, maxY, maxZ).color(r, g, b, a * 0.85f);
        bb.vertex(m, maxX, minY, maxZ).color(r, g, b, a * 0.85f);
    }

    /**
     * Draws a 3D rotation ring around a given center.
     * axis: 0=X (YZ plane), 1=Y (XZ plane), 2=Z (XY plane)
     */
    private static void drawRotationRing(BufferBuilder bb, Matrix4f m,
                                         float cx, float cy, float cz,
                                         float radius, float width, int axis,
                                         float r, float g, float b, float a) {
        int segments = 32;
        double step = 2.0 * Math.PI / segments;
        float rIn = radius - width;
        float rOut = radius + width;

        for (int i = 0; i < segments; i++) {
            double a1 = i * step;
            double a2 = (i + 1) * step;

            float cos1 = (float) Math.cos(a1), sin1 = (float) Math.sin(a1);
            float cos2 = (float) Math.cos(a2), sin2 = (float) Math.sin(a2);

            if (axis == 1) { // Y axis rotation (XZ plane)
                bb.vertex(m, cx + cos1 * rIn, cy, cz + sin1 * rIn).color(r, g, b, a);
                bb.vertex(m, cx + cos1 * rOut, cy, cz + sin1 * rOut).color(r, g, b, a);
                bb.vertex(m, cx + cos2 * rOut, cy, cz + sin2 * rOut).color(r, g, b, a);
                bb.vertex(m, cx + cos2 * rIn, cy, cz + sin2 * rIn).color(r, g, b, a);
            } else if (axis == 0) { // X axis rotation (YZ plane)
                bb.vertex(m, cx, cy + cos1 * rIn, cz + sin1 * rIn).color(r, g, b, a);
                bb.vertex(m, cx, cy + cos1 * rOut, cz + sin1 * rOut).color(r, g, b, a);
                bb.vertex(m, cx, cy + cos2 * rOut, cz + sin2 * rOut).color(r, g, b, a);
                bb.vertex(m, cx, cy + cos2 * rIn, cz + sin2 * rIn).color(r, g, b, a);
            } else { // Z axis rotation (XY plane)
                bb.vertex(m, cx + cos1 * rIn, cy + sin1 * rIn, cz).color(r, g, b, a);
                bb.vertex(m, cx + cos1 * rOut, cy + sin1 * rOut, cz).color(r, g, b, a);
                bb.vertex(m, cx + cos2 * rOut, cy + sin2 * rOut, cz).color(r, g, b, a);
                bb.vertex(m, cx + cos2 * rIn, cy + sin2 * rIn, cz).color(r, g, b, a);
            }
        }
    }
}
