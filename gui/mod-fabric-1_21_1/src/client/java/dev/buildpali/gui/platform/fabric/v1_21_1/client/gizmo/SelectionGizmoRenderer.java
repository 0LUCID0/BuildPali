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
 * <p>The selection's handles, where {@link GizmoLayout} puts them (the mouse finds them there too): a plate on each
 * face (drag to resize, or to extrude), an arrow per axis out from the face on the camera's side (move, clone, stack,
 * flip) or, with the rotate tool, a ring per axis (turn about it; snaps every 15 degrees, free with Shift), small dots
 * at the corners. The handle under the mouse, or grabbed, turns white. Colours: X red, Y green, Z blue.</p>
 */
public final class SelectionGizmoRenderer {

    private SelectionGizmoRenderer() {}

    public static void register() {
        WorldRenderEvents.LAST.register(SelectionGizmoRenderer::render);
    }

    private static void render(WorldRenderContext context) {
        EditorState f = EditorState.get();
        if (!f.showGizmo || f.selectionPos1 == null || f.selectionPos2 == null) return;
        // a shaped selection shows its shape: no box gizmo round it (unless a drag of it is under way)
        if (SelectionGrabHandler.shapedSelection() && !SelectionGrabHandler.isGrabbing()) return;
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

        RenderSystem.enableDepthTest();
        RenderSystem.enablePolygonOffset();
        RenderSystem.polygonOffset(-2.0f, -2.0f);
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

            BufferBuilder bb = tess.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            GizmoLayout lay = GizmoLayout.of(p1, p2, cam);
            float sc = (float) lay.scale;
            float[][] axisColor = {{1.0f, 0.27f, 0.27f}, {0.3f, 0.9f, 0.35f}, {0.3f, 0.45f, 1.0f}};

            // ── corners: small dots (they do nothing) ──
            for (double x : new double[]{lay.lo[0], lay.hi[0]})
                for (double y : new double[]{lay.lo[1], lay.hi[1]})
                    for (double z : new double[]{lay.lo[2], lay.hi[2]})
                        drawCornerCube(bb, m, (float) x, (float) y, (float) z, 0.07f * sc, 1f, 0.85f, 0f, 0.9f);

            // ── face plates: a square on each face's middle (resize / extrude); white under the mouse ──
            boolean rings = SelectionGrabHandler.ringsShown();
            // with a block tool on, the box alone: its handles take no presses then
            for (int k = 0; SelectionGrabHandler.handlesActive() && k < 3; k++) {
                int[] uv = GizmoLayout.plane(k);
                float hs = (float) lay.plateHalf(k);
                for (int sign : new int[]{-1, 1}) {
                    double[] fc = lay.faceCenter(k, sign);
                    fc[k] += sign * 0.02;
                    SelectionGrabHandler.Face face = GizmoLayout.face(k, sign);
                    boolean active = isFaceActive(face, hovered, grabbed);
                    float[] c = active ? new float[]{1f, 1f, 1f} : axisColor[k];
                    float a = active ? 0.8f : rings ? 0.18f : 0.32f;
                    drawPlate(bb, m, fc, uv, hs, c[0], c[1], c[2], a);
                    drawPlate(bb, m, fc, uv, hs + 0.05f, c[0] * 0.7f, c[1] * 0.7f, c[2] * 0.7f, a * 0.6f);   // its rim
                }
            }

            if (SelectionGrabHandler.arrowsShown()) {
                // ── axis arrows: out from the face on the camera's side, clear of its plate (move/clone/stack/flip) ──
                for (int k = 0; k < 3; k++) {
                    int side = lay.arrowSide(k, cam);
                    SelectionGrabHandler.Axis ax = GizmoLayout.axisOf(k);
                    boolean active = hoveredAxis == ax || (grabbedAxis == ax && !SelectionGrabHandler.isRingGrab());
                    float[] c = active ? new float[]{1f, 1f, 1f} : axisColor[k];
                    double[] a0 = lay.arrowPoint(k, side, lay.arrowStart());
                    double[] a1 = lay.arrowPoint(k, side, lay.arrowShaftEnd());
                    double[] tip = lay.arrowPoint(k, side, lay.arrowTip());
                    drawStemLine(bb, m, (float) a0[0], (float) a0[1], (float) a0[2], (float) a1[0], (float) a1[1], (float) a1[2],
                        0.05f * sc, c[0], c[1], c[2], 0.95f);
                    drawCone(bb, m, a1, tip, k, (float) lay.coneRadius(), c[0], c[1], c[2], 1f);
                }
            }
            if (rings) {
                // ── rotation rings: one per axis round the centre; drag along one to turn about its axis ──
                for (int k = 0; k < 3; k++) {
                    SelectionGrabHandler.Axis ax = GizmoLayout.axisOf(k);
                    boolean grabbedRing = SelectionGrabHandler.isRingGrab() && grabbedAxis == ax;
                    boolean active = SelectionGrabHandler.getHoveredRing() == ax || grabbedRing;
                    float[] c = active ? new float[]{1f, 1f, 1f} : axisColor[k];
                    float radius = (float) lay.ringRadius(k);
                    drawRotationRing(bb, m, (float) cx, (float) cy, (float) cz, radius, 0.09f * sc, k, c[0], c[1], c[2], active ? 1f : 0.8f);
                    if (grabbedRing) {   // the turn so far: an arc from where it was grabbed, snap marks every 15 degrees
                        Vec3d[] ray = SelectionGrabRayHelper.currentRay();
                        double now = ray == null ? Double.NaN : lay.ringAngle(k, ray[0], ray[1]);
                        double turned = SelectionGrabDragController.builderRotateDegrees();
                        if (!Double.isNaN(now)) {
                            double from = now - SelectionGrabDragController.ringSweep();
                            double sweep = turned > 180 ? turned - 360 : turned;
                            drawArc(bb, m, (float) cx, (float) cy, (float) cz, radius - 0.3f, 0.08f, k, from, sweep, 1f, 0.85f, 0.3f, 1f);
                            for (int q = 0; q < 24; q++) {
                                double ang = Math.toRadians(from + q * 15);
                                double[] pt = {cx, cy, cz};
                                int[] uv = GizmoLayout.plane(k);
                                pt[uv[0]] += radius * Math.cos(ang);
                                pt[uv[1]] += radius * Math.sin(ang);
                                drawCornerCube(bb, m, (float) pt[0], (float) pt[1], (float) pt[2], q % 6 == 0 ? 0.09f : 0.05f, 1f, 1f, 1f, 0.9f);
                            }
                        }
                    }
                }
            }

            // ── the centre ──
            drawCornerCube(bb, m, (float) cx, (float) cy, (float) cz, 0.1f, 1f, 1f, 1f, 0.9f);

            // 단일 드로우콜로 통합 디스패치
            BufferRenderer.drawWithGlobalProgram(bb.end());

        } catch (Exception ignored) {
        } finally {
            matrices.pop();
            RenderSystem.polygonOffset(0.0f, 0.0f);
            RenderSystem.disablePolygonOffset();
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
    static void drawCornerCube(BufferBuilder bb, Matrix4f m,
                                        float x, float y, float z, float s,
                                        float r, float g, float b, float a) {
        float x1 = x-s, y1 = y-s, z1 = z-s;
        float x2 = x+s, y2 = y+s, z2 = z+s;
        // Bottom (-Y, CCW from outside)
        bb.vertex(m,x1,y1,z1).color(r,g,b,a); bb.vertex(m,x2,y1,z1).color(r,g,b,a);
        bb.vertex(m,x2,y1,z2).color(r,g,b,a); bb.vertex(m,x1,y1,z2).color(r,g,b,a);
        // Top (+Y, CCW from outside)
        bb.vertex(m,x1,y2,z1).color(r,g,b,a); bb.vertex(m,x1,y2,z2).color(r,g,b,a);
        bb.vertex(m,x2,y2,z2).color(r,g,b,a); bb.vertex(m,x2,y2,z1).color(r,g,b,a);
        // Sides (all 4 proper outward-facing quads: North, South, West, East)
        float sa = a * 0.85f;
        // North (z1)
        bb.vertex(m,x2,y1,z1).color(r,g,b,sa); bb.vertex(m,x1,y1,z1).color(r,g,b,sa);
        bb.vertex(m,x1,y2,z1).color(r,g,b,sa); bb.vertex(m,x2,y2,z1).color(r,g,b,sa);
        // South (z2)
        bb.vertex(m,x1,y1,z2).color(r,g,b,sa); bb.vertex(m,x2,y1,z2).color(r,g,b,sa);
        bb.vertex(m,x2,y2,z2).color(r,g,b,sa); bb.vertex(m,x1,y2,z2).color(r,g,b,sa);
        // West (x1)
        bb.vertex(m,x1,y1,z1).color(r,g,b,sa); bb.vertex(m,x1,y1,z2).color(r,g,b,sa);
        bb.vertex(m,x1,y2,z2).color(r,g,b,sa); bb.vertex(m,x1,y2,z1).color(r,g,b,sa);
        // East (x2)
        bb.vertex(m,x2,y1,z2).color(r,g,b,sa); bb.vertex(m,x2,y1,z1).color(r,g,b,sa);
        bb.vertex(m,x2,y2,z1).color(r,g,b,sa); bb.vertex(m,x2,y2,z2).color(r,g,b,sa);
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
    static void drawStemLine(BufferBuilder bb, Matrix4f m,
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

        // Bottom (-Y, CCW from outside)
        bb.vertex(m, minX, minY, minZ).color(r, g, b, a);
        bb.vertex(m, maxX, minY, minZ).color(r, g, b, a);
        bb.vertex(m, maxX, minY, maxZ).color(r, g, b, a);
        bb.vertex(m, minX, minY, maxZ).color(r, g, b, a);
        // Top (+Y, CCW from outside)
        bb.vertex(m, minX, maxY, minZ).color(r, g, b, a);
        bb.vertex(m, minX, maxY, maxZ).color(r, g, b, a);
        bb.vertex(m, maxX, maxY, maxZ).color(r, g, b, a);
        bb.vertex(m, maxX, maxY, minZ).color(r, g, b, a);
        // North (-Z, CCW from outside)
        bb.vertex(m, maxX, minY, minZ).color(r, g, b, a * 0.9f);
        bb.vertex(m, minX, minY, minZ).color(r, g, b, a * 0.9f);
        bb.vertex(m, minX, maxY, minZ).color(r, g, b, a * 0.9f);
        bb.vertex(m, maxX, maxY, minZ).color(r, g, b, a * 0.9f);
        // South (+Z, CCW from outside)
        bb.vertex(m, minX, minY, maxZ).color(r, g, b, a * 0.9f);
        bb.vertex(m, maxX, minY, maxZ).color(r, g, b, a * 0.9f);
        bb.vertex(m, maxX, maxY, maxZ).color(r, g, b, a * 0.9f);
        bb.vertex(m, minX, maxY, maxZ).color(r, g, b, a * 0.9f);
        // West (-X, CCW from outside)
        bb.vertex(m, minX, minY, minZ).color(r, g, b, a * 0.85f);
        bb.vertex(m, minX, minY, maxZ).color(r, g, b, a * 0.85f);
        bb.vertex(m, minX, maxY, maxZ).color(r, g, b, a * 0.85f);
        bb.vertex(m, minX, maxY, minZ).color(r, g, b, a * 0.85f);
        // East (+X, CCW from outside)
        bb.vertex(m, maxX, minY, maxZ).color(r, g, b, a * 0.85f);
        bb.vertex(m, maxX, minY, minZ).color(r, g, b, a * 0.85f);
        bb.vertex(m, maxX, maxY, minZ).color(r, g, b, a * 0.85f);
        bb.vertex(m, maxX, maxY, maxZ).color(r, g, b, a * 0.85f);
    }

    /**
     * Draws a 3D rotation ring around a given center.
     * axis: 0=X (YZ plane), 1=Y (XZ plane), 2=Z (XY plane)
     */
    static void drawRotationRing(BufferBuilder bb, Matrix4f m,
                                         float cx, float cy, float cz,
                                         float radius, float width, int axis,
                                         float r, float g, float b, float a) {
        // a band in the ring's plane, both sides (one winding was culled from below), 64 segments
        drawArc(bb, m, cx, cy, cz, radius, width, axis, 0, 360, r, g, b, a);
    }

    /** A cone from a ring (radius {@code radius}, across axis {@code k}) at {@code base} to {@code tip}, shaded round. */
    static void drawCone(BufferBuilder bb, Matrix4f m, double[] base, double[] tip, int k, float radius,
                                 float r, float g, float b, float a) {
        int n = 16;
        int[] uv = GizmoLayout.plane(k);
        for (int i = 0; i < n; i++) {
            double a0 = 2 * Math.PI * i / n, a1 = 2 * Math.PI * (i + 1) / n;
            double[] p0 = base.clone(), p1 = base.clone();
            p0[uv[0]] += radius * Math.cos(a0);
            p0[uv[1]] += radius * Math.sin(a0);
            p1[uv[0]] += radius * Math.cos(a1);
            p1[uv[1]] += radius * Math.sin(a1);
            float lit = (float) (0.6 + 0.4 * (0.5 + 0.5 * Math.cos((a0 + a1) / 2 - 0.8)));
            float cr = r * lit, cg = g * lit, cb = b * lit;
            bb.vertex(m, (float) p0[0], (float) p0[1], (float) p0[2]).color(cr, cg, cb, a);
            bb.vertex(m, (float) p1[0], (float) p1[1], (float) p1[2]).color(cr, cg, cb, a);
            bb.vertex(m, (float) tip[0], (float) tip[1], (float) tip[2]).color(cr, cg, cb, a);
            bb.vertex(m, (float) tip[0], (float) tip[1], (float) tip[2]).color(cr, cg, cb, a);
            // and its base, so it reads from behind too
            bb.vertex(m, (float) p1[0], (float) p1[1], (float) p1[2]).color(r * 0.5f, g * 0.5f, b * 0.5f, a);
            bb.vertex(m, (float) p0[0], (float) p0[1], (float) p0[2]).color(r * 0.5f, g * 0.5f, b * 0.5f, a);
            bb.vertex(m, (float) base[0], (float) base[1], (float) base[2]).color(r * 0.5f, g * 0.5f, b * 0.5f, a);
            bb.vertex(m, (float) base[0], (float) base[1], (float) base[2]).color(r * 0.5f, g * 0.5f, b * 0.5f, a);
        }
    }

    /** Part of a ring across axis {@code k}: from {@code fromDeg} through {@code sweepDeg} (either way). */
    static void drawArc(BufferBuilder bb, Matrix4f m, float cx, float cy, float cz, float radius, float width, int k,
                                double fromDeg, double sweepDeg, float r, float g, float b, float a) {
        int n = Math.max(2, (int) Math.ceil(Math.abs(sweepDeg) / 5));
        int[] uv = GizmoLayout.plane(k);
        double[] c = {cx, cy, cz};
        for (int i = 0; i < n; i++) {
            double t0 = Math.toRadians(fromDeg + sweepDeg * i / n), t1 = Math.toRadians(fromDeg + sweepDeg * (i + 1) / n);
            double[][] q = new double[4][];
            double[] rr = {radius - width, radius + width, radius + width, radius - width};
            double[] tt = {t0, t0, t1, t1};
            for (int j = 0; j < 4; j++) {
                q[j] = c.clone();
                q[j][uv[0]] += rr[j] * Math.cos(tt[j]);
                q[j][uv[1]] += rr[j] * Math.sin(tt[j]);
            }
            for (int j = 0; j < 4; j++) bb.vertex(m, (float) q[j][0], (float) q[j][1], (float) q[j][2]).color(r, g, b, a);
            for (int j = 3; j >= 0; j--) bb.vertex(m, (float) q[j][0], (float) q[j][1], (float) q[j][2]).color(r, g, b, a);
        }
    }

    /** A square (half-size {@code hs}) on the plane of axes {@code uv} at {@code c}, seen from both sides. */
    static void drawPlate(BufferBuilder bb, Matrix4f m, double[] c, int[] uv, float hs, float r, float g, float b, float a) {
        double[][] q = new double[4][];
        int[][] du = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        for (int i = 0; i < 4; i++) {
            q[i] = c.clone();
            q[i][uv[0]] += du[i][0] * hs;
            q[i][uv[1]] += du[i][1] * hs;
        }
        for (int i = 0; i < 4; i++) bb.vertex(m, (float) q[i][0], (float) q[i][1], (float) q[i][2]).color(r, g, b, a);
        for (int i = 3; i >= 0; i--) bb.vertex(m, (float) q[i][0], (float) q[i][1], (float) q[i][2]).color(r, g, b, a);
    }
}
