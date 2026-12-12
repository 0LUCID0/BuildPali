package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.MaskArgumentType;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.BrushCommandExecutor;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

import java.util.function.BiFunction;

/**
 * Registers the /bp tool brush command tree (shape, terrain, paint and history brushes) and hands the rarer ones to its helper.
 */
public final class BrushCommands {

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
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 20))
                .executes(BrushCommandExecutor::executeBrushSmooth)
            )
        );

        // /bp tool brush clipboard
        brush.then(CommandManager.literal("clipboard")
            .executes(BrushCommandExecutor::executeBrushClipboard)
        );

        // /bp tool brush apply - 바라보는 블록에 활성 브러시 적용 (WorldEdit 방식)
        brush.then(CommandManager.literal("apply")
            .executes(BrushCommandExecutor::executeBrushApply)
        );

        // unbinding, info and the list are /bp tool none|info|list: they cover brushes and tools alike

        // /bp tool brush mask <mask>
        brush.then(CommandManager.literal("mask")
            .executes(ctx -> BrushCommandExecutor.executeBrushMask(ctx, null))
            .then(CommandManager.argument("mask", MaskArgumentType.mask())
                .executes(ctx -> BrushCommandExecutor.executeBrushMask(ctx, StringArgumentType.getString(ctx, "mask")))
            )
        );

        // /bp tool brush size <size>
        brush.then(CommandManager.literal("size")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "size"))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 100))
                .executes(BrushCommandExecutor::executeBrushSize)
            )
        );

        // ========== ADDITIONAL BRUSHES ==========

        // /bp tool brush gravity [radius]
        addRadiusCommand(brush, "gravity", 1, 20, 5, BrushCommandExecutor::executeBrushGravity);

        // /bp tool brush circle <pattern> [radius] [-f] — FastAsyncWorldEdit's circle brush: a ring (-f a disc) square to your look
        brush.then(CommandManager.literal("circle")
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> BrushBindingHelpers.bindCircle(ctx, 5, false))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                    .executes(ctx -> BrushBindingHelpers.bindCircle(ctx, IntegerArgumentType.getInteger(ctx, "radius"), false))
                    .then(OptionsArgument.slot(OptionsArgument.declare("filled", CommandOptions.Kind.BOOLEAN),
                        (ctx, o) -> BrushBindingHelpers.bindCircle(ctx, IntegerArgumentType.getInteger(ctx, "radius"), o.flag("filled")))))));

        // /bp tool brush extinguish [radius]
        addRadiusCommand(brush, "extinguish", 1, 50, 5, BrushCommandExecutor::executeBrushExtinguish);

        // /bp tool brush raise <radius>
        brush.then(CommandManager.literal("raise")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "raise"))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 20))
                .executes(BrushCommandExecutor::executeBrushRaise)
            )
        );

        // /bp tool brush lower <radius>
        brush.then(CommandManager.literal("lower")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "lower"))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 20))
                .executes(BrushCommandExecutor::executeBrushLower)
            )
        );

        // /bp tool brush flatten <radius> [depth] — levels terrain to the clicked Y
        brush.then(CommandManager.literal("flatten")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "flatten"))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 20))
                .executes(ctx -> BrushCommandExecutor.executeBrushFlatten(ctx, 4))
                .then(CommandManager.argument("depth", IntegerArgumentType.integer(1, 20))
                    .executes(ctx -> BrushCommandExecutor.executeBrushFlatten(ctx,
                        IntegerArgumentType.getInteger(ctx, "depth"))))
            )
        );
        // /bp tool brush cliff <radius> [depth] — FastAsyncWorldEdit's cliff brush ("flatcylinder"): the flatten
        //     brush's cylinder, which levels to the clicked height and leaves a cliff at its edge
        brush.then(CommandManager.literal("cliff")
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 20))
                .executes(ctx -> BrushCommandExecutor.executeBrushFlatten(ctx, 8))
                .then(CommandManager.argument("depth", IntegerArgumentType.integer(1, 20))
                    .executes(ctx -> BrushCommandExecutor.executeBrushFlatten(ctx,
                        IntegerArgumentType.getInteger(ctx, "depth"))))));

        // /bp tool brush snow <radius>
        addRadiusCommand(brush, "snow", 1, 20, 5, BrushCommandExecutor::executeBrushSnow);

        // /bp tool brush line <block>
        brush.then(CommandManager.literal("line")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "line"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(BrushCommandExecutor::executeBrushLine)
            )
        );

        // /bp tool brush set <block> [radius]
        brush.then(CommandManager.literal("set")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "set"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> BrushCommandExecutor.executeBrushSet(ctx, 1))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 50))
                    .executes(ctx -> BrushCommandExecutor.executeBrushSet(ctx, IntegerArgumentType.getInteger(ctx, "radius")))
                )
            )
        );

        // /bp tool brush paint <block> [radius] — surface-only re-skin
        brush.then(CommandManager.literal("paint")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "paint"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> BrushCommandExecutor.executeBrushPaint(ctx, 3))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 20))
                    .executes(ctx -> BrushCommandExecutor.executeBrushPaint(ctx, IntegerArgumentType.getInteger(ctx, "radius")))
                )
            )
        );

        // /bp tool brush butcher [radius]
        addRadiusCommand(brush, "butcher", 1, 100, 5, BrushCommandExecutor::executeBrushButcher);

        // /bp tool brush erosion [radius]
        addRadiusCommand(brush, "erosion", 1, 10, 3, BrushCommandExecutor::executeBrushErosion);

        // /bp tool brush fill [radius] [depth]
        brush.then(CommandManager.literal("fill")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "fill"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 50))
                    .executes(ctx -> BrushCommandExecutor.executeBrushFill(ctx, IntegerArgumentType.getInteger(ctx, "radius"), 1))
                    .then(CommandManager.argument("depth", IntegerArgumentType.integer(1, 256))
                        .executes(ctx -> BrushCommandExecutor.executeBrushFill(ctx,
                            IntegerArgumentType.getInteger(ctx, "radius"),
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
                    .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 20))
                        .executes(BrushCommandExecutor::executeBrushGradient)
                    )
                )
            )
        );

        // /bp tool brush splatter <block> <radius> [strength]
        brush.then(CommandManager.literal("splatter")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "splatter"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 20))
                    .executes(ctx -> BrushCommandExecutor.executeBrushSplatter(ctx, 0.5))
                    .then(CommandManager.argument("strength", DoubleArgumentType.doubleArg(0.1, 1.0))
                        .executes(ctx -> BrushCommandExecutor.executeBrushSplatter(ctx, DoubleArgumentType.getDouble(ctx, "strength")))
                    )
                )
            )
        );

        // ========== BRUSH HISTORY ==========

        // /bp tool brush history
        brush.then(CommandManager.literal("history")
            .executes(BrushCommandExecutor::executeBrushHistoryInfo)
            // /bp tool brush history undo
            .then(CommandManager.literal("undo")
                .executes(BrushCommandExecutor::executeBrushHistoryUndo))
            // /bp tool brush history redo
            .then(CommandManager.literal("redo")
                .executes(BrushCommandExecutor::executeBrushHistoryRedo))
            // /bp tool brush history clear
            .then(CommandManager.literal("clear")
                .executes(BrushCommandExecutor::executeBrushHistoryClear))
        );

        // ========== NEW BRUSHES ==========

        // /bp tool brush noise <type> <radius> [scale]
        brush.then(CommandManager.literal("noise")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "noise"))
            .then(CommandManager.argument("type", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (String t : dev.buildpali.core.logic.edit.NoiseKind.words()) builder.suggest(t);
                    return builder.buildFuture();
                })
                .executes(ctx -> BrushCommandExecutor.executeBrushNoise(ctx,
                        StringArgumentType.getString(ctx, "type"), 5, 1.0))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 30))
                    .executes(ctx -> BrushCommandExecutor.executeBrushNoise(ctx,
                            StringArgumentType.getString(ctx, "type"),
                            IntegerArgumentType.getInteger(ctx, "radius"), 1.0))
                    .then(CommandManager.argument("scale", DoubleArgumentType.doubleArg(0.01, 50.0))
                        .executes(ctx -> BrushCommandExecutor.executeBrushNoise(ctx,
                                StringArgumentType.getString(ctx, "type"),
                                IntegerArgumentType.getInteger(ctx, "radius"),
                                DoubleArgumentType.getDouble(ctx, "scale")))))));

        // /bp tool brush layer <topBlock> [midBlock] [baseBlock] <radius>
        brush.then(CommandManager.literal("layer")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "layer"))
            .then(CommandManager.argument("topBlock", PatternArgumentType.pattern())
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "layer"))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 20))
                    .executes(ctx -> BrushCommandExecutor.executeBrushLayer(ctx,
                            PatternArgumentType.getPattern(ctx, "topBlock"), null, null,
                            IntegerArgumentType.getInteger(ctx, "radius")))
                    .then(CommandManager.argument("midBlock", PatternArgumentType.pattern())
                        .then(CommandManager.argument("baseBlock", PatternArgumentType.pattern())
                            .executes(ctx -> BrushCommandExecutor.executeBrushLayer(ctx,
                                    PatternArgumentType.getPattern(ctx, "topBlock"),
                                    PatternArgumentType.getPattern(ctx, "midBlock"),
                                    PatternArgumentType.getPattern(ctx, "baseBlock"),
                                    IntegerArgumentType.getInteger(ctx, "radius"))))))));

        // /bp tool brush texture <flatBlock> <steepBlock> <radius> [slope]
        brush.then(CommandManager.literal("texture")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "texture"))
            .then(CommandManager.argument("flatBlock", PatternArgumentType.pattern())
                .then(CommandManager.argument("steepBlock", PatternArgumentType.pattern())
                    .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 20))
                        .executes(ctx -> BrushCommandExecutor.executeBrushTexture(ctx,
                                PatternArgumentType.getPattern(ctx, "flatBlock"),
                                PatternArgumentType.getPattern(ctx, "steepBlock"),
                                IntegerArgumentType.getInteger(ctx, "radius"), 0.5))
                        .then(CommandManager.argument("slope", DoubleArgumentType.doubleArg(0.0, 1.0))
                            .executes(ctx -> BrushCommandExecutor.executeBrushTexture(ctx,
                                    PatternArgumentType.getPattern(ctx, "flatBlock"),
                                    PatternArgumentType.getPattern(ctx, "steepBlock"),
                                    IntegerArgumentType.getInteger(ctx, "radius"),
                                    DoubleArgumentType.getDouble(ctx, "slope"))))))));

        // /bp tool brush scatter <block> <radius> [density]
        brush.then(CommandManager.literal("scatter")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "tool brush", "scatter"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 30))
                    .executes(ctx -> BrushCommandExecutor.executeBrushScatter(ctx,
                            PatternArgumentType.getPattern(ctx, "pattern"),
                            IntegerArgumentType.getInteger(ctx, "radius"), 0.3))
                    .then(CommandManager.argument("density", dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments.density())
                        .executes(ctx -> BrushCommandExecutor.executeBrushScatter(ctx,
                                PatternArgumentType.getPattern(ctx, "pattern"),
                                IntegerArgumentType.getInteger(ctx, "radius"),
                                dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments.density(ctx, "density") / 100))))));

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
            .then(CommandManager.argument("radius", DoubleArgumentType.doubleArg(1, 100))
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
            .then(CommandManager.argument("radius", DoubleArgumentType.doubleArg(1, 100))
                .then(CommandManager.argument("height", dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments.height())
                    .executes(ctx -> BrushCommandExecutor.executeBrushCylinder(ctx, false))
                    .then(OptionsArgument.slot(OptionsArgument.HOLLOW, (ctx, o) -> BrushCommandExecutor.executeBrushCylinder(ctx, o.flag("hollow"))))
                )
            )
        );
        brush.then(literal);
    }

    private static void addRadiusCommand(LiteralArgumentBuilder<ServerCommandSource> brush, String literalName,
                                         int min, int max, int defaultRadius,
                                         BiFunction<CommandContext<ServerCommandSource>, Integer, Integer> executor) {
        brush.then(CommandManager.literal(literalName)
            .executes(ctx -> executor.apply(ctx, defaultRadius))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(min, max))
                .executes(ctx -> executor.apply(ctx, IntegerArgumentType.getInteger(ctx, "radius"))))
        );
    }
}
