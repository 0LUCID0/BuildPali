package dev.buildpali.core.platform.fabric.v1_21_1.command.executor.util;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages player-specific building configuration (fast mode, block limits, movement speed).
 */
public final class UtilPlayerConfigHandler {
    /** What each player chose with /bp util fast; the others get the config's fastEdits. */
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

    public static int getPlayerLimit(String playerId) {
        return PLAYER_LIMITS.getOrDefault(playerId, -1);
    }

    public static int executeFastToggle(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        String id = player.getUuidAsString();
        boolean nowOn = !isFastMode(id);
        return applyFastMode(player, id, nowOn);
    }

    public static int executeFastSet(CommandContext<ServerCommandSource> ctx, boolean on) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        return applyFastMode(player, player.getUuidAsString(), on);
    }

    private static int applyFastMode(ServerPlayerEntity player, String id, boolean on) {
        FAST_MODE.put(id, on);
        player.sendMessage(BuildPaliCoreFabricMod.msg(on ? "msg.util.fast.on" : "msg.util.fast.off"), false);
        return 1;
    }

    public static int executeLimitInfo(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        int limit = getPlayerLimit(player.getUuidAsString());
        if (limit < 0) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.util.limit.info.unlimited"), false);
        } else {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.util.limit.info.set", "limit", String.valueOf(limit)), false);
        }
        return 1;
    }

    public static int executeLimit(CommandContext<ServerCommandSource> ctx, int limit) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        String id = player.getUuidAsString();
        if (limit < 0) {
            PLAYER_LIMITS.remove(id);
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.util.limit.cleared"), false);
        } else {
            PLAYER_LIMITS.put(id, limit);
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.util.limit.applied", "limit", String.valueOf(limit)), false);
        }
        return 1;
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

            if (isFlying) {
                float flySpeed = (float) (0.05 * multiplier);
                player.getAbilities().setFlySpeed(flySpeed);
                player.sendAbilitiesUpdate();
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.speed.set.fly",
                    "speed", String.format("%.1f", multiplier)), false);
            } else {
                float walkSpeed = (float) (0.1 * multiplier);
                player.getAbilities().setWalkSpeed(walkSpeed);
                player.sendAbilitiesUpdate();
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

    public static int executeSuperPickaxe(CommandContext<ServerCommandSource> ctx, String mode, int radius) {
        ServerCommandSource source = ctx.getSource();
        try {
            source.getPlayerOrThrow();
            if (mode.equals("off")) {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sp.disabled"), false);
            } else {
                source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.sp.enabled",
                    "mode", mode, "radius", String.valueOf(radius)), false);
            }
            return 1;
        } catch (Exception e) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
    }
}