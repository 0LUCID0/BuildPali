package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import dev.buildpali.core.logic.edit.terrain.TerrainScatter;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.RatioArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.logic.brush.ErosionBrush;
import dev.buildpali.core.logic.brush.FlattenBrush;
import dev.buildpali.core.logic.brush.GravityBrush;
import dev.buildpali.core.logic.brush.LayerBrush;
import dev.buildpali.core.logic.brush.MorphBrush;
import dev.buildpali.core.logic.brush.RaiseBrush;
import dev.buildpali.core.logic.brush.ScatterBrush;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpCommands;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PointArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.BrushApplyExecutor;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.PullBrush;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditLimits;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;

/**
 * The {@code near} commands for terrain operations that were brushes only (COMMAND_STRUCTURE_DESIGN 2.7): each runs
 * the same brush once at a point ({@code at=}, or where the player stands) with a radius, so a player who cannot click
 * - or an AI - reaches it, and the brush and the command cannot drift apart.
 */
public final class NearBrushCommands {

    private NearBrushCommands() {}

    private static final Map<String, CommandOptions.Kind> DECLARED = OptionsArgument.AT_MASK;
    private static final Map<String, CommandOptions.Kind> SCATTER_OPTS = OptionsArgument.declare(
        "at", CommandOptions.Kind.WHOLE,
        "mask", CommandOptions.Kind.VALUE,
        "cells", CommandOptions.Kind.VALUE,
        "edge", CommandOptions.Kind.WHOLE);
    private static final Map<String, CommandOptions.Kind> LAYER_OPTS = OptionsArgument.declare(
        "at", CommandOptions.Kind.WHOLE,
        "mask", CommandOptions.Kind.VALUE,
        "mid", CommandOptions.Kind.VALUE,
        "base", CommandOptions.Kind.VALUE);

    /** Registers {@code near erode|raise|lower|flatten|fillgaps|gravity|pull|morph|scatter|layer}. */
    public static void register(LiteralArgumentBuilder<ServerCommandSource> near) {
        near.then(radiusOnly("erode", ErosionBrush::new));
        near.then(radiusOnly("fillgaps", MorphBrush::fillGaps));
        near.then(radiusOnly("gravity", GravityBrush::new));
        near.then(radiusOnly("pull", PullBrush::new));

        // /bp near raise|lower <radius> [amount] - amount: blocks up or down (default 1)
        for (String op : new String[]{"raise", "lower"}) {
            int sign = op.equals("raise") ? 1 : -1;
            near.then(literal(op).then(radius()
                .then(run(CommandManager.argument("amount", IntegerArgumentType.integer(1, 32)), op,
                    ctx -> new RaiseBrush(r(ctx), sign * IntegerArgumentType.getInteger(ctx, "amount"))))
                .then(OptionsArgument.slot(DECLARED, (ctx, o) -> apply(ctx, o, op, new RaiseBrush(r(ctx), sign))))
                .executes(ctx -> apply(ctx, CommandOptions.none(), op, new RaiseBrush(r(ctx), sign)))));
        }

        // /bp near flatten <radius> [depth] - depth: how far below the surface it reaches (default 8)
        near.then(literal("flatten").then(radius()
            .then(run(CommandManager.argument("depth", IntegerArgumentType.integer(1, 32)), "flatten",
                ctx -> new FlattenBrush(r(ctx), IntegerArgumentType.getInteger(ctx, "depth"))))
            .then(OptionsArgument.slot(DECLARED, (ctx, o) -> apply(ctx, o, "flatten", new FlattenBrush(r(ctx), 8))))
            .executes(ctx -> apply(ctx, CommandOptions.none(), "flatten", new FlattenBrush(r(ctx), 8)))));

        // /bp near morph <radius> <erode_faces> <erode_iterations> <grow_faces> <grow_iterations>
        near.then(literal("morph").then(radius()
            .then(CommandManager.argument("erode_faces", IntegerArgumentType.integer(1, 6))
                .then(CommandManager.argument("erode_iterations", IntegerArgumentType.integer(0, 10))
                    .then(CommandManager.argument("grow_faces", IntegerArgumentType.integer(1, 6))
                        .then(run(CommandManager.argument("grow_iterations", IntegerArgumentType.integer(0, 10)), "morph",
                            ctx -> new MorphBrush(r(ctx), i(ctx, "erode_faces"), i(ctx, "erode_iterations"),
                                i(ctx, "grow_faces"), i(ctx, "grow_iterations")))))))));

        // /bp near scatter <pattern> <radius> [density 0..1] [cells=ground|all] [edge=] [at=] [mask=]
        Map<String, String[]> cells = Map.of("cells", TerrainScatter.Cells.words());
        near.then(literal("scatter").then(CommandManager.argument("pattern", PatternArgumentType.pattern()).then(
            run(radius()
                    // before the options: the first that reads the word gets it
                    .then(run(CommandManager.argument("density", RatioArgumentType.ratio()), "scatter", SCATTER_OPTS, cells,
                        (ctx, o) -> scatterBrush(ctx, o, RatioArgumentType.getRatio(ctx, "density")))),
                "scatter", SCATTER_OPTS, cells, (ctx, o) -> scatterBrush(ctx, o, TerrainScatter.DENSITY)))));

        // /bp near layer <pattern> <radius> [mid=] [base=] [at=] [mask=]
        near.then(literal("layer").then(CommandManager.argument("pattern", PatternArgumentType.pattern()).then(
            run(radius(), "layer", LAYER_OPTS, (ctx, o) -> {
                String mid = o.value("mid", null);
                String base = o.value("base", null);
                return new LayerBrush(r(ctx), block(ctx, "pattern"),
                    mid != null && !mid.isBlank() ? new FabricBlockImpl(mid.trim()) : null,
                    base != null && !base.isBlank() ? new FabricBlockImpl(base.trim()) : null);
            }))));
    }

