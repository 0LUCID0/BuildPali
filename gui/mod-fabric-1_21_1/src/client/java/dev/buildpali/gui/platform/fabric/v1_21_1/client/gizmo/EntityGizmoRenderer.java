package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.util.List;

/**
 * 3D viewport renderer for entity center markers and the selected entity's transform gizmo (§9.12).
 */
public final class EntityGizmoRenderer {

    private static final double MARKER_RANGE_SQ = 48.0 * 48.0;

    private EntityGizmoRenderer() {}

    public static void register() {
        WorldRenderEvents.LAST.register(EntityGizmoRenderer::render);
    }

    private static void render(WorldRenderContext context) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.world == null || !(mc.currentScreen instanceof EditorUiSurface)) return;
        MatrixStack matrices = context.matrixStack();
        if (matrices == null) return;
        Vec3d cam = context.camera().getPos();

        List<Entity> selected = EntityGizmoController.getSelected();
        Entity hovered = EntityGizmoController.getHoveredEntity();

        RenderSystem.enableDepthTest();
        RenderSystem.enablePolygonOffset();
        RenderSystem.polygonOffset(-2.0f, -2.0f);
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
        matrices.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f m = matrices.peek().getPositionMatrix();

        try {
            // Two-pass gizmo depth: faint X-ray behind solid blocks so 3D axes/rings stay readable, crisp in front.
            RenderSystem.depthFunc(GL11.GL_GREATER);
            drawPass(mc, m, cam, selected, hovered, 0.25f);
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            drawPass(mc, m, cam, selected, hovered, 1.0f);
        } catch (Exception ignored) {
        } finally {
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            matrices.pop();
            RenderSystem.polygonOffset(0.0f, 0.0f);
            RenderSystem.disablePolygonOffset();
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
        }
    }

    private static void drawPass(MinecraftClient mc, Matrix4f m, Vec3d cam,
                                 List<Entity> selected, Entity hovered, float alphaScale) {
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder bb = tess.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        boolean drewAnything = false;

        // Subtle clickable center dots on nearby Display / ArmorStand / Marker entities
        for (Entity e : mc.world.getEntities()) {
            if (!EntityGizmoController.isManageable(e)) continue;
            if (e.squaredDistanceTo(cam) > MARKER_RANGE_SQ) continue;
            Box box = EntityGizmoController.shownBox(e);
            float cx = (float) ((box.minX + box.maxX) * 0.5);
            float cy = (float) ((box.minY + box.maxY) * 0.5);
            float cz = (float) ((box.minZ + box.maxZ) * 0.5);
            boolean isSel = EntityGizmoController.isSelected(e);
            if (isSel) continue; // Selected entity already has wireframe + gizmo; center cube obscures small block displays.
            boolean isHov = hovered != null && hovered.getUuid().equals(e.getUuid());
            float sz = isHov ? 0.065f : 0.05f;
            float r = isHov ? 1.0f : 0.35f;
            float g = isHov ? 0.9f : 0.85f;
            float b = isHov ? 0.35f : 0.95f;
            SelectionGizmoRenderer.drawCornerCube(bb, m, cx, cy, cz, sz, r, g, b, (isHov ? 0.9f : 0.6f) * alphaScale);
            drewAnything = true;
        }

        if (!selected.isEmpty()) {
            drewAnything = true;
            if (selected.size() == 1
                    && selected.get(0) instanceof net.minecraft.entity.decoration.ArmorStandEntity stand) {
                drawArmorStandGizmo(bb, m, cam, stand, alphaScale);
            } else {
            GizmoLayout localLay = EntityGizmoController.localLayout(selected, cam);
            GizmoLayout lay = EntityGizmoController.currentLayout(selected, cam);
            float sc = (float) lay.scale;
            float lsc = (float) localLay.scale;
            float[][] axisColor = {{1.0f, 0.27f, 0.27f}, {0.3f, 0.9f, 0.35f}, {0.3f, 0.45f, 1.0f}};
            boolean grabbing = EntityGizmoController.isGrabbing();
            GizmoLayout.Hit activeHit = grabbing
                ? EntityGizmoController.getGrabbedHit() : EntityGizmoController.getHoveredHit();
            String grabKind = grabbing && activeHit != null ? activeHit.kind() : null;
            int grabAxis = grabbing && activeHit != null ? activeHit.axis() : -1;

            // Wireframe & face scale plates always hug the single BlockDisplayEntity's local frame (scale has no shear).
            org.joml.Quaternionf localRot = selected.size() == 1 ? EntityGizmoController.blockDisplayRotation(selected.get(0)) : null;
            Matrix4f lm = localRot == null ? m : new Matrix4f(m)
                .translate((float) localLay.center[0], (float) localLay.center[1], (float) localLay.center[2])
                .rotate(localRot)
                .translate((float) -localLay.center[0], (float) -localLay.center[1], (float) -localLay.center[2]);

            // Move arrows, rotation rings, and drag guide line follow the active space (Local or World).
            org.joml.Quaternionf frameRot = EntityGizmoController.activeGizmoRotation(selected);
            Matrix4f gm = frameRot == null ? m : new Matrix4f(m)
                .translate((float) lay.center[0], (float) lay.center[1], (float) lay.center[2])
                .rotate(frameRot)
                .translate((float) -lay.center[0], (float) -lay.center[1], (float) -lay.center[2]);
            Vec3d frameCam = cam;
            if (frameRot != null) {
                org.joml.Vector3f rel = new org.joml.Quaternionf(frameRot).conjugate().transform(new org.joml.Vector3f(
                    (float) (cam.x - lay.center[0]), (float) (cam.y - lay.center[1]), (float) (cam.z - lay.center[2])));
                frameCam = new Vec3d(lay.center[0] + rel.x, lay.center[1] + rel.y, lay.center[2] + rel.z);
            }

            // Thin 12-edge bounding wireframe (replaces decorative floating corner cubes)
            float edgeAlpha = (grabbing ? 0.16f : 0.34f) * alphaScale;
            float eth = 0.011f * lsc;
            float lx0 = (float) localLay.lo[0], ly0 = (float) localLay.lo[1], lz0 = (float) localLay.lo[2];
            float lx1 = (float) localLay.hi[0], ly1 = (float) localLay.hi[1], lz1 = (float) localLay.hi[2];
            // X edges
            SelectionGizmoRenderer.drawStemLine(bb, lm, lx0, ly0, lz0, lx1, ly0, lz0, eth, 0.35f, 0.85f, 1.0f, edgeAlpha);
            SelectionGizmoRenderer.drawStemLine(bb, lm, lx0, ly1, lz0, lx1, ly1, lz0, eth, 0.35f, 0.85f, 1.0f, edgeAlpha);
            SelectionGizmoRenderer.drawStemLine(bb, lm, lx0, ly0, lz1, lx1, ly0, lz1, eth, 0.35f, 0.85f, 1.0f, edgeAlpha);
            SelectionGizmoRenderer.drawStemLine(bb, lm, lx0, ly1, lz1, lx1, ly1, lz1, eth, 0.35f, 0.85f, 1.0f, edgeAlpha);
            // Y edges
            SelectionGizmoRenderer.drawStemLine(bb, lm, lx0, ly0, lz0, lx0, ly1, lz0, eth, 0.35f, 0.85f, 1.0f, edgeAlpha);
            SelectionGizmoRenderer.drawStemLine(bb, lm, lx1, ly0, lz0, lx1, ly1, lz0, eth, 0.35f, 0.85f, 1.0f, edgeAlpha);
            SelectionGizmoRenderer.drawStemLine(bb, lm, lx0, ly0, lz1, lx0, ly1, lz1, eth, 0.35f, 0.85f, 1.0f, edgeAlpha);
            SelectionGizmoRenderer.drawStemLine(bb, lm, lx1, ly0, lz1, lx1, ly1, lz1, eth, 0.35f, 0.85f, 1.0f, edgeAlpha);
            // Z edges
            SelectionGizmoRenderer.drawStemLine(bb, lm, lx0, ly0, lz0, lx0, ly0, lz1, eth, 0.35f, 0.85f, 1.0f, edgeAlpha);
            SelectionGizmoRenderer.drawStemLine(bb, lm, lx1, ly0, lz0, lx1, ly0, lz1, eth, 0.35f, 0.85f, 1.0f, edgeAlpha);
            SelectionGizmoRenderer.drawStemLine(bb, lm, lx0, ly1, lz0, lx0, ly1, lz1, eth, 0.35f, 0.85f, 1.0f, edgeAlpha);
            SelectionGizmoRenderer.drawStemLine(bb, lm, lx1, ly1, lz0, lx1, ly1, lz1, eth, 0.35f, 0.85f, 1.0f, edgeAlpha);

            // Active axis guide line during drag (Blender/Unity-style)
            if (grabbing && grabAxis >= 0) {
                boolean faceGuide = "face".equals(grabKind);
                GizmoLayout guideLay = faceGuide ? localLay : lay;
                Matrix4f guideMat = faceGuide ? lm : gm;
                float[] gc = axisColor[grabAxis];
                float reach = (float) Math.max(guideLay.ringRadius(grabAxis) + 1.5, 4.0);
                double[] g0 = guideLay.center.clone(), g1 = guideLay.center.clone();
                g0[grabAxis] -= reach;
                g1[grabAxis] += reach;
                SelectionGizmoRenderer.drawStemLine(bb, guideMat,
                    (float) g0[0], (float) g0[1], (float) g0[2],
                    (float) g1[0], (float) g1[1], (float) g1[2],
                    0.022f * (faceGuide ? lsc : sc), gc[0], gc[1], gc[2], 0.85f * alphaScale);
            }

            // DisplayEntity face scale plates (dimmed when rotating or moving, only active axis emphasized when scaling)
            if (EntityGizmoController.canResize(selected)) {
                for (int k = 0; k < 3; k++) {
                    int[] uv = GizmoLayout.plane(k);
                    float hs = (float) localLay.plateHalf(k);
                    for (int sign : new int[]{-1, 1}) {
                        double[] fc = localLay.faceCenter(k, sign);
                        fc[k] += sign * 0.005;
                        boolean act = activeHit != null && "face".equals(activeHit.kind())
                            && activeHit.axis() == k && activeHit.sign() == sign;
                        float[] c = act ? new float[]{1f, 1f, 1f} : axisColor[k];
                        float a = act ? 0.85f : (grabbing ? ("face".equals(grabKind) && k == grabAxis ? 0.4f : 0.08f) : 0.22f);
                        SelectionGizmoRenderer.drawPlate(bb, lm, fc, uv, hs, c[0], c[1], c[2], a * alphaScale);
                    }
                }
            }

            // Axis move arrows (side chosen from frameCam so arrows always face the viewer in the active frame)
            for (int k = 0; k < 3; k++) {
                int side = lay.arrowSide(k, frameCam);
                boolean act = activeHit != null && "axis".equals(activeHit.kind()) && activeHit.axis() == k;
                float[] c = act ? new float[]{1f, 1f, 1f} : axisColor[k];
                float a = act ? 1.0f : (grabbing ? ("face".equals(grabKind) && k == grabAxis ? 0.65f : 0.12f) : 0.95f);
                double[] a0 = lay.arrowPoint(k, side, lay.arrowStart());
                double[] a1 = lay.arrowPoint(k, side, lay.arrowShaftEnd());
                double[] tip = lay.arrowPoint(k, side, lay.arrowTip());
                SelectionGizmoRenderer.drawStemLine(bb, gm,
                    (float) a0[0], (float) a0[1], (float) a0[2],
                    (float) a1[0], (float) a1[1], (float) a1[2],
                    0.045f * sc, c[0], c[1], c[2], a * alphaScale);
                SelectionGizmoRenderer.drawCone(bb, gm, a1, tip, k, (float) lay.coneRadius(), c[0], c[1], c[2], a * alphaScale);
            }

            // Rotation rings (during ring drag, only the active ring stays bright)
            for (int k = 0; k < 3; k++) {
                boolean act = activeHit != null && "ring".equals(activeHit.kind()) && activeHit.axis() == k;
                float[] c = act ? new float[]{1f, 1f, 1f} : axisColor[k];
                float a = act ? 1.0f : (grabbing ? 0.12f : 0.78f);
                float radius = (float) lay.ringRadius(k);
                SelectionGizmoRenderer.drawRotationRing(bb, gm,
                    (float) lay.center[0], (float) lay.center[1], (float) lay.center[2],
                    radius, (act ? 0.095f : 0.075f) * sc, k, c[0], c[1], c[2], a * alphaScale);
            }
            }
        }

        if (drewAnything) {
            BufferRenderer.drawWithGlobalProgram(bb.end());
        } else {
            bb.end().close();
        }
    }

    private static void drawArmorStandGizmo(BufferBuilder bb, Matrix4f m, Vec3d cam,
                                            net.minecraft.entity.decoration.ArmorStandEntity stand, float alphaScale) {
        float[][] axisColor = {{1.0f, 0.27f, 0.27f}, {0.3f, 0.9f, 0.35f}, {0.3f, 0.45f, 1.0f}};
        boolean grabbing = EntityGizmoController.isGrabbing();
        GizmoLayout.Hit activeHit = grabbing
            ? EntityGizmoController.getGrabbedHit() : EntityGizmoController.getHoveredHit();
        int selJoint = EntityGizmoController.getSelectedJoint();
        int hovJoint = EntityGizmoController.getHoveredJoint();

        // Draw 6 clickable joint pivot dots directly on the armor stand (large enough to peek past limb sticks).
        float dotBase = stand.isSmall() ? 0.044f : 0.068f;
        for (int j = 0; j < ArmorStandJoints.COUNT; j++) {
            Vec3d p = ArmorStandJoints.pivot(stand, j);
            boolean isSel = j == selJoint;
            boolean isHov = j == hovJoint;
            float sz = isSel ? dotBase * 1.35f : (isHov ? dotBase * 1.2f : dotBase);
            float r = isSel ? 1.0f : (isHov ? 1.0f : 0.35f);
            float g = isSel ? 1.0f : (isHov ? 0.85f : 0.9f);
            float b = isSel ? 1.0f : (isHov ? 0.25f : 1.0f);
            float a = (isSel ? 1.0f : (isHov ? 0.95f : (grabbing ? 0.2f : 0.72f))) * alphaScale;
            SelectionGizmoRenderer.drawCornerCube(bb, m, (float) p.x, (float) p.y, (float) p.z, sz, r, g, b, a);
        }

        if (selJoint >= 0) {
            // Joint mode: 3 compact X/Y/Z rotation rings right around the active joint, rotated by stand yaw.
            GizmoLayout jLay = ArmorStandJoints.jointLayout(stand, selJoint, cam);
            float sc = (float) jLay.scale;
            org.joml.Quaternionf jRot = ArmorStandJoints.facing(stand);
            Matrix4f jm = new Matrix4f(m)
                .translate((float) jLay.center[0], (float) jLay.center[1], (float) jLay.center[2])
                .rotate(jRot)
                .translate((float) -jLay.center[0], (float) -jLay.center[1], (float) -jLay.center[2]);
            for (int k = 0; k < 3; k++) {
                boolean act = activeHit != null && "ring".equals(activeHit.kind()) && activeHit.axis() == k;
                float[] c = act ? new float[]{1f, 1f, 1f} : axisColor[k];
                float a = act ? 1.0f : (grabbing ? 0.14f : 0.85f);
                float radius = (float) jLay.ringRadius(k);
                SelectionGizmoRenderer.drawRotationRing(bb, jm,
                    (float) jLay.center[0], (float) jLay.center[1], (float) jLay.center[2],
                    radius, (act ? 0.085f : 0.062f) * sc, k, c[0], c[1], c[2], a * alphaScale);
            }
            return;
        }

        // Whole-stand mode: 3 move arrows + only the Y (yaw) rotation ring (X/Z body rings do nothing on armor stands).
        GizmoLayout lay = EntityGizmoController.currentLayout(List.of(stand), cam);
        float sc = (float) lay.scale;
        int grabAxis = grabbing && activeHit != null ? activeHit.axis() : -1;
        if (grabbing && grabAxis >= 0) {
            float[] gc = axisColor[grabAxis];
            float reach = (float) Math.max(lay.ringRadius(grabAxis) + 1.5, 4.0);
            double[] g0 = lay.center.clone(), g1 = lay.center.clone();
            g0[grabAxis] -= reach;
            g1[grabAxis] += reach;
            SelectionGizmoRenderer.drawStemLine(bb, m,
                (float) g0[0], (float) g0[1], (float) g0[2],
                (float) g1[0], (float) g1[1], (float) g1[2],
                0.022f * sc, gc[0], gc[1], gc[2], 0.85f * alphaScale);
        }
        for (int k = 0; k < 3; k++) {
            int side = lay.arrowSide(k, cam);
            boolean act = activeHit != null && "axis".equals(activeHit.kind()) && activeHit.axis() == k;
            float[] c = act ? new float[]{1f, 1f, 1f} : axisColor[k];
            float a = act ? 1.0f : (grabbing ? 0.12f : 0.95f);
            double[] a0 = lay.arrowPoint(k, side, lay.arrowStart());
            double[] a1 = lay.arrowPoint(k, side, lay.arrowShaftEnd());
            double[] tip = lay.arrowPoint(k, side, lay.arrowTip());
            SelectionGizmoRenderer.drawStemLine(bb, m,
                (float) a0[0], (float) a0[1], (float) a0[2],
                (float) a1[0], (float) a1[1], (float) a1[2],
                0.045f * sc, c[0], c[1], c[2], a * alphaScale);
            SelectionGizmoRenderer.drawCone(bb, m, a1, tip, k, (float) lay.coneRadius(), c[0], c[1], c[2], a * alphaScale);
        }
        boolean yawAct = activeHit != null && "ring".equals(activeHit.kind()) && activeHit.axis() == 1;
        float[] yc = yawAct ? new float[]{1f, 1f, 1f} : axisColor[1];
        float ya = yawAct ? 1.0f : (grabbing ? 0.12f : 0.82f);
        SelectionGizmoRenderer.drawRotationRing(bb, m,
            (float) lay.center[0], (float) lay.center[1], (float) lay.center[2],
            (float) lay.ringRadius(1), (yawAct ? 0.095f : 0.075f) * sc, 1, yc[0], yc[1], yc[2], ya * alphaScale);
    }
}
