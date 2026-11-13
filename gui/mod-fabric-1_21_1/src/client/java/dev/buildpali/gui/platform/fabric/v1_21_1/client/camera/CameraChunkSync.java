package dev.buildpali.gui.platform.fabric.v1_21_1.client.camera;

import dev.buildpali.gui.integration.GuiEditorPackets;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;

/**
 * Tells the server which chunk the editor camera is in, when it changes, so the chunks it sends (and keeps loaded)
 * follow the camera and the viewport is drawn in full wherever it flies; and when the camera is off, so they follow the
 * player again. Once per client tick.
 */
public final class CameraChunkSync {

    private static ChunkPos sent;
    private static Object sentWorld;
    /** The state not told to the server yet (a new world: told whatever it is, off included). */
    private static boolean unsent = true;
    /** Where the player was last tick, to see a teleport. */
    private static Vec3d lastPlayer;

    private CameraChunkSync() {}

    public static void tick(MinecraftClient client) {
        if (client.world == null || client.player == null || client.getNetworkHandler() == null) {
            sent = null;
            sentWorld = null;
            unsent = true;
            lastPlayer = null;
            return;
        }
        if (sentWorld != client.world) {   // a new world or dimension: told the camera's state there, whatever it is
            sent = null;
            sentWorld = client.world;
            unsent = true;
            lastPlayer = null;
        }
        // the player teleported (a jump no flight makes) with the camera away: the camera goes with them, the view kept
        // (it stayed behind, and the chunks round the player - which the client cannot hold while its centre is the
        // camera - never came)
        var p = client.player.getPos();
        // (not when the player came to the camera: "teleport the player to the camera")
        if (lastPlayer != null && EditorCameraManager.isActive() && p.squaredDistanceTo(lastPlayer) > 48 * 48
                && p.squaredDistanceTo(EditorCameraManager.getPos()) > 64 * 64) {
            EditorCameraManager.setView(EditorCameraManager.getPos().add(p.subtract(lastPlayer)),
                EditorCameraManager.getYaw(1f), EditorCameraManager.getPitch(1f));
        }
        lastPlayer = p;
        ChunkPos now = EditorCameraManager.isActive() ? new ChunkPos(BlockPos.ofFloored(EditorCameraManager.getPos())) : null;
        if (!unsent && (now == null ? sent == null : now.equals(sent))) return;
        GuiEditorPackets.editorCamera(now == null ? null : now.getStartPos());
        sent = now;
        unsent = false;
    }

    /** The chunk last told to the server, or null (for the harness). */
    public static ChunkPos sent() {
        return sent;
    }
}
