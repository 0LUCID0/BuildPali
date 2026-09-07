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
            float axisHandleSize = 0.18f;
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
}
