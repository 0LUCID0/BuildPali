package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import net.minecraft.text.Text;

/**
 * Brush tool configuration (type, radius, intensity, block) state.
 */
public class BrushPanelState {
    private static BrushPanelState INSTANCE;

    public static BrushPanelState get() {
        if (INSTANCE == null) {
            INSTANCE = new BrushPanelState();
        }
        return INSTANCE;
    }

    public static String[] getBrushTypeLabels() {
        return new String[]{
            Text.translatable("gui.brush.type.sphere").getString(),
            Text.translatable("gui.brush.type.cyl").getString(),
            Text.translatable("gui.brush.type.flatten").getString(),
            Text.translatable("gui.brush.type.smooth").getString(),
            Text.translatable("gui.brush.type.erode").getString(),
            Text.translatable("gui.brush.type.gravity").getString(),
            Text.translatable("gui.brush.type.heightmap").getString(),
            Text.translatable("gui.brush.type.snow").getString()
        };
    }
    public static final String[] BRUSH_TYPE_LABELS = getBrushTypeLabels();
    public static final String[] BRUSH_TYPE_IDS    = {"sphere","cyl","flatten","smooth","erode","gravity","heightmap","snow"};

    public int     brushTypeIndex    = 0;
    public int     brushRadius       = 5;
    public double  brushIntensity    = 1.0;
    public String  brushBlock        = "stone";
    public boolean brushBlockFocused = false;
    public int     brushBlockCursor  = 5;
    public boolean brushActive       = false;
    public double  brushFlattenH     = 64.0;
}
