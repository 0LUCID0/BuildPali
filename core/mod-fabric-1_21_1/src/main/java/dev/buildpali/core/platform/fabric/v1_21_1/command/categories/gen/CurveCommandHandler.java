package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.CurveGenerator;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import net.minecraft.block.Block;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.List;

/**
 * Handles Catmull-Rom spline curve generation commands.
 */
public final class CurveCommandHandler {
    private CurveCommandHandler() {}

    public static int executeCurveWaypoint(CommandContext<ServerCommandSource> ctx, int[] coords) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        String playerId = player.getUuidAsString();
        BlockPos3i pos;
        if (coords != null) {
            pos = new BlockPos3i(coords[0], coords[1], coords[2]);
        } else {
            BlockPos bp = player.getBlockPos();
            pos = new BlockPos3i(bp.getX(), bp.getY(), bp.getZ());
        }
        int count = CurveGenerator.addWaypoint(playerId, pos);
        String hint = count >= 2 ? BuildPaliCoreFabricMod.getLocalizedString("msg.curve.waypoint_hint") : "";
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.curve.waypoint_added",
            "count", count, "x", pos.getX(), "y", pos.getY(), "z", pos.getZ(), "hint", hint), false);
        return 1;
    }

    public static int executeCurveRun(CommandContext<ServerCommandSource> ctx, double tension, int thickness) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        String playerId = player.getUuidAsString();
        List<BlockPos3i> waypoints = CurveGenerator.getWaypoints(playerId);

        if (waypoints.size() < 2) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.curve.min_waypoints", "count", waypoints.size()), false);
            return 0;
        }

        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        List<BlockPos3i> curvePts = CurveGenerator.catmullRom(waypoints, tension, thickness);

        ServerWorld world = player.getServerWorld();
        Block block = resolveBlock(pattern);
        if (block == null) return 0;
        net.minecraft.block.BlockState state = block.getDefaultState();
        BlockPos.Mutable bp = new BlockPos.Mutable();
        int placed = 0;
        for (BlockPos3i pos : curvePts) {
            bp.set(pos.getX(), pos.getY(), pos.getZ());
            if (!world.isInBuildLimit(bp)) continue;
            world.setBlockState(bp, state);
            placed++;
        }

        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.curve.completed",
            "count", placed, "waypoints", waypoints.size(), "tension", tension, "thickness", thickness), false);
        return 1;
    }

    public static int executeCurveClear(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        CurveGenerator.clearWaypoints(player.getUuidAsString());
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.gen.waypoints_cleared"), false);
        return 1;
    }

    public static int executeCurveList(CommandContext<ServerCommandSource> ctx) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        List<BlockPos3i> pts = CurveGenerator.getWaypoints(player.getUuidAsString());
        if (pts.isEmpty()) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.curve.empty"), false);
            return 1;
        }
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.curve.list_header", "count", pts.size()), false);
        for (int i = 0; i < pts.size(); i++) {
            BlockPos3i p = pts.get(i);
            player.sendMessage(Text.literal(
                "  §e" + (i+1) + ". §b(" + p.getX() + ", " + p.getY() + ", " + p.getZ() + ")"), false);
        }
        return 1;
    }

    private static Block resolveBlock(String pattern) {
        try {
            String id = pattern.contains(":") ? pattern : "minecraft:" + pattern;
            Identifier identifier = Identifier.of(id);
            return Registries.BLOCK.getOrEmpty(identifier).orElse(null);
        } catch (Exception e) {
            return null;
        }
    }
}