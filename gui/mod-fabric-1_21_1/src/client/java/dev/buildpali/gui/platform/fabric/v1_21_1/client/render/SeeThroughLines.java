package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;

import java.util.List;

/**
 * Lines drawn over the world, not hidden by blocks in front of them: the parts of a selection box behind terrain.
 * Same set-up as vanilla {@code RenderLayer.LINES} but without the depth test and without writing depth.
 * {@code RenderLayer.of} is package-private, so this subclass applies the phases itself (they are protected).
 */
final class SeeThroughLines extends RenderLayer {

    private static List<RenderPhase> phases() {
        return List.of(LINES_PROGRAM, FULL_LINE_WIDTH, VIEW_OFFSET_Z_LAYERING, TRANSLUCENT_TRANSPARENCY,
                ITEM_ENTITY_TARGET, COLOR_MASK, DISABLE_CULLING, ALWAYS_DEPTH_TEST);
    }

    private static RenderLayer layer;

    /** Created on first use (the render thread), not in a static initializer. */
    static RenderLayer get() {
        if (layer == null) layer = new SeeThroughLines();
        return layer;
    }

    private SeeThroughLines() {
        super("buildpali_lines_see_through", VertexFormats.LINES, VertexFormat.DrawMode.LINES, 1536, false, false,
                () -> phases().forEach(RenderPhase::startDrawing), () -> phases().forEach(RenderPhase::endDrawing));
    }
}
