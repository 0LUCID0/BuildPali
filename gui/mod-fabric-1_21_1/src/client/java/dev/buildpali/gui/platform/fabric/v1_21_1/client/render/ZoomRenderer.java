package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.pool.ObjectPoolManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.font.TextRenderer;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.text.Text;
import org.joml.Matrix4f;

/**
 * 줌 렌더링 관리
 * 책임: 프레임버퍼 기반 확대/축소 렌더링
 */
public class ZoomRenderer {

    /**
     * 줌 뷰포트 렌더링
     *
     * @param context 렌더링 컨텍스트
     * @param client 마인크래프트 클라이언트
     * @param zoom 줌 배율
     * @param mouseX 마우스 X 좌표
     * @param mouseY 마우스 Y 좌표
     * @param centerX 중앙 영역 X 시작점
     * @param centerY 중앙 영역 Y 시작점
     * @param centerWidth 중앙 영역 너비
     * @param centerHeight 중앙 영역 높이
     */
    public static void renderZoomViewport(DrawContext context, MinecraftClient client, float zoom,
                                         int mouseX, int mouseY,
                                         int centerX, int centerY, int centerWidth, int centerHeight) {
        if (client == null || client.getFramebuffer() == null) {
            return;
        }

        if (zoom <= 1.0f) {
            return; // 1.0 이하면 확대 없음
        }

        // 중앙 뷰포트 영역에서만 확대
        if (mouseX < centerX || mouseX >= centerX + centerWidth ||
            mouseY < centerY || mouseY >= centerY + centerHeight) {
            return;
        }

        double scale = client.getWindow().getScaleFactor();
        int fbWidth = client.getFramebuffer().textureWidth;
        int fbHeight = client.getFramebuffer().textureHeight;

        float srcW = (float) (centerWidth * scale / zoom);
        float srcH = (float) (centerHeight * scale / zoom);
        float srcCenterX = (float) (mouseX * scale);
        float srcCenterY = (float) (mouseY * scale);

        float srcX0 = Math.max(0.0f, Math.min(fbWidth - srcW, srcCenterX - srcW * 0.5f));
        float srcY0 = Math.max(0.0f, Math.min(fbHeight - srcH, srcCenterY - srcH * 0.5f));
        float srcX1 = srcX0 + srcW;
        float srcY1 = srcY0 + srcH;

        float u0 = srcX0 / fbWidth;
        float u1 = srcX1 / fbWidth;
        float v0 = 1.0f - (srcY0 / fbHeight);
        float v1 = 1.0f - (srcY1 / fbHeight);

        RenderSystem.setShader(GameRenderer::getPositionTexProgram);
        RenderSystem.setShaderTexture(0, client.getFramebuffer().getColorAttachment());
        RenderSystem.enableBlend();

        Matrix4f matrix = context.getMatrices().peek().getPositionMatrix();
        BufferBuilder buffer = Tessellator.getInstance()
            .begin(VertexFormat.DrawMode.QUADS,
                   VertexFormats.POSITION_TEXTURE);
        buffer.vertex(matrix, centerX, centerY + centerHeight, 0).texture(u0, v1);
        buffer.vertex(matrix, centerX + centerWidth, centerY + centerHeight, 0).texture(u1, v1);
        buffer.vertex(matrix, centerX + centerWidth, centerY, 0).texture(u1, v0);
        buffer.vertex(matrix, centerX, centerY, 0).texture(u0, v0);
        BufferRenderer.drawWithGlobalProgram(buffer.end());
        RenderSystem.disableBlend();
    }

    /**
     * 줌 정보 렌더링
     */
    public static void renderZoomInfo(DrawContext context, TextRenderer textRenderer, float zoom,
                                     int centerX, int infoY) {
        float zoomPercent = zoom * 100f;
        StringBuilder zoomBuilder = ObjectPoolManager.acquireStringBuilder();
        zoomBuilder.append("Zoom: ");
        appendOneDecimal(zoomBuilder, zoomPercent);
        zoomBuilder.append("% (").append(Text.translatable("gui.render.zoom_scale").getString()).append(": ");
        appendOneDecimal(zoomBuilder, zoom);
        zoomBuilder.append(")");
        String zoomText = zoomBuilder.toString();
        ObjectPoolManager.releaseStringBuilder(zoomBuilder);
        context.drawTextWithShadow(textRenderer, zoomText, centerX + 10, infoY, 0xFFFFFF);
    }

    private static void appendOneDecimal(StringBuilder sb, float value) {
        int whole = (int) value;
        int frac = Math.abs((int) (value * 10) % 10);
        sb.append(whole).append('.').append(frac);
    }
}
