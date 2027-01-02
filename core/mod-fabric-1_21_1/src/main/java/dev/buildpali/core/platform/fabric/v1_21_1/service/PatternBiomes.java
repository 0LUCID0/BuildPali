package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.PlayerEditState;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandServices;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * FAWE's $biome pattern, the platform half: the biomes a player's edit noted
 * ({@link PlayerEditState}) are painted when that edit's job ends, as one step in their history.
 * A job's start drops anything left from outside a job, so only its own edit paints.
 */
public final class PatternBiomes {

    private PatternBiomes() {}

    /** Who the patterns of a player's running job write for, and where. */
    private record By(ServerPlayerEntity player, ServerWorld world) {}

    private static final Map<String, By> RUNNING = new ConcurrentHashMap<>();

    /** The player's job is about to run. */
    public static void jobStarted(String playerId) {
        PlayerEditState.takeBiomes(playerId);
        RUNNING.remove(playerId);
    }

    /** {@code player}'s job binds its patterns: what they note is painted for them, also when they have left by its end. */
    static void writesFor(ServerPlayerEntity player) {
        RUNNING.put(player.getUuidAsString(), new By(player, player.getServerWorld()));
    }

    /** The player's job has ended, however it ended. */
    public static void jobEnded(String playerId) {
        Map<BlockPos3i, String> biomes = PlayerEditState.takeBiomes(playerId);
        By by = RUNNING.remove(playerId);
        if (biomes.isEmpty()) return;
        MinecraftServer server = BuildPaliCoreFabricMod.getServer();
        if (server == null || by == null) return;
        server.execute(() -> {
            var change = BiomeEdits.paintAt(by.world, by.player, playerId, biomes);
            if (change == null) return;
            var history = CommandServices.getHistoryService();
            if (history != null) history.record(playerId, change);
            by.player.sendMessage(BuildPaliCoreFabricMod.msg("msg.biome.pattern", "cells", String.valueOf(change.size())), false);
        });
    }
}
