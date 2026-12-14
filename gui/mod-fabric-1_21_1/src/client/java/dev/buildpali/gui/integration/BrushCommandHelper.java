package dev.buildpali.gui.integration;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerLimits;
import net.minecraft.text.Text;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

/**
 * Handles brush and terrain sculpt commands.
 */
public final class BrushCommandHelper {

    private BrushCommandHelper() {}

    /**
     * Send a terrain brush command.
     */
    public static void sendTerrainBrushCommand(String type, int radius, double intensity) {
        int limit = ServerLimits.brushRadius();
        switch (type.toLowerCase()) {
            case "smooth":
                CommandContextHelper.sendCommand(String.format("tool brush smooth %d", clamp(radius, limit)));
                break;
            case "erode":
                CommandContextHelper.sendCommand(String.format("tool brush erode %d", clamp(radius, limit)));
                break;
            case "raise":
                CommandContextHelper.sendCommand(String.format("tool brush raise %d", clamp(radius, limit)));
                break;
            case "lower":
                CommandContextHelper.sendCommand(String.format("tool brush lower %d", clamp(radius, limit)));
                break;
            default:
                CommandContextHelper.sendCommand(String.format("tool brush smooth %d", clamp(radius, limit)));
                break;
        }
    }

    /**
     * Send a terrain apply command.
     */
    public static void sendTerrainApplyCommand() {
        CommandContextHelper.sendCommand("tool brush apply");
    }

    /**
     * Send a terrain generate command.
     */
    public static void sendTerrainGenerateCommand(String type, int radius) {
        switch (type.toLowerCase()) {
            case "flat":
            case "flatten":
                CommandContextHelper.sendCommand(String.format("tool brush lower %d", clamp(radius, ServerLimits.brushRadius())));
                break;
            default:
                CommandContextHelper.sendCommand(String.format("tool brush smooth %d", clamp(radius, ServerLimits.brushRadius())));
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
                CommandContextHelper.sendCommand(String.format("tool brush sphere %s %d", safeBlock, radius));
                break;
            case "cyl":
            case "cylinder":
                CommandContextHelper.sendCommand(String.format("tool brush cylinder %s %d %d", safeBlock, radius, radius));
                break;
            case "smooth":
                CommandContextHelper.sendCommand(String.format("tool brush smooth %d", radius));
                break;
            case "erode":
                CommandContextHelper.sendCommand(String.format("tool brush erode %d", radius));
                break;
            case "gravity":
                CommandContextHelper.sendCommand(String.format("tool brush gravity %d", radius));
                break;
            case "raise":
                CommandContextHelper.sendCommand(String.format("tool brush raise %d", radius));
                break;
            case "flatten":
                CommandContextHelper.sendCommand(String.format("tool brush lower %d", radius));
                break;
            case "heightmap":
                CommandContextHelper.sendCommand(String.format("tool brush smooth %d", radius));
                break;
            case "snow":
                CommandContextHelper.sendCommand(String.format("tool brush snow %d", radius));
                break;
            default:
                CommandContextHelper.sendCommand(String.format("tool brush sphere %s %d", safeBlock, radius));
                break;
        }
    }

    public static void sendGravityBrushCommand(int radius) {
        CommandContextHelper.sendCommand(String.format("tool brush gravity %d", radius));
    }

    public static void sendGravityBrushCommand(String material, int radius) {
        // the gravity brush drops what is there; it takes no block
        CommandContextHelper.sendCommand(String.format("tool brush gravity %d", clamp(radius, ServerLimits.brushRadius())));
        EditorState.get().showToast(GuiText.tr("gui.toast.brush.gravity", material, radius).getString(), false);
    }

    public static void sendFlattenBrushCommand(int radius, double height) {
        CommandContextHelper.sendCommand(String.format("tool brush flatten %d", radius));
    }

    public static void sendBrushApplyCommand() {
        CommandContextHelper.sendCommand("tool apply");
    }

    public static void sendBrushClearCommand() {
        CommandContextHelper.sendCommand("tool unbind");
    }

    /** The brush commands' radius limits: past them the line doesn't parse and nothing happens. */
    private static int clamp(int radius, int max) {
        return Math.max(1, Math.min(max, radius));
    }
}
