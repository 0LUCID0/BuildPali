package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;
import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.core.logic.shape.ShapeTransform;
import dev.buildpali.core.logic.object.ShapeObjectRecipe;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandUtils;
import dev.buildpali.core.platform.fabric.v1_21_1.object.VoxelObjectSessionManager;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeCommandExecutor;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.AxisArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.suggestion.PatternSuggestionProvider;

/**
 * The shapes of /bp generate (sphere, cylinder, pyramid ...), placed at a point, with full argument support.
 * Structure: /bp generate <subcommand> ...
 * Subcommands: sphere, cylinder, pyramid, cone, torus, dome, ellipsoid, circle, cuboid
 * All shapes accept {@code hollow=true} ({@code -h}), {@code mask=<expr>}, and {@code at=x,y,z}; round ones also
 * {@code object=true}, which keeps the shape as an object that turns and scales without loss.
 *
 * <p>Parts: the command tree ({@link #register}); the engine line ({@code executeShape}); keeping a round shape as an
 * object ({@code keepAsObject}); one method per shape.
 */
public final class ShapeCommands {
    /** Shape options plus {@code height=} for the pyramid (its base size is the positional argument). */
    private static final java.util.Map<String, dev.buildpali.core.logic.command.syntax.CommandOptions.Kind> PYRAMID;
    static {
        PYRAMID = new java.util.LinkedHashMap<>(OptionsArgument.SHAPE);
        PYRAMID.put("height", dev.buildpali.core.logic.command.syntax.CommandOptions.Kind.WHOLE);
    }

    private ShapeCommands() {}

    @SuppressWarnings("unused")
    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> shape = parent;

