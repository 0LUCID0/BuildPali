package dev.buildpali.gui.integration;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.text.Text;

/**
 * Handles generation and dispatching of 3D geometric shape commands.
 */
public final class ShapeCommandHelper {

    private ShapeCommandHelper() {}

    /**
     * AXIOM style shape generation command.
     * Positions at crosshair block if available, otherwise player position.
     */
    public static void sendShapeCommand(String shapeType, String material, double radius, double height) {
        String type = shapeType.toLowerCase();
        String coords = CommandContextHelper.crosshairCoords();

        String cmd;
        switch (type) {
            case "sphere":
                cmd = String.format("shape sphere %s %.1f", material, radius);
                break;
            case "cylinder": case "cyl":
                cmd = String.format("shape cylinder %s %.1f %d", material, radius, Math.max(1, (int) height));
                break;
            case "cone":
                cmd = String.format("shape cone %s %.1f %d", material, radius, Math.max(1, (int) height));
                break;
            case "pyramid":
                cmd = String.format("shape pyramid %s %d", material, Math.max(1, (int) radius));
                break;
            case "torus": {
                double minor = height > 0 ? height : Math.max(1.0, radius / 3.0);
                cmd = String.format("shape torus %s %.1f %.1f", material, radius, minor);
                break;
            }
            case "dome":
                cmd = String.format("shape dome %s %.1f", material, radius);
                break;
            case "ellipsoid": {
                double ry = height > 0 ? height : radius;
                cmd = String.format("shape ellipsoid %s %.1f %.1f %.1f", material, radius, ry, radius);
                break;
            }
            default:
                cmd = String.format("shape %s %s %.1f", type, material, radius);
                break;
        }

        if (!coords.isEmpty()) cmd += " " + coords;

        CommandContextHelper.sendCommand(cmd);
        EditorState.get().pushJob(Text.translatable("gui.job.shape.generate", shapeType, (int) radius).getString());
        String crosshairSuffix = coords.isEmpty() ? "" : Text.translatable("gui.toast.shape.crosshair_suffix").getString();
        EditorState.get().showToast(Text.translatable("gui.toast.shape.generated", shapeType, crosshairSuffix).getString(), false);
    }

    /**
     * Places shape at exact world block coordinate.
     */
    public static void placeShapeAtPos(String shapeType, String material,
                                       double radius, double height,
                                       int x, int y, int z) {
        String type = shapeType.toLowerCase();
        String cmd;
        switch (type) {
            case "sphere":
                cmd = String.format("shape sphere %s %.1f %d %d %d", material, radius, x, y, z);
                break;
            case "cylinder": case "cyl":
                cmd = String.format("shape cylinder %s %.1f %d %d %d %d", material, radius, Math.max(1, (int) height), x, y, z);
                break;
            case "cone":
                cmd = String.format("shape cone %s %.1f %d %d %d %d", material, radius, Math.max(1, (int) height), x, y, z);
                break;
            case "pyramid":
                cmd = String.format("shape pyramid %s %d %d %d %d", material, Math.max(1, (int) radius), x, y, z);
                break;
            case "torus": {
                double minor = height > 0 ? height : Math.max(1.0, radius / 3.0);
                cmd = String.format("shape torus %s %.1f %.1f %d %d %d", material, radius, minor, x, y, z);
                break;
            }
            case "dome":
                cmd = String.format("shape dome %s %.1f %d %d %d", material, radius, x, y, z);
                break;
            case "ellipsoid": {
                double ry = height > 0 ? height : radius;
                cmd = String.format("shape ellipsoid %s %.1f %.1f %.1f %d %d %d", material, radius, ry, radius, x, y, z);
                break;
            }
            default:
                cmd = String.format("shape %s %s %.1f %d %d %d", type, material, radius, x, y, z);
                break;
        }
        CommandContextHelper.sendCommand(cmd);
        EditorState.get().pushJob(Text.translatable("gui.job.shape.placed", shapeType, x, y, z).getString());
        EditorState.get().showToast(Text.translatable("gui.toast.shape.placed", shapeType, x, y, z).getString(), false);
    }

    /**
     * Builds shape command string for preview and debug.
     */
    public static String buildShapeCommandString(String shapeType, String material, double radius, double height) {
        if (height == 0) {
            return String.format("%sshape %s %s %.1f",
                    CommandContextHelper.COMMAND_PREFIX, shapeType.toLowerCase(), material, radius);
        } else {
            return String.format("%sshape %s %s %.1f %.1f",
                    CommandContextHelper.COMMAND_PREFIX, shapeType.toLowerCase(), material, radius, height);
        }
    }

    /**
     * Hollow shape command dispatch.
     */
    public static void sendHollowShapeCommand(String shapeType, String material, double radius, int thickness) {
        String coords = CommandContextHelper.crosshairCoords();
        String cmd = String.format("shape %s %s %.1f -h %d", shapeType, material, radius, Math.max(1, thickness));
        if (!coords.isEmpty()) cmd += " " + coords;
        CommandContextHelper.sendCommand(cmd);
        EditorState.get().showToast(Text.translatable("gui.toast.shape.hollow", shapeType, thickness).getString(), false);
    }
}
