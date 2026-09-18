package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnnotationStore;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

/**
 * Draws the annotations as labels above their blocks, facing the camera and seen through
 * walls (so a note on the far side of a build still shows), within 128 blocks.
 */
public final class AnnotationRenderer {

    private static final double MAX_DISTANCE = 128;

    private AnnotationRenderer() {}

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(AnnotationRenderer::render);
    }

    private static void render(WorldRenderContext ctx) {
        if (!AnnotationStore.isVisible() || ctx.consumers() == null || ctx.matrixStack() == null) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return;
        var list = AnnotationStore.list();
        if (list.isEmpty()) return;
        String dim = mc.world.getRegistryKey().getValue().toString();
        TextRenderer tr = mc.textRenderer;
        Vec3d cam = ctx.camera().getPos();
        MatrixStack m = ctx.matrixStack();
        var rot = ctx.camera().getRotation();
        final double maxDistSq = MAX_DISTANCE * MAX_DISTANCE;
        for (var a : list) {
            if (!dim.equals(a.dimension())) continue;
            double dx = a.x() + 0.5 - cam.x, dy = a.y() + 1.35 - cam.y, dz = a.z() + 0.5 - cam.z;
            double distSq = dx * dx + dy * dy + dz * dz;
            if (distSq > maxDistSq) continue;
            double dist = Math.sqrt(distSq);
            m.push();
            m.translate(dx, dy, dz);
            m.multiply(rot);
            // name-tag size and up: a note should read from across a build, not only up close
            float s = 0.025f * (float) Math.max(1.5, dist / 8.0);
            m.scale(s, -s, s);
            String text = "✎ " + a.text();
            float x = -tr.getWidth(text) / 2f;
            tr.draw(text, x, 0, 0xFFFFE680, false, m.peek().getPositionMatrix(), ctx.consumers(),
                TextRenderer.TextLayerType.SEE_THROUGH, 0x66000000, LightmapTextureManager.MAX_LIGHT_COORDINATE);
            m.pop();
        }
    }
}
