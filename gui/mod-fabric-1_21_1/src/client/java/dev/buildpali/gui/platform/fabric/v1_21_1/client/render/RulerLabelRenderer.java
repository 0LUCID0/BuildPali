package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * The ruler's measurement, on its line in the viewport: at the line's middle, facing the camera and seen through
 * walls. From the first click it measures to the block under the cursor; after the second, between the two. (It was
 * only in the side panel, which the click did not rebuild, and a toast: the ruler looked like it only drew a line.)
 */
public final class RulerLabelRenderer {

    private RulerLabelRenderer() {}

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(RulerLabelRenderer::render);
    }

    /** The other end: the second click, or while there is none, the block under the cursor. */
    public static BlockPos otherEnd(EditorState f) {
        if (f.rulerB != null) return f.rulerB;
        var h = ViewportRaycastManager.getCurrentHit();
        return h == null || h.getType() == HitResult.Type.MISS ? null : h.getBlockPos();
    }

    private static void render(WorldRenderContext ctx) {
        EditorState f = EditorState.get();
        if (!"ruler".equals(f.activeTool) || f.rulerA == null || ctx.consumers() == null || ctx.matrixStack() == null) return;
        BlockPos b = otherEnd(f);
        if (b == null) return;
        String text = EditorState.rulerReadout(f.rulerA, b);
        MinecraftClient mc = MinecraftClient.getInstance();
        TextRenderer tr = mc.textRenderer;
        Vec3d cam = ctx.camera().getPos();
        double mx = (f.rulerA.getX() + b.getX()) / 2.0 + 0.5, my = (f.rulerA.getY() + b.getY()) / 2.0 + 1.1,
            mz = (f.rulerA.getZ() + b.getZ()) / 2.0 + 0.5;
        double dx = mx - cam.x, dy = my - cam.y, dz = mz - cam.z;
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        MatrixStack m = ctx.matrixStack();
        m.push();
        m.translate(dx, dy, dz);
        m.multiply(ctx.camera().getRotation());
        float s = 0.025f * (float) Math.max(1.0, dist / 8.0);   // readable from across a build
        m.scale(s, -s, s);
        tr.draw(text, -tr.getWidth(text) / 2f, 0, 0xFF80FFFF, false, m.peek().getPositionMatrix(), ctx.consumers(),
            TextRenderer.TextLayerType.SEE_THROUGH, 0x99000000, LightmapTextureManager.MAX_LIGHT_COORDINATE);
        m.pop();
    }
}
