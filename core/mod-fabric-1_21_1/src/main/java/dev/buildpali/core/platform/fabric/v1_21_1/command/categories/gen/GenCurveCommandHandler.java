package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpCommands;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

/**
 * Command registrations for spline curve and surface generation commands.
 */
public final class GenCurveCommandHandler {
    private GenCurveCommandHandler() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> gen) {
        // /bp gen surface <smart|flat|bezier|catmull> <pattern> [thickness]
        gen.then(CommandManager.literal("surface")
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (String t : new String[]{"smart", "flat", "bezier", "catmull"}) builder.suggest(t);
                    return builder.buildFuture();
                })
                .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                    .executes(ctx -> CurveCommandHandler.executeSurface(ctx, StringArgumentType.getString(ctx, "type"), 1))
                    .then(CommandManager.argument("thickness", IntegerArgumentType.integer(1, 8))
                        .executes(ctx -> CurveCommandHandler.executeSurface(ctx, StringArgumentType.getString(ctx, "type"),
                            IntegerArgumentType.getInteger(ctx, "thickness")))))));

        // ========== CURVE (Catmull-Rom spline) ==========
        LiteralArgumentBuilder<ServerCommandSource> curveNode =
            CommandManager.literal("curve")
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "curve"));

        curveNode.then(CommandManager.literal("waypoint")
            .executes(ctx -> CurveCommandHandler.executeCurveWaypoint(ctx, null))
            .then(CommandManager.argument("x", IntegerArgumentType.integer())
                .then(CommandManager.argument("y", IntegerArgumentType.integer())
                    .then(CommandManager.argument("z", IntegerArgumentType.integer())
                        .executes(ctx -> CurveCommandHandler.executeCurveWaypoint(ctx,
                            new int[]{
                                IntegerArgumentType.getInteger(ctx, "x"),
                                IntegerArgumentType.getInteger(ctx, "y"),
                                IntegerArgumentType.getInteger(ctx, "z")
                            }))))));

        curveNode.then(CommandManager.literal("run")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "curve run"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> CurveCommandHandler.executeCurveRun(ctx, 0.5, 0))
                .then(CommandManager.argument("tension", DoubleArgumentType.doubleArg(0.0, 1.0))
                    .executes(ctx -> CurveCommandHandler.executeCurveRun(ctx,
                        DoubleArgumentType.getDouble(ctx, "tension"), 0))
                    .then(CommandManager.argument("thickness", IntegerArgumentType.integer(0, 16))
                        .executes(ctx -> CurveCommandHandler.executeCurveRun(ctx,
                            DoubleArgumentType.getDouble(ctx, "tension"),
                            IntegerArgumentType.getInteger(ctx, "thickness")))))));

        curveNode.then(CommandManager.literal("clear")
            .executes(CurveCommandHandler::executeCurveClear));

        curveNode.then(CommandManager.literal("list")
            .executes(CurveCommandHandler::executeCurveList));

        gen.then(curveNode);
    }
}
