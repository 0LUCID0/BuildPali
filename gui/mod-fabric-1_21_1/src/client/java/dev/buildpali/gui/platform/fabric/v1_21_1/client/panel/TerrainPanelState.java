package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import net.minecraft.text.Text;

/**
 * Terrain sculpted brush configuration and interaction state.
 */
public class TerrainPanelState {
    private static TerrainPanelState INSTANCE;

    public static TerrainPanelState get() {
        if (INSTANCE == null) {
            INSTANCE = new TerrainPanelState();
        }
        return INSTANCE;
    }

    public static String[] getBrushLabels() {
        return new String[]{
            Text.translatable("gui.brush.mode.smooth").getString(),
            Text.translatable("gui.brush.mode.erode").getString(),
            Text.translatable("gui.brush.mode.raise").getString(),
            Text.translatable("gui.brush.mode.lower").getString()
        };
    }

    public static final String[] BRUSH_LABELS = getBrushLabels();
    public static final String[] BRUSH_IDS    = {"smooth", "erode", "raise", "lower"};

    public int    terrainBrushIndex = 0;
    public double terrainSize       = 10.0;
    public double terrainStrength   = 1.0;
}
