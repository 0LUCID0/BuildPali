package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen.CurveCommandHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen.GenExecutionHelper;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen.MeshDeformCommandHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen.RecipeCommandHandler;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.service.Heightmaps;
import dev.buildpali.core.platform.fabric.v1_21_1.service.ImageBlocks;
import dev.buildpali.core.platform.fabric.v1_21_1.service.Placement;
import dev.buildpali.core.platform.fabric.v1_21_1.service.VanillaGeneration;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.util.math.BlockPos;

/**
 * Advanced generation commands grouped under /bp gen (maze, heightmap, layers, generate, generatebiome).
 * 📍 모든 gen 명령어는 선택적으로 마지막에 [x y z] 좌표를 받을 수 있습니다.
 */
public final class GenCommands {
    private GenCommands() {}

    @SuppressWarnings("unused")
    /** Decimals on purpose: three trailing integers would be read as coordinates. */
    private static int blob(CommandContext<ServerCommandSource> ctx, double frequency, double amplitude, int[] coords) {
        String cmd = String.format(java.util.Locale.ROOT, "blob %s %.2f %.2f %.2f", PatternArgumentType.getPattern(ctx, "pattern"),
            DoubleArgumentType.getDouble(ctx, "radius"), frequency, amplitude);
        if (coords != null) cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int placeImage(CommandContext<ServerCommandSource> ctx, int width, boolean wall) {
        var player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        return ImageBlocks.place(player,
            StringArgumentType.getString(ctx, "file"), width, wall) > 0 ? 1 : 0;
    }

    private static int placeVanilla(CommandContext<ServerCommandSource> ctx, boolean feature, int[] coords) {
        var player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        var id = IdentifierArgumentType.getIdentifier(ctx, "id");
        var placed = Placement.resolve(player);
        var at = coords != null ? new BlockPos(coords[0], coords[1], coords[2])
            : new BlockPos(placed.getX(), placed.getY(), placed.getZ());
        return feature
            ? VanillaGeneration.placeFeature(player, id, at)
            : VanillaGeneration.placeStructure(player, id, at);
    }

    /** {@code <pattern> [x y z [facing]]} after a recipe's sizes {@code a} (and {@code b}). */
    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<ServerCommandSource, String> recipeTail(
            String kind, String a, String b, boolean faces) {
        var tail = CommandManager.argument("pattern", PatternArgumentType.pattern())
            .executes(ctx -> placeRecipe(ctx, kind, a, b, null, null));
        var z = CommandManager.argument("z", IntegerArgumentType.integer())
            .executes(ctx -> placeRecipe(ctx, kind, a, b, GenExecutionHelper.getCoords(ctx), null));
        if (faces) {
            z.then(CommandManager.argument("facing", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (String f : new String[]{"north", "south", "east", "west"}) builder.suggest(f);
                    return builder.buildFuture();
                })
                .executes(ctx -> placeRecipe(ctx, kind, a, b, GenExecutionHelper.getCoords(ctx),
                    StringArgumentType.getString(ctx, "facing"))));
        }
        return tail.then(CommandManager.argument("x", IntegerArgumentType.integer())
            .then(CommandManager.argument("y", IntegerArgumentType.integer()).then(z)));
    }

