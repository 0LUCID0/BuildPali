package dev.buildpali.gui.platform.fabric.v1_21_1.client.tool;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

/**
 * Pure placement execution for the 3D voxel text tool.
 */
public final class TextToolLogic {

    private TextToolLogic() {}

    /** Places the configured voxel text on {@code anchor}, oriented toward the camera yaw. */
    public static void place(BlockPos anchor) {
        EditorState st = EditorState.get();
        float yaw = EditorCameraManager.isActive() ? EditorCameraManager.getYaw(1f) : 0f;
        String facing = Direction.fromRotation(yaw).asString();
        String shared = CurrentMaterial.get();
        String material = shared == null || shared.isBlank() ? "stone" : shared;
        GuiEditorPackets.text(st.textToolText.replace('|', '\n'), material, st.textToolScale, st.textToolDepth,
                st.textToolFloor, facing, anchor, st.textToolFont);
    }
}
