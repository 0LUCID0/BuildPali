package dev.buildpali.core.platform.fabric.v1_21_1.client;

import dev.buildpali.core.platform.fabric.v1_21_1.network.NbtEditPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/**
 * Client-side C2S sender for the NBT editor (read or merge a target's NBT). The GUI module calls
 * it by reflection, like {@link BlueprintInstallPacketSender}, to keep gui and core compiled apart.
 */
public final class NbtEditPacketSender {

    private NbtEditPacketSender() {}

    /** @return whether it was sent (false when the text is too long for one packet, or there's no connection) */
    public static boolean send(String target, String snbt) {
        if (target == null || target.isEmpty() || (snbt != null && snbt.length() > NbtEditPayload.MAX_SNBT)) return false;
        try {
            ClientPlayNetworking.send(new NbtEditPayload(target, snbt == null ? "" : snbt));
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
