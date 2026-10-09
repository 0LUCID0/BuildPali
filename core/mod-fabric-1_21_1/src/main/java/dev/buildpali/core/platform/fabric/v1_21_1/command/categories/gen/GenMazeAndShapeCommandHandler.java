package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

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

/**
 * Command registrations and handlers for procedural mazes, blobs, ores, trees, caves, and noise generation.
 */
public final class GenMazeAndShapeCommandHandler {
    private GenMazeAndShapeCommandHandler() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> gen) {
        // /bp gen maze <wallBlock> [roomSize] [wallThickness] [-a algorithm] [-s rect|circle|half|quarter] [x y z]
        gen.then(CommandManager.literal("maze")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "maze"))
            .then(CommandManager.argument("wallBlock", PatternArgumentType.pattern())
                .executes(ctx -> GenExecutionHelper.executeMaze(ctx, 5, 1, "dfs", null))
                .then(CommandManager.argument("roomSize", IntegerArgumentType.integer(1, 50))
                    .executes(ctx -> GenExecutionHelper.executeMaze(ctx, IntegerArgumentType.getInteger(ctx, "roomSize"), 1, "dfs", null))
                    .then(CommandManager.argument("wallThickness", IntegerArgumentType.integer(1, 10))
                        .executes(ctx -> maze(ctx, "dfs", null, null))
                        .then(mazeShape(ctx -> "dfs"))
                        .then(CommandManager.literal("-a")
                            .then(CommandManager.argument("algorithm", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("dfs");
                                    builder.suggest("prim");
                                    builder.suggest("kruskal");
                                    builder.suggest("bsp");
                                    builder.suggest("grow");
                                    builder.suggest("div");
                                    builder.suggest("eller");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> maze(ctx, StringArgumentType.getString(ctx, "algorithm"), null, null))
                                .then(mazeShape(ctx -> StringArgumentType.getString(ctx, "algorithm")))
                                .then(mazeCoords(ctx -> maze(ctx, StringArgumentType.getString(ctx, "algorithm"), null,
                                    GenExecutionHelper.getCoords(ctx))))))))));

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

    private static int maze(CommandContext<ServerCommandSource> ctx, String algorithm, String shape, int[] coords) {
        return GenExecutionHelper.executeMaze(ctx, IntegerArgumentType.getInteger(ctx, "roomSize"),
            IntegerArgumentType.getInteger(ctx, "wallThickness"), algorithm, shape, coords);
    }

    /** {@code -s <shape> [x y z]}: rect, or a round, half or quarter maze (the point picks the side or corner). */
    private static LiteralArgumentBuilder<ServerCommandSource> mazeShape(java.util.function.Function<CommandContext<ServerCommandSource>, String> algorithm) {
        return CommandManager.literal("-s")
            .then(CommandManager.argument("shape", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (String s : new String[]{"rect", "circle", "half", "quarter"}) builder.suggest(s);
                    return builder.buildFuture();
                })
                .executes(ctx -> maze(ctx, algorithm.apply(ctx), StringArgumentType.getString(ctx, "shape"), null))
                .then(mazeCoords(ctx -> maze(ctx, algorithm.apply(ctx), StringArgumentType.getString(ctx, "shape"),
                    GenExecutionHelper.getCoords(ctx)))));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<ServerCommandSource, Integer> mazeCoords(
            com.mojang.brigadier.Command<ServerCommandSource> run) {
        return CommandManager.argument("x", IntegerArgumentType.integer())
            .then(CommandManager.argument("y", IntegerArgumentType.integer())
                .then(CommandManager.argument("z", IntegerArgumentType.integer())
                    .executes(run)));
    }

    public static int blob(CommandContext<ServerCommandSource> ctx, double frequency, double amplitude, int[] coords) {
        String cmd = String.format(java.util.Locale.ROOT, "blob %s %.2f %.2f %.2f", PatternArgumentType.getPattern(ctx, "pattern"),
            DoubleArgumentType.getDouble(ctx, "radius"), frequency, amplitude);
        if (coords != null) cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }
}
