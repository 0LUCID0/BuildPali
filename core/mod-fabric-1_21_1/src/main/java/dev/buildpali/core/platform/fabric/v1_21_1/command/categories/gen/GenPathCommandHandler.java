package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.RatioArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PointArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpCommands;
import java.util.Map;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

/**
 * Registers /bp generate path: points kept per player, then a line or a surface through them, or through the
 * points given inline with {@code points=} (what the GUI path tools send).
 */
public final class GenPathCommandHandler {
    private GenPathCommandHandler() {}

    /** {@code points=x,y,z;x,y,z;...}: the points to use instead of the stored ones. */
    static final Map<String, CommandOptions.Kind> PATH_OPTIONS = OptionsArgument.declare("points", CommandOptions.Kind.WHOLE);

    public static void register(LiteralArgumentBuilder<ServerCommandSource> gen) {
        LiteralArgumentBuilder<ServerCommandSource> path = CommandManager.literal("path")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "generate", "path"));

        // /bp generate path point [point]: add a point (where you stand, or the one given)
        path.then(CommandManager.literal("point")
            .executes(ctx -> CurveCommandHandler.executeCurveWaypoint(ctx, null))
            .then(CommandManager.argument("point", PointArgumentType.point())
                .executes(ctx -> {
                    net.minecraft.util.math.BlockPos p = PointArgumentType.get(ctx, "point");
                    return p == null ? 0 : CurveCommandHandler.executeCurveWaypoint(ctx, new int[]{p.getX(), p.getY(), p.getZ()});
                })));
        path.then(CommandManager.literal("list").executes(CurveCommandHandler::executeCurveList));
        path.then(CommandManager.literal("clear").executes(CurveCommandHandler::executeCurveClear));

        // /bp generate path line <pattern> [tension] [thickness] [width=] [ground=] [smooth=] [points=...] [mask=]: a Catmull-Rom curve
        // through the points, round or (with a width) flat
        path.then(CommandManager.literal("line")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "generate", "path line"))
            // each positional child goes in before its node's options slot: the slot reads the rest of the line,
            // and of two children that both parse Brigadier takes the one added first
            .then(OptionsArgument.attach(CommandManager.argument("pattern", PatternArgumentType.pattern())
                    .then(OptionsArgument.attach(CommandManager.argument("tension", RatioArgumentType.ratio())
                            .then(OptionsArgument.attach(CommandManager.argument("thickness", IntegerArgumentType.integer(0, 16)),
                                PathLineBuilder.OPTIONS, (ctx, o) -> CurveCommandHandler.executeCurveRun(ctx,
                                    RatioArgumentType.getRatio(ctx, "tension"), IntegerArgumentType.getInteger(ctx, "thickness"), o))),
                        PathLineBuilder.OPTIONS, (ctx, o) -> CurveCommandHandler.executeCurveRun(ctx,
                            RatioArgumentType.getRatio(ctx, "tension"), 0, o))),
                    PathLineBuilder.OPTIONS, (ctx, o) -> CurveCommandHandler.executeCurveRun(ctx, 0.5, 0, o))));

        // /bp generate path surface <smart|flat|bezier|catmull> <pattern> [thickness] [points=...]: a surface over them
        path.then(CommandManager.literal("surface")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "generate", "path surface"))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (String t : new String[]{"smart", "flat", "bezier", "catmull"}) builder.suggest(t);
                    return builder.buildFuture();
                })
                .then(OptionsArgument.attach(CommandManager.argument("pattern", PatternArgumentType.pattern())
                        .then(OptionsArgument.attach(CommandManager.argument("thickness", IntegerArgumentType.integer(1, 8)),
                            PATH_OPTIONS, (ctx, o) -> CurveCommandHandler.executeSurface(ctx, StringArgumentType.getString(ctx, "type"),
                                IntegerArgumentType.getInteger(ctx, "thickness"), o))),
                    PATH_OPTIONS, (ctx, o) -> CurveCommandHandler.executeSurface(ctx, StringArgumentType.getString(ctx, "type"), 1, o)))));

        gen.then(path);
    }
}
