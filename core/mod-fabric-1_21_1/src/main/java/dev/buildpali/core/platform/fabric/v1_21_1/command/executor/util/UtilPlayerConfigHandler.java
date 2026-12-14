package dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages player-specific building configuration (fast mode, block limits, movement speed).
 */
public final class UtilPlayerConfigHandler {
    /** What each player chose with /bp system configuration fast; the others get the config's fastEdits. */
    private static final Map<String, Boolean> FAST_MODE = new ConcurrentHashMap<>();
    private static final Map<String, Integer> PLAYER_LIMITS = new ConcurrentHashMap<>();

    private UtilPlayerConfigHandler() {}

    /** Whether the player's edits write straight into chunk sections (FabricWorldAccess's fast writes). */
    public static boolean isFastMode(String playerId) {
        Boolean chosen = playerId == null ? null : FAST_MODE.get(playerId);
        if (chosen != null) return chosen;
        var config = BuildPaliCoreFabricMod.getConfig();
        return config == null || config.isFastEdits();
    }

    public static void setFastMode(String playerId, boolean on) {
        if (playerId != null) FAST_MODE.put(playerId, on);
    }

    public static int getPlayerLimit(String playerId) {
        return PLAYER_LIMITS.getOrDefault(playerId, -1);
    }

    public static void setPlayerLimit(String playerId, int limit) {
        if (playerId == null) return;
        if (limit < 0) PLAYER_LIMITS.remove(playerId);
        else PLAYER_LIMITS.put(playerId, limit);
    }

    public static int executeSpeedInfo(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            float flySpeed = player.getAbilities().getFlySpeed();
            float walkSpeed = player.getAbilities().getWalkSpeed();
            float flyMult = flySpeed / 0.05f;
            float walkMult = walkSpeed / 0.1f;
            boolean isFlying = player.getAbilities().flying;

            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.speed.current",
                "walk", String.format("%.1f", walkMult),
                "fly", String.format("%.1f", flyMult),
                "mode", isFlying ? "flying" : "walking"), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
    }

    public static int executeSpeedSet(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            double multiplier = DoubleArgumentType.getDouble(ctx, "multiplier");
            boolean isFlying = player.getAbilities().flying;

            float flySpeed = (float) (0.05 * multiplier);
            player.getAbilities().setFlySpeed(flySpeed);
            player.getAbilities().setWalkSpeed(0.1f);
            player.sendAbilitiesUpdate();
            if (isFlying) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.speed.set.fly",
                    "speed", String.format("%.1f", multiplier)), false);
            } else {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.speed.set.walk",
                    "speed", String.format("%.1f", multiplier)), false);
            }
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
    }

    public static int executeSpeedReset(CommandContext<ServerCommandSource> ctx) {
        ServerCommandSource source = ctx.getSource();
        try {
            ServerPlayerEntity player = source.getPlayerOrThrow();
            player.getAbilities().setFlySpeed(0.05f);
            player.getAbilities().setWalkSpeed(0.1f);
            player.sendAbilitiesUpdate();
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.speed.reset"), false);
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
    }
}