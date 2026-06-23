package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

/**
 * Advanced generation commands grouped under /bp gen (maze, heightmap, layers, generate, generatebiome).
 * 📍 모든 gen 명령어는 선택적으로 마지막에 [x y z] 좌표를 받을 수 있습니다.
 */
public final class GenCommands {
    private GenCommands() {}

    @SuppressWarnings("unused")
    public static void register(LiteralArgumentBuilder<ServerCommandSource> bp, CommandDispatcher<ServerCommandSource> dispatcher) {
        // dispatcher parameter is reserved for future use
        // Root category: /bp gen
        LiteralArgumentBuilder<ServerCommandSource> gen = CommandManager.literal("gen")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.gen", 2))
            .executes(ctx -> HelpCommands.showIncompleteCommandHelp(ctx.getSource(), "gen"));

        // /bp gen maze <wallBlock> [roomSize] [wallThickness] [-a algorithm] [x y z]
        gen.then(CommandManager.literal("maze")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "maze"))
            .then(CommandManager.argument("wallBlock", PatternArgumentType.pattern())
                .executes(ctx -> executeMaze(ctx, 5, 1, "dfs", null))
                .then(CommandManager.argument("roomSize", IntegerArgumentType.integer(1, 50))
                    .executes(ctx -> executeMaze(ctx, IntegerArgumentType.getInteger(ctx, "roomSize"), 1, "dfs", null))
                    .then(CommandManager.argument("wallThickness", IntegerArgumentType.integer(1, 10))
                        .executes(ctx -> executeMaze(ctx,
                            IntegerArgumentType.getInteger(ctx, "roomSize"),
                            IntegerArgumentType.getInteger(ctx, "wallThickness"), "dfs", null))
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
                                .executes(ctx -> executeMaze(ctx,
                                    IntegerArgumentType.getInteger(ctx, "roomSize"),
                                    IntegerArgumentType.getInteger(ctx, "wallThickness"),
                                    StringArgumentType.getString(ctx, "algorithm"), null))
                                // 좌표 옵션 추가
                                .then(CommandManager.argument("x", IntegerArgumentType.integer())
                                    .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                        .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                            .executes(ctx -> executeMaze(ctx,
                                                IntegerArgumentType.getInteger(ctx, "roomSize"),
                                                IntegerArgumentType.getInteger(ctx, "wallThickness"),
                                                StringArgumentType.getString(ctx, "algorithm"),
                                                getCoords(ctx))))))))))));

        // /bp gen heightmap <file> <pattern> [maxHeight] [x y z]
        gen.then(CommandManager.literal("heightmap")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "heightmap"))
            .then(CommandManager.argument("file", StringArgumentType.word())
                .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                    .executes(ctx -> executeHeightmap(ctx, 255, null))
                    .then(CommandManager.argument("maxHeight", IntegerArgumentType.integer(1, 256))
                        .executes(ctx -> executeHeightmap(ctx, IntegerArgumentType.getInteger(ctx, "maxHeight"), null))
                        // 좌표 옵션 추가
                        .then(CommandManager.argument("x", IntegerArgumentType.integer())
                            .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                    .executes(ctx -> executeHeightmap(ctx, IntegerArgumentType.getInteger(ctx, "maxHeight"), getCoords(ctx)))))))
                    // 좌표만 있고 maxHeight 없는 경우도 지원
                    .then(CommandManager.argument("x", IntegerArgumentType.integer())
                        .then(CommandManager.argument("y", IntegerArgumentType.integer())
                            .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                .executes(ctx -> executeHeightmap(ctx, 255, getCoords(ctx)))))))));

        // /bp gen layers <layers> [x y z]
        gen.then(CommandManager.literal("layers")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "layers"))
            .then(CommandManager.argument("layers", StringArgumentType.greedyString())
                .executes(ctx -> executeLayers(ctx, null))));
                // 참고: greedyString 때문에 좌표 옵션 추가가 복잡함 - 현재는 플레이어 기준으로 실행

        // /bp gen generate <pattern> <expression> [x y z]
        gen.then(CommandManager.literal("generate")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "generate"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(CommandManager.argument("expression", StringArgumentType.greedyString())
                    .executes(ctx -> executeGenerate(ctx, null)))));
                // 참고: greedyString 때문에 좌표 옵션 추가가 복잡함 - 현재는 플레이어 기준으로 실행

        // /bp gen generatebiome <biome> [x y z]
        gen.then(CommandManager.literal("generatebiome")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "generatebiome"))
            .then(CommandManager.argument("biome", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    try {
                        var world = ctx.getSource().getWorld();
                        var biomeRegistry = world.getRegistryManager().get(net.minecraft.registry.RegistryKeys.BIOME);
                        biomeRegistry.getIds().forEach(id -> builder.suggest(id.toString()));
                    } catch (Exception ignored) {}
                    return builder.buildFuture();
                })
                .executes(ctx -> executeGenerateBiome(ctx, null))
                // 좌표 옵션 추가
                .then(CommandManager.argument("x", IntegerArgumentType.integer())
                    .then(CommandManager.argument("y", IntegerArgumentType.integer())
                        .then(CommandManager.argument("z", IntegerArgumentType.integer())
                            .executes(ctx -> executeGenerateBiome(ctx, getCoords(ctx))))))));

        // ========== NEW GEN COMMANDS ==========

        // /bp gen tree <type> [x y z]
        // 지원 타입: oak, birch, spruce, jungle, acacia, dark_oak, cherry, mangrove, bamboo, azalea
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
                .executes(ctx -> executeTree(ctx, null))
                .then(CommandManager.argument("x", IntegerArgumentType.integer())
                    .then(CommandManager.argument("y", IntegerArgumentType.integer())
                        .then(CommandManager.argument("z", IntegerArgumentType.integer())
                            .executes(ctx -> executeTree(ctx, getCoords(ctx))))))));

        // /bp gen ore <block> <size> <count> [x y z]
        gen.then(CommandManager.literal("ore")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "ore"))
            .then(CommandManager.argument("block", PatternArgumentType.pattern())
                .then(CommandManager.argument("size", IntegerArgumentType.integer(1, 64))
                    .executes(ctx -> executeOre(ctx, IntegerArgumentType.getInteger(ctx, "size"), 1, null))
                    .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 256))
                        .executes(ctx -> executeOre(ctx,
                            IntegerArgumentType.getInteger(ctx, "size"),
                            IntegerArgumentType.getInteger(ctx, "count"), null))
                        .then(CommandManager.argument("x", IntegerArgumentType.integer())
                            .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                    .executes(ctx -> executeOre(ctx,
                                        IntegerArgumentType.getInteger(ctx, "size"),
                                        IntegerArgumentType.getInteger(ctx, "count"),
                                        getCoords(ctx))))))))));

        // /bp gen noise <type> <scale> [x y z]
        // 타입: perlin, simplex, worley, value, cellular, ridged, billow, voronoi
        gen.then(CommandManager.literal("noise")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "noise"))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (String t : new String[]{"perlin","simplex","worley","value","cellular","ridged","billow","voronoi"}) {
                        builder.suggest(t);
                    }
                    return builder.buildFuture();
                })
                .executes(ctx -> executeNoise(ctx, 1.0, null))
                .then(CommandManager.argument("scale", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(0.01, 100.0))
                    .executes(ctx -> executeNoise(ctx, com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "scale"), null))
                    .then(CommandManager.argument("x", IntegerArgumentType.integer())
                        .then(CommandManager.argument("y", IntegerArgumentType.integer())
                            .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                .executes(ctx -> executeNoise(ctx,
                                    com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "scale"),
                                    getCoords(ctx)))))))));

        // /bp gen caves [density] [x y z]
        gen.then(CommandManager.literal("caves")
            .executes(ctx -> executeCaves(ctx, 0.5, null))
            .then(CommandManager.argument("density", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(0.1, 1.0))
                .executes(ctx -> executeCaves(ctx,
                    com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "density"), null))
                .then(CommandManager.argument("x", IntegerArgumentType.integer())
                    .then(CommandManager.argument("y", IntegerArgumentType.integer())
                        .then(CommandManager.argument("z", IntegerArgumentType.integer())
                            .executes(ctx -> executeCaves(ctx,
                                com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(ctx, "density"),
                                getCoords(ctx))))))));

        // Attach the category to /bp
        bp.then(gen);
    }

    private static int[] getCoords(CommandContext<ServerCommandSource> ctx) {
        try {
            int x = IntegerArgumentType.getInteger(ctx, "x");
            int y = IntegerArgumentType.getInteger(ctx, "y");
            int z = IntegerArgumentType.getInteger(ctx, "z");
            return new int[]{x, y, z};
        } catch (Exception e) {
            return null;
        }
    }

    private static int executeMaze(CommandContext<ServerCommandSource> ctx, int roomSize, int wallThickness, String algorithm, int[] coords) {
        String wallBlock = PatternArgumentType.getPattern(ctx, "wallBlock");
        String cmd = "maze " + wallBlock + " " + roomSize + " " + wallThickness + " -a " + algorithm;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int executeHeightmap(CommandContext<ServerCommandSource> ctx, int maxHeight, int[] coords) {
        String file = StringArgumentType.getString(ctx, "file");
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        String cmd = "heightmap " + file + " " + pattern + " " + maxHeight;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int executeLayers(CommandContext<ServerCommandSource> ctx, int[] coords) {
        String layers = StringArgumentType.getString(ctx, "layers");
        String cmd = "layers " + layers;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int executeGenerate(CommandContext<ServerCommandSource> ctx, int[] coords) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        String expression = StringArgumentType.getString(ctx, "expression");
        String cmd = "generate " + pattern + " " + expression;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int executeGenerateBiome(CommandContext<ServerCommandSource> ctx, int[] coords) {
        String biome = StringArgumentType.getString(ctx, "biome");
        String cmd = "generatebiome " + biome;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    // ========== New Gen Executors ==========

    private static int executeTree(CommandContext<ServerCommandSource> ctx, int[] coords) {
        String type = StringArgumentType.getString(ctx, "type");
        String cmd = "tree " + type;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int executeOre(CommandContext<ServerCommandSource> ctx, int size, int count, int[] coords) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        String cmd = "ore " + block + " " + size + " " + count;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int executeNoise(CommandContext<ServerCommandSource> ctx, double scale, int[] coords) {
        String type = StringArgumentType.getString(ctx, "type");
        String cmd = String.format("noise %s %.2f", type, scale);
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int executeCaves(CommandContext<ServerCommandSource> ctx, double density, int[] coords) {
        String cmd = String.format("caves %.2f", density);
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }
}
