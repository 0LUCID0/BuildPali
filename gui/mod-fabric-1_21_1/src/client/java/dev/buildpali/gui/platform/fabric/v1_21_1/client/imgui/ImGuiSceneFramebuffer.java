package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui;

import org.lwjgl.opengl.GL30;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gui.DrawContext;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.util.function.Consumer;

/**
 * Offscreen framebuffer bridge that renders native Minecraft {@link DrawContext} scenes
 * (such as {@code WorldSliceCanvas} and {@code TimeDialCanvas}) into an OpenGL texture
 * consumed by {@code ImGui.image(...)}. Must be invoked outside an active ImGui frame.
 */
public final class ImGuiSceneFramebuffer {
    public static final int MAX_PIXEL_SCALE = 16;

    private SimpleFramebuffer fbo;
    private int lastLogicalW;
    private int lastLogicalH;

    public long render(DrawContext context, int logicalW, int logicalH, double scaleFactor, Consumer<DrawContext> drawer) {
        if (context == null || drawer == null || logicalW <= 0 || logicalH <= 0) {
            return 0L;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getFramebuffer() == null) {
            return 0L;
        }
        ensureTexture(logicalW, logicalH, scaleFactor);

        context.draw();
        RenderSystem.backupProjectionMatrix();
        var mvStack = RenderSystem.getModelViewStack();
        mvStack.pushMatrix();
        try {
            Matrix4f ortho = new Matrix4f().setOrtho(0.0f, logicalW, logicalH, 0.0f, 1000.0f, 21000.0f);
            RenderSystem.setProjectionMatrix(ortho, VertexSorter.BY_Z);
            mvStack.identity();
            mvStack.translate(0.0f, 0.0f, -11000.0f);
            RenderSystem.applyModelViewMatrix();

            RenderSystem.disableScissor();
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableDepthTest();

            fbo.setClearColor(0.0f, 0.0f, 0.0f, 0.0f);
            fbo.clear(MinecraftClient.IS_SYSTEM_MAC);
            fbo.beginWrite(true);

            context.getMatrices().push();
            context.getMatrices().loadIdentity();
            drawer.accept(context);
            context.draw();
            context.getMatrices().pop();
        } finally {
            mvStack.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
            mc.getFramebuffer().beginWrite(true);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        }
        return Integer.toUnsignedLong(fbo.getColorAttachment());
    }

    /** Copy the completed editor frame before drawing the outer workspace into the main framebuffer. */
    public long captureEditor(MinecraftClient client) {
        var source = client.getFramebuffer();
        int w = source.viewportWidth;
        if (w <= 0 || source.viewportHeight <= 0) return 0L;
        int h = source.viewportHeight;
        ensureTexture(w, h, 1);
        try {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, source.fbo);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, fbo.fbo);
            GL30.glBlitFramebuffer(0, 0, source.viewportWidth, source.viewportHeight, 0, 0, w, h,
                GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);
        } finally {
            source.beginWrite(true);
        }
        return textureId();
    }

    long ensureTexture(int logicalW, int logicalH, double scaleFactor) {
        float scale = (float) Math.max(1.0, Math.min(MAX_PIXEL_SCALE, scaleFactor));
        int physW = Math.max(1, Math.round(logicalW * scale));
        int physH = Math.max(1, Math.round(logicalH * scale));

        if (fbo == null) {
            fbo = new SimpleFramebuffer(physW, physH, true, MinecraftClient.IS_SYSTEM_MAC);
        } else if (fbo.textureWidth != physW || fbo.textureHeight != physH) {
            fbo.resize(physW, physH, MinecraftClient.IS_SYSTEM_MAC);
        }
        lastLogicalW = logicalW;
        lastLogicalH = logicalH;

        return textureId();
    }

    public long textureId() {
        return fbo != null ? Integer.toUnsignedLong(fbo.getColorAttachment()) : 0L;
    }

    public int logicalWidth() {
        return lastLogicalW;
    }

    public int logicalHeight() {
        return lastLogicalH;
    }

    public void dispose() {
        if (fbo != null) {
            try {
                fbo.delete();
            } catch (Exception ignored) {
            }
            fbo = null;
        }
        lastLogicalW = 0;
        lastLogicalH = 0;
    }
}
