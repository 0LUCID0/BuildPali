package dev.buildpali.core.platform.fabric.v1_21_1.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import java.util.logging.Logger;

public class VisualizerClientInit implements ClientModInitializer {
    private static final Logger LOGGER = Logger.getLogger(VisualizerClientInit.class.getName());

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
                    LOGGER.warning("SelectionRenderer error: " + e.getMessage());
                }
            });
        } catch (Throwable t) {
            LOGGER.warning("Visualizer client init failed: " + t.getMessage());
        }
    }

    public static final class SelectionRendererState {
        public volatile net.minecraft.util.math.BlockPos pos1 = null;
        public volatile net.minecraft.util.math.BlockPos pos2 = null;

        public void updateSelection(net.minecraft.util.math.BlockPos p1, net.minecraft.util.math.BlockPos p2) {
            this.pos1 = p1; this.pos2 = p2;
        }
    }
}
