package dev.buildpali.core.platform.fabric.v1_21_1.client;

import dev.buildpali.core.platform.fabric.v1_21_1.network.BlueprintInstallPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/**
 * Client-side C2S sender for Axiom's Clipboard Installation: a blueprint share code the editor
 * found on the OS clipboard. The GUI module calls it by reflection, like
 * {@link EditorActionPacketSender}, to keep gui and core compiled apart.
 */
public final class BlueprintInstallPacketSender {

    private BlueprintInstallPacketSender() {}

    /** @return whether the code was sent (false when it's too long for one packet, or there's no connection) */
    public static boolean send(String code) {
        if (code == null || code.isEmpty() || code.length() > BlueprintInstallPayload.MAX_CODE) return false;
        try {
            ClientPlayNetworking.send(new BlueprintInstallPayload(code));
            return true;
        } catch (Exception e) {
            return false;   // payload not registered / not connected
        }
    }
}
