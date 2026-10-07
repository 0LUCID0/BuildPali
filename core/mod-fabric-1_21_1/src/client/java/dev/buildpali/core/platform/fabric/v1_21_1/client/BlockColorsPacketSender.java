package dev.buildpali.core.platform.fabric.v1_21_1.client;

import dev.buildpali.core.platform.fabric.v1_21_1.network.BlockColorsPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/**
 * Client-side C2S sender for the block colours of the player's pack. The GUI module measures them and
 * calls this by reflection, like {@link BlueprintInstallPacketSender}, to keep gui and core compiled apart.
 */
public final class BlockColorsPacketSender {

    private BlockColorsPacketSender() {}

    /**
     * Sends a table's text form, split at line ends into pieces that fit a packet.
     * @return whether it was sent (false with no connection, or a server without BuildPali)
     */
    public static boolean send(String table) {
        if (table == null) return false;
        try {
            if (!ClientPlayNetworking.canSend(BlockColorsPayload.ID)) return false;
            int from = 0, n = table.length();
            boolean first = true;
            do {
                int to = Math.min(n, from + BlockColorsPayload.MAX_CHUNK);
                if (to < n) {
                    int nl = table.lastIndexOf('\n', to - 1);
                    if (nl >= from) to = nl + 1;
                }
                ClientPlayNetworking.send(new BlockColorsPayload(first, to >= n, table.substring(from, to)));
                first = false;
                from = to;
            } while (from < n);
            return true;
        } catch (Exception e) {
            return false;   // payload not registered / not connected
        }
    }
}
