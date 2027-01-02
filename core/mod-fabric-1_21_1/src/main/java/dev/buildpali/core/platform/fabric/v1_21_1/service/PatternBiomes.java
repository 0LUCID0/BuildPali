package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.PlayerEditState;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Map;
import java.util.UUID;

/**
 * FAWE's $biome pattern, the platform half: the biomes a player's edit noted
 * ({@link PlayerEditState}) are painted when that edit's job ends, as one step in their history.
 * A job's start drops anything left from outside a job, so only its own edit paints.
 */
public final class PatternBiomes {

    private PatternBiomes() {}

    /** The player's job is about to run. */
    public static void jobStarted(String playerId) {
        PlayerEditState.takeBiomes(playerId);
    }

    /** The player's job has ended, however it ended. */
    public static void jobEnded(String playerId) {
        Map<BlockPos3i, String> biomes = PlayerEditState.takeBiomes(playerId);
        if (biomes.isEmpty()) return;
        MinecraftServer server = BuildPaliCoreFabricMod.getServer();
        if (server == null) return;
        server.execute(() -> {
            ServerPlayerEntity player;
            try {
                player = server.getPlayerManager().getPlayer(UUID.fromString(playerId));
            } catch (IllegalArgumentException e) {
                return;
            }
            if (player == null) return;
            var change = BiomeEdits.paintAt(player.getServerWorld(), player, playerId, biomes);
            if (change == null) return;
            var history = CommandServices.getHistoryService();
            if (history != null) history.record(playerId, change);
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.biome.pattern", "cells", String.valueOf(change.size())), false);
        });
    }
}
