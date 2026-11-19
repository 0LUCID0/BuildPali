package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.Objects;

/**
 * The editor's UI drawn into a buffer and put on the screen from it, redrawn only when it can have changed: input over
 * the UI (a hover, a press, a key), a live value changing (the selection's size, the ruler's length - redrawn the frame
 * it changes), or otherwise thirty times a second (animations, a blinking caret, the status line). Every rectangle and
 * icon the UI draws is its own draw call in this game version; drawn every frame (300+ a second) they took half the
 * render thread - the frame rate halved, and the server, pacing the chunks it sends by how fast the client takes them,
 * sent a fifth fewer while the editor was open.
 */
public final class UiFrameCache {

    private static final long PERIOD_NS = 33_000_000L;

    private static Framebuffer fbo;
    private static long lastDrawNs;
    private static boolean dirty = true;
    private static double lastMx = Double.NaN, lastMy = Double.NaN;
    private static boolean lastInViewport;
    private static final List<Live> LIVE = new ArrayList<>();

    private record Live(WeakReference<Object> owner, Supplier<String> value, String[] shown) {}

    private UiFrameCache() {}

    /** Drawn straight to the screen every frame, as before (the harness compares the two). */
    public static boolean bypass;

    /** Something the UI shows changed or will (input, a rebuild): redrawn next frame. */
    public static void markDirty() {
        dirty = true;
    }

    /**
     * A value that must show the moment it changes (the selection's size): checked each frame, the UI redrawn when it
     * differs from what was drawn. {@code owner} keeps it registered (a label; gone with it).
     */
    public static void watch(Object owner, Supplier<String> value) {
        LIVE.add(new Live(new WeakReference<>(owner), value, new String[]{value.get()}));
    }

    private static boolean liveChanged() {
        boolean changed = false;
        for (int i = LIVE.size() - 1; i >= 0; i--) {
            Live l = LIVE.get(i);
            if (l.owner().get() == null) {
                LIVE.remove(i);
                continue;
            }
            String now;
            try {
                now = l.value().get();
            } catch (RuntimeException e) {
                now = null;
            }
            if (!Objects.equals(now, l.shown()[0])) {
                l.shown()[0] = now;
                changed = true;
            }
        }
        return changed;
    }

    /** Whether the UI is drawn anew this frame. */
    static boolean shouldRedraw(double mx, double my, boolean inViewport) {
        long now = System.nanoTime();
        // the cursor moved over the UI, or out of it (its hover to clear): not over the viewport alone
        boolean moved = mx != lastMx || my != lastMy;
        if (moved && (!inViewport || !lastInViewport)) dirty = true;
        lastMx = mx;
        lastMy = my;
        lastInViewport = inViewport;
        if (liveChanged()) dirty = true;
        if (now - lastDrawNs >= PERIOD_NS) dirty = true;
        MinecraftClient mc = MinecraftClient.getInstance();
        int w = mc.getWindow().getFramebufferWidth(), h = mc.getWindow().getFramebufferHeight();
        if (fbo == null || fbo.textureWidth != w || fbo.textureHeight != h) dirty = true;
        return dirty;
    }

    /** Draws the UI ({@code draw}) into the buffer. */
    static void redraw(DrawContext context, Runnable draw) {
        MinecraftClient mc = MinecraftClient.getInstance();
        int w = mc.getWindow().getFramebufferWidth(), h = mc.getWindow().getFramebufferHeight();
        if (fbo == null) fbo = new SimpleFramebuffer(w, h, true, MinecraftClient.IS_SYSTEM_MAC);
        else if (fbo.textureWidth != w || fbo.textureHeight != h) fbo.resize(w, h, MinecraftClient.IS_SYSTEM_MAC);
        fbo.setClearColor(0f, 0f, 0f, 0f);
        fbo.clear(MinecraftClient.IS_SYSTEM_MAC);
        fbo.beginWrite(true);
        try {
            draw.run();
            context.draw();   // the batched text and quads into the buffer too
        } finally {
            mc.getFramebuffer().beginWrite(true);
        }
        dirty = false;
        lastDrawNs = System.nanoTime();
    }

    /** The buffer over the screen (its colours are already weighted by their alpha: blended as such). */
    static void blit(DrawContext context, int width, int height) {
        if (fbo == null) return;
        RenderSystem.setShader(GameRenderer::getPositionTexProgram);
        RenderSystem.setShaderTexture(0, fbo.getColorAttachment());
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(com.mojang.blaze3d.platform.GlStateManager.SrcFactor.ONE,
            com.mojang.blaze3d.platform.GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA,
            com.mojang.blaze3d.platform.GlStateManager.SrcFactor.ONE,
            com.mojang.blaze3d.platform.GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.disableDepthTest();
        Matrix4f mat = context.getMatrices().peek().getPositionMatrix();
        // Exact logical extent of the FBO (fboPx / scale) so fractional GUI scales blit 1:1 texel-to-pixel without 1px ceil stretch
        MinecraftClient mc = MinecraftClient.getInstance();
        double scale = mc != null && mc.getWindow() != null ? mc.getWindow().getScaleFactor() : 1.0;
        float blitW = scale > 0.0 ? (float) (fbo.textureWidth / scale) : (float) width;
        float blitH = scale > 0.0 ? (float) (fbo.textureHeight / scale) : (float) height;
        var bb = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE);
        bb.vertex(mat, 0, 0, 0).texture(0f, 1f);
        bb.vertex(mat, 0, blitH, 0).texture(0f, 0f);
        bb.vertex(mat, blitW, blitH, 0).texture(1f, 0f);
        bb.vertex(mat, blitW, 0, 0).texture(1f, 1f);
        BufferRenderer.drawWithGlobalProgram(bb.end());
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
    }

    public static void dispose() {
        if (fbo != null) {
            try {
                fbo.delete();
            } catch (Exception ignored) {}
            fbo = null;
        }
        dirty = true;
    }
}
