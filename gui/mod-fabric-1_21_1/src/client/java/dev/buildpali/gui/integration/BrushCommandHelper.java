package dev.buildpali.gui.integration;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.text.Text;

/**
 * Handles brush and terrain sculpt commands.
 */
public final class BrushCommandHelper {

    private BrushCommandHelper() {}

    /**
     * Send a terrain brush command.
     */
    public static void sendTerrainBrushCommand(String type, int radius, double intensity) {
        switch (type.toLowerCase()) {
            case "smooth":
                CommandContextHelper.sendCommand(String.format("brush smooth %d", radius));
                break;
            case "erode":
                CommandContextHelper.sendCommand(String.format("brush erosion %d", radius));
                break;
            case "raise":
                CommandContextHelper.sendCommand(String.format("brush raise %d", radius));
                break;
            case "lower":
                CommandContextHelper.sendCommand(String.format("brush lower %d", radius));
                break;
            default:
                CommandContextHelper.sendCommand(String.format("brush smooth %d", radius));
                break;
        }
    }

    /**
     * Send a terrain apply command.
     */
    public static void sendTerrainApplyCommand() {
        CommandContextHelper.sendCommand("brush apply");
    }

    /**
     * Send a terrain generate command.
     */
    public static void sendTerrainGenerateCommand(String type, int radius) {
        switch (type.toLowerCase()) {
            case "flat":
            case "flatten":
                CommandContextHelper.sendCommand(String.format("brush lower %d", radius));
                break;
            default:
                CommandContextHelper.sendCommand(String.format("brush smooth %d", radius));
                break;
        }
    }

    /**
     * Send standard brush command.
     */
    public static void sendBrushCommand(String type, int radius, String block) {
        String safeBlock = CommandContextHelper.sanitizeCommandToken(block);
        switch (type) {
            case "sphere":
                CommandContextHelper.sendCommand(String.format("brush sphere %s %d", safeBlock, radius));
                break;
            case "cyl":
            case "cylinder":
                CommandContextHelper.sendCommand(String.format("brush cyl %s %d %d", safeBlock, radius, radius));
                break;
            case "smooth":
                CommandContextHelper.sendCommand(String.format("brush smooth %d", radius));
                break;
            case "erode":
                CommandContextHelper.sendCommand(String.format("brush erosion %d", radius));
                break;
            case "gravity":
                CommandContextHelper.sendCommand(String.format("brush gravity %d", radius));
                break;
            case "raise":
                CommandContextHelper.sendCommand(String.format("brush raise %d", radius));
                break;
            case "flatten":
                CommandContextHelper.sendCommand(String.format("brush lower %d", radius));
                break;
            case "heightmap":
                CommandContextHelper.sendCommand(String.format("brush smooth %d", radius));
                break;
            case "snow":
                CommandContextHelper.sendCommand(String.format("brush snow %d", radius));
                break;
            default:
                CommandContextHelper.sendCommand(String.format("brush sphere %s %d", safeBlock, radius));
                break;
        }
    }

    public static void sendGravityBrushCommand(int radius) {
        CommandContextHelper.sendCommand(String.format("brush gravity %d", radius));
    }

    public static void sendGravityBrushCommand(String material, int radius) {
        CommandContextHelper.sendCommand(String.format("brush gravity %s %d", CommandContextHelper.sanitizeCommandToken(material), radius));
        EditorState.get().showToast(Text.translatable("gui.toast.brush.gravity", material, radius).getString(), false);
    }

    public static void sendFlattenBrushCommand(int radius, double height) {
        CommandContextHelper.sendCommand(String.format("brush flatten %d", radius));
    }

    public static void sendBrushApplyCommand() {
        CommandContextHelper.sendCommand("brush apply");
    }

    public static void sendBrushClearCommand() {
        CommandContextHelper.sendCommand("brush none");
    }

    public static void sendOverlayBrushCommand(String material, int radius) {
        CommandContextHelper.sendCommand(String.format("brush overlay %s %d", CommandContextHelper.sanitizeCommandToken(material), radius));
        EditorState.get().showToast(Text.translatable("gui.toast.brush.overlay", material, radius).getString(), false);
    }
}