        // ========== SPHERE ==========
        // /bp generate sphere <pattern> <radius> [-h|hollow=true] [mask=<mask>] [at=x,y,z]
        shape.then(CommandManager.literal("sphere")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "generate", "sphere"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "generate", "sphere"))
                .then(OptionsArgument.attach(CommandManager.argument("radius", DoubleArgumentType.doubleArg(0.1, 1000)),
                    OptionsArgument.SHAPE, (ctx, o) -> executeSphere(ctx, o)))));

        // ========== CUBOID ==========
        // /bp generate cuboid <pattern> <width> <height> <depth> [-h|hollow=true] [mask=<mask>] [at=x,y,z]
        shape.then(CommandManager.literal("cuboid")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "generate", "cuboid"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("width", IntegerArgumentType.integer(1, 256))
                    .then(CommandManager.argument("height", dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments.height())
                        .then(OptionsArgument.attach(CommandManager.argument("depth", IntegerArgumentType.integer(1, 256)),
                            OptionsArgument.SHAPE, (ctx, o) -> executeCuboid(ctx, o)))))));

        // ========== CYLINDER ==========
        // /bp generate cylinder <pattern> <radius> <height> [-h|hollow=true] [mask=<mask>] [at=x,y,z]
        shape.then(CommandManager.literal("cylinder")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "generate", "cylinder"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("radius", DoubleArgumentType.doubleArg(0.1, 1000))
                    .then(OptionsArgument.attach(CommandManager.argument("height", dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments.height()),
                        OptionsArgument.SHAPE, (ctx, o) -> executeCylinder(ctx, o))))));

        // ========== PYRAMID ==========
        // /bp generate pyramid <pattern> <size> [-h|hollow=true] [mask=<mask>] [at=x,y,z]
        shape.then(CommandManager.literal("pyramid")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "generate", "pyramid"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(OptionsArgument.attach(CommandManager.argument("size", IntegerArgumentType.integer(1, 500)),
                    PYRAMID, (ctx, o) -> executePyramid(ctx, o)))));

        // ========== CONE ==========
        // /bp generate cone <pattern> <radius> <height> [-h|hollow=true] [mask=<mask>] [at=x,y,z]
        shape.then(CommandManager.literal("cone")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "generate", "cone"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("radius", DoubleArgumentType.doubleArg(0.1, 1000))
                    .then(OptionsArgument.attach(CommandManager.argument("height", dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments.height()),
                        OptionsArgument.SHAPE, (ctx, o) -> executeCone(ctx, o))))));

        // ========== TORUS ==========
        // /bp generate torus <pattern> <major_radius> <minor_radius> [-h|hollow=true] [mask=<mask>] [at=x,y,z]
        shape.then(CommandManager.literal("torus")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "generate", "torus"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("major_radius", DoubleArgumentType.doubleArg(1, 500))
                    .then(OptionsArgument.attach(CommandManager.argument("minor_radius", DoubleArgumentType.doubleArg(0.1, 100)),
                        OptionsArgument.SHAPE, (ctx, o) -> executeTorus(ctx, o))))));

        // ========== DOME ==========
        // /bp generate dome <pattern> <radius> [-h|hollow=true] [mask=<mask>] [at=x,y,z]
        shape.then(CommandManager.literal("dome")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "generate", "dome"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(OptionsArgument.attach(CommandManager.argument("radius", DoubleArgumentType.doubleArg(0.1, 1000)),
                    OptionsArgument.SHAPE, (ctx, o) -> executeDome(ctx, o)))));

        // ========== ELLIPSOID ==========
        // /bp generate ellipsoid <pattern> <rx> <ry> <rz> [-h|hollow=true] [mask=<mask>] [at=x,y,z]
        shape.then(CommandManager.literal("ellipsoid")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "generate", "ellipsoid"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("rx", DoubleArgumentType.doubleArg(0.1, 500))
                    .then(CommandManager.argument("ry", DoubleArgumentType.doubleArg(0.1, 500))
                        .then(OptionsArgument.attach(CommandManager.argument("rz", DoubleArgumentType.doubleArg(0.1, 500)),
                            OptionsArgument.SHAPE, (ctx, o) -> executeEllipsoid(ctx, o)))))));

        // ========== CIRCLE ==========
        // /bp generate circle <pattern> <radius> [x|y|z] [-h|hollow=true] [mask=<mask>] [at=x,y,z]
        var circleRadius = OptionsArgument.attach(
            CommandManager.argument("radius", DoubleArgumentType.doubleArg(0.1, 1000))
                .then(OptionsArgument.attach(CommandManager.argument("axis", AxisArgumentType.axis()),
                    OptionsArgument.SHAPE, (ctx, o) -> executeCircle(ctx, AxisArgumentType.getAxis(ctx, "axis"), o))),
            OptionsArgument.SHAPE, (ctx, o) -> executeCircle(ctx, "y", o));
        shape.then(CommandManager.literal("circle")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "generate", "circle"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(circleRadius)));

    }

    /**
     * A round shape's size argument as a radius: with {@code diameter=true} the number is the width in blocks
     * ({@link BlockSampling#radiusForDiameter}), so an even width such as 10 is possible.
     */
    private static double size(CommandContext<ServerCommandSource> ctx, CommandOptions options, String name) {
        double value = DoubleArgumentType.getDouble(ctx, name);
        return options.flag("diameter") ? BlockSampling.radiusForDiameter(Math.max(1.0, value)) : value;
    }

    // ========== Helper Methods ==========

    private static int executeShape(CommandContext<ServerCommandSource> ctx, String commandPrefix,
                                    CommandOptions options, String params) {
        int[] coords = OptionsArgument.at(ctx, options);
        if (coords == OptionsArgument.INVALID_POS) return 0;
        String cmd = commandPrefix + " " + params;
        if (options.flag("hollow")) cmd += " h";
        if (options.has("height")) {
            String raw = options.value("height", "");
            try {
                int h = Integer.parseInt(raw);
                if (h < 1 || h > 500) throw new NumberFormatException();
                cmd += " height=" + h;
            } catch (NumberFormatException e) {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value",
                    "word", "height=" + raw, "allowed", "1..500"));
                return 0;
            }
        }
        if (options.has("dir")) {
            String dir = OptionsArgument.dir(ctx, options, "up", false);
            if (dir == null) return 0;
            cmd += " dir=" + dir;
        }
        if (options.has("scale")) {
            String raw = options.value("scale", "");
            try {
                ShapeTransform.parseScale(raw);
            } catch (IllegalArgumentException e) {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value",
                    "word", "scale=" + raw, "allowed", ShapeTransform.MIN_SCALE + ".." + ShapeTransform.MAX_SCALE
                        + " (one number, or x,y,z)"));
                return 0;
            }
            cmd += " scale=" + raw;
        }
        return ShapeCommandExecutor.execute(ctx, cmd, coords, options.value("mask", null), null);
    }

    /**
     * A shape through the engine, or with {@code object=true} kept as an object: {@code numbers} and {@code axis} are
     * its recipe (null numbers: the shape has no field and cannot be kept).
     */
    private static int executeGenericShape(CommandContext<ServerCommandSource> ctx, String pattern,
            String commandName, CommandOptions options, String params, java.util.Map<String, Double> numbers, String axis) {
        if (options.flag("object")) {
            if (numbers == null) return refuseObject(ctx);
            return keepAsObject(ctx, pattern, commandName, options, numbers, axis);
        }
        return executeShape(ctx, "shape " + commandName + " " + pattern, options, params);
    }

    private static java.util.Map<String, Double> numbers(Object... kv) {
        java.util.Map<String, Double> m = new java.util.LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], ((Number) kv[i + 1]).doubleValue());
        return m;
    }

    private static int refuseObject(CommandContext<ServerCommandSource> ctx) {
        ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.shape.object_round_only"));
        return 0;
    }

    /**
     * {@code object=true}: the shape is placed as a new shape object (its recipe, not its blocks, is the source), so
     * {@code object rotate} and {@code object scale} re-sample it without loss. One block and no {@code mask=},
     * {@code dir=} or {@code scale=}: the object's own turn and scale replace the last two.
     */
    private static int keepAsObject(CommandContext<ServerCommandSource> ctx, String pattern, String type,
                                    CommandOptions options, java.util.Map<String, Double> numbers, String axis) {
        net.minecraft.server.network.ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        for (String word : new String[]{"mask", "dir", "scale"}) {
            if (options.has(word)) {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.shape.object_option", "word", word + "="));
                return 0;
            }
        }
        if (!CommandUtils.parseBlockPattern(pattern).success()) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.shape.object_one_block", "pattern", pattern));
            return 0;
        }
        String state = pattern.contains(":") ? pattern : "minecraft:" + pattern;
        int[] coords = OptionsArgument.at(ctx, options);
        if (coords == OptionsArgument.INVALID_POS) return 0;
        dev.buildpali.api.world.BlockPos3i centre = coords != null
            ? dev.buildpali.api.world.BlockPos3i.of(coords[0], coords[1], coords[2])
            : dev.buildpali.core.platform.fabric.v1_21_1.service.Placement.resolve(player);
        ShapeObjectRecipe recipe = new ShapeObjectRecipe(type, numbers, options.flag("hollow"), axis, state);
        String id = type + "-" + Long.toString(System.currentTimeMillis(), 36);
        dev.buildpali.api.object.VoxelObject obj = ShapeObjectRecipe.object(id, type, recipe, centre);
        VoxelObjectSessionManager.getInstance().place(player, obj, r ->
            ctx.getSource().sendMessage(BuildPaliCoreFabricMod.msg("msg.shape.object_kept",
                "shape", type, "count", r.placed)));
        return 1;
    }

    // ========== Execute Methods ==========

    private static int executeSphere(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        double radius = size(ctx, options, "radius");
        return executeGenericShape(ctx, pattern, "sphere", options, String.valueOf(radius),
            numbers("radius", radius), null);
    }

    private static int executeCuboid(CommandContext<ServerCommandSource> ctx, CommandOptions options) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        int width = IntegerArgumentType.getInteger(ctx, "width");
        int height = dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments.height(ctx, "height");
        int depth = IntegerArgumentType.getInteger(ctx, "depth");
        if (options.flag("object")) return refuseObject(ctx);
        return executeShape(ctx, "cuboid " + pattern, options, width + " " + height + " " + depth);
    }

    private static int executeCylinder(CommandContext<ServerCommandSource> ctx, CommandOptions options) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        double radius = size(ctx, options, "radius");
        int height = dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments.height(ctx, "height");
        return executeGenericShape(ctx, pattern, "cylinder", options, radius + " " + height,
            numbers("radius", radius, "height", height), "y");
    }

    private static int executePyramid(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        int size = IntegerArgumentType.getInteger(ctx, "size");
        return executeGenericShape(ctx, pattern, "pyramid", options, String.valueOf(size), null, null);
    }

    private static int executeCone(CommandContext<ServerCommandSource> ctx, CommandOptions options) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        double radius = size(ctx, options, "radius");
        int height = dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments.height(ctx, "height");
        return executeGenericShape(ctx, pattern, "cone", options, radius + " " + height,
            numbers("radius", radius, "height", height), "y");
    }

    private static int executeTorus(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        double majorRadius = DoubleArgumentType.getDouble(ctx, "major_radius");
        double minorRadius = size(ctx, options, "minor_radius");
        return executeGenericShape(ctx, pattern, "torus", options, majorRadius + " " + minorRadius,
            numbers("major", majorRadius, "minor", minorRadius), null);
    }

    private static int executeDome(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        double radius = size(ctx, options, "radius");
        return executeGenericShape(ctx, pattern, "dome", options, String.valueOf(radius),
            numbers("radius", radius), "up");
    }

    private static int executeEllipsoid(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        double rx = size(ctx, options, "rx");
        double ry = size(ctx, options, "ry");
        double rz = size(ctx, options, "rz");
        return executeGenericShape(ctx, pattern, "ellipsoid", options, rx + " " + ry + " " + rz,
            numbers("rx", rx, "ry", ry, "rz", rz), null);
    }

    private static int executeCircle(CommandContext<ServerCommandSource> ctx, String axis, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        double radius = size(ctx, options, "radius");
        return executeGenericShape(ctx, pattern, "circle", options, radius + " " + axis,
            numbers("radius", radius), axis);
    }
}