package dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Voxel-style Selection Gizmo Renderer.
 * Draws blocky (Minecraft-friendly) cube handles on each face and corner.
 */
public final class VoxelGizmoRenderer {

    private VoxelGizmoRenderer() {}

    public static void register() {
        WorldRenderEvents.LAST.register(VoxelGizmoRenderer::renderStyle);
    }

    static void renderStyle(WorldRenderContext context) {
        EditorState f = EditorState.get();
        if (!f.showGizmo || f.selectionPos1 == null || f.selectionPos2 == null) return;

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

            // 1. 코너 마커 (노란색 큐브)
            BufferBuilder bb = tess.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            float yr = 1.0f, yg = 0.85f, yb = 0.0f, ya = 0.9f;
            float cs = 0.15f; // 코너 크기
            drawCube(bb, m, minX, minY, minZ, cs, yr, yg, yb, ya);
            drawCube(bb, m, maxX, minY, minZ, cs, yr, yg, yb, ya);
            drawCube(bb, m, minX, maxY, minZ, cs, yr, yg, yb, ya);
            drawCube(bb, m, maxX, maxY, minZ, cs, yr, yg, yb, ya);
            drawCube(bb, m, minX, minY, maxZ, cs, yr, yg, yb, ya);
            drawCube(bb, m, maxX, minY, maxZ, cs, yr, yg, yb, ya);
            drawCube(bb, m, minX, maxY, maxZ, cs, yr, yg, yb, ya);
            drawCube(bb, m, maxX, maxY, maxZ, cs, yr, yg, yb, ya);
            BufferRenderer.drawWithGlobalProgram(bb.end());

            // 2. 6개 면 큐브 핸들 (Axiom 스타일 큐브)
            BufferBuilder bb2 = tess.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            float hs = 0.25f; // 핸들 큐브 크기
            float grabA = (grabbed != SelectionGrabHandler.Face.NONE) ? 1.0f : 0.8f;

            // X_MAX (+X): 빨간색
            float xMaxA = isFaceActive(SelectionGrabHandler.Face.X_MAX, hovered, grabbed) ? 1.0f : 0.65f * grabA;
            drawCube(bb2, m, maxX, (float)cy, (float)cz, hs, 0.9f, 0.2f, 0.2f, xMaxA);

            // X_MIN (-X): 빨간색
            float xMinA = isFaceActive(SelectionGrabHandler.Face.X_MIN, hovered, grabbed) ? 1.0f : 0.65f * grabA;
            drawCube(bb2, m, minX, (float)cy, (float)cz, hs, 0.9f, 0.2f, 0.2f, xMinA);

            // Y_MAX (+Y): 초록색
            float yMaxA = isFaceActive(SelectionGrabHandler.Face.Y_MAX, hovered, grabbed) ? 1.0f : 0.65f * grabA;
            drawCube(bb2, m, (float)cx, maxY, (float)cz, hs, 0.2f, 0.9f, 0.2f, yMaxA);

            // Y_MIN (-Y): 초록색
            float yMinA = isFaceActive(SelectionGrabHandler.Face.Y_MIN, hovered, grabbed) ? 1.0f : 0.65f * grabA;
            drawCube(bb2, m, (float)cx, minY, (float)cz, hs, 0.2f, 0.9f, 0.2f, yMinA);

            // Z_MAX (+Z): 파란색
            float zMaxA = isFaceActive(SelectionGrabHandler.Face.Z_MAX, hovered, grabbed) ? 1.0f : 0.65f * grabA;
            drawCube(bb2, m, (float)cx, (float)cy, maxZ, hs, 0.2f, 0.2f, 0.9f, zMaxA);

            // Z_MIN (-Z): 파란색
            float zMinA = isFaceActive(SelectionGrabHandler.Face.Z_MIN, hovered, grabbed) ? 1.0f : 0.65f * grabA;
            drawCube(bb2, m, (float)cx, (float)cy, minZ, hs, 0.2f, 0.2f, 0.9f, zMinA);

            float axisLenX = (float) Math.max(1.2, ((maxX - minX) / 2.0) + 0.8);
            float axisLenY = (float) Math.max(1.2, ((maxY - minY) / 2.0) + 0.8);
            float axisLenZ = (float) Math.max(1.2, ((maxZ - minZ) / 2.0) + 0.8);
            drawCube(
                    bb2, m,
                    (float) cx + axisLenX, (float) cy, (float) cz,
                    0.16f, 1.0f, 0.2f, 0.2f,
                    hoveredAxis == SelectionGrabHandler.Axis.X || grabbedAxis == SelectionGrabHandler.Axis.X ? 1.0f : 0.7f
            );
            drawCube(
                    bb2, m,
                    (float) cx, (float) cy + axisLenY, (float) cz,
                    0.16f, 0.2f, 1.0f, 0.2f,
                    hoveredAxis == SelectionGrabHandler.Axis.Y || grabbedAxis == SelectionGrabHandler.Axis.Y ? 1.0f : 0.7f
            );
            drawCube(
                    bb2, m,
                    (float) cx, (float) cy, (float) cz + axisLenZ,
                    0.16f, 0.2f, 0.2f, 1.0f,
                    hoveredAxis == SelectionGrabHandler.Axis.Z || grabbedAxis == SelectionGrabHandler.Axis.Z ? 1.0f : 0.7f
            );

            BufferRenderer.drawWithGlobalProgram(bb2.end());

            // 3. 중앙 지표 (흰색 큐브 또는 VoxelObject 활성 시 청록색 피벗)
            BufferBuilder bb3 = tess.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            if (f.activeVoxelObject != null) {
                // VoxelObject active pivot: cyan/magenta indicator
                drawCube(bb3, m, (float)cx, (float)cy, (float)cz, 0.22f, 0.0f, 0.9f, 0.9f, 0.95f);
            } else {
                drawCube(bb3, m, (float)cx, (float)cy, (float)cz, 0.12f, 1.0f, 1.0f, 1.0f, 0.85f);
            }
            BufferRenderer.drawWithGlobalProgram(bb3.end());

        } catch (Exception ignored) {
        } finally {
            matrices.pop();
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
        }
    }


    private static boolean isFaceActive(SelectionGrabHandler.Face face,
                                        SelectionGrabHandler.Face hovered,
                                        SelectionGrabHandler.Face grabbed) {
        return face == hovered || face == grabbed;
    }

    private static void drawCube(BufferBuilder bb, Matrix4f m,
                                 float x, float y, float z, float s,
                                 float r, float g, float b, float a) {
        float x1 = x - s, y1 = y - s, z1 = z - s;
        float x2 = x + s, y2 = y + s, z2 = z + s;

        // Bottom
        bb.vertex(m, x1, y1, z1).color(r, g, b, a);
        bb.vertex(m, x1, y1, z2).color(r, g, b, a);
        bb.vertex(m, x2, y1, z2).color(r, g, b, a);
        bb.vertex(m, x2, y1, z1).color(r, g, b, a);

        // Top
        bb.vertex(m, x1, y2, z1).color(r, g, b, a);
        bb.vertex(m, x2, y2, z1).color(r, g, b, a);
        bb.vertex(m, x2, y2, z2).color(r, g, b, a);
        bb.vertex(m, x1, y2, z2).color(r, g, b, a);

        // North
        bb.vertex(m, x1, y1, z1).color(r, g, b, a);
        bb.vertex(m, x2, y1, z1).color(r, g, b, a);
        bb.vertex(m, x2, y2, z1).color(r, g, b, a);
        bb.vertex(m, x1, y2, z1).color(r, g, b, a);

        // South
        bb.vertex(m, x1, y1, z2).color(r, g, b, a);
        bb.vertex(m, x1, y2, z2).color(r, g, b, a);
        bb.vertex(m, x2, y2, z2).color(r, g, b, a);
        bb.vertex(m, x2, y1, z2).color(r, g, b, a);

        // West
        bb.vertex(m, x1, y1, z1).color(r, g, b, a);
        bb.vertex(m, x1, y2, z1).color(r, g, b, a);
        bb.vertex(m, x1, y2, z2).color(r, g, b, a);
        bb.vertex(m, x1, y1, z2).color(r, g, b, a);

        // East
        bb.vertex(m, x2, y1, z1).color(r, g, b, a);
        bb.vertex(m, x2, y1, z2).color(r, g, b, a);
        bb.vertex(m, x2, y2, z2).color(r, g, b, a);
        bb.vertex(m, x2, y2, z1).color(r, g, b, a);
    }
}
