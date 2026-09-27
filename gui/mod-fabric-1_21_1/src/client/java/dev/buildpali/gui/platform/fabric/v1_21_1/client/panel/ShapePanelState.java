package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import net.minecraft.text.Text;

/**
 * Shape panel interaction and configuration state.
 */
public class ShapePanelState {
    private static ShapePanelState INSTANCE;

    public static ShapePanelState get() {
        if (INSTANCE == null) {
            INSTANCE = new ShapePanelState();
        }
        return INSTANCE;
    }

    public static String[] getShapeTypeLabels() {
        return new String[]{
            Text.translatable("gui.shape.type.sphere").getString(),
            Text.translatable("gui.shape.type.cylinder").getString(),
            Text.translatable("gui.shape.type.cone").getString(),
            Text.translatable("gui.shape.type.pyramid").getString(),
            Text.translatable("gui.shape.type.torus").getString(),
            Text.translatable("gui.shape.type.hemisphere").getString(),
            Text.translatable("gui.shape.type.dome").getString()
        };
    }

    public static final String[] SHAPE_TYPE_LABELS = getShapeTypeLabels();
    public static final String[] SHAPE_TYPE_IDS    = {"sphere", "cylinder", "cone", "pyramid", "torus", "hemisphere", "dome"};

    public static String[] getMaterialLabels() {
        return new String[]{
            Text.translatable("gui.material.stone").getString(),
            Text.translatable("gui.material.oak_log").getString(),
            Text.translatable("gui.material.oak_leaves").getString(),
            Text.translatable("gui.material.glass").getString(),
            Text.translatable("gui.material.bricks").getString(),
            Text.translatable("gui.material.sand").getString(),
            Text.translatable("gui.material.dirt").getString(),
            Text.translatable("gui.material.gold").getString(),
            Text.translatable("gui.material.diamond").getString(),
            Text.translatable("gui.material.quartz").getString()
        };
    }

    public static final String[] MATERIAL_LABELS = getMaterialLabels();
    public static final String[] MATERIAL_IDS    = {"stone", "oak_log", "oak_leaves", "glass", "bricks", "sand", "dirt", "gold_block", "diamond_block", "quartz_block"};

    public int    shapeTypeIndex     = 0;
    public int    shapeMaterialIndex = 0;
    public double shapeRadius        = 10.0;
    public double shapeHeight        = 10.0;
}
