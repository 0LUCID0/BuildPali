package dev.buildpali.core.platform.fabric.v1_21_1.network;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * Server-side S2C sender for {@link AiChatEventPayload}.
 * Invoked directly or via reflection from {@code buildpali-ai} so modules remain compile-isolated.
 */
public final class AiChatPackets {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-network");

    private AiChatPackets() {}

    /**
     * Returns whether the client has registered a receiver for {@link AiChatEventPayload}.
     */
    public static boolean canSend(ServerPlayerEntity player) {
        try {
            return player != null && ServerPlayNetworking.canSend(player, AiChatEventPayload.ID);
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Sends a bounded {@link AiChatEventPayload} to the given player if supported.
     */
    public static boolean send(ServerPlayerEntity player,
                               String turnId,
                               String kind,
                               String text,
                               List<String> commands,
                               int current,
                               int total,
                               boolean pendingApproval,
                               String jobId) {
        if (!canSend(player)) {
            return false;
        }
        try {
            AiChatEventPayload payload = new AiChatEventPayload(
                turnId,
                kind,
                text,
                commands == null ? List.of() : commands,
                current,
                total,
                pendingApproval,
                jobId
            );
            ServerPlayNetworking.send(player, payload);
            return true;
        } catch (Throwable t) {
            LOGGER.debug("Failed to send AiChatEventPayload ({}) to player", kind, t);
            return false;
        }
    }
}
