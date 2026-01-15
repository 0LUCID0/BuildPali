package dev.buildpali.core.platform.fabric.v1_21_1.client;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.util.math.BlockPos;

/**
 * Placeholder selection renderer: original detailed renderer relies on specific
 * mapping methods that differ across environments; to keep client compilation
 * and runClient working during refactor we provide a safe no-op implementation.
 */
public final class SelectionRenderer {
    private SelectionRenderer() {}

    public static void render(WorldRenderContext context, VisualizerClientInit.SelectionRendererState state) {
        // Intentionally empty placeholder. Real rendering was removed to avoid
        // compilation issues with different mapping versions (RenderSystem, Tessellator, etc.).
        if (state == null) return;
        BlockPos p1 = state.pos1;
        BlockPos p2 = state.pos2;
        if (p1 == null || p2 == null) return;
        // no-op
    }
}
