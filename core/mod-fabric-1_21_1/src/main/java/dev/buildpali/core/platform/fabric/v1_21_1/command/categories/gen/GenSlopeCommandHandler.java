package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.logic.command.syntax.OptionException;
import dev.buildpali.core.logic.command.syntax.PosOption;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.shape.CurveGenerator;
import dev.buildpali.core.platform.fabric.v1_21_1.command.JobFootprint;
import dev.buildpali.core.logic.edit.terrain.TerrainSlope;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpCommands;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.List;
import java.util.Map;

/**
 * /bp generate slope: shapes the ground into a slope between the selection's two corners, or the two points given with
 * {@code points=} (what the editor's slope tool sends).
 */
public final class GenSlopeCommandHandler {

    private GenSlopeCommandHandler() {}

    /** Steepest and flattest bank: blocks out per block of height. */
    private static final double MAX_SIDES = 8;

    private static final Map<String, CommandOptions.Kind> OPTIONS = OptionsArgument.declare(
        "points", CommandOptions.Kind.WHOLE, "sides", CommandOptions.Kind.NUMBER, "fill", CommandOptions.Kind.BOOLEAN,
        "cut", CommandOptions.Kind.BOOLEAN, "smooth", CommandOptions.Kind.BOOLEAN, "mask", CommandOptions.Kind.VALUE);

    public static void register(LiteralArgumentBuilder<ServerCommandSource> gen) {
        // /bp generate slope <width> [pattern] [points=] [sides=] [fill=] [cut=] [smooth=] [mask=]
        gen.then(CommandManager.literal("slope")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "generate", "slope"))
            .then(OptionsArgument.attach(CommandManager.argument("width", IntegerArgumentType.integer(1, 128))
                    .then(OptionsArgument.attach(CommandManager.argument("pattern", PatternArgumentType.pattern()), OPTIONS,
                        (ctx, o) -> run(ctx, PatternArgumentType.getPattern(ctx, "pattern"), o))),
                OPTIONS, (ctx, o) -> run(ctx, null, o))));
    }

    private static int run(CommandContext<ServerCommandSource> ctx, String pattern, CommandOptions given) {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("error.player_only"), false);
            return 0;
        }
        BlockPos3i[] ends = ends(source, player, given);
        if (ends == null) return 0;
        if (ends[0].getX() == ends[1].getX() && ends[0].getZ() == ends[1].getZ()) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.slope.same_column"));
            return 0;
        }
        double sides = Double.parseDouble(given.value("sides", "1"));
        if (!(sides >= 0 && sides <= MAX_SIDES)) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value", "word", "sides=" + given.value("sides", ""),
                "allowed", "0.." + (int) MAX_SIDES));
            return 0;
        }
        TerrainSlope.Options options = new TerrainSlope.Options();
        options.sides = sides;
        options.fill = !"false".equals(given.value("fill", "true"));
        options.cut = !"false".equals(given.value("cut", "true"));
        options.smooth = given.flag("smooth");
        if (!options.fill && !options.cut) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.slope.nothing_to_do"));
            return 0;
        }
        return build(source, player, ends, IntegerArgumentType.getInteger(ctx, "width"), pattern, options,
            given.value("mask", null));
    }

    /** The points the slope joins; null after telling the player what is missing. */
    private static BlockPos3i[] ends(ServerCommandSource source, ServerPlayerEntity player, CommandOptions given) {
        if (given.has("points")) {
            String raw = given.value("points", "");
            List<BlockPos3i> points = CurveCommandHandler.parsePoints(raw);
            if (points != null && points.size() == 2) return points.toArray(new BlockPos3i[0]);
            source.sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value", "word", "points=" + raw, "allowed", "x,y,z;x,y,z"));
            return null;
        }
        try {
            String id = player.getUuidAsString();
            return new BlockPos3i[] {PosOption.parsePos("pos1", id), PosOption.parsePos("pos2", id)};
        } catch (OptionException e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.engine.no_selection"));
            return null;
        }
    }

    private static int build(ServerCommandSource source, ServerPlayerEntity player, BlockPos3i[] ends, int width,
                             String surface, TerrainSlope.Options options, String maskText) {
        final Pattern pattern;
        try {
            pattern = surface == null ? null : PatternParser.parse(surface, ShapeBlockResolver::resolveBlock);
        } catch (IllegalArgumentException e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.tool.bad_pattern", "pattern", surface));
            return 0;
        }
        ServerWorld world = player.getServerWorld();
        int side = width / 2 + 3;
        JobFootprint area = PlannedEdit.around(world, List.of(ends), side + (int) Math.ceil(TerrainSlope.REACH * options.sides));
        return PlannedEdit.run(source, player, new PlannedEdit.Request("slope", area, ends[0], maskText, pattern, work -> {
            if (pattern != null) options.surface = pos -> work.session().patternBlock(pos, pattern);
            if (TerrainSlope.fits(ends[0], ends[1], width)) {
                work.world().prefetchAlong(CurveGenerator.curve(List.of(ends), 0).samples, side);
            }
            return TerrainSlope.plan(ends[0], ends[1], width, options, work.ground(),
                world.getBottomY(), world.getTopY() - 1, work.limit());
        }, count -> BuildPaliCoreFabricMod.msg(count == 0 ? "msg.slope.unchanged" : "msg.slope.done", "count", count),
            "msg.slope.too_large"));
    }
}
