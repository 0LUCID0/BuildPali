package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import dev.buildpali.core.logic.command.syntax.CommandOptions;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.CurveGenerator;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.List;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.shape.SurfaceGenerator;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver;
import java.util.Set;

/**
 * Runs /bp generate path: the per-player points, and the Catmull-Rom line and the surface laid through them.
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

    /**
     * Axiom's modelling surfaces through {@code points} (see SurfaceGenerator): smart, flat,
     * bezier or catmull, {@code thickness} blocks thick, in {@code pattern}, through the session.
     *
     * @return blocks queued, or -1 when the pattern doesn't parse
     */
    public static int buildSurface(ServerPlayerEntity player, List<BlockPos3i> points, String type, String pattern, int thickness) {
        final Pattern pat;
        try {
            pat = PatternParser.parse(pattern,
                ShapeBlockResolver::resolveBlock);
        } catch (Exception e) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_pattern", "detail", e)), false);
            return -1;
        }
        Set<BlockPos3i> cells = SurfaceGenerator.generate(type, points, thickness);
        var world = player.getServerWorld();
        List<BlockPos3i> inside = cells.stream()
            .filter(q -> q.getY() >= world.getBottomY() && q.getY() < world.getTopY()).toList();
        if (!SessionEditRunner.allows(player, inside.size())) return 0;
        SessionEditRunner.apply(player,
            session -> inside.forEach(q -> session.setBlockWithPattern(q, pat)));
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.surface.built", "type", type, "count", inside.size(),
            "points", points.size(), "thickness", thickness), false);
        return inside.size();
    }

    /** /bp generate path surface <type> <pattern> [thickness]: through the /bp generate path waypoints. */
    /**
     * The points a line or surface goes through: the {@code points=} list when given (x,y,z;x,y,z;..., at most 32),
     * else the player's stored ones; null after telling the player the list does not read.
     */
    private static List<BlockPos3i> points(ServerCommandSource source, String playerId, CommandOptions options) {
        if (!options.has("points")) return CurveGenerator.getWaypoints(playerId);
        String raw = options.value("points", "");
        List<BlockPos3i> out = parsePoints(raw);
        if (out == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value", "word", "points=" + raw, "allowed", "x,y,z;x,y,z;... (2-32)"));
            return null;
        }
        return out;
    }

    /** {@code x,y,z;x,y,z;...} as points, at most 32; null when it does not read. */
    static List<BlockPos3i> parsePoints(String raw) {
        List<BlockPos3i> out = new java.util.ArrayList<>();
        for (String q : raw.split(";")) {
            String[] c = q.trim().split(",");
            if (c.length != 3) return null;
            try {
                out.add(BlockPos3i.of(Integer.parseInt(c[0].trim()), Integer.parseInt(c[1].trim()), Integer.parseInt(c[2].trim())));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return out.size() > 32 ? null : out;
    }

    public static int executeSurface(CommandContext<ServerCommandSource> ctx, String type, int thickness, CommandOptions options) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        List<BlockPos3i> points = points(ctx.getSource(), player.getUuidAsString(), options);
        if (points == null) return 0;
        if (points.size() < 3) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.surface.need3", "count", points.size()), false);
            return 0;
        }
        return buildSurface(player, points, type, PatternArgumentType.getPattern(ctx, "pattern"), thickness) >= 0 ? 1 : 0;
    }

    public static int executeCurveRun(CommandContext<ServerCommandSource> ctx, double tension, int thickness, CommandOptions options) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        String playerId = player.getUuidAsString();
        List<BlockPos3i> waypoints = points(ctx.getSource(), playerId, options);
        if (waypoints == null) return 0;

        if (waypoints.size() < 2) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.curve.min_waypoints", "count", waypoints.size()), false);
            return 0;
        }

        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return buildPath(player, waypoints, pattern, tension, thickness) >= 0 ? 1 : 0;
    }

    /**
     * Lays a Catmull-Rom path through {@code waypoints} in {@code pattern}, {@code thickness}
     * blocks around the curve. Through an edit session: it undoes, and physics follows the
     * player's setting (this wrote straight to the world before — no undo, sand fell).
     *
     * @return blocks queued, or -1 when the pattern doesn't parse
     */
    public static int buildPath(ServerPlayerEntity player, List<BlockPos3i> waypoints, String pattern,
                                double tension, int thickness) {
        final Pattern pat;
        try {
            pat = PatternParser.parse(pattern,
                ShapeBlockResolver::resolveBlock);
        } catch (IllegalArgumentException e) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_pattern", "detail", e)), false);
            return -1;
        }
        ServerWorld world = player.getServerWorld();
        int bottom = world.getBottomY(), top = world.getTopY();
        List<BlockPos3i> inside = CurveGenerator.catmullRom(waypoints, tension, thickness).stream()
            .filter(q -> q.getY() >= bottom && q.getY() < top).toList();
        if (!SessionEditRunner.allows(player, inside.size())) return 0;
        SessionEditRunner.apply(player,
            session -> inside.forEach(q -> session.setBlockWithPattern(q, pat)));
        player.sendMessage(BuildPaliCoreFabricMod.msg("msg.curve.completed",
            "count", inside.size(), "waypoints", waypoints.size(), "tension", tension, "thickness", thickness), false);
        return inside.size();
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
}