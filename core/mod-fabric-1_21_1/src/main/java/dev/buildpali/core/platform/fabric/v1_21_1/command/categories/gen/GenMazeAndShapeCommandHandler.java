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
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * Command registrations and handlers for procedural mazes, blobs, ores, trees, caves, and noise generation.
 */
public final class GenMazeAndShapeCommandHandler {
    private GenMazeAndShapeCommandHandler() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> gen) {
        // /bp gen maze <wallBlock> [roomSize] [wallThickness] [options...] - options in any order, then [x y z]:
        //   -a <algorithm>, -s rect|circle|half|quarter, -e <ways in> (a count, or n,ne,...,45d,X/Z,in), -l <levels>,
        //   -v <percent of rooms with a way up>, -w <doorway width>, -r <seed>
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
                        .then(CommandManager.argument("options", StringArgumentType.greedyString())
                            .suggests(GenMazeAndShapeCommandHandler::suggestMazeOptions)
                            .executes(ctx -> GenExecutionHelper.executeMazeOptions(ctx,
                                IntegerArgumentType.getInteger(ctx, "roomSize"),
                                IntegerArgumentType.getInteger(ctx, "wallThickness"),
                                StringArgumentType.getString(ctx, "options"))))))));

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

    /** Suggests the next maze option: a flag, or after one its values. */
    static CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> suggestMazeOptions(
            CommandContext<ServerCommandSource> ctx, com.mojang.brigadier.suggestion.SuggestionsBuilder builder) {
        String typed = builder.getRemaining();
        int cut = typed.lastIndexOf(' ') + 1;
        String before = typed.substring(0, cut).trim(), last = typed.substring(cut);
        String flag = before.isEmpty() ? "" : before.substring(before.lastIndexOf(' ') + 1);
        String[] values;
        switch (flag) {
            case "-a": values = new String[]{"dfs", "prim", "kruskal", "grow", "div", "eller", "bsp"}; break;
            case "-s": values = new String[]{"rect", "circle", "half", "quarter"}; break;
            case "-e": values = new String[]{"1", "2", "4", "0", "n", "n,s", "e,w", "ne,sw", "45d", "in", "n,in"}; break;
            case "-l": values = new String[]{"2", "3", "4"}; break;
            case "-v": values = new String[]{"5", "10", "20", "40"}; break;
            case "-w": values = new String[]{"1", "2", "3"}; break;
            case "-r": values = new String[]{"1", "42", "2026"}; break;
            case "-b": values = new String[]{"10", "25", "50"}; break;
            case "-g": values = new String[]{"gold_block", "diamond_block", "beacon", "lantern"}; break;
            case "-c": values = new String[]{"scaffolding", "ladder"}; break;
            case "-d": values = new String[]{"easy", "normal", "hard"}; break;
            case "-p": values = new String[]{"red_carpet", "red_carpet,first", "white_carpet", "redstone_wire"}; break;
            case "-m": values = new String[]{"stone_bricks/mossy_stone_bricks/cracked_stone_bricks", "oak_leaves/spruce_leaves"}; break;
            case "-h": values = new String[]{"3", "4", "5", "8"}; break;
            default: values = new String[]{"-a", "-s", "-e", "-l", "-v", "-w", "-r", "-b", "-g", "-c", "-d", "-p", "-m", "-h"};
        }
        var at = builder.createOffset(builder.getStart() + cut);
        for (String v : values) if (v.startsWith(last)) at.suggest(v);
        return at.buildFuture();
    }

    public static int blob(CommandContext<ServerCommandSource> ctx, double frequency, double amplitude, int[] coords) {
        String cmd = String.format(Locale.ROOT, "blob %s %.2f %.2f %.2f", PatternArgumentType.getPattern(ctx, "pattern"),
            DoubleArgumentType.getDouble(ctx, "radius"), frequency, amplitude);
        if (coords != null) cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }
}
