package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpCommands;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import dev.buildpali.core.logic.shape.maze.MazeOptionNames;
import java.util.Locale;

/**
 * Command registrations for edit maze, gen blob and gen tree: the maze fills the selection, the generators build at a point.
 */
public final class GenMazeAndShapeCommandHandler {
    private GenMazeAndShapeCommandHandler() {}

    /**
     * Registers {@code edit maze}: a maze fills the selection (its shape follows the selection; {@code at=} only turns
     * a half or quarter maze), so it is an edit, not a generator at a point.
     */
    public static void registerMaze(LiteralArgumentBuilder<ServerCommandSource> edit) {
        // /bp edit maze <wallBlock> [roomSize] [wallThickness] [name=value ...] in any order (MAZE_OPTIONS)
        edit.then(CommandManager.literal("maze")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "maze"))
            .then(CommandManager.argument("wallBlock", PatternArgumentType.pattern())
                .executes(ctx -> GenExecutionHelper.executeMaze(ctx, 5, 1, dev.buildpali.core.logic.shape.maze.MazeAlgorithmKind.DFS.word(), null))
                .then(CommandManager.argument("roomSize", IntegerArgumentType.integer(1, 50))
                    .executes(ctx -> GenExecutionHelper.executeMaze(ctx, IntegerArgumentType.getInteger(ctx, "roomSize"), 1, dev.buildpali.core.logic.shape.maze.MazeAlgorithmKind.DFS.word(), null))
                    .then(CommandManager.argument("wallThickness", IntegerArgumentType.integer(1, 10))
                        .executes(ctx -> GenExecutionHelper.executeMaze(ctx,
                            IntegerArgumentType.getInteger(ctx, "roomSize"),
                            IntegerArgumentType.getInteger(ctx, "wallThickness"), dev.buildpali.core.logic.shape.maze.MazeAlgorithmKind.DFS.word(), null))
                        .then(OptionsArgument.slot(MAZE_DECLARED, MAZE_VALUES,
                                (ctx, o) -> GenExecutionHelper.executeMazeOptions(ctx,
                                    IntegerArgumentType.getInteger(ctx, "roomSize"),
                                    IntegerArgumentType.getInteger(ctx, "wallThickness"), mazeLine(o))))))));
    }

    public static void register(LiteralArgumentBuilder<ServerCommandSource> gen) {
        // /bp generate blob <pattern> <radius> [frequency amplitude] [at=x,y,z]
        gen.then(CommandManager.literal("blob")
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(OptionsArgument.attach(
                    CommandManager.argument("radius", DoubleArgumentType.doubleArg(1, 64))
                        .then(CommandManager.argument("frequency", DoubleArgumentType.doubleArg(0.05, 16))
                            .then(OptionsArgument.attach(CommandManager.argument("amplitude", DoubleArgumentType.doubleArg(0, 1)),
                                OptionsArgument.AT, (ctx, o) -> {
                                    int[] pos = OptionsArgument.at(ctx, o);
                                    return pos == OptionsArgument.INVALID_POS ? 0
                                        : blob(ctx, DoubleArgumentType.getDouble(ctx, "frequency"),
                                            DoubleArgumentType.getDouble(ctx, "amplitude"), pos);
                                }))),
                    OptionsArgument.AT, (ctx, o) -> {
                        int[] pos = OptionsArgument.at(ctx, o);
                        return pos == OptionsArgument.INVALID_POS ? 0 : blob(ctx, 1.0, 0.5, pos);
                    }))));

        // /bp generate tree <type> [at=x,y,z] [seed=<n>]
        gen.then(CommandManager.literal("tree")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "generate", "tree"))
            .then(OptionsArgument.attach(
                CommandManager.argument("type", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        // a wood grows its own tree (an unknown wood gets oak blocks); bamboo is its own plant
                        for (String t : dev.buildpali.core.logic.generator.tree.TreeWoods.from(net.minecraft.registry.Registries.BLOCK.getIds().stream().map(Object::toString).toList())) builder.suggest(t);
                        builder.suggest("bamboo");
                        return builder.buildFuture();
                    }),
                OptionsArgument.declare("at", CommandOptions.Kind.VALUE, "seed", CommandOptions.Kind.VALUE),
                (ctx, o) -> {
                    int[] pos = OptionsArgument.at(ctx, o);
                    if (pos == OptionsArgument.INVALID_POS) return 0;
                    long salt = 0L;
                    if (o.has("seed")) {
                        String raw = o.value("seed", "");
                        try {
                            salt = Long.parseLong(raw);
                        } catch (NumberFormatException e) {
                            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value",
                                "word", "seed=" + raw, "allowed", "integer"));
                            return 0;
                        }
                    }
                    return GenExecutionHelper.executeTree(ctx, pos, salt);
                })));
    }

    private static final String[][] MAZE_OPTIONS = MazeOptionNames.OPTIONS;

    private static final java.util.Map<String, CommandOptions.Kind> MAZE_DECLARED = new java.util.LinkedHashMap<>();
    private static final java.util.Map<String, String[]> MAZE_VALUES = new java.util.HashMap<>();
    static {
        for (String[] o : MAZE_OPTIONS) {
            MAZE_DECLARED.put(o[0], CommandOptions.Kind.VALUE);
            if (!o[2].isEmpty()) MAZE_VALUES.put(o[0], o[2].split("[|]"));
        }
    }

    /** The engine's option line: "algo=prim shape=circle" (names, never letters), then the at=x,y,z point as "x y z". */
    static String mazeLine(CommandOptions options) {
        StringBuilder line = new StringBuilder();
        for (String[] o : MAZE_OPTIONS) {
            if (o[1].isEmpty() || !options.has(o[0])) continue;
            line.append(' ').append(o[0]).append('=').append(options.value(o[0], ""));
        }
        if (options.has("at")) line.append(' ').append(options.value("at", "").replace(',', ' '));
        return line.toString().trim();
    }

    public static int blob(CommandContext<ServerCommandSource> ctx, double frequency, double amplitude, int[] coords) {
        String cmd = String.format(Locale.ROOT, "blob %s %.2f %.2f %.2f", PatternArgumentType.getPattern(ctx, "pattern"),
            DoubleArgumentType.getDouble(ctx, "radius"), frequency, amplitude);
        if (coords != null) cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }
}