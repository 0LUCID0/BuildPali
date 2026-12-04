package dev.buildpali.core.platform.fabric.v1_21_1.client;
import net.minecraft.util.math.BlockPos;


import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Holds the client's copy of the selection corners for {@link SelectionRenderer}, plus a render hook used only as an entrypoint.
 *
 * <p>{@code fabric.mod.json} does not list it as an entrypoint; {@link BuildPaliCoreFabricModClient} only writes {@link #STATE}.
 */
public class VisualizerClientInit implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-visualizer");

    // Shared state for renderer (kept for compatibility)
    public static final SelectionRendererState STATE = new SelectionRendererState();

    @Override
    public void onInitializeClient() {
        try {
            // Register render callback (calls no-op SelectionRenderer)
            WorldRenderEvents.LAST.register(context -> {
                try {
                    SelectionRenderer.render(context, STATE);
                } catch (Exception e) {
                    LOGGER.warn("SelectionRenderer error", e);
                }
            });
        } catch (Throwable t) {
            LOGGER.warn("Visualizer client init failed", t);
        }
    }

    public static final class SelectionRendererState {
        public volatile BlockPos pos1 = null;
        public volatile BlockPos pos2 = null;

        public void updateSelection(BlockPos p1, BlockPos p2) {
            this.pos1 = p1; this.pos2 = p2;
        }
    }
}
