package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.logic.command.syntax.OptionException;
import dev.buildpali.core.logic.command.syntax.PosOption;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.edit.terrain.TerrainSlope;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpCommands;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditLimits;
import dev.buildpali.core.platform.fabric.v1_21_1.service.UtilEditEngine;
import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

/**
 * /bp generate slope: shapes the ground into a slope between the selection's two corners, or the two points given with
 * {@code points=} (what the editor's slope tool sends).
 */
public final class GenSlopeCommandHandler {

    private GenSlopeCommandHandler() {}

    /** Steepest and flattest bank: blocks out per block of height. */
    private static final double MAX_SIDES = 8;
    /** Changes in one slope, when the player's own limit allows more: they are worked out in one go. */
    private static final int MAX_CHANGES = 2_000_000;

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
        Pattern pattern;
        try {
            pattern = surface == null ? null : PatternParser.parse(surface, ShapeBlockResolver::resolveBlock);
        } catch (IllegalArgumentException e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.tool.bad_pattern", "pattern", surface));
            return 0;
        }
        ServerWorld world = player.getServerWorld();
        String playerId = player.getUuidAsString();
        long seed = SessionEditRunner.seedFor(playerId);
        try {
            UtilEditEngine.resolvePlayerMask(player, new FabricWorldAccess(world), ends[0], maskText, seed);
        } catch (RuntimeException e) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message",
                BuildPaliCoreFabricMod.getLocalizedString("msg.engine.bad_mask", "detail", e)));
            return 0;
        }
        int limit = Math.min(MAX_CHANGES, EditLimits.forPlayer(player).maxBlocksPerEdit());
        IntConsumer report = count -> player.sendMessage(count < 0
            ? BuildPaliCoreFabricMod.msg("msg.slope.too_large", "max", limit)
            : BuildPaliCoreFabricMod.msg(count == 0 ? "msg.slope.unchanged" : "msg.slope.done", "count", count), false);
        // the ground is read as the player's next job, after the edits issued before this one
        int changed = SessionEditRunner.reporting(report, () -> SessionEditRunner.applyReading(player, session -> {
            WorldAccess reads = session.preEditView(FabricWorldAccess.forPlayer(world, playerId));
            Mask mask = UtilEditEngine.resolvePlayerMask(player, reads, ends[0], maskText, seed);
            if (pattern != null) options.surface = pos -> session.patternBlock(pos, pattern);
            List<TerrainSlope.Write> writes = TerrainSlope.plan(ends[0], ends[1], width, options, reads::getBlockSnapshot,
                world.getBottomY(), world.getTopY() - 1, limit);
            return writes == null ? -1 : write(session, writes, pattern, mask, reads);
        }));
        if (changed == SessionEditRunner.QUEUED) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.edit.queued"), false);
            return 1;
        }
        report.accept(changed);
        return changed > 0 ? 1 : 0;
    }

    private static int write(AsyncEditSession session, List<TerrainSlope.Write> writes, Pattern pattern, Mask mask,
                             WorldAccess reads) {
        Block air = ShapeBlockResolver.resolveBlock("minecraft:air");
        int count = 0;
        for (TerrainSlope.Write w : writes) {
            if (mask != null) {
                Block now = reads.getBlock(w.pos);
                if (!mask.test(w.pos, now == null || now.getId() == null ? "minecraft:air" : now.getId())) continue;
            }
            if (w.surface) session.setBlockWithPattern(w.pos, pattern);
            else session.setBlock(w.pos, w.block == null ? air : w.block);
            count++;
        }
        return count;
    }
}
