package dev.buildpali.core.platform.fabric.v1_21_1.client;

import dev.buildpali.core.platform.fabric.v1_21_1.network.EditorActionPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.util.math.BlockPos;

/**
 * Client-side C2S sender for the editor GUI's interactive tools (AXIOM-style —
 * no chat commands). Lives in the core client module so it can reference the
 * payload and Fabric networking; the GUI module invokes it via reflection to
 * keep gui↔core compile isolation (same as {@link SculptPacketSender}).
 *
 * <pre>
 * Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.client.EditorActionPacketSender")
 *     .getMethod("send", String.class, String.class, String.class, String.class,
 *                int.class, int.class, BlockPos.class, String.class)
 *     .invoke(null, tool, action, brushType, block, radius, amount, center, mask);
 * </pre>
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
