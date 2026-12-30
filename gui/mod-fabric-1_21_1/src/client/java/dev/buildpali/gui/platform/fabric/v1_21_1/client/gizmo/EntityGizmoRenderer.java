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
            boolean isHov = hovered != null && hovered.getUuid().equals(e.getUuid());
            float sz = isSel ? 0.085f : (isHov ? 0.075f : 0.055f);
            float r = isSel ? 1.0f : (isHov ? 1.0f : 0.35f);
            float g = isSel ? 1.0f : (isHov ? 0.9f : 0.85f);
            float b = isSel ? 1.0f : (isHov ? 0.35f : 0.95f);
            SelectionGizmoRenderer.drawCornerCube(bb, m, cx, cy, cz, sz, r, g, b, (isSel || isHov ? 0.95f : 0.65f) * alphaScale);
            drewAnything = true;
        }

        if (!selected.isEmpty()) {
            drewAnything = true;
            GizmoLayout lay = EntityGizmoController.currentLayout(selected, cam);
            float sc = (float) lay.scale;
            float[][] axisColor = {{1.0f, 0.27f, 0.27f}, {0.3f, 0.9f, 0.35f}, {0.3f, 0.45f, 1.0f}};
            GizmoLayout.Hit activeHit = EntityGizmoController.isGrabbing()
                ? EntityGizmoController.getGrabbedHit() : EntityGizmoController.getHoveredHit();

            // Box corners around entity (real rotated OBB corners for a single BlockDisplayEntity)
            Vec3d[] obb = selected.size() == 1 ? EntityGizmoController.blockDisplayCorners(selected.get(0)) : null;
            if (obb != null) {
                for (Vec3d c : obb) {
                    SelectionGizmoRenderer.drawCornerCube(bb, m, (float) c.x, (float) c.y, (float) c.z,
                        0.055f * sc, 0.35f, 0.85f, 1.0f, 0.9f * alphaScale);
                }
            } else {
                for (double x : new double[]{lay.lo[0], lay.hi[0]})
                    for (double y : new double[]{lay.lo[1], lay.hi[1]})
                        for (double z : new double[]{lay.lo[2], lay.hi[2]})
                            SelectionGizmoRenderer.drawCornerCube(bb, m, (float) x, (float) y, (float) z,
                                0.055f * sc, 0.35f, 0.85f, 1.0f, 0.9f * alphaScale);
            }

            // Rotate the entire gizmo frame (face plates, arrows, rings) with a single BlockDisplayEntity's local rotation.
            org.joml.Quaternionf localRot = selected.size() == 1 ? EntityGizmoController.blockDisplayRotation(selected.get(0)) : null;
            Matrix4f gm = localRot == null ? m : new Matrix4f(m)
                .translate((float) lay.center[0], (float) lay.center[1], (float) lay.center[2])
                .rotate(localRot)
                .translate((float) -lay.center[0], (float) -lay.center[1], (float) -lay.center[2]);
            Vec3d localCam = cam;
            if (localRot != null) {
                org.joml.Vector3f rel = new org.joml.Quaternionf(localRot).conjugate().transform(new org.joml.Vector3f(
                    (float) (cam.x - lay.center[0]), (float) (cam.y - lay.center[1]), (float) (cam.z - lay.center[2])));
                localCam = new Vec3d(lay.center[0] + rel.x, lay.center[1] + rel.y, lay.center[2] + rel.z);
            }

            // DisplayEntity face scale plates
            if (EntityGizmoController.canResize(selected)) {
                for (int k = 0; k < 3; k++) {
                    int[] uv = GizmoLayout.plane(k);
                    float hs = (float) lay.plateHalf(k);
                    for (int sign : new int[]{-1, 1}) {
                        double[] fc = lay.faceCenter(k, sign);
                        fc[k] += sign * 0.005;
                        boolean act = activeHit != null && "face".equals(activeHit.kind())
                            && activeHit.axis() == k && activeHit.sign() == sign;
                        float[] c = act ? new float[]{1f, 1f, 1f} : axisColor[k];
                        SelectionGizmoRenderer.drawPlate(bb, gm, fc, uv, hs, c[0], c[1], c[2], (act ? 0.8f : 0.3f) * alphaScale);
                    }
                }
            }

            // Axis move arrows (side chosen from localCam so arrows always face the viewer in the rotated frame)
            for (int k = 0; k < 3; k++) {
                int side = lay.arrowSide(k, localCam);
                boolean act = activeHit != null && "axis".equals(activeHit.kind()) && activeHit.axis() == k;
                float[] c = act ? new float[]{1f, 1f, 1f} : axisColor[k];
                double[] a0 = lay.arrowPoint(k, side, lay.arrowStart());
                double[] a1 = lay.arrowPoint(k, side, lay.arrowShaftEnd());
                double[] tip = lay.arrowPoint(k, side, lay.arrowTip());
                SelectionGizmoRenderer.drawStemLine(bb, gm,
                    (float) a0[0], (float) a0[1], (float) a0[2],
                    (float) a1[0], (float) a1[1], (float) a1[2],
                    0.045f * sc, c[0], c[1], c[2], 0.95f * alphaScale);
                SelectionGizmoRenderer.drawCone(bb, gm, a1, tip, k, (float) lay.coneRadius(), c[0], c[1], c[2], alphaScale);
            }

            // Rotation rings
            for (int k = 0; k < 3; k++) {
                boolean act = activeHit != null && "ring".equals(activeHit.kind()) && activeHit.axis() == k;
                float[] c = act ? new float[]{1f, 1f, 1f} : axisColor[k];
                float radius = (float) lay.ringRadius(k);
                SelectionGizmoRenderer.drawRotationRing(bb, gm,
                    (float) lay.center[0], (float) lay.center[1], (float) lay.center[2],
                    radius, 0.075f * sc, k, c[0], c[1], c[2], (act ? 1f : 0.78f) * alphaScale);
            }
        }

        if (drewAnything) {
            BufferRenderer.drawWithGlobalProgram(bb.end());
        } else {
            bb.end().close();
        }
    }
}
