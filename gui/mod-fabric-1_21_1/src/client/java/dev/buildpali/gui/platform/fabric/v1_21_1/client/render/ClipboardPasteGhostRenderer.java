package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * 클립보드 붙여넣기 영역 바운딩 박스 및 반투명 채우기 렌더러.
 */
public final class ClipboardPasteGhostRenderer {

    private ClipboardPasteGhostRenderer() {}

    /**
     * 크로스헤어가 향하는 블록 위에 클립보드 크기만큼의 반투명 상자를 렌더링한다.
     * 실제 블록 데이터 없이 치수(W×H×D)만으로 영역을 시각화한다.
     */
    public static void renderPastePreview(WorldRenderContext context, EditorState f, BlockPos base) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || base == null) return;

        MatrixStack matrices = context.matrixStack();
        if (matrices == null) return;
        Vec3d camPos = context.camera().getPos();

        int w = f.clipboardW, h = f.clipboardH, d = f.clipboardD;

        RenderSystem.enableDepthTest();
        RenderSystem.enablePolygonOffset();
        RenderSystem.polygonOffset(-1.0f, -1.0f);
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
        Matrix4f m = matrices.peek().getPositionMatrix();

        try {
            // Render wireframe bounding box (cyan/light-blue)
            renderPasteBox(m, base, w, h, d);
            // Render semi-transparent fill (light blue, very transparent)
            renderPasteFill(m, base, w, h, d);
        } finally {
            matrices.pop();
            RenderSystem.polygonOffset(0.0f, 0.0f);
            RenderSystem.disablePolygonOffset();
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
        }
    }

    /** Wireframe outline of the paste region (cyan). */
    public static void renderPasteBox(Matrix4f m, BlockPos base, int w, int h, int d) {
        float x1 = base.getX(), y1 = base.getY(), z1 = base.getZ();
        float x2 = x1 + w, y2 = y1 + h, z2 = z1 + d;

        try {
            Tessellator tess = Tessellator.getInstance();
            BufferBuilder bb = tess.begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);
            float r = PreviewPalette.ghostR(), g = PreviewPalette.ghostG(), b = PreviewPalette.ghostB(), a = PreviewPalette.A_GHOST;
            // 12 edges of the box
            // Bottom square
            bb.vertex(m,x1,y1,z1).color(r,g,b,a); bb.vertex(m,x2,y1,z1).color(r,g,b,a);
            bb.vertex(m,x2,y1,z1).color(r,g,b,a); bb.vertex(m,x2,y1,z2).color(r,g,b,a);
            bb.vertex(m,x2,y1,z2).color(r,g,b,a); bb.vertex(m,x1,y1,z2).color(r,g,b,a);
            bb.vertex(m,x1,y1,z2).color(r,g,b,a); bb.vertex(m,x1,y1,z1).color(r,g,b,a);
            // Top square
            bb.vertex(m,x1,y2,z1).color(r,g,b,a); bb.vertex(m,x2,y2,z1).color(r,g,b,a);
            bb.vertex(m,x2,y2,z1).color(r,g,b,a); bb.vertex(m,x2,y2,z2).color(r,g,b,a);
            bb.vertex(m,x2,y2,z2).color(r,g,b,a); bb.vertex(m,x1,y2,z2).color(r,g,b,a);
            bb.vertex(m,x1,y2,z2).color(r,g,b,a); bb.vertex(m,x1,y2,z1).color(r,g,b,a);
            // Vertical edges
            bb.vertex(m,x1,y1,z1).color(r,g,b,a); bb.vertex(m,x1,y2,z1).color(r,g,b,a);
            bb.vertex(m,x2,y1,z1).color(r,g,b,a); bb.vertex(m,x2,y2,z1).color(r,g,b,a);
            bb.vertex(m,x2,y1,z2).color(r,g,b,a); bb.vertex(m,x2,y2,z2).color(r,g,b,a);
            bb.vertex(m,x1,y1,z2).color(r,g,b,a); bb.vertex(m,x1,y2,z2).color(r,g,b,a);
            BufferRenderer.drawWithGlobalProgram(bb.end());
        } catch (Exception ignored) {}
    }

    /** Semi-transparent fill of the paste region (very light blue). */
    public static void renderPasteFill(Matrix4f m, BlockPos base, int w, int h, int d) {
        float x1 = base.getX(), y1 = base.getY(), z1 = base.getZ();
        float x2 = x1 + w, y2 = y1 + h, z2 = z1 + d;

        float r = PreviewPalette.ghostR(), g = PreviewPalette.ghostG(), b = PreviewPalette.ghostB(), a = PreviewPalette.A_FILL;
        try {
            Tessellator tess = Tessellator.getInstance();
            BufferBuilder bb = tess.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            // 6 faces
            bb.vertex(m,x1,y1,z1).color(r,g,b,a); bb.vertex(m,x1,y1,z2).color(r,g,b,a);
            bb.vertex(m,x2,y1,z2).color(r,g,b,a); bb.vertex(m,x2,y1,z1).color(r,g,b,a); // bottom
            bb.vertex(m,x1,y2,z1).color(r,g,b,a); bb.vertex(m,x2,y2,z1).color(r,g,b,a);
            bb.vertex(m,x2,y2,z2).color(r,g,b,a); bb.vertex(m,x1,y2,z2).color(r,g,b,a); // top
            bb.vertex(m,x1,y1,z1).color(r,g,b,a); bb.vertex(m,x2,y1,z1).color(r,g,b,a);
            bb.vertex(m,x2,y2,z1).color(r,g,b,a); bb.vertex(m,x1,y2,z1).color(r,g,b,a); // north
            bb.vertex(m,x1,y1,z2).color(r,g,b,a); bb.vertex(m,x1,y2,z2).color(r,g,b,a);
            bb.vertex(m,x2,y2,z2).color(r,g,b,a); bb.vertex(m,x2,y1,z2).color(r,g,b,a); // south
            bb.vertex(m,x1,y1,z1).color(r,g,b,a); bb.vertex(m,x1,y2,z1).color(r,g,b,a);
            bb.vertex(m,x1,y2,z2).color(r,g,b,a); bb.vertex(m,x1,y1,z2).color(r,g,b,a); // west
            bb.vertex(m,x2,y1,z1).color(r,g,b,a); bb.vertex(m,x2,y1,z2).color(r,g,b,a);
            bb.vertex(m,x2,y2,z2).color(r,g,b,a); bb.vertex(m,x2,y2,z1).color(r,g,b,a); // east
            BufferRenderer.drawWithGlobalProgram(bb.end());
        } catch (Exception ignored) {}
    }
}
