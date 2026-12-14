package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.MaskArgumentType;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.BrushCommandExecutor;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

/**
 * Registers the /bp tool brush command tree (shape, terrain, paint and special brushes) and hands the rarer ones to its helper.
 */
public final class BrushCommands {

    @FunctionalInterface
    private interface RadiusExec {
        int run(CommandContext<ServerCommandSource> ctx, int radius) throws CommandSyntaxException;
    }

    private BrushCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> parent, CommandDispatcher<ServerCommandSource> dispatcher) {
        assert dispatcher != null;
        LiteralArgumentBuilder<ServerCommandSource> brush = CommandManager.literal("brush")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.brush", 2))
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "tool brush"));

        // /bp tool brush sphere <pattern> <radius> [-h]
        addSphereCommand(brush, "sphere", true);

        // /bp tool brush cylinder <pattern> <radius> <height> [-h]
        addCylinderCommand(brush, "cylinder", true);

        // /bp tool brush smooth <radius>
        brush.then(CommandManager.literal("smooth")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "smooth"))
            .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                .executes(BrushCommandExecutor::executeBrushSmooth)
            )
        );

        // /bp tool brush clipboard
        brush.then(CommandManager.literal("clipboard")
            .executes(BrushCommandExecutor::executeBrushClipboard)
        );

        // ========== ADDITIONAL BRUSHES ==========

        // /bp tool brush gravity [radius]
        addBrushRadiusCommand(brush, "gravity", 5, BrushCommandExecutor::executeBrushGravity);

        // /bp tool brush circle <pattern> [radius] [-f]
        brush.then(CommandManager.literal("circle")
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> BrushBindingHelpers.bindCircle(ctx, 5, false))
                .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                    .executes(ctx -> BrushBindingHelpers.bindCircle(ctx, NumberArguments.brushRadius(ctx, "radius"), false))
                    .then(OptionsArgument.slot(OptionsArgument.declare("filled", CommandOptions.Kind.BOOLEAN),
                        (ctx, o) -> BrushBindingHelpers.bindCircle(ctx, NumberArguments.brushRadius(ctx, "radius"), o.flag("filled")))))));

        // /bp tool brush extinguish [radius]
        addBrushRadiusCommand(brush, "extinguish", 5, BrushCommandExecutor::executeBrushExtinguish);

        // /bp tool brush raise <radius>
        brush.then(CommandManager.literal("raise")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "raise"))
            .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                .executes(BrushCommandExecutor::executeBrushRaise)
            )
        );

        // /bp tool brush lower <radius>
        brush.then(CommandManager.literal("lower")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "lower"))
            .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                .executes(BrushCommandExecutor::executeBrushLower)
            )
        );

        // /bp tool brush flatten <radius> [depth] — levels terrain to the clicked Y
        brush.then(CommandManager.literal("flatten")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "flatten"))
            .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                .executes(ctx -> BrushCommandExecutor.executeBrushFlatten(ctx, 4))
                .then(CommandManager.argument("depth", IntegerArgumentType.integer(1, 20))
                    .executes(ctx -> BrushCommandExecutor.executeBrushFlatten(ctx,
                        IntegerArgumentType.getInteger(ctx, "depth"))))
            )
        );
        // /bp tool brush cliff <radius> [depth]
        brush.then(CommandManager.literal("cliff")
            .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                .executes(ctx -> BrushCommandExecutor.executeBrushFlatten(ctx, 8))
                .then(CommandManager.argument("depth", IntegerArgumentType.integer(1, 20))
                    .executes(ctx -> BrushCommandExecutor.executeBrushFlatten(ctx,
                        IntegerArgumentType.getInteger(ctx, "depth"))))));

        // /bp tool brush snow [radius]
        addBrushRadiusCommand(brush, "snow", 5, BrushCommandExecutor::executeBrushSnow);

        // /bp tool brush line <pattern>
        brush.then(CommandManager.literal("line")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "line"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(BrushCommandExecutor::executeBrushLine)
            )
        );

        // /bp tool brush set <pattern> [radius]
        brush.then(CommandManager.literal("set")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "set"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> BrushCommandExecutor.executeBrushSet(ctx, 1))
                .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                    .executes(ctx -> BrushCommandExecutor.executeBrushSet(ctx, NumberArguments.brushRadius(ctx, "radius")))
                )
            )
        );

        // /bp tool brush paint <pattern> [radius] — surface-only re-skin
        brush.then(CommandManager.literal("paint")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "paint"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> BrushCommandExecutor.executeBrushPaint(ctx, 3))
                .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                    .executes(ctx -> BrushCommandExecutor.executeBrushPaint(ctx, NumberArguments.brushRadius(ctx, "radius")))
                )
            )
        );

        // /bp tool brush butcher [radius] — search radius
        brush.then(CommandManager.literal("butcher")
            .executes(ctx -> BrushCommandExecutor.executeBrushButcher(ctx, 5))
            .then(CommandManager.argument("radius", NumberArguments.searchRadius())
                .executes(ctx -> BrushCommandExecutor.executeBrushButcher(ctx, NumberArguments.searchRadius(ctx, "radius")))));

        // /bp tool brush erode [radius]
        addBrushRadiusCommand(brush, "erode", 3, BrushCommandExecutor::executeBrushErosion);

        // /bp tool brush fill <pattern> <radius> [depth]
        brush.then(CommandManager.literal("fill")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "fill"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                    .executes(ctx -> BrushCommandExecutor.executeBrushFill(ctx, NumberArguments.brushRadius(ctx, "radius"), 1))
                    .then(CommandManager.argument("depth", IntegerArgumentType.integer(1, 256))
                        .executes(ctx -> BrushCommandExecutor.executeBrushFill(ctx,
                            NumberArguments.brushRadius(ctx, "radius"),
                            IntegerArgumentType.getInteger(ctx, "depth")))
                    )
                )
            )
        );

        // /bp tool brush gradient <innerBlock> <outerBlock> <radius>
        brush.then(CommandManager.literal("gradient")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "gradient"))
            .then(CommandManager.argument("innerBlock", PatternArgumentType.pattern())
                .then(CommandManager.argument("outerBlock", PatternArgumentType.pattern())
                    .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                        .executes(BrushCommandExecutor::executeBrushGradient)
                    )
                )
            )
        );

        // /bp tool brush splatter <pattern> <radius> [strength]
        brush.then(CommandManager.literal("splatter")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "splatter"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                    .executes(ctx -> BrushCommandExecutor.executeBrushSplatter(ctx, 0.5))
                    .then(CommandManager.argument("strength", DoubleArgumentType.doubleArg(0.1, 1.0))
                        .executes(ctx -> BrushCommandExecutor.executeBrushSplatter(ctx, DoubleArgumentType.getDouble(ctx, "strength")))
                    )
                )
            )
        );

        // ========== NEW BRUSHES ==========

        // /bp tool brush noise <type> [radius] [scale]
        brush.then(CommandManager.literal("noise")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "noise"))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (String t : dev.buildpali.core.logic.edit.NoiseKind.words()) builder.suggest(t);
                    return builder.buildFuture();
                })
                .executes(ctx -> BrushCommandExecutor.executeBrushNoise(ctx,
                        StringArgumentType.getString(ctx, "type"), 5, 1.0))
                .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                    .executes(ctx -> BrushCommandExecutor.executeBrushNoise(ctx,
                            StringArgumentType.getString(ctx, "type"),
                            NumberArguments.brushRadius(ctx, "radius"), 1.0))
                    .then(CommandManager.argument("scale", DoubleArgumentType.doubleArg(0.01, 50.0))
                        .executes(ctx -> BrushCommandExecutor.executeBrushNoise(ctx,
                                StringArgumentType.getString(ctx, "type"),
                                NumberArguments.brushRadius(ctx, "radius"),
                                DoubleArgumentType.getDouble(ctx, "scale")))))));

        // /bp tool brush layer <topBlock> [radius] [mid=<pattern>] [base=<pattern>]
        var layerOpts = OptionsArgument.declare("mid", CommandOptions.Kind.VALUE, "base", CommandOptions.Kind.VALUE);
        brush.then(CommandManager.literal("layer")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "layer"))
            .then(CommandManager.argument("topBlock", PatternArgumentType.pattern())
                .executes(ctx -> BrushCommandExecutor.executeBrushLayer(ctx,
                    PatternArgumentType.getPattern(ctx, "topBlock"), null, null, 5))
                .then(OptionsArgument.attach(
                    CommandManager.argument("radius", NumberArguments.brushRadius()),
                    layerOpts,
                    (ctx, o) -> BrushCommandExecutor.executeBrushLayer(ctx,
                        PatternArgumentType.getPattern(ctx, "topBlock"),
                        o.value("mid", null), o.value("base", null),
                        NumberArguments.brushRadius(ctx, "radius"))))
                .then(OptionsArgument.slot(layerOpts,
                    (ctx, o) -> BrushCommandExecutor.executeBrushLayer(ctx,
                        PatternArgumentType.getPattern(ctx, "topBlock"),
                        o.value("mid", null), o.value("base", null), 5)))));

        // /bp tool brush texture <flatBlock> <steepBlock> <radius> [slope]
        brush.then(CommandManager.literal("texture")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "texture"))
            .then(CommandManager.argument("flatBlock", PatternArgumentType.pattern())
                .then(CommandManager.argument("steepBlock", PatternArgumentType.pattern())
                    .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                        .executes(ctx -> BrushCommandExecutor.executeBrushTexture(ctx,
                                PatternArgumentType.getPattern(ctx, "flatBlock"),
                                PatternArgumentType.getPattern(ctx, "steepBlock"),
                                NumberArguments.brushRadius(ctx, "radius"), 0.5))
                        .then(CommandManager.argument("slope", DoubleArgumentType.doubleArg(0.0, 1.0))
                            .executes(ctx -> BrushCommandExecutor.executeBrushTexture(ctx,
                                    PatternArgumentType.getPattern(ctx, "flatBlock"),
                                    PatternArgumentType.getPattern(ctx, "steepBlock"),
                                    NumberArguments.brushRadius(ctx, "radius"),
                                    DoubleArgumentType.getDouble(ctx, "slope"))))))));

        // /bp tool brush scatter <pattern> <radius> [density]
        brush.then(CommandManager.literal("scatter")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "scatter"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                    .executes(ctx -> BrushCommandExecutor.executeBrushScatter(ctx,
                            PatternArgumentType.getPattern(ctx, "pattern"),
                            NumberArguments.brushRadius(ctx, "radius"), 0.3))
                    .then(CommandManager.argument("density", NumberArguments.density())
                        .executes(ctx -> BrushCommandExecutor.executeBrushScatter(ctx,
                                PatternArgumentType.getPattern(ctx, "pattern"),
                                NumberArguments.brushRadius(ctx, "radius"),
                                NumberArguments.density(ctx, "density") / 100))))));

        // Delegate to advanced / procedural brush commands
        BrushAdvancedCommands.register(brush, dispatcher);

        parent.then(brush);
    }

    private static void addSphereCommand(LiteralArgumentBuilder<ServerCommandSource> brush, String literalName, boolean includeHelp) {
        LiteralArgumentBuilder<ServerCommandSource> literal = CommandManager.literal(literalName);
        if (includeHelp) {
            literal = literal.executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "sphere"));
        }

        literal.then(CommandManager.argument("pattern", PatternArgumentType.pattern())
            .then(CommandManager.argument("radius", NumberArguments.brushRadiusDouble())
                .executes(ctx -> BrushCommandExecutor.executeBrushSphere(ctx, false))
                .then(OptionsArgument.slot(OptionsArgument.HOLLOW, (ctx, o) -> BrushCommandExecutor.executeBrushSphere(ctx, o.flag("hollow"))))
            )
        );
        brush.then(literal);
    }

    private static void addCylinderCommand(LiteralArgumentBuilder<ServerCommandSource> brush, String literalName, boolean includeHelp) {
        LiteralArgumentBuilder<ServerCommandSource> literal = CommandManager.literal(literalName);
        if (includeHelp) {
            literal = literal.executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "cylinder"));
        }

        literal.then(CommandManager.argument("pattern", PatternArgumentType.pattern())
            .then(CommandManager.argument("radius", NumberArguments.brushRadiusDouble())
                .then(CommandManager.argument("height", NumberArguments.height())
                    .executes(ctx -> BrushCommandExecutor.executeBrushCylinder(ctx, false))
                    .then(OptionsArgument.slot(OptionsArgument.HOLLOW, (ctx, o) -> BrushCommandExecutor.executeBrushCylinder(ctx, o.flag("hollow"))))
                )
            )
        );
        brush.then(literal);
    }

    private static void addBrushRadiusCommand(LiteralArgumentBuilder<ServerCommandSource> brush, String literalName,
                                              int defaultRadius, RadiusExec executor) {
        brush.then(CommandManager.literal(literalName)
            .executes(ctx -> executor.run(ctx, defaultRadius))
            .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                .executes(ctx -> executor.run(ctx, NumberArguments.brushRadius(ctx, "radius"))))
        );
    }
}
