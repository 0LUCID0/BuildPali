package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;
import dev.buildpali.core.logic.edit.terrain.TerrainScatter;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.RatioArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.MaskArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;


import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.AxisArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.DirectionArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.ExpressionArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import java.util.Map;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockInfo;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

import java.util.function.Function;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.service.selection.SelectionService;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import dev.buildpali.core.platform.fabric.v1_21_1.command.suggestion.RemapSuggestionProvider;
import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.ArgsService;
import dev.buildpali.core.platform.fabric.v1_21_1.service.BlockUpdates;
import dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.ClipboardEngine;
import dev.buildpali.core.platform.fabric.v1_21_1.service.FeatureScatter;
import dev.buildpali.core.platform.fabric.v1_21_1.service.RegenEngine;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SnowSmoothing;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.command.argument.IdentifierArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen.GenExecutionHelper;
import net.minecraft.command.CommandSource;
import static dev.buildpali.core.platform.fabric.v1_21_1.command.categories.EditCommandExecutors.*;

/**
 * Edit commands - operations that require a selection.
 * Structure: /bp edit <subcommand> ...
 *
 * All commands in this category operate on the player's current selection.
 * Optional {@code box=x1,y1,z1..x2,y2,z2} can override the selection inline.
 */
public final class EditCommands {
    private EditCommands() {}

    /** Options of the terrain operations over the selection: the edit options and {@code edge=} (border fade). */
    private static final java.util.Map<String, dev.buildpali.core.logic.command.syntax.CommandOptions.Kind> TERRAIN_OPTIONS =
        OptionsArgument.declare("mask", dev.buildpali.core.logic.command.syntax.CommandOptions.Kind.VALUE,
            "box", dev.buildpali.core.logic.command.syntax.CommandOptions.Kind.WHOLE,
            "edge", dev.buildpali.core.logic.command.syntax.CommandOptions.Kind.WHOLE);
    /** edit scatter's options: the terrain ones, and cells= (the ground or every cell). */
    private static final java.util.Map<String, dev.buildpali.core.logic.command.syntax.CommandOptions.Kind> SCATTER_OPTIONS =
        OptionsArgument.declare("mask", dev.buildpali.core.logic.command.syntax.CommandOptions.Kind.VALUE,
            "box", dev.buildpali.core.logic.command.syntax.CommandOptions.Kind.WHOLE,
            "edge", dev.buildpali.core.logic.command.syntax.CommandOptions.Kind.WHOLE,
            "cells", dev.buildpali.core.logic.command.syntax.CommandOptions.Kind.VALUE);
    /** edit surface's options: the usual mask and box, and depth= (how many blocks down from the top). */
    private static final java.util.Map<String, dev.buildpali.core.logic.command.syntax.CommandOptions.Kind> SURFACE_OPTIONS =
        OptionsArgument.declare("mask", dev.buildpali.core.logic.command.syntax.CommandOptions.Kind.VALUE,
            "box", dev.buildpali.core.logic.command.syntax.CommandOptions.Kind.WHOLE,
            "depth", dev.buildpali.core.logic.command.syntax.CommandOptions.Kind.WHOLE);

    /** {@code edge=<0..32>} (0 when absent), or -1 after saying the value is wrong. */
    private static int edge(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx,
                            dev.buildpali.core.logic.command.syntax.CommandOptions o) {
        return OptionsArgument.whole(ctx, o, "edge", 0, 0, 32);
    }

    /** Runs {@code terrain <op> <numbers> <edge> [pattern]} over the selection, after reading {@code edge=}. */
    private static int terrain(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx,
                               dev.buildpali.core.logic.command.syntax.CommandOptions o, String op, String numbers, String pattern) {
        int edge = edge(ctx, o);
        if (edge < 0) return 0;
        return executeWithOptions(ctx, "terrain " + op + " " + numbers + " " + edge + (pattern == null ? "" : " " + pattern), o);
    }

