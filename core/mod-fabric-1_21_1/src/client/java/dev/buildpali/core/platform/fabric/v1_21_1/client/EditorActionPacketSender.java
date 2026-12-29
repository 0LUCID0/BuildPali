package dev.buildpali.core.platform.fabric.v1_21_1.client;

import dev.buildpali.core.platform.fabric.v1_21_1.network.EditorActionPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.util.math.BlockPos;

/**
 * Sends the editor's tool actions to the server as structured packets (no chat commands). In the core because the payload
 * and its limits are the core's; the GUI module calls it.
 */
public final class EditorActionPacketSender {

    private EditorActionPacketSender() {}

    public static void send(String tool, String action, String brushType, String block,
                            int radius, int amount, BlockPos center, String mask) {
        try {
            ClientPlayNetworking.send(new EditorActionPayload(
                tool == null ? "brush" : tool,
                action == null ? "apply" : action,
                brushType == null ? "sphere" : brushType,
                block == null ? "stone" : block,
                radius, amount,
                center == null ? BlockPos.ORIGIN : center,
                mask == null ? "" : mask));
        } catch (Exception e) {
            // payload not registered / not connected — ignore
        }
    }

    /** Returns true when the connected server supports the BuildPali editor action channel. */
    public static boolean canSend() {
        try {
            return ClientPlayNetworking.canSend(EditorActionPayload.ID);
        } catch (Throwable t) {
            return false;
        }
    }

    /** Convenience for stroke_begin / stroke_end (no target). */
    public static void stroke(String action) {
        send("brush", action, "sphere", "stone", 1, 1, BlockPos.ORIGIN, "");
    }
}