    /** The brush of {@code <pattern> <radius>} with {@code cells=} and {@code edge=}, or null after telling the player which is wrong. */
    static ScatterBrush scatterBrush(CommandContext<ServerCommandSource> ctx, CommandOptions o, double density) {
        String cells = OptionsArgument.choice(ctx, o, "cells", "ground", TerrainScatter.Cells.words());
        if (cells == null) return null;
        int edge = OptionsArgument.whole(ctx, o, "edge", 0, 0, r(ctx));
        if (edge < 0) return null;
        return new ScatterBrush(r(ctx), block(ctx, "pattern"), density, TerrainScatter.Cells.of(cells), edge);
    }

    /** Makes the brush, or null after telling the player what is wrong. */
    @FunctionalInterface
    private interface Make {
        BrushTool make(CommandContext<ServerCommandSource> ctx, CommandOptions o) throws Exception;
    }

    private static LiteralArgumentBuilder<ServerCommandSource> literal(String op) {
        return CommandManager.literal(op)
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "near", op));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<ServerCommandSource, Integer> radius() {
        return CommandManager.argument("radius", NumberArguments.brushRadius());
    }

    private static LiteralArgumentBuilder<ServerCommandSource> radiusOnly(String op, Function<Integer, BrushTool> make) {
        return literal(op).then(run(radius(), op, ctx -> make.apply(r(ctx))));
    }

    /** {@code node} runs the brush, plain or with {@code at=}/{@code mask=} options. */
    private static <T extends ArgumentBuilder<ServerCommandSource, T>> T run(
            T node, String op, java.util.function.Function<CommandContext<ServerCommandSource>, BrushTool> make) {
        return run(node, op, DECLARED, (ctx, o) -> make.apply(ctx));
    }

    private static <T extends ArgumentBuilder<ServerCommandSource, T>> T run(
            T node, String op, Map<String, CommandOptions.Kind> declared, Make make) {
        return run(node, op, declared, Map.of(), make);
    }

    private static <T extends ArgumentBuilder<ServerCommandSource, T>> T run(
            T node, String op, Map<String, CommandOptions.Kind> declared, Map<String, String[]> values, Make make) {
        return OptionsArgument.attach(node, declared, values, (ctx, o) -> {
            BrushTool brush;
            try {
                brush = make.make(ctx, o);
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                throw e;
            } catch (Exception e) {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", String.valueOf(e.getMessage())));
                return 0;
            }
            return brush == null ? 0 : apply(ctx, o, op, brush);
        });
    }

    private static int apply(CommandContext<ServerCommandSource> ctx, CommandOptions o, String op, BrushTool brush)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerCommandSource source = ctx.getSource();
        ServerPlayerEntity player = source.getPlayer();
        if (player == null) {
            source.sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        int radius = r(ctx), max = EditLimits.of(ctx.getSource()).maxBrushRadius();
        if (radius > max) {
            source.sendError(BuildPaliCoreFabricMod.msg("arg.number.radius_over_limit",
                "radius", String.valueOf(radius), "max", String.valueOf(max)));
            return 0;
        }
        int[] at = OptionsArgument.at(ctx, o);
        if (at == OptionsArgument.INVALID_POS) return 0;
        BlockPos3i target;
        if (at != null) {
            target = BlockPos3i.of(at[0], at[1], at[2]);
        } else {
            BlockPos p = PointArgumentType.resolve(source, PointArgumentType.me());
            if (p == null) return 0;
            target = BlockPos3i.of(p.getX(), p.getY(), p.getZ());
        }
        int placed = BrushApplyExecutor.applyAt(player, brush, target, o.value("mask", null));
        if (placed < 0) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.near.op_failed", "op", op));
            return 0;
        }
        source.sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.near.op_done", "op", op, "count", String.valueOf(placed)), false);
        return 1;
    }

    private static int r(CommandContext<ServerCommandSource> ctx) {
        return IntegerArgumentType.getInteger(ctx, "radius");
    }

    private static int i(CommandContext<ServerCommandSource> ctx, String name) {
        return IntegerArgumentType.getInteger(ctx, name);
    }

    private static FabricBlockImpl block(CommandContext<ServerCommandSource> ctx, String name) {
        return new FabricBlockImpl(PatternArgumentType.getPattern(ctx, name));
    }
}
