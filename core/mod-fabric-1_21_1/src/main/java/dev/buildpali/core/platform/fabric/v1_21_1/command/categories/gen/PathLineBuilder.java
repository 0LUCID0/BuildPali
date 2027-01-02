package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.edit.terrain.PathRibbon;
import dev.buildpali.core.logic.edit.terrain.PathSurface;
import dev.buildpali.core.logic.edit.terrain.TerrainSlope;
import dev.buildpali.core.logic.shape.CurveGenerator;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lays /bp generate path line: round along the curve, or flat with a width of its own, on the ground and smoothed when
 * asked.
 */
final class PathLineBuilder {

    /** Widest path, as for the slope. */
    static final int MAX_WIDTH = 128;
    /** The width of a path that is asked to follow the ground or to be smooth, and not how wide. */
    private static final int WIDTH = 3;
    private static final String TOO_LARGE = "msg.path.too_large";

    /** What {@code generate path line} takes: {@code width=5} or {@code width=7..3}, {@code ground=}, {@code smooth=}. */
    static final Map<String, CommandOptions.Kind> OPTIONS = OptionsArgument.declare(
        "points", CommandOptions.Kind.WHOLE, "width", CommandOptions.Kind.WHOLE, "ground", CommandOptions.Kind.BOOLEAN,
        "smooth", CommandOptions.Kind.BOOLEAN, "mask", CommandOptions.Kind.VALUE);

    private PathLineBuilder() {}

    /** Resolves blocks as every command does, and knows where along the path a place lies. */
    private static final class Along implements PatternParser.PathResolver {
        private final Map<BlockPos3i, Double> places = new ConcurrentHashMap<>();

        @Override
        public Block resolve(String blockName) {
            return ShapeBlockResolver.resolveBlock(blockName);
        }

        @Override
        public double along(BlockPos3i pos) {
            return places.getOrDefault(pos, Double.NaN);
        }
    }

    /** {@code thickness}: blocks round the curve, or for a flat path how deep it is. */
    static int build(ServerCommandSource source, ServerPlayerEntity player, List<BlockPos3i> points, String patternText,
                     double tension, int thickness, CommandOptions given) {
        int[] width = null;
        if (given.has("width")) {
            width = parseWidth(given.value("width", ""));
            if (width == null) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value", "word", "width=" + given.value("width", ""),
                    "allowed", "1.." + MAX_WIDTH + ", 7..3"));
                return 0;
            }
        } else if (given.flag("ground") || given.flag("smooth")) {
            width = new int[] {WIDTH, WIDTH};
        }
        int most = PlannedEdit.limit(player);
        if (CurveGenerator.surelyOver(points, width != null, most)) {
            player.sendMessage(BuildPaliCoreFabricMod.msg(TOO_LARGE, "max", most), false);
            return 0;
        }
        Along along = new Along();
        final Pattern pattern;
        try {
            pattern = PatternParser.parse(patternText, along);
        } catch (IllegalArgumentException e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message",
                BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_pattern", "detail", e)));
            return 0;
        }
        ServerWorld world = player.getServerWorld();
        int bottom = world.getBottomY(), top = world.getTopY() - 1;
        CurveGenerator.Curve curve = CurveGenerator.curve(points, tension);
        PlannedEdit.Plan plan;
        if (width == null) {
            plan = work -> round(CurveGenerator.placesAlong(curve, thickness, work.limit()), along, bottom, top);
        } else {
            int from = width[0], to = width[1];
            PathSurface.Options options = new PathSurface.Options();
            options.depth = Math.max(1, thickness);
            options.ground = given.flag("ground");
            options.smooth = given.flag("smooth");
            options.places = along.places::put;
            plan = work -> {
                options.surface = pos -> work.session().patternBlock(pos, pattern);
                List<PathRibbon.Column> columns = PathRibbon.columns(curve, from, to, work.limit());
                options.ahead = () -> work.world().prefetchAlong(curve.samples, Math.max(from, to) / 2 + 2);
                return PathSurface.plan(columns, curve, options, work.ground(), bottom, top, work.limit());
            };
        }
        int side = width == null ? thickness : Math.max(width[0], width[1]) / 2;
        return PlannedEdit.run(source, player, new PlannedEdit.Request("path",
            PlannedEdit.around(world, points, CurveGenerator.overshoot(points) + side + 3), points.get(0),
            given.value("mask", null), pattern, plan,
            count -> count == 0 ? BuildPaliCoreFabricMod.msg("msg.path.unchanged")
                : BuildPaliCoreFabricMod.msg("msg.curve.completed", "count", count, "waypoints", points.size()),
            TOO_LARGE));
    }

    private static List<TerrainSlope.Write> round(Map<BlockPos3i, Double> cells, Along along, int bottom, int top) {
        if (cells == null) return null;
        List<TerrainSlope.Write> out = new ArrayList<>(cells.size());
        cells.forEach((pos, place) -> {
            if (pos.getY() < bottom || pos.getY() > top) return;
            along.places.put(pos, place);
            out.add(new TerrainSlope.Write(pos, null, true));
        });
        return out;
    }

    /** {@code 5} or {@code 7..3} (at the start, at the end) as two widths; null when it does not read. */
    static int[] parseWidth(String raw) {
        int dots = raw.indexOf("..");
        try {
            int from = Integer.parseInt(dots < 0 ? raw : raw.substring(0, dots));
            int to = dots < 0 ? from : Integer.parseInt(raw.substring(dots + 2));
            return from >= 1 && to >= 1 && from <= MAX_WIDTH && to <= MAX_WIDTH ? new int[] {from, to} : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
