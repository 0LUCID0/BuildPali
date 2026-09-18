package dev.buildpali.gui.integration;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.client.MinecraftClient;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

/**
 * Handles generation and dispatching of 3D geometric shape commands.
 */
public final class ShapeCommandHelper {

    private ShapeCommandHelper() {}

    /**
     * Places a shape at the crosshair block (or the player, with nothing aimed at) — the shape
     * tool's packet, so it lands in history like a click with the tool. These buttons used to
     * build /bp shape lines, and got the syntax wrong for hollow shapes and cuboids.
     */
    public static void sendShapeCommand(String shapeType, String material, double radius, double height) {
        BlockPos aimed = CommandContextHelper.getCrosshairTarget();
        BlockPos at = aimed != null ? aimed : selectionCenterOrNull();
        if (at == null) {
            EditorState.get().showToast(Text.translatable("gui.toast.shape.no_target").getString(), true);
            return;
        }
        place(shapeType, material, radius, height, at);
        EditorState.get().pushJob(GuiText.tr("gui.job.shape.generate", shapeType, (int) radius).getString());
        EditorState.get().showToast(Text.translatable("gui.toast.shape.generated", shapeType, "").getString(), false);
    }

    /**
     * Places shape at exact world block coordinate.
     */
    public static void placeShapeAtPos(String shapeType, String material,
                                        double radius, double height,
                                        int x, int y, int z) {
        place(shapeType, material, radius, height, new BlockPos(x, y, z));
        EditorState.get().pushJob(GuiText.tr("gui.job.shape.placed", shapeType, x, y, z).getString());
        EditorState.get().showToast(GuiText.tr("gui.toast.shape.placed", shapeType, x, y, z).getString(), false);
    }

    /** {@code shapeType} as the tool names it ("sphere", "hsphere" hollow, ...); height 0 = the panel's height. */
    private static void place(String shapeType, String material, double radius, double height, BlockPos at) {
        String type = shapeType == null || shapeType.isBlank() ? "sphere" : shapeType.toLowerCase(java.util.Locale.ROOT);
        if (type.equals("cyl")) type = "cylinder";
        String block = material == null || material.isBlank() ? "stone" : material.trim();
        int h = height > 0 ? (int) Math.round(height) : (int) Math.round(EditorState.get().shapePreviewHeight);
        GuiEditorPackets.applyShape(type, block, Math.max(1, (int) Math.round(radius)), Math.max(1, h), at);
    }

    private static BlockPos selectionCenterOrNull() {
        EditorState st = EditorState.get();
        if (st.hasSelection && st.selectionPos1 != null && st.selectionPos2 != null) {
            int cx = (st.selectionPos1.getX() + st.selectionPos2.getX()) / 2;
            int cy = (st.selectionPos1.getY() + st.selectionPos2.getY()) / 2;
            int cz = (st.selectionPos1.getZ() + st.selectionPos2.getZ()) / 2;
            return new BlockPos(cx, cy, cz);
        }
        return null;
    }

    /**
     * Builds shape command string for preview and debug.
     */
    public static String buildShapeCommandString(String shapeType, String material, double radius, double height) {
        if (height == 0) {
            return String.format(java.util.Locale.ROOT, "%sshape %s %s %.1f",
                    CommandContextHelper.COMMAND_PREFIX, shapeType.toLowerCase(), material, radius);
        } else {
            return String.format(java.util.Locale.ROOT, "%sshape %s %s %.1f %.1f",
                    CommandContextHelper.COMMAND_PREFIX, shapeType.toLowerCase(), material, radius, height);
        }
    }

    /**
     * Hollow shape command dispatch.
     */
    public static void sendHollowShapeCommand(String shapeType, String material, double radius, int thickness) {
        String type = shapeType == null || shapeType.isBlank() ? "sphere" : shapeType.toLowerCase(java.util.Locale.ROOT);
        BlockPos aimed = CommandContextHelper.getCrosshairTarget();
        BlockPos at = aimed != null ? aimed : selectionCenterOrNull();
        if (at == null) {
            EditorState.get().showToast(Text.translatable("gui.toast.shape.no_target").getString(), true);
            return;
        }
        place(type.startsWith("h") ? type : "h" + type, material, radius, 0, at);
        EditorState.get().showToast(GuiText.tr("gui.toast.shape.hollow", shapeType, thickness).getString(), false);
    }
}
