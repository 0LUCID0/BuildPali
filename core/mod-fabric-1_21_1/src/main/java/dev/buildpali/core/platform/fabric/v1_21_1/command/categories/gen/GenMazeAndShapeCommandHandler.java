package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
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
import java.util.concurrent.CompletableFuture;

/**
 * Command registrations and handlers for procedural mazes, blobs, ores, trees, caves, and noise generation.
 */
public final class GenMazeAndShapeCommandHandler {
    private GenMazeAndShapeCommandHandler() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> gen) {
        // /bp gen maze <wallBlock> [roomSize] [wallThickness] [name=value ...] in any order (MAZE_OPTIONS)
        gen.then(CommandManager.literal("maze")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "maze"))
            .then(CommandManager.argument("wallBlock", PatternArgumentType.pattern())
                .executes(ctx -> GenExecutionHelper.executeMaze(ctx, 5, 1, "dfs", null))
                .then(CommandManager.argument("roomSize", IntegerArgumentType.integer(1, 50))
                    .executes(ctx -> GenExecutionHelper.executeMaze(ctx, IntegerArgumentType.getInteger(ctx, "roomSize"), 1, "dfs", null))
                    .then(CommandManager.argument("wallThickness", IntegerArgumentType.integer(1, 10))
                        .executes(ctx -> GenExecutionHelper.executeMaze(ctx,
                            IntegerArgumentType.getInteger(ctx, "roomSize"),
                            IntegerArgumentType.getInteger(ctx, "wallThickness"), "dfs", null))
                        .then(OptionsArgument.slot(MAZE_DECLARED, MAZE_VALUES,
                                (ctx, o) -> GenExecutionHelper.executeMazeOptions(ctx,
                                    IntegerArgumentType.getInteger(ctx, "roomSize"),
                                    IntegerArgumentType.getInteger(ctx, "wallThickness"), mazeLine(o))))))));

        // /bp gen blob <pattern> <radius> [frequency amplitude] [x y z]
        gen.then(CommandManager.literal("blob")
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(CommandManager.argument("radius", DoubleArgumentType.doubleArg(1, 64))
                    .executes(ctx -> blob(ctx, 1.0, 0.5, null))
                    .then(CommandManager.argument("frequency", DoubleArgumentType.doubleArg(0.05, 16))
                        .then(CommandManager.argument("amplitude", DoubleArgumentType.doubleArg(0, 1))
                            .executes(ctx -> blob(ctx, DoubleArgumentType.getDouble(ctx, "frequency"), DoubleArgumentType.getDouble(ctx, "amplitude"), null))
                            .then(CommandManager.argument("x", IntegerArgumentType.integer())
                                .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                    .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                        .executes(ctx -> blob(ctx, DoubleArgumentType.getDouble(ctx, "frequency"),
                                            DoubleArgumentType.getDouble(ctx, "amplitude"), GenExecutionHelper.getCoords(ctx)))))))))));

        // /bp gen ores [mask]
        gen.then(CommandManager.literal("ores")
            .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "ores"))
            .then(CommandManager.argument("mask", StringArgumentType.greedyString())
                .executes(ctx -> BuildPaliCoreFabricMod.executeShapeCommand(ctx, "ores " + StringArgumentType.getString(ctx, "mask").trim()))));

        // /bp gen tree <type> [x y z]
        gen.then(CommandManager.literal("tree")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "tree"))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (String t : new String[]{"oak","birch","spruce","jungle","acacia","dark_oak",
                            "cherry","mangrove","bamboo","azalea","big_oak","mega_spruce","mega_jungle"}) {
                        builder.suggest(t);
                    }
                    return builder.buildFuture();
                })
                .executes(ctx -> GenExecutionHelper.executeTree(ctx, null, 0L))
                .then(CommandManager.argument("x", IntegerArgumentType.integer())
                    .then(CommandManager.argument("y", IntegerArgumentType.integer())
                        .then(CommandManager.argument("z", IntegerArgumentType.integer())
                            .executes(ctx -> GenExecutionHelper.executeTree(ctx, GenExecutionHelper.getCoords(ctx), 0L))
                            .then(CommandManager.argument("salt", LongArgumentType.longArg())
                                .executes(ctx -> GenExecutionHelper.executeTree(ctx, GenExecutionHelper.getCoords(ctx),
                                    LongArgumentType.getLong(ctx, "salt")))))))));

        // /bp gen ore <block> <size> <count> [x y z]
        gen.then(CommandManager.literal("ore")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "ore"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .then(CommandManager.argument("size", IntegerArgumentType.integer(1, 64))
                    .executes(ctx -> GenExecutionHelper.executeOre(ctx, IntegerArgumentType.getInteger(ctx, "size"), 1, null))
                    .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 256))
                        .executes(ctx -> GenExecutionHelper.executeOre(ctx,
                            IntegerArgumentType.getInteger(ctx, "size"),
                            IntegerArgumentType.getInteger(ctx, "count"), null))
                        .then(CommandManager.argument("x", IntegerArgumentType.integer())
                            .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                    .executes(ctx -> GenExecutionHelper.executeOre(ctx,
                                        IntegerArgumentType.getInteger(ctx, "size"),
                                        IntegerArgumentType.getInteger(ctx, "count"),
                                        GenExecutionHelper.getCoords(ctx))))))))));

        // /bp gen noise <type> <scale> [x y z]
        gen.then(CommandManager.literal("noise")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "noise"))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (String t : new String[]{"perlin","simplex","worley","value","cellular","ridged","billow","voronoi"}) {
                        builder.suggest(t);
                    }
                    return builder.buildFuture();
                })
                .executes(ctx -> GenExecutionHelper.executeNoise(ctx, 1.0, null))
                .then(CommandManager.argument("scale", DoubleArgumentType.doubleArg(0.01, 100.0))
                    .executes(ctx -> GenExecutionHelper.executeNoise(ctx, DoubleArgumentType.getDouble(ctx, "scale"), null))
                    .then(CommandManager.argument("x", IntegerArgumentType.integer())
                        .then(CommandManager.argument("y", IntegerArgumentType.integer())
                            .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                .executes(ctx -> GenExecutionHelper.executeNoise(ctx,
                                    DoubleArgumentType.getDouble(ctx, "scale"),
                                    GenExecutionHelper.getCoords(ctx)))))))));

        // /bp gen caves [density] [x y z]
        gen.then(CommandManager.literal("caves")
            .executes(ctx -> GenExecutionHelper.executeCaves(ctx, 0.5, null))
            .then(CommandManager.argument("density", DoubleArgumentType.doubleArg(0.1, 1.0))
                .executes(ctx -> GenExecutionHelper.executeCaves(ctx,
                    DoubleArgumentType.getDouble(ctx, "density"), null))
                .then(CommandManager.argument("x", IntegerArgumentType.integer())
                    .then(CommandManager.argument("y", IntegerArgumentType.integer())
                        .then(CommandManager.argument("z", IntegerArgumentType.integer())
                            .executes(ctx -> GenExecutionHelper.executeCaves(ctx,
                                DoubleArgumentType.getDouble(ctx, "density"),
                                GenExecutionHelper.getCoords(ctx))))))));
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

    /** The engine's option line:"-a prim -s circle", then the facing=x,y,z coordinates as "x y z". */
    static String mazeLine(CommandOptions options) {
        StringBuilder line = new StringBuilder();
        for (String[] o : MAZE_OPTIONS) {
            if (o[1].isEmpty() || !options.has(o[0])) continue;
            line.append(" -").append(o[1]).append(' ').append(options.value(o[0], ""));
        }
        if (options.has("facing")) line.append(' ').append(options.value("facing", "").replace(',', ' '));
        return line.toString().trim();
    }

    public static int blob(CommandContext<ServerCommandSource> ctx, double frequency, double amplitude, int[] coords) {
        String cmd = String.format(Locale.ROOT, "blob %s %.2f %.2f %.2f", PatternArgumentType.getPattern(ctx, "pattern"),
            DoubleArgumentType.getDouble(ctx, "radius"), frequency, amplitude);
        if (coords != null) cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }
}
