package dev.buildpali.core.platform.fabric.v1_21_1.network;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Server-side network helper for Visualizer protocol using CustomPayload API.
 */
public final class VisualizerNetworkHandler {
    private static final Logger LOGGER = Logger.getLogger(VisualizerNetworkHandler.class.getName());

    // Track which players completed handshake (handshake must be registered elsewhere by platform receiver)
    private static final Set<java.util.UUID> modUsers = ConcurrentHashMap.newKeySet();

    private VisualizerNetworkHandler() {}

    public static void markPlayerAsMod(java.util.UUID playerUuid) {
        modUsers.add(playerUuid);
    }

    public static void sendSelectionToPlayer(String playerUuidStr, BlockPos p1, BlockPos p2, SelectionPackets.RegionType type) {
        try {
            var server = BuildPaliCoreFabricMod.getServer();
            if (server == null) return;
            java.util.UUID uuid = java.util.UUID.fromString(playerUuidStr);
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(uuid);
            if (player == null) return;

            if (!modUsers.contains(uuid)) return;

            SelectionCustomPayloads.SelectionPacketPayload payload = new SelectionCustomPayloads.SelectionPacketPayload(p1, p2, type);
            ServerPlayNetworking.send(player, payload);
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Failed to send selection packet", e);
        }
    }

    public static void sendGhostBlockMap(ServerPlayerEntity player, Map<BlockPos, Integer> map) {
        try {
            if (player == null) return;
            SelectionCustomPayloads.GhostPacketPayload payload = new SelectionCustomPayloads.GhostPacketPayload(map);
            ServerPlayNetworking.send(player, payload);
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Failed to send ghost packet", e);
        }
    }
}
