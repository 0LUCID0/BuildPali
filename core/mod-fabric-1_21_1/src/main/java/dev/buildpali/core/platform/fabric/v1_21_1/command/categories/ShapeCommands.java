package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;
import dev.buildpali.core.logic.shape.ShapeTransform;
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
 * Shape commands with full argument support for tab-completion.
 * Structure: /bp shape <subcommand> ...
 * Subcommands: sphere, cylinder, pyramid, cone, torus, dome, ellipsoid, circle, cuboid
 * All shapes accept {@code hollow=true} ({@code -h}), {@code mask=<expr>}, and {@code at=x,y,z}.
 */
public final class ShapeCommands {
    /** Shape options plus {@code height=} for the pyramid (its base size is the positional argument). */
    private static final java.util.Map<String, dev.buildpali.core.logic.command.syntax.CommandOptions.Kind> PYRAMID;
    static {
        PYRAMID = new java.util.LinkedHashMap<>(OptionsArgument.SHAPE);
        PYRAMID.put("height", dev.buildpali.core.logic.command.syntax.CommandOptions.Kind.VALUE);
    }

    private ShapeCommands() {}

    @SuppressWarnings("unused")
    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> shape = CommandManager.literal("shape")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.shape", 2))
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "shape"));

        // ========== SPHERE ==========
        // /bp shape sphere <pattern> <radius> [-h|hollow=true] [mask=<mask>] [at=x,y,z]
        shape.then(CommandManager.literal("sphere")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "sphere"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "sphere"))
                .then(OptionsArgument.attach(CommandManager.argument("radius", DoubleArgumentType.doubleArg(0.1, 1000)),
                    OptionsArgument.SHAPE, (ctx, o) -> executeSphere(ctx, o)))));

        // ========== CUBOID ==========
        // /bp shape cuboid <pattern> <width> <height> <depth> [-h|hollow=true] [mask=<mask>] [at=x,y,z]
        shape.then(CommandManager.literal("cuboid")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "cuboid"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("width", IntegerArgumentType.integer(1, 256))
                    .then(CommandManager.argument("height", IntegerArgumentType.integer(1, 256))
                        .then(OptionsArgument.attach(CommandManager.argument("depth", IntegerArgumentType.integer(1, 256)),
                            OptionsArgument.SHAPE, (ctx, o) -> executeCuboid(ctx, o)))))));

        // ========== CYLINDER ==========
        // /bp shape cylinder <pattern> <radius> <height> [-h|hollow=true] [mask=<mask>] [at=x,y,z]
        shape.then(CommandManager.literal("cylinder")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "cylinder"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("radius", DoubleArgumentType.doubleArg(0.1, 1000))
                    .then(OptionsArgument.attach(CommandManager.argument("height", IntegerArgumentType.integer(1, 1000)),
                        OptionsArgument.SHAPE, (ctx, o) -> executeCylinder(ctx, o))))));

        // ========== PYRAMID ==========
        // /bp shape pyramid <pattern> <size> [-h|hollow=true] [mask=<mask>] [at=x,y,z]
        shape.then(CommandManager.literal("pyramid")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "pyramid"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(OptionsArgument.attach(CommandManager.argument("size", IntegerArgumentType.integer(1, 500)),
                    PYRAMID, (ctx, o) -> executePyramid(ctx, o)))));

        // ========== CONE ==========
        // /bp shape cone <pattern> <radius> <height> [-h|hollow=true] [mask=<mask>] [at=x,y,z]
        shape.then(CommandManager.literal("cone")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "cone"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("radius", DoubleArgumentType.doubleArg(0.1, 1000))
                    .then(OptionsArgument.attach(CommandManager.argument("height", IntegerArgumentType.integer(1, 1000)),
                        OptionsArgument.SHAPE, (ctx, o) -> executeCone(ctx, o))))));

        // ========== TORUS ==========
        // /bp shape torus <pattern> <majorRadius> <minorRadius> [-h|hollow=true] [mask=<mask>] [at=x,y,z]
        shape.then(CommandManager.literal("torus")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "torus"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("majorRadius", DoubleArgumentType.doubleArg(1, 500))
                    .then(OptionsArgument.attach(CommandManager.argument("minorRadius", DoubleArgumentType.doubleArg(0.1, 100)),
                        OptionsArgument.SHAPE, (ctx, o) -> executeTorus(ctx, o))))));

        // ========== DOME ==========
        // /bp shape dome <pattern> <radius> [-h|hollow=true] [mask=<mask>] [at=x,y,z]
        shape.then(CommandManager.literal("dome")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "dome"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(OptionsArgument.attach(CommandManager.argument("radius", DoubleArgumentType.doubleArg(0.1, 1000)),
                    OptionsArgument.SHAPE, (ctx, o) -> executeDome(ctx, o)))));

        // ========== ELLIPSOID ==========
        // /bp shape ellipsoid <pattern> <rx> <ry> <rz> [-h|hollow=true] [mask=<mask>] [at=x,y,z]
        shape.then(CommandManager.literal("ellipsoid")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "ellipsoid"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(CommandManager.argument("rx", DoubleArgumentType.doubleArg(0.1, 500))
                    .then(CommandManager.argument("ry", DoubleArgumentType.doubleArg(0.1, 500))
                        .then(OptionsArgument.attach(CommandManager.argument("rz", DoubleArgumentType.doubleArg(0.1, 500)),
                            OptionsArgument.SHAPE, (ctx, o) -> executeEllipsoid(ctx, o)))))));

        // ========== CIRCLE ==========
        // /bp shape circle <pattern> <radius> [x|y|z] [-h|hollow=true] [mask=<mask>] [at=x,y,z]
        var circleRadius = OptionsArgument.attach(
            CommandManager.argument("radius", DoubleArgumentType.doubleArg(0.1, 1000))
                .then(OptionsArgument.attach(CommandManager.argument("axis", AxisArgumentType.axis()),
                    OptionsArgument.SHAPE, (ctx, o) -> executeCircle(ctx, AxisArgumentType.getAxis(ctx, "axis"), o))),
            OptionsArgument.SHAPE, (ctx, o) -> executeCircle(ctx, "y", o));
        shape.then(CommandManager.literal("circle")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "shape", "circle"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .suggests(PatternSuggestionProvider::suggestPattern)
                .then(circleRadius)));

        parent.then(shape);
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
            String dir = shapeDirection(ctx.getSource(), options.value("dir", ""));
            if (dir == null) {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value",
                    "word", "dir=" + options.value("dir", ""), "allowed", "up, down, north, south, east, west, me"));
                return 0;
            }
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

    /** A {@code dir=} word as one of the six directions; {@code me} is where the player looks. Null when unknown. */
    static String shapeDirection(ServerCommandSource source, String raw) {
        String d = raw.toLowerCase(java.util.Locale.ROOT);
        switch (d) {
            case "u": return "up";
            case "d": return "down";
            case "n": return "north";
            case "s": return "south";
            case "e": return "east";
            case "w": return "west";
            case "me": {
                var player = source.getPlayer();
                if (player == null) return null;
                return dev.buildpali.core.logic.type.Direction.fromLook(player.getYaw(), player.getPitch()).word();
            }
            default: return ShapeTransform.DIRECTIONS.contains(d) ? d : null;
        }
    }

    private static int executeGenericShape(CommandContext<ServerCommandSource> ctx, String pattern,
            String commandName, CommandOptions options, String params) {
        return executeShape(ctx, "shape " + commandName + " " + pattern, options, params);
    }

    // ========== Execute Methods ==========

    private static int executeSphere(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        double radius = DoubleArgumentType.getDouble(ctx, "radius");
        return executeGenericShape(ctx, pattern, "sphere", options, String.valueOf(radius));
    }

    private static int executeCuboid(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        int width = IntegerArgumentType.getInteger(ctx, "width");
        int height = IntegerArgumentType.getInteger(ctx, "height");
        int depth = IntegerArgumentType.getInteger(ctx, "depth");
        return executeShape(ctx, "cuboid " + pattern, options, width + " " + height + " " + depth);
    }

    private static int executeCylinder(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        double radius = DoubleArgumentType.getDouble(ctx, "radius");
        int height = IntegerArgumentType.getInteger(ctx, "height");
        return executeGenericShape(ctx, pattern, "cylinder", options, radius + " " + height);
    }

    private static int executePyramid(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        int size = IntegerArgumentType.getInteger(ctx, "size");
        return executeGenericShape(ctx, pattern, "pyramid", options, String.valueOf(size));
    }

    private static int executeCone(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        double radius = DoubleArgumentType.getDouble(ctx, "radius");
        int height = IntegerArgumentType.getInteger(ctx, "height");
        return executeGenericShape(ctx, pattern, "cone", options, radius + " " + height);
    }

    private static int executeTorus(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        double majorRadius = DoubleArgumentType.getDouble(ctx, "majorRadius");
        double minorRadius = DoubleArgumentType.getDouble(ctx, "minorRadius");
        return executeGenericShape(ctx, pattern, "torus", options, majorRadius + " " + minorRadius);
    }

    private static int executeDome(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        double radius = DoubleArgumentType.getDouble(ctx, "radius");
        return executeGenericShape(ctx, pattern, "dome", options, String.valueOf(radius));
    }

    private static int executeEllipsoid(CommandContext<ServerCommandSource> ctx, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        double rx = DoubleArgumentType.getDouble(ctx, "rx");
        double ry = DoubleArgumentType.getDouble(ctx, "ry");
        double rz = DoubleArgumentType.getDouble(ctx, "rz");
        return executeGenericShape(ctx, pattern, "ellipsoid", options, rx + " " + ry + " " + rz);
    }

    private static int executeCircle(CommandContext<ServerCommandSource> ctx, String axis, CommandOptions options) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        double radius = DoubleArgumentType.getDouble(ctx, "radius");
        return executeGenericShape(ctx, pattern, "circle", options, radius + " " + axis);
    }
}