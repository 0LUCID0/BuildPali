package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Overlay3D;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * In-game Augmented Reality (AR) visual overlay for highlighting VLM critique regions
 * and physical structural stability flaws directly inside the 3D viewport.
 */
public final class VlmCritiqueOverlayRenderer {

    public static class CritiqueMarker {
        public final double x1, y1, z1;
        public final double x2, y2, z2;
        public final String label;
        public final float r, g, b;
        public final long expiresAtMs;

        public CritiqueMarker(double x1, double y1, double z1, double x2, double y2, double z2,
                              String label, float r, float g, float b, long durationMs) {
            this.x1 = Math.min(x1, x2);
            this.y1 = Math.min(y1, y2);
            this.z1 = Math.min(z1, z2);
            this.x2 = Math.max(x1, x2);
            this.y2 = Math.max(y1, y2);
            this.z2 = Math.max(z1, z2);
            this.label = label != null ? label : "";
            this.r = r;
            this.g = g;
            this.b = b;
            this.expiresAtMs = System.currentTimeMillis() + Math.max(1000L, durationMs);
        }
    }

    private static final List<CritiqueMarker> MARKERS = new CopyOnWriteArrayList<>();
    private static final int MAX_RENDER_MARKERS = 200;

    private VlmCritiqueOverlayRenderer() {}

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(VlmCritiqueOverlayRenderer::render);
    }

    public static void addBlockFlaw(int x, int y, int z, String label, int severity) {
        float r = Overlay3D.CRITIQUE_LOW_R, g = Overlay3D.CRITIQUE_LOW_G, b = Overlay3D.CRITIQUE_LOW_B;
        if (severity >= 7) {
            r = Overlay3D.CRITIQUE_HIGH_R; g = Overlay3D.CRITIQUE_HIGH_G; b = Overlay3D.CRITIQUE_HIGH_B;
        } else if (severity >= 4) {
            r = Overlay3D.CRITIQUE_MED_R; g = Overlay3D.CRITIQUE_MED_G; b = Overlay3D.CRITIQUE_MED_B;
        }
        addMarker(x, y, z, x + 1.0, y + 1.0, z + 1.0, label, r, g, b, 15000L);
    }

    public static void addMarker(double x1, double y1, double z1, double x2, double y2, double z2,
                                 String label, float r, float g, float b, long durationMs) {
        MARKERS.add(new CritiqueMarker(x1, y1, z1, x2, y2, z2, label, r, g, b, durationMs));
        if (MARKERS.size() > MAX_RENDER_MARKERS) {
            MARKERS.remove(0);
        }
    }

    public static void clear() {
        MARKERS.clear();
    }

    public static int getMarkerCount() {
        return MARKERS.size();
    }

    private static void render(WorldRenderContext context) {
        if (MARKERS.isEmpty()) return;

        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return;

        Vec3d cam = context.camera().getPos();
        MatrixStack matrices = context.matrixStack();
        VertexConsumerProvider consumers = context.consumers();
        if (matrices == null || consumers == null) return;

        long now = System.currentTimeMillis();
        // Evict expired
        MARKERS.removeIf(m -> now > m.expiresAtMs);
        if (MARKERS.isEmpty()) return;

        matrices.push();
        matrices.translate(-cam.x, -cam.y, -cam.z);
        VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);

        float pulseAlpha = 0.5f + 0.35f * (float) Math.sin(now / 220.0);

        for (CritiqueMarker m : MARKERS) {
            WorldRenderer.drawBox(
                    matrices, lines,
                    m.x1, m.y1, m.z1,
                    m.x2, m.y2, m.z2,
                    m.r, m.g, m.b, pulseAlpha
            );
        }

        matrices.pop();
    }
}