    private static int placeRecipe(CommandContext<ServerCommandSource> ctx, String kind, String a, String b,
                                   int[] coords, String facing) {
        if (facing != null && !java.util.List.of("north", "south", "east", "west").contains(facing)) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.gen.recipe.facing", "facing", facing));
            return 0;
        }
        return RecipeCommandHandler.place(ctx, kind, IntegerArgumentType.getInteger(ctx, a),
            b == null ? 0 : IntegerArgumentType.getInteger(ctx, b), PatternArgumentType.getPattern(ctx, "pattern"),
            coords == null ? null : new BlockPos(coords[0], coords[1], coords[2]), facing);
    }

    public static void register(LiteralArgumentBuilder<ServerCommandSource> bp, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> gen = CommandManager.literal("gen")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.gen", 2))
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "gen"));

        // /bp gen maze <wallBlock> [roomSize] [wallThickness] [-a algorithm] [x y z]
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
                                .executes(ctx -> GenExecutionHelper.executeMaze(ctx,
                                    IntegerArgumentType.getInteger(ctx, "roomSize"),
                                    IntegerArgumentType.getInteger(ctx, "wallThickness"),
                                    StringArgumentType.getString(ctx, "algorithm"), null))
                                .then(CommandManager.argument("x", IntegerArgumentType.integer())
                                    .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                        .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                            .executes(ctx -> GenExecutionHelper.executeMaze(ctx,
                                                IntegerArgumentType.getInteger(ctx, "roomSize"),
                                                IntegerArgumentType.getInteger(ctx, "wallThickness"),
                                                StringArgumentType.getString(ctx, "algorithm"),
                                                GenExecutionHelper.getCoords(ctx))))))))))));

        // /bp gen image <file> [width] [flat|wall] — FastAsyncWorldEdit's //img: the picture in concrete, wool
        //     and terracotta, flat ahead of you or as a wall in front of you
        gen.then(CommandManager.literal("image")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "image"))
            .then(CommandManager.argument("file", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    Heightmaps.list().forEach(builder::suggest);
                    return builder.buildFuture();
                })
                .executes(ctx -> placeImage(ctx, 0, false))
                .then(CommandManager.argument("width", IntegerArgumentType.integer(1, 256))
                    .executes(ctx -> placeImage(ctx, IntegerArgumentType.getInteger(ctx, "width"), false))
                    .then(CommandManager.literal("flat")
                        .executes(ctx -> placeImage(ctx, IntegerArgumentType.getInteger(ctx, "width"), false)))
                    .then(CommandManager.literal("wall")
                        .executes(ctx -> placeImage(ctx, IntegerArgumentType.getInteger(ctx, "width"), true))))));

        // /bp gen heightmap <file> <pattern> [maxHeight] [x y z]
        gen.then(CommandManager.literal("heightmap")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "heightmap"))
            .then(CommandManager.argument("file", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    Heightmaps.list().forEach(builder::suggest);
                    return builder.buildFuture();
                })
                .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                    .executes(ctx -> GenExecutionHelper.executeHeightmap(ctx, 255, null))
                    .then(CommandManager.argument("maxHeight", IntegerArgumentType.integer(1, 256))
                        .executes(ctx -> GenExecutionHelper.executeHeightmap(ctx, IntegerArgumentType.getInteger(ctx, "maxHeight"), null))
                        .then(CommandManager.argument("x", IntegerArgumentType.integer())
                            .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                    .executes(ctx -> GenExecutionHelper.executeHeightmap(ctx, IntegerArgumentType.getInteger(ctx, "maxHeight"), GenExecutionHelper.getCoords(ctx)))))))
                    .then(CommandManager.argument("x", IntegerArgumentType.integer())
                        .then(CommandManager.argument("y", IntegerArgumentType.integer())
                            .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                .executes(ctx -> GenExecutionHelper.executeHeightmap(ctx, 255, GenExecutionHelper.getCoords(ctx)))))))));

        // /bp gen layers <layers> [x y z]
        gen.then(CommandManager.literal("layers")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "layers"))
            .then(CommandManager.argument("layers", StringArgumentType.greedyString())
                .executes(ctx -> GenExecutionHelper.executeLayers(ctx, null))));

        // /bp gen generate <pattern> <expression> [x y z]
        gen.then(CommandManager.literal("generate")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "generate"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(CommandManager.argument("expression", StringArgumentType.greedyString())
                    .executes(ctx -> GenExecutionHelper.executeGenerate(ctx, null)))));

        // /bp gen generatebiome <biome> [x y z]
        gen.then(CommandManager.literal("generatebiome")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "generatebiome"))
            .then(CommandManager.argument("biome", IdentifierArgumentType.identifier())
                .suggests((ctx, builder) -> {
                    try {
                        var world = ctx.getSource().getWorld();
                        var biomeRegistry = world.getRegistryManager().get(RegistryKeys.BIOME);
                        biomeRegistry.getIds().forEach(id -> builder.suggest(id.toString()));
                    } catch (Exception ignored) {}
                    return builder.buildFuture();
                })
                .executes(ctx -> GenExecutionHelper.executeGenerateBiome(ctx, null))
                .then(CommandManager.argument("x", IntegerArgumentType.integer())
                    .then(CommandManager.argument("y", IntegerArgumentType.integer())
                        .then(CommandManager.argument("z", IntegerArgumentType.integer())
                            .executes(ctx -> GenExecutionHelper.executeGenerateBiome(ctx, GenExecutionHelper.getCoords(ctx)))
                            .then(CommandManager.argument("radius", IntegerArgumentType.integer(0, 64))
                                .executes(ctx -> GenExecutionHelper.executeGenerateBiome(ctx,
                                    GenExecutionHelper.getCoords(ctx), IntegerArgumentType.getInteger(ctx, "radius")))))))));

        // /bp gen feature <id> [x y z], /bp gen structure <id> [x y z] — WorldEdit's /feature and
        // /structure: a vanilla configured feature or structure, undoable
        for (String kind : new String[]{"feature", "structure"}) {
            boolean isFeature = kind.equals("feature");
            gen.then(CommandManager.literal(kind)
                .executes(ctx -> { ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.gen." + kind + ".usage"), false); return 0; })
                .then(CommandManager.argument("id", IdentifierArgumentType.identifier())
                    .suggests((ctx, builder) -> {
                        try {
                            var registry = ctx.getSource().getRegistryManager().get(isFeature ? RegistryKeys.CONFIGURED_FEATURE : RegistryKeys.STRUCTURE);
                            return CommandSource.suggestIdentifiers(registry.getIds(), builder);
                        } catch (Exception ignored) {
                            return builder.buildFuture();
                        }
                    })
                    .executes(ctx -> placeVanilla(ctx, isFeature, null))
                    .then(CommandManager.argument("x", IntegerArgumentType.integer())
                        .then(CommandManager.argument("y", IntegerArgumentType.integer())
                            .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                .executes(ctx -> placeVanilla(ctx, isFeature, GenExecutionHelper.getCoords(ctx))))))));
        }

        // /bp gen surface <smart|flat|bezier|catmull> <pattern> [thickness] — Axiom's modelling surfaces
        // through the /bp gen curve waypoints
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

        // /bp gen blob <pattern> <radius> [frequency amplitude] [x y z] — FastAsyncWorldEdit's //blob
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

        // /bp gen ores [mask] — FastAsyncWorldEdit's //ores: the overworld's ores through the selection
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

        // /bp gen recipe pillar <height> <pattern> [x y z], arch <span> <pattern> [x y z [facing]],
        //     spiral <radius> <height> <pattern> [x y z], wall <length> <pattern> [x y z [facing]] — the
        //     editor's recipe structures, one undoable edit
        LiteralArgumentBuilder<ServerCommandSource> recipe = CommandManager.literal("recipe")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "recipe"));
        recipe.then(CommandManager.literal("pillar")
            .then(CommandManager.argument("height", IntegerArgumentType.integer(3, 64))
                .then(recipeTail("pillar", "height", null, false))));
        recipe.then(CommandManager.literal("arch")
            .then(CommandManager.argument("span", IntegerArgumentType.integer(3, 63))
                .then(recipeTail("arch", "span", null, true))));
        recipe.then(CommandManager.literal("spiral")
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(2, 16))
                .then(CommandManager.argument("height", IntegerArgumentType.integer(2, 128))
                    .then(recipeTail("spiral", "radius", "height", false)))));
        recipe.then(CommandManager.literal("wall")
            .then(CommandManager.argument("length", IntegerArgumentType.integer(2, 256))
                .then(recipeTail("wall", "length", null, true))));
        gen.then(recipe);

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

        // ========== MESH DEFORM ==========

        LiteralArgumentBuilder<ServerCommandSource> deformNode =
            CommandManager.literal("deform")
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "deform"));

        // all of the engine's ops (slope_paint and rock were only reachable from the sculpt tool)
        for (String opName : new String[]{"raise","lower","smooth","spike","flatten","inflate","pinch","carve","slope_paint","rock"}) {
            deformNode.then(CommandManager.literal(opName)
                .executes(ctx -> MeshDeformCommandHandler.executeDeform(ctx, opName, 10, 5.0, "cosine", null, null))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 128))
                    .executes(ctx -> MeshDeformCommandHandler.executeDeform(ctx, opName,
                        IntegerArgumentType.getInteger(ctx, "radius"), 5.0, "cosine", null, null))
                    .then(CommandManager.argument("strength", DoubleArgumentType.doubleArg(0.1, 50.0))
                        .executes(ctx -> MeshDeformCommandHandler.executeDeform(ctx, opName,
                            IntegerArgumentType.getInteger(ctx, "radius"),
                            DoubleArgumentType.getDouble(ctx, "strength"),
                            "cosine", null, null))
                        .then(CommandManager.argument("falloff", StringArgumentType.word())
                            .suggests((ctx, builder) -> {
                                for (String f : new String[]{"cosine","gaussian","linear","sharp"})
                                    builder.suggest(f);
                                return builder.buildFuture();
                            })
                            .executes(ctx -> MeshDeformCommandHandler.executeDeform(ctx, opName,
                                IntegerArgumentType.getInteger(ctx, "radius"),
                                DoubleArgumentType.getDouble(ctx, "strength"),
                                StringArgumentType.getString(ctx, "falloff"), null, null))
                            .then(CommandManager.argument("material", PatternArgumentType.pattern())
                                .executes(ctx -> MeshDeformCommandHandler.executeDeform(ctx, opName,
                                    IntegerArgumentType.getInteger(ctx, "radius"),
                                    DoubleArgumentType.getDouble(ctx, "strength"),
                                    StringArgumentType.getString(ctx, "falloff"),
                                    null,
                                    PatternArgumentType.getPattern(ctx, "material")))
                                // at a block (the sculpt tool's click), not where the player looks
                                .then(CommandManager.argument("x", IntegerArgumentType.integer())
                                    .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                        .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                            .executes(ctx -> MeshDeformCommandHandler.executeDeform(ctx, opName,
                                                IntegerArgumentType.getInteger(ctx, "radius"),
                                                DoubleArgumentType.getDouble(ctx, "strength"),
                                                StringArgumentType.getString(ctx, "falloff"),
                                                GenExecutionHelper.getCoords(ctx),
                                                PatternArgumentType.getPattern(ctx, "material")))))))))));
        }

        gen.then(deformNode);

        bp.then(gen);
    }
}