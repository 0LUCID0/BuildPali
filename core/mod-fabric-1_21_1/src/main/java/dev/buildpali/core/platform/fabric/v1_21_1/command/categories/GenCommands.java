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
 * Generation commands grouped under /bp gen (maze, heightmap, layers, generate, generatebiome).
 */
public final class GenCommands {
    private GenCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> bp, CommandDispatcher<ServerCommandSource> dispatcher) {
        // Root category: /bp gen
        LiteralArgumentBuilder<ServerCommandSource> gen = CommandManager.literal("gen")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.gen", 2))
            .executes(ctx -> HelpCommands.showIncompleteCommandHelp(ctx.getSource(), "gen"));

        // /bp gen maze <wallBlock> [roomSize] [wallThickness] [-a algorithm]
        gen.then(CommandManager.literal("maze")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "maze"))
            .then(CommandManager.argument("wallBlock", PatternArgumentType.pattern())
                .executes(ctx -> executeMaze(ctx, 5, 1, "dfs"))
                .then(CommandManager.argument("roomSize", IntegerArgumentType.integer(1, 50))
                    .executes(ctx -> executeMaze(ctx, IntegerArgumentType.getInteger(ctx, "roomSize"), 1, "dfs"))
                    .then(CommandManager.argument("wallThickness", IntegerArgumentType.integer(1, 10))
                        .executes(ctx -> executeMaze(ctx,
                            IntegerArgumentType.getInteger(ctx, "roomSize"),
                            IntegerArgumentType.getInteger(ctx, "wallThickness"), "dfs"))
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
                                    StringArgumentType.getString(ctx, "algorithm")))))))));

        // /bp gen heightmap <file> <pattern> [maxHeight]
        gen.then(CommandManager.literal("heightmap")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "heightmap"))
            .then(CommandManager.argument("file", StringArgumentType.word())
                .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                    .executes(ctx -> executeHeightmap(ctx, 64))
                    .then(CommandManager.argument("maxHeight", IntegerArgumentType.integer(1, 256))
                        .executes(ctx -> executeHeightmap(ctx, IntegerArgumentType.getInteger(ctx, "maxHeight")))))));

        // /bp gen layers <layers>
        gen.then(CommandManager.literal("layers")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "layers"))
            .then(CommandManager.argument("layers", StringArgumentType.greedyString())
                .executes(GenCommands::executeLayers)));

        // /bp gen generate <pattern> <expression>
        gen.then(CommandManager.literal("generate")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "generate"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(CommandManager.argument("expression", StringArgumentType.greedyString())
                    .executes(GenCommands::executeGenerate))));

        // /bp gen generatebiome <biome>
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
                .executes(GenCommands::executeGenerateBiome)));

        // Attach the category to /bp
        bp.then(gen);
    }

    private static int executeMaze(CommandContext<ServerCommandSource> ctx, int roomSize, int wallThickness, String algorithm) {
        String wallBlock = PatternArgumentType.getPattern(ctx, "wallBlock");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx,
            "maze " + wallBlock + " " + roomSize + " " + wallThickness + " -a " + algorithm);
    }

    private static int executeHeightmap(CommandContext<ServerCommandSource> ctx, int maxHeight) {
        String file = StringArgumentType.getString(ctx, "file");
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "heightmap " + file + " " + pattern + " " + maxHeight);
    }

    private static int executeLayers(CommandContext<ServerCommandSource> ctx) {
        String layers = StringArgumentType.getString(ctx, "layers");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "layers " + layers);
    }

    private static int executeGenerate(CommandContext<ServerCommandSource> ctx) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        String expression = StringArgumentType.getString(ctx, "expression");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "generate " + pattern + " " + expression);
    }

    private static int executeGenerateBiome(CommandContext<ServerCommandSource> ctx) {
        String biome = StringArgumentType.getString(ctx, "biome");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, "generatebiome " + biome);
    }
}