    private static int scatter(com.mojang.brigadier.context.CommandContext<ServerCommandSource> ctx,
                               dev.buildpali.core.logic.command.syntax.CommandOptions o, double density) {
        String cells = OptionsArgument.choice(ctx, o, "cells", "ground", TerrainScatter.Cells.words());
        if (cells == null) return 0;
        return terrain(ctx, o, cells.equals("all") ? "scatter all" : "scatter", RatioArgumentType.text(density),
            PatternArgumentType.getPattern(ctx, "pattern"));
    }

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> edit = CommandManager.literal("edit")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.edit", 2))
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "edit"));
        dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen.GenMazeAndShapeCommandHandler.registerMaze(edit);

        var biome = CommandManager.literal("biome")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "biome"));
        biome.then(CommandManager.literal("set")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "biome set"))
            .then(CommandManager.argument("biome", IdentifierArgumentType.identifier())
                .suggests((ctx, builder) -> {
                    try {
                        var world = ctx.getSource().getWorld();
                        var biomeRegistry = world.getRegistryManager().get(RegistryKeys.BIOME);
                        biomeRegistry.getIds().forEach(id -> builder.suggest(id.toString()));
                    } catch (Exception ignored) {}
                    return builder.buildFuture();
                })
                .executes(ctx -> GenExecutionHelper.executeGenerateBiome(ctx, null))));
        edit.then(biome);


        // /bp edit noise <type> [scale] [at=x,y,z]
        var noiseOptions = OptionsArgument.declare("at", CommandOptions.Kind.WHOLE,
            "seed", CommandOptions.Kind.WHOLE, "rng", CommandOptions.Kind.VALUE);
        var noiseValues = java.util.Map.of("rng", new String[]{"java", "splitmix64"});
        edit.then(CommandManager.literal("noise")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "noise"))
            .then(OptionsArgument.attach(
                CommandManager.argument("type", StringArgumentType.word())
                    .suggests((ctx, builder) -> net.minecraft.command.CommandSource.suggestMatching(
                        dev.buildpali.core.logic.edit.NoiseKind.words(), builder))
                    .then(OptionsArgument.attach(CommandManager.argument("scale", DoubleArgumentType.doubleArg(0.01, 100.0)),
                        noiseOptions, noiseValues, (ctx, o) -> EditCommandExecutors.executeNoise(ctx, DoubleArgumentType.getDouble(ctx, "scale"), o))),
                noiseOptions, noiseValues, (ctx, o) -> EditCommandExecutors.executeNoise(ctx, 1.0, o))));

        // ========== SELECTION GENERATORS ==========

        // /bp edit generate <pattern> <expression> [mask=...] [box=...]
        edit.then(CommandManager.literal("generate")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "generate"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(OptionsArgument.attach(
                    CommandManager.argument("expression", ExpressionArgumentType.expression()),
                    OptionsArgument.EDIT, EditCommandExecutors::executeGenerate))));

        // /bp edit ore <pattern> <size 1..64> [count 1..256] [mask=...] [box=...]
        edit.then(CommandManager.literal("ore")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "ore"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(OptionsArgument.attach(
                    CommandManager.argument("size", IntegerArgumentType.integer(1, 64))
                        .then(OptionsArgument.attach(CommandManager.argument("count", IntegerArgumentType.integer(1, 256)),
                            OptionsArgument.EDIT, (ctx, o) -> EditCommandExecutors.executeOre(ctx,
                                IntegerArgumentType.getInteger(ctx, "size"), IntegerArgumentType.getInteger(ctx, "count"), o))),
                    OptionsArgument.EDIT, (ctx, o) -> EditCommandExecutors.executeOre(ctx,
                        IntegerArgumentType.getInteger(ctx, "size"), 1, o)))));

        // /bp edit ores [ground=<mask>] [mask=...] [box=...]: the overworld's ores through ground= (stone and its kin by default)
        var oresOptions = OptionsArgument.declare("ground", CommandOptions.Kind.VALUE,
            "mask", CommandOptions.Kind.VALUE, "box", CommandOptions.Kind.WHOLE);
        edit.then(OptionsArgument.attach(CommandManager.literal("ores"), oresOptions,
            (ctx, o) -> EditCommandExecutors.executeInSelection(ctx,
                o.has("ground") ? "ores " + o.value("ground", "").trim() : "ores", o)));

        // /bp edit caves [density 0..1] [seed=<n>] [mask=...] [box=...]
        var cavesOptions = OptionsArgument.declare("seed", CommandOptions.Kind.WHOLE,
            "mask", CommandOptions.Kind.VALUE, "box", CommandOptions.Kind.WHOLE);
        edit.then(OptionsArgument.attach(CommandManager.literal("caves")
                .then(OptionsArgument.attach(CommandManager.argument("density", RatioArgumentType.ratio()),
                    cavesOptions, (ctx, o) -> EditCommandExecutors.executeCaves(ctx, RatioArgumentType.getRatio(ctx, "density"), o))),
            cavesOptions, (ctx, o) -> EditCommandExecutors.executeCaves(ctx, 0.5, o)));

        // ========== BASIC BLOCK OPERATIONS ==========

        // /bp edit set <pattern> [at=x,y,z] [mask=<mask>] [box=x1,y1,z1..x2,y2,z2]
        edit.then(CommandManager.literal("set")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "set"))
            .then(OptionsArgument.attach(CommandManager.argument("pattern", PatternArgumentType.pattern()),
                OptionsArgument.SET, (ctx, o) -> executeSet(ctx, o))));

        // /bp edit replace <from> <to> [mask=<mask>] [box=...]
        edit.then(CommandManager.literal("replace")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "replace"))
            // /bp edit replace pairs <from> <to> [<from> <to> ...]: several replacements in one pass, first match wins
            .then(CommandManager.literal("pairs")
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "replace pairs"))
                .then(CommandManager.argument("pairs", StringArgumentType.greedyString())
                    .executes(EditCommandExecutors::executeReplacePairs)))
            .then(CommandManager.argument("from", MaskArgumentType.mask())
                .executes(ctx -> executeReplaceNonAir(ctx))
                .then(OptionsArgument.attach(CommandManager.argument("to", PatternArgumentType.pattern()),
                    OptionsArgument.EDIT, (ctx, o) -> executeReplace(ctx, o)))));

        // ========== STRUCTURE EDGES ==========

        // /bp edit walls <pattern> [mask=<mask>] [box=...]
        edit.then(CommandManager.literal("walls")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "walls"))
            .then(OptionsArgument.attach(CommandManager.argument("pattern", PatternArgumentType.pattern()),
                OptionsArgument.EDIT, (ctx, o) -> executeWalls(ctx, o))));

        // /bp edit faces <pattern> [mask=<mask>] [box=...]
        edit.then(CommandManager.literal("faces")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "faces"))
            .then(OptionsArgument.attach(CommandManager.argument("pattern", PatternArgumentType.pattern()),
                OptionsArgument.EDIT, (ctx, o) -> executeFaces(ctx, o))));

        // /bp edit center <pattern> [mask=<mask>] [box=...]
        edit.then(CommandManager.literal("center")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "center"))
            .then(OptionsArgument.attach(CommandManager.argument("pattern", PatternArgumentType.pattern()),
                OptionsArgument.EDIT, (ctx, o) -> executeCenter(ctx, o))));

        // /bp edit line <pattern> [mask=<mask>] [box=...]
        edit.then(CommandManager.literal("line")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "line"))
            .then(OptionsArgument.attach(CommandManager.argument("pattern", PatternArgumentType.pattern()),
                OptionsArgument.EDIT, (ctx, o) -> executeLine(ctx, o))));

        // /bp edit hollow [thickness] [mask=<mask>] [box=<...>]
        edit.then(CommandManager.literal("hollow")
            .executes(ctx -> executeHollow(ctx, 1, CommandOptions.none()))
            .then(OptionsArgument.attach(CommandManager.argument("thickness", IntegerArgumentType.integer(1, 10)),
                OptionsArgument.EDIT, (ctx, o) -> executeHollow(ctx, IntegerArgumentType.getInteger(ctx, "thickness"), o)))
            .then(OptionsArgument.slot(OptionsArgument.EDIT, (ctx, o) -> executeHollow(ctx, 1, o))));

        // ========== TERRAIN EDITING ==========

        // /bp edit smooth [iterations] [mask=<mask>] [box=<...>]
        edit.then(CommandManager.literal("smooth")
            .executes(ctx -> executeSmooth(ctx, 1, CommandOptions.none()))
            .then(OptionsArgument.attach(CommandManager.argument("iterations", IntegerArgumentType.integer(1, 10)),
                OptionsArgument.EDIT, (ctx, o) -> executeSmooth(ctx, IntegerArgumentType.getInteger(ctx, "iterations"), o)))
            .then(OptionsArgument.slot(OptionsArgument.EDIT, (ctx, o) -> executeSmooth(ctx, 1, o))));

        // /bp edit naturalize [mask=<mask>] [box=<...>]
        edit.then(OptionsArgument.attach(CommandManager.literal("naturalize"),
            OptionsArgument.EDIT, (ctx, o) -> executeNaturalize(ctx, o)));

        // /bp edit overlay <pattern> [mask=<mask>] [box=<...>]
        edit.then(CommandManager.literal("overlay")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "overlay"))
            .then(OptionsArgument.attach(CommandManager.argument("pattern", PatternArgumentType.pattern()),
                OptionsArgument.EDIT, (ctx, o) -> executeOverlay(ctx, o))));

        // ========== NATURE EFFECTS ==========

        // /bp edit flora [density] [mask=<mask>] [box=<...>]
        edit.then(CommandManager.literal("flora")
            .executes(ctx -> executeFlora(ctx, 0.1, CommandOptions.none()))
            .then(OptionsArgument.attach(CommandManager.argument("density", RatioArgumentType.ratio()),
                OptionsArgument.EDIT, (ctx, o) -> executeFlora(ctx, RatioArgumentType.getRatio(ctx, "density"), o)))
            .then(OptionsArgument.slot(OptionsArgument.EDIT, (ctx, o) -> executeFlora(ctx, 0.1, o))));

        // /bp edit forest [type] [density] [box=<...>] — WorldEdit's //forest: trees on the selection's ground
        edit.then(CommandManager.literal("forest")
            .executes(ctx -> executeForest(ctx, "tree", 0.05, CommandOptions.none()))
            .then(OptionsArgument.attach(
                CommandManager.argument("type", StringArgumentType.word())
                    .suggests((ctx, builder) -> CommandSource.suggestMatching(
                        FeatureScatter.treeTypes(), builder))
                    .then(OptionsArgument.attach(CommandManager.argument("density", RatioArgumentType.ratio()),
                        OptionsArgument.BOX, (ctx, o) -> executeForest(ctx,
                            StringArgumentType.getString(ctx, "type"),
                            RatioArgumentType.getRatio(ctx, "density"), o))),
                OptionsArgument.BOX, (ctx, o) -> executeForest(ctx, StringArgumentType.getString(ctx, "type"), 0.05, o)))
            .then(OptionsArgument.slot(OptionsArgument.BOX, (ctx, o) -> executeForest(ctx, "tree", 0.05, o))));

        // /bp edit revolve <n|full> — revolves the selection around the player's vertical axis
        edit.then(CommandManager.literal("revolve")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "revolve"))
            .then(CommandManager.argument("count", StringArgumentType.word())
                .suggests((ctx, builder) -> CommandSource.suggestMatching(
                    java.util.List.of("full", "4", "6", "8", "12"), builder))
                .executes(ctx -> executeRevolve(ctx, StringArgumentType.getString(ctx, "count")))));

        // /bp edit green [mask=<mask>] [box=<...>]
        edit.then(OptionsArgument.attach(CommandManager.literal("green"),
            OptionsArgument.EDIT, (ctx, o) -> executeGreen(ctx, o)));

        // /bp edit snow [mask=<mask>] [box=<...>]
        edit.then(OptionsArgument.attach(CommandManager.literal("snow"),
            OptionsArgument.EDIT, (ctx, o) -> executeSnow(ctx, o)));

        // /bp edit thaw [mask=<mask>] [box=<...>]
        edit.then(OptionsArgument.attach(CommandManager.literal("thaw"),
            OptionsArgument.EDIT, (ctx, o) -> executeThaw(ctx, o)));

        // ========== MOVE/STACK ==========

        Map<String, CommandOptions.Kind> moveOpts = OptionsArgument.declare(
            "moveselection", CommandOptions.Kind.BOOLEAN,
            "entities", CommandOptions.Kind.VALUE,
            "skipair", CommandOptions.Kind.BOOLEAN,
            "mask", CommandOptions.Kind.VALUE,
            "box", CommandOptions.Kind.WHOLE);
        Map<String, CommandOptions.Kind> stackOrCloneOpts = OptionsArgument.declare(
            "moveselection", CommandOptions.Kind.BOOLEAN,
            "entities", CommandOptions.Kind.VALUE,
            "mask", CommandOptions.Kind.VALUE,
            "box", CommandOptions.Kind.WHOLE);

        // /bp edit move <amount> [direction] [-s] [-a] [-e] [mask=<mask>] [box=<...>]
        edit.then(CommandManager.literal("move")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "move"))
            .then(CommandManager.argument("amount", IntegerArgumentType.integer(1, 1000))
                .executes(ctx -> executeMove(ctx, IntegerArgumentType.getInteger(ctx, "amount"), DirectionArgumentType.look(ctx), CommandOptions.none()))
                // [moveselection=true|-s] [skipair=true|-a]: -a leaves the selection's air behind
                .then(OptionsArgument.attach(CommandManager.argument("dir", DirectionArgumentType.direction()),
                    moveOpts,
                    (ctx, o) -> executeMove(ctx, IntegerArgumentType.getInteger(ctx, "amount"),
                        DirectionArgumentType.getDirection(ctx, "dir"), o)))
                .then(OptionsArgument.slot(moveOpts,
                    (ctx, o) -> executeMove(ctx, IntegerArgumentType.getInteger(ctx, "amount"), DirectionArgumentType.look(ctx), o)))));

        // /bp edit stack <count> [direction] [moveselection=true|-s] [entities=true|-e] [mask=<mask>] [box=<...>]
        edit.then(CommandManager.literal("stack")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "stack"))
            .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 100))
                .executes(ctx -> executeStack(ctx, IntegerArgumentType.getInteger(ctx, "count"), DirectionArgumentType.look(ctx), CommandOptions.none()))
                .then(OptionsArgument.attach(CommandManager.argument("dir", DirectionArgumentType.direction()),
                    stackOrCloneOpts,
                    (ctx, o) -> executeStack(ctx, IntegerArgumentType.getInteger(ctx, "count"),
                        DirectionArgumentType.getDirection(ctx, "dir"), o)))
                .then(OptionsArgument.slot(stackOrCloneOpts,
                    (ctx, o) -> executeStack(ctx, IntegerArgumentType.getInteger(ctx, "count"), DirectionArgumentType.look(ctx), o)))));

        // /bp edit clone <amount> [direction] [moveselection=true|-s] [entities=true|-e] [mask=<mask>] [box=<...>] — non-destructive
        // to the "amount" (a single copy placed amount blocks along direction, source untouched).
        edit.then(CommandManager.literal("clone")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "clone"))
            .then(CommandManager.argument("amount", IntegerArgumentType.integer(1, 1000))
                .executes(ctx -> executeClone(ctx, IntegerArgumentType.getInteger(ctx, "amount"), DirectionArgumentType.look(ctx), CommandOptions.none()))
                .then(OptionsArgument.attach(CommandManager.argument("dir", DirectionArgumentType.direction()),
                    stackOrCloneOpts,
                    (ctx, o) -> executeClone(ctx, IntegerArgumentType.getInteger(ctx, "amount"),
                        DirectionArgumentType.getDirection(ctx, "dir"), o)))
                .then(OptionsArgument.slot(stackOrCloneOpts,
                    (ctx, o) -> executeClone(ctx, IntegerArgumentType.getInteger(ctx, "amount"), DirectionArgumentType.look(ctx), o)))));

        // /bp edit rotate <angle> [axis] [box=<...>] [displays] — rotate the selection in place about its centre;
        // displays: any angle, each block becoming a display entity turned to its exact place
        var rotateOpts = OptionsArgument.declare("box", CommandOptions.Kind.WHOLE, "displays", CommandOptions.Kind.BOOLEAN);
        edit.then(CommandManager.literal("rotate")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "rotate"))
            .then(CommandManager.argument("angle", DoubleArgumentType.doubleArg(-360, 360))
                .suggests((ctx, builder) -> {
                    builder.suggest("90").suggest("180").suggest("270").suggest("-90");
                    return builder.buildFuture();
                })
                .executes(ctx -> executeInPlaceRotate(ctx, DoubleArgumentType.getDouble(ctx, "angle"), "y", CommandOptions.none()))
                .then(OptionsArgument.attach(CommandManager.argument("axis", AxisArgumentType.axis()),
                    rotateOpts, (ctx, o) -> executeInPlaceRotate(ctx,
                        DoubleArgumentType.getDouble(ctx, "angle"),
                        AxisArgumentType.getAxis(ctx, "axis"), o)))
                .then(OptionsArgument.slot(rotateOpts, (ctx, o) -> executeInPlaceRotate(ctx,
                    DoubleArgumentType.getDouble(ctx, "angle"), "y", o)))));

        // /bp edit distort <size> [amount]: blocks shift up to amount along a smooth noise with bends size long
        edit.then(CommandManager.literal("distort")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "distort"))
            .then(CommandManager.argument("size", IntegerArgumentType.integer(2, 64))
                .executes(ctx -> executeDistort(ctx, 2))
                .then(CommandManager.argument("amount", IntegerArgumentType.integer(1, 8))
                    .executes(ctx -> executeDistort(ctx, IntegerArgumentType.getInteger(ctx, "amount"))))));

        // /bp edit shatter <pieces> [crack]: the selection broken into fragments with cracks crack blocks wide
        edit.then(CommandManager.literal("shatter")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "shatter"))
            .then(CommandManager.argument("pieces", IntegerArgumentType.integer(2, 64))
                .executes(ctx -> executeShatter(ctx, 1))
                .then(CommandManager.argument("crack", IntegerArgumentType.integer(1, 4))
                    .executes(ctx -> executeShatter(ctx, IntegerArgumentType.getInteger(ctx, "crack"))))));

        // /bp edit autoshade <palette> [direction]: blocks shaded by how lit they are, the palette darkest first
        edit.then(CommandManager.literal("autoshade")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "autoshade"))
            .then(CommandManager.argument("palette", PatternArgumentType.pattern())
                .executes(ctx -> executeAutoshade(ctx, "up"))
                .then(CommandManager.argument("light", DirectionArgumentType.direction())
                    .executes(ctx -> executeAutoshade(ctx, DirectionArgumentType.getDirection(ctx, "light"))))));

        // /bp edit flip [axis] [box=<...>]: mirror the selection in place (default: the axis the player looks along)
        edit.then(CommandManager.literal("flip")
            .executes(ctx -> executeInPlaceFlip(ctx, AxisArgumentType.look(ctx), CommandOptions.none()))
            .then(OptionsArgument.attach(CommandManager.argument("axis", AxisArgumentType.axis()),
                OptionsArgument.BOX, (ctx, o) -> executeInPlaceFlip(ctx, AxisArgumentType.getAxis(ctx, "axis"), o)))
            .then(OptionsArgument.slot(OptionsArgument.BOX, (ctx, o) -> executeInPlaceFlip(ctx, AxisArgumentType.look(ctx), o))));

        // /bp edit extrude <amount> [direction] [box=<...>] — push a face out (or carve it in when negative)
        edit.then(CommandManager.literal("extrude")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "extrude"))
            .then(CommandManager.argument("amount", IntegerArgumentType.integer(-64, 64))
                .executes(ctx -> executeExtrude(ctx, IntegerArgumentType.getInteger(ctx, "amount"), DirectionArgumentType.look(ctx), CommandOptions.none()))
                .then(OptionsArgument.attach(CommandManager.argument("dir", DirectionArgumentType.direction()),
                    OptionsArgument.BOX, (ctx, o) -> executeExtrude(ctx,
                        IntegerArgumentType.getInteger(ctx, "amount"),
                        DirectionArgumentType.getDirection(ctx, "dir"), o)))
                .then(OptionsArgument.slot(OptionsArgument.BOX,
                    (ctx, o) -> executeExtrude(ctx, IntegerArgumentType.getInteger(ctx, "amount"), DirectionArgumentType.look(ctx), o)))));

        // /bp edit regenerate [box=<...>]
        edit.then(OptionsArgument.attach(CommandManager.literal("regenerate"),
            OptionsArgument.BOX, EditCommandExecutors::executeRegen));

        // /bp edit surface <pattern> [depth=<n>] [mask=] [box=] - the top depth blocks (1 by default) of each column's
        // ground repainted, as the layer brush does
        edit.then(CommandManager.literal("surface")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "surface"))
            .then(OptionsArgument.attach(CommandManager.argument("pattern", PatternArgumentType.pattern()),
                SURFACE_OPTIONS, (ctx, o) -> {
                    int depth = OptionsArgument.whole(ctx, o, "depth", 1, 1, 32);
                    if (depth < 0) return 0;
                    return executeWithOptions(ctx, "terrain layer " + depth + " " + PatternArgumentType.getPattern(ctx, "pattern"), o);
                })));
        // The terrain brushes' operations over the selection (COMMAND_STRUCTURE_DESIGN 2.9); edge=<n> fades the
        // strength over the last n border columns. gravity is edit fall; pull has no selection form.
        // /bp edit raise|lower <amount> [edge=] [mask=] [box=]
        for (String op : new String[]{"raise", "lower"}) {
            int sign = op.equals("raise") ? 1 : -1;
            edit.then(CommandManager.literal(op)
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", op))
                .then(OptionsArgument.attach(CommandManager.argument("amount", IntegerArgumentType.integer(1, 32)),
                    TERRAIN_OPTIONS, (ctx, o) -> terrain(ctx, o, "raise",
                        String.valueOf(sign * IntegerArgumentType.getInteger(ctx, "amount")), null))));
        }
        // /bp edit flatten <y> [edge=] [mask=] [box=] - each column's ground brought to height y
        edit.then(CommandManager.literal("flatten")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "flatten"))
            .then(OptionsArgument.attach(CommandManager.argument("y", IntegerArgumentType.integer(-4064, 4064)),
                TERRAIN_OPTIONS, (ctx, o) -> terrain(ctx, o, "flatten", String.valueOf(IntegerArgumentType.getInteger(ctx, "y")), null))));
        // /bp edit erode [iterations 1..5] [edge=] [mask=] [box=]
        edit.then(CommandManager.literal("erode")
            .then(OptionsArgument.attach(CommandManager.argument("iterations", IntegerArgumentType.integer(1, 5)),
                TERRAIN_OPTIONS, (ctx, o) -> terrain(ctx, o, "erode", String.valueOf(IntegerArgumentType.getInteger(ctx, "iterations")), null)))
            .then(OptionsArgument.slot(TERRAIN_OPTIONS, (ctx, o) -> terrain(ctx, o, "erode", "1", null)))
            .executes(ctx -> terrain(ctx, CommandOptions.none(), "erode", "1", null)));
        // /bp edit scatter <pattern> [density 0..1] [cells=ground|all] [edge=] [mask=] [box=]
        java.util.Map<String, String[]> cells = java.util.Map.of("cells", TerrainScatter.Cells.words());
        edit.then(CommandManager.literal("scatter")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "scatter"))
            .then(OptionsArgument.attach(CommandManager.argument("pattern", PatternArgumentType.pattern())
                    // before the options: the first that reads the word gets it
                    .then(OptionsArgument.attach(CommandManager.argument("density", RatioArgumentType.ratio()), SCATTER_OPTIONS, cells,
                        (ctx, o) -> scatter(ctx, o, RatioArgumentType.getRatio(ctx, "density")))),
                SCATTER_OPTIONS, cells, (ctx, o) -> scatter(ctx, o, TerrainScatter.DENSITY))));
        // /bp edit morph <erode_faces> <erode_iterations> <grow_faces> <grow_iterations> [mask=] [box=]
        edit.then(CommandManager.literal("morph")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "morph"))
            .then(CommandManager.argument("erode_faces", IntegerArgumentType.integer(1, 6))
                .then(CommandManager.argument("erode_iterations", IntegerArgumentType.integer(0, 10))
                    .then(CommandManager.argument("grow_faces", IntegerArgumentType.integer(1, 6))
                        .then(OptionsArgument.attach(CommandManager.argument("grow_iterations", IntegerArgumentType.integer(0, 10)),
                            OptionsArgument.EDIT, (ctx, o) -> executeWithOptions(ctx, "terrain morph "
                                + IntegerArgumentType.getInteger(ctx, "erode_faces") + " " + IntegerArgumentType.getInteger(ctx, "erode_iterations") + " "
                                + IntegerArgumentType.getInteger(ctx, "grow_faces") + " " + IntegerArgumentType.getInteger(ctx, "grow_iterations"), o)))))));
        // /bp edit fillgaps [mask=] [box=] - one pass that fills hollows and smooths dents, as the fillgaps brush
        edit.then(OptionsArgument.attach(CommandManager.literal("fillgaps"), OptionsArgument.EDIT,
            (ctx, o) -> executeWithOptions(ctx, "terrain fillgaps", o)));
        // /bp edit fall [mask=<mask>] [box=<...>] — FastAsyncWorldEdit's //fall: floating blocks in selection fall
        edit.then(OptionsArgument.attach(CommandManager.literal("fall"),
            OptionsArgument.EDIT, (ctx, o) -> executeWithOptions(ctx, "fall", o)));

        // /bp edit snowsmooth [iterations] [stack] [box=<...>] — WorldEdit's //snowsmooth
        edit.then(CommandManager.literal("snowsmooth")
            .executes(ctx -> executeSnowSmooth(ctx, 1, 1, CommandOptions.none()))
            .then(OptionsArgument.attach(
                CommandManager.argument("iterations", IntegerArgumentType.integer(1, 10))
                    .then(OptionsArgument.attach(CommandManager.argument("stack", IntegerArgumentType.integer(0, 8)),
                        OptionsArgument.BOX, (ctx, o) -> executeSnowSmooth(ctx,
                            IntegerArgumentType.getInteger(ctx, "iterations"),
                            IntegerArgumentType.getInteger(ctx, "stack"), o))),
                OptionsArgument.BOX, (ctx, o) -> executeSnowSmooth(ctx,
                    IntegerArgumentType.getInteger(ctx, "iterations"), 1, o)))
            .then(OptionsArgument.slot(OptionsArgument.BOX, (ctx, o) -> executeSnowSmooth(ctx, 1, 1, o))));

        // /bp edit update [shapes|physics] [box=<...>] — WorldEdit's //update
        edit.then(CommandManager.literal("update")
            .executes(ctx -> executeUpdate(ctx, false, CommandOptions.none()))
            .then(OptionsArgument.attach(CommandManager.literal("shapes"),
                OptionsArgument.BOX, (ctx, o) -> executeUpdate(ctx, false, o)))
            .then(OptionsArgument.attach(CommandManager.literal("physics"),
                OptionsArgument.BOX, (ctx, o) -> executeUpdate(ctx, true, o)))
            .then(OptionsArgument.slot(OptionsArgument.BOX, (ctx, o) -> executeUpdate(ctx, false, o))));

        // /bp edit light <relight|block|sky|clear> [box=<...>]
        var light = CommandManager.literal("light")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "light"));
        light.then(OptionsArgument.attach(CommandManager.literal("relight"),
            OptionsArgument.BOX, EditCommandExecutors::executeLight));
        light.then(CommandManager.literal("block")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "light block"))
            .then(OptionsArgument.attach(CommandManager.argument("level", IntegerArgumentType.integer(0, 15)),
                OptionsArgument.BOX, (ctx, o) -> {
                    BlockPos3i[] box = OptionsArgument.box(ctx, o);
                    return box == OptionsArgument.INVALID_BOX ? 0
                        : UtilSubcommandExecutors.setLight(ctx, false, IntegerArgumentType.getInteger(ctx, "level"), box);
                })));
        light.then(CommandManager.literal("sky")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "light sky"))
            .then(OptionsArgument.attach(CommandManager.argument("level", IntegerArgumentType.integer(0, 15)),
                OptionsArgument.BOX, (ctx, o) -> {
                    BlockPos3i[] box = OptionsArgument.box(ctx, o);
                    return box == OptionsArgument.INVALID_BOX ? 0
                        : UtilSubcommandExecutors.setLight(ctx, true, IntegerArgumentType.getInteger(ctx, "level"), box);
                })));
        light.then(OptionsArgument.attach(CommandManager.literal("clear"),
            OptionsArgument.BOX, (ctx, o) -> {
                BlockPos3i[] box = OptionsArgument.box(ctx, o);
                return box == OptionsArgument.INVALID_BOX ? 0 : UtilSubcommandExecutors.setLight(ctx, null, 0, box);
            }));
        // /bp edit light place <pattern> [side=] [target=] [mount=] [cells=] [preview=] [box=]
        light.then(CommandManager.literal("place")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "light place"))
            .then(OptionsArgument.attach(CommandManager.argument("pattern", PatternArgumentType.pattern()),
                EditCommandExecutors.LIGHT_PLACE, EditCommandExecutors.LIGHT_VALUES, EditCommandExecutors::executeLightPlace)));
        // /bp edit light dark [side=] [target=] [cells=] [box=]
        light.then(OptionsArgument.attach(CommandManager.literal("dark"),
            EditCommandExecutors.LIGHT_DARK, EditCommandExecutors.LIGHT_VALUES, EditCommandExecutors::executeLightDark));
        edit.then(light);

        // ========== SWAP/REMAP ==========

        // /bp edit swap <first> <second> [mask=<mask>] [box=<...>] - 두 블록 종류를 서로 교환
        edit.then(CommandManager.literal("swap")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "swap"))
            .then(CommandManager.argument("first", PatternArgumentType.pattern())
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "swap"))
                .then(OptionsArgument.attach(CommandManager.argument("second", PatternArgumentType.pattern()),
                    OptionsArgument.EDIT, (ctx, o) -> executeSwap(ctx, o)))));

        var materialArgs = OptionsArgument.attach(
                CommandManager.argument("from", PatternArgumentType.pattern())
                    .suggests(RemapSuggestionProvider::suggest)
                    .then(OptionsArgument.attach(
                        CommandManager.argument("to", StringArgumentType.word())
                            .suggests(RemapSuggestionProvider::suggest),
                        OptionsArgument.EDIT, EditCommandExecutors::executeRemapPair)),
                OptionsArgument.EDIT, EditCommandExecutors::executeRemapSingle);
        edit.then(CommandManager.literal("remap")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "remap"))
            .then(CommandManager.literal("material").then(materialArgs))
            .then(CommandManager.literal("form")
                .then(CommandManager.argument("from", StringArgumentType.word())
                    .suggests((ctx, builder) -> CommandSource.suggestMatching(FabricBlockInfo.formNames(), builder))
                    .then(OptionsArgument.attach(CommandManager.argument("to", StringArgumentType.word())
                        .suggests((ctx, builder) -> CommandSource.suggestMatching(FabricBlockInfo.formNames(), builder)),
                        OptionsArgument.EDIT, (ctx, options) -> executeWithOptions(ctx,
                            "remap form " + StringArgumentType.getString(ctx, "from") + " "
                                + StringArgumentType.getString(ctx, "to"), options)))))
            .then(materialArgs));

        // ========== DEFORM ==========

        // /bp edit deform <expression> [raw=true] [origin=true|-o] [mask=<mask>] [box=<...>] - 표현식 기반 영역 변형
        // 예: /bp edit deform "y+=sin(x/5)*3" 또는 /bp edit deform y-=2 raw=true
        edit.then(CommandManager.literal("deform")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "edit", "deform"))
            .then(OptionsArgument.attach(
                CommandManager.argument("expression", ExpressionArgumentType.expression()),
                OptionsArgument.declare(
                    "raw", CommandOptions.Kind.BOOLEAN,
                    "origin", CommandOptions.Kind.BOOLEAN,
                    "mask", CommandOptions.Kind.VALUE,
                    "box", CommandOptions.Kind.WHOLE),
                EditCommandExecutors::executeDeform)));









        // Register the edit category
        parent.then(edit);
    }
}


