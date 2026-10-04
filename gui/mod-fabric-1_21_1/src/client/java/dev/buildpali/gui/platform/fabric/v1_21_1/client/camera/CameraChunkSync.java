package dev.buildpali.gui.platform.fabric.v1_21_1.client.camera;

import dev.buildpali.gui.integration.GuiEditorPackets;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;

/**
 * Tells the server which chunk the editor camera is in, when it changes, so the chunks it sends (and keeps loaded)
 * follow the camera and the viewport is drawn in full wherever it flies; and when the camera is off, so they follow the
 * player again. Once per client tick.
 */
public final class CameraChunkSync {

    private static ChunkPos sent;
    private static Object sentWorld;

    private CameraChunkSync() {}

    public static void tick(MinecraftClient client) {
        if (client.world == null || client.player == null || client.getNetworkHandler() == null) {
            sent = null;
            sentWorld = null;
            return;
        }
        if (sentWorld != client.world) {   // a new world or dimension: the server knows nothing of the camera there
            sent = null;
            sentWorld = client.world;
        }
        ChunkPos now = EditorCameraManager.isActive() ? new ChunkPos(BlockPos.ofFloored(EditorCameraManager.getPos())) : null;
        if (now == null ? sent == null : now.equals(sent)) return;
        GuiEditorPackets.editorCamera(now == null ? null : now.getStartPos());
        sent = now;
    }

    /** The chunk last told to the server, or null (for the harness). */
    public static ChunkPos sent() {
        return sent;
    }
}
