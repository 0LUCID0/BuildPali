package dev.buildpali.core.platform.fabric.v1_21_1.network;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Sends our messages, and only to a client that said it takes them: the one place that decides whether a player has the
 * mod, by what their game announced and not by what they did.
 */
public final class ModClients {

    private ModClients() {}

    /** Whether {@code player}'s game announced that it takes {@code id}. */
    public static boolean takes(ServerPlayerEntity player, CustomPayload.Id<?> id) {
        return player != null && player.networkHandler != null && ServerPlayNetworking.canSend(player, id);
    }

    /** @return whether it was sent: false for a game without the mod */
    public static boolean send(ServerPlayerEntity player, CustomPayload payload) {
        if (!takes(player, payload.getId())) return false;
        ServerPlayNetworking.send(player, payload);
        return true;
    }
}
