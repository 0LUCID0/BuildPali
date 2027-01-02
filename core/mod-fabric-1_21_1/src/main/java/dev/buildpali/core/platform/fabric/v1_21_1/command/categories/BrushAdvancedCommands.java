package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import dev.buildpali.core.logic.edit.paint.BlockPicture;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.RatioArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.MaskArgumentType;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.logic.command.syntax.BrushCommandText;
import dev.buildpali.core.logic.brush.DeformBrush;
import dev.buildpali.core.logic.brush.MorphBrush;
import dev.buildpali.core.logic.brush.SnowSmoothBrush;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.ExpressionArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.CommandBrush;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ScatterClipboardBrush;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.PullBrush;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.StructureBrush;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SweepBrush;
import dev.buildpali.core.platform.fabric.v1_21_1.service.brush.BrushRecipes;
import dev.buildpali.core.platform.fabric.v1_21_1.service.Heightmaps;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import java.util.concurrent.CompletableFuture;

/**
 * Registers the less common /bp tool brush subcommands and /bp custom brush saved-recipe management.
 */
final class BrushAdvancedCommands {

    private BrushAdvancedCommands() {}

    static void registerCustom(LiteralArgumentBuilder<ServerCommandSource> custom) {
        // /bp custom brush save <name> | load <name> | list
        LiteralArgumentBuilder<ServerCommandSource> brush = CommandManager.literal("brush")
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "custom brush"));
        brush.then(CommandManager.literal("save")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .executes(ctx -> BrushBindingHelpers.saveBrush(ctx, StringArgumentType.getString(ctx, "name")))));
        brush.then(CommandManager.literal("load")
            .then(CommandManager.argument("name", StringArgumentType.word())
                .suggests((ctx, b) -> {
                    BrushRecipes.saved().keySet().forEach(b::suggest);
                    return b.buildFuture();
                })
                .executes(ctx -> BrushBindingHelpers.loadBrush(ctx, StringArgumentType.getString(ctx, "name")))));
        brush.then(CommandManager.literal("list")
            .executes(BrushBindingHelpers::listSavedBrushes));
        custom.then(brush);
    }

    static void register(LiteralArgumentBuilder<ServerCommandSource> brush, CommandDispatcher<ServerCommandSource> dispatcher) {

        // /bp tool brush item <item> [radius] [density] [dir=]
        brush.then(CommandManager.literal("item")
            .then(CommandManager.argument("item", IdentifierArgumentType.identifier())
                .suggests((ctx, b) -> CommandSource.suggestIdentifiers(Registries.ITEM.getIds(), b))
                .executes(ctx -> BrushBindingHelpers.bindItem(ctx, 2, 100, "up"))
                .then(CommandManager.argument("radius", NumberArguments.strokeRadius())
                    .executes(ctx -> BrushBindingHelpers.bindItem(ctx, IntegerArgumentType.getInteger(ctx, "radius"), 100, "up"))
                    .then(CommandManager.argument("density", RatioArgumentType.ratio())
                        .executes(ctx -> BrushBindingHelpers.bindItem(ctx, IntegerArgumentType.getInteger(ctx, "radius"),
                            RatioArgumentType.getPercent(ctx, "density"), "up"))
                        .then(OptionsArgument.slot(
                            OptionsArgument.declare(
                                "dir", CommandOptions.Kind.VALUE),
                            java.util.Map.of("dir", dev.buildpali.core.logic.type.Direction.SET.canonicalWords().toArray(new String[0])),
                            (ctx, o) -> {
                                String dir = OptionsArgument.dir(ctx, o, "up", false);
                                return dir == null ? 0 : BrushBindingHelpers.bindItem(ctx, IntegerArgumentType.getInteger(ctx, "radius"),
                                    RatioArgumentType.getPercent(ctx, "density"), dir);
                            }))))));

        // /bp tool brush shatter [pattern] [radius] [pieces]
        brush.then(CommandManager.literal("shatter")
            .executes(ctx -> BrushBindingHelpers.bindShatter(ctx, "air", 10, 10))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> BrushBindingHelpers.bindShatter(ctx, PatternArgumentType.getPattern(ctx, "pattern"), 10, 10))
                .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                    .executes(ctx -> BrushBindingHelpers.bindShatter(ctx, PatternArgumentType.getPattern(ctx, "pattern"),
                        NumberArguments.brushRadius(ctx, "radius"), 10))
                    .then(CommandManager.argument("pieces", IntegerArgumentType.integer(2, 64))
                        .executes(ctx -> BrushBindingHelpers.bindShatter(ctx, PatternArgumentType.getPattern(ctx, "pattern"),
                            NumberArguments.brushRadius(ctx, "radius"), IntegerArgumentType.getInteger(ctx, "pieces")))))));

        // /bp tool brush image <file> [radius] [dither=none|blue|bayer|diffuse] [palette=<mask>]
        var imageOptions = OptionsArgument.declare("dither", CommandOptions.Kind.VALUE, "palette", CommandOptions.Kind.VALUE);
        var imageValues = java.util.Map.of("dither", BlockPicture.Mixing.words());
        brush.then(CommandManager.literal("image")
            .then(CommandManager.argument("file", StringArgumentType.word())
                .suggests((ctx, b) -> {
                    Heightmaps.list().forEach(b::suggest);
                    return b.buildFuture();
                })
                .executes(ctx -> BrushBindingHelpers.bindImage(ctx, 5, CommandOptions.none()))
                .then(OptionsArgument.attach(CommandManager.argument("radius", NumberArguments.brushRadius()), imageOptions, imageValues,
                    (ctx, o) -> BrushBindingHelpers.bindImage(ctx, NumberArguments.brushRadius(ctx, "radius"), o)))
                .then(OptionsArgument.slot(imageOptions, imageValues, (ctx, o) -> BrushBindingHelpers.bindImage(ctx, 5, o)))));

        // /bp tool brush sweep [count]
        brush.then(CommandManager.literal("sweep")
            .executes(ctx -> ProceduralBrushHandler.bindSimple(ctx,
                new SweepBrush(-1)))
            .then(CommandManager.argument("count", IntegerArgumentType.integer(1, 1000))
                .executes(ctx -> ProceduralBrushHandler.bindSimple(ctx,
                    new SweepBrush(IntegerArgumentType.getInteger(ctx, "count"))))));

        // /bp tool brush surfacespline <pattern> [radius] [tension]
        brush.then(CommandManager.literal("surfacespline")
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> BrushBindingHelpers.bindSurfaceSpline(ctx, 0, 0.5))
                .then(CommandManager.argument("radius", NumberArguments.strokeRadius())
                    .executes(ctx -> BrushBindingHelpers.bindSurfaceSpline(ctx, IntegerArgumentType.getInteger(ctx, "radius"), 0.5))
                    .then(CommandManager.argument("tension", RatioArgumentType.ratio())
                        .executes(ctx -> BrushBindingHelpers.bindSurfaceSpline(ctx, IntegerArgumentType.getInteger(ctx, "radius"),
                            RatioArgumentType.getRatio(ctx, "tension")))))));

        // /bp tool brush spline <pattern> [size]
        brush.then(CommandManager.literal("spline")
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> BrushBindingHelpers.bindSpline(ctx, 25))
                .then(CommandManager.argument("size", IntegerArgumentType.integer(0, 64))
                    .executes(ctx -> BrushBindingHelpers.bindSpline(ctx, IntegerArgumentType.getInteger(ctx, "size"))))));

        // /bp tool brush catenary <pattern> [slack] [radius] [-h] [style=rope|chain]
        brush.then(CommandManager.literal("catenary")
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> BrushBindingHelpers.bindCatenary(ctx, 1.2, 0, ""))
                .then(CommandManager.argument("slack", DoubleArgumentType.doubleArg(1, 10))
                    .executes(ctx -> BrushBindingHelpers.bindCatenary(ctx, DoubleArgumentType.getDouble(ctx, "slack"), 0, ""))
                    .then(CommandManager.argument("radius", NumberArguments.strokeRadius())
                        .executes(ctx -> BrushBindingHelpers.bindCatenary(ctx, DoubleArgumentType.getDouble(ctx, "slack"),
                            IntegerArgumentType.getInteger(ctx, "radius"), ""))
                        // [hollow=true|-h] [style=rope|chain]
                        .then(OptionsArgument.slot(OptionsArgument.declare("hollow", CommandOptions.Kind.BOOLEAN,
                                "style", CommandOptions.Kind.VALUE),
                            java.util.Map.of("style", new String[]{"rope", "chain"}),
                            (ctx, o) -> {
                                String style = OptionsArgument.choice(ctx, o, "style", "rope", "rope", "chain");
                                if (style == null) return 0;
                                String flags = (o.flag("hollow") ? "h" : "") + (style.equals("chain") ? "s" : "");
                                return BrushBindingHelpers.bindCatenary(ctx, DoubleArgumentType.getDouble(ctx, "slack"),
                                    IntegerArgumentType.getInteger(ctx, "radius"), flags.isEmpty() ? "" : "-" + flags);
                            }))))));

        // /bp tool brush stencil <pattern> <image> [radius] [onlywhite=true]
        brush.then(CommandManager.literal("stencil")
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(CommandManager.argument("image", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        Heightmaps.list().forEach(builder::suggest);
                        return builder.buildFuture();
                    })
                    .executes(ctx -> BrushBindingHelpers.bindStencil(ctx, 5, false))
                    .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                        .executes(ctx -> BrushBindingHelpers.bindStencil(ctx, NumberArguments.brushRadius(ctx, "radius"), false))
                        .then(OptionsArgument.slot(OptionsArgument.declare("onlywhite", CommandOptions.Kind.BOOLEAN),
                            (ctx, o) -> BrushBindingHelpers.bindStencil(ctx, NumberArguments.brushRadius(ctx, "radius"), o.flag("onlywhite"))))))));

        // /bp tool brush pull [radius]
        brush.then(CommandManager.literal("pull")
            .executes(ctx -> ProceduralBrushHandler.bindSimple(ctx,
                new PullBrush(4)))
            .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                .executes(ctx -> ProceduralBrushHandler.bindSimple(ctx,
                    new PullBrush(NumberArguments.brushRadius(ctx, "radius"))))));

        // /bp tool brush scatterclipboard <radius> <points> <spacing>
        brush.then(CommandManager.literal("scatterclipboard")
            .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                .then(CommandManager.argument("points", IntegerArgumentType.integer(1, 32))
                    .then(CommandManager.argument("spacing", IntegerArgumentType.integer(0, 64))
                        .executes(ctx -> ProceduralBrushHandler.bindSimple(ctx,
                            new ScatterClipboardBrush(NumberArguments.brushRadius(ctx, "radius"),
                                IntegerArgumentType.getInteger(ctx, "points"), IntegerArgumentType.getInteger(ctx, "spacing"))))))));

        // /bp tool brush surface <pattern> [radius]
        brush.then(CommandManager.literal("surface")
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> BrushBindingHelpers.bindSurface(ctx, 5))
                .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                    .executes(ctx -> BrushBindingHelpers.bindSurface(ctx, NumberArguments.brushRadius(ctx, "radius"))))));

        // /bp tool brush command <radius> <commands;...> and /bp tool brush scattercommand <radius> <points> <spacing> <commands;...>
        brush.then(CommandManager.literal("command")
            .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                .then(CommandManager.argument("commands", StringArgumentType.greedyString())
                    .suggests(BrushAdvancedCommands::suggestPlaces)
                    .executes(ctx -> bindCommands(ctx, 0, 0)))));
        brush.then(CommandManager.literal("scattercommand")
            .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                .then(CommandManager.argument("points", IntegerArgumentType.integer(1, 64))
                    .then(CommandManager.argument("spacing", IntegerArgumentType.integer(0, 32))
                        .then(CommandManager.argument("commands", StringArgumentType.greedyString())
                            .suggests(BrushAdvancedCommands::suggestPlaces)
                            .executes(ctx -> bindCommands(ctx, IntegerArgumentType.getInteger(ctx, "points"),
                                IntegerArgumentType.getInteger(ctx, "spacing"))))))));

        // /bp tool brush structure <id>
        brush.then(CommandManager.literal("structure")
            .then(CommandManager.argument("id", IdentifierArgumentType.identifier())
                .suggests((ctx, builder) -> {
                    try {
                        return CommandSource.suggestIdentifiers(ctx.getSource().getRegistryManager()
                            .get(RegistryKeys.STRUCTURE).getIds(), builder);
                    } catch (Exception ignored) {
                        return builder.buildFuture();
                    }
                })
                .executes(ctx -> ProceduralBrushHandler.bindSimple(ctx,
                    new StructureBrush(5,
                        IdentifierArgumentType.getIdentifier(ctx, "id").toString())))));

        // /bp tool brush recursive <pattern> [radius]
        brush.then(CommandManager.literal("recursive")
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> BrushBindingHelpers.bindRecursive(ctx, 8))
                .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                    .executes(ctx -> BrushBindingHelpers.bindRecursive(ctx, NumberArguments.brushRadius(ctx, "radius"))))));

        // /bp tool brush heightmap <image> [radius] [strength] [mode=] [randomrotation=]
        brush.then(CommandManager.literal("heightmap")
            .then(CommandManager.argument("image", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    Heightmaps.list().forEach(builder::suggest);
                    return builder.buildFuture();
                })
                .executes(ctx -> BrushBindingHelpers.bindHeightmap(ctx, 5, 5, ""))
                .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                    .executes(ctx -> BrushBindingHelpers.bindHeightmap(ctx, NumberArguments.brushRadius(ctx, "radius"), 5, ""))
                    .then(CommandManager.argument("strength", IntegerArgumentType.integer(1, 64))
                        .executes(ctx -> BrushBindingHelpers.bindHeightmap(ctx, NumberArguments.brushRadius(ctx, "radius"),
                            IntegerArgumentType.getInteger(ctx, "strength"), ""))
                        // [mode=raise|erase|flatten] [randomrotation=true]
                        .then(OptionsArgument.slot(OptionsArgument.declare("mode", CommandOptions.Kind.VALUE,
                                "randomrotation", CommandOptions.Kind.BOOLEAN),
                            java.util.Map.of("mode", new String[]{"raise", "erase", "flatten"}),
                            (ctx, o) -> {
                                String mode = OptionsArgument.choice(ctx, o, "mode", "raise", "raise", "erase", "flatten");
                                if (mode == null) return 0;
                                String flags = (mode.equals("erase") ? "-e " : mode.equals("flatten") ? "-f " : "")
                                    + (o.flag("randomrotation") ? "-r" : "");
                                return BrushBindingHelpers.bindHeightmap(ctx, NumberArguments.brushRadius(ctx, "radius"),
                                    IntegerArgumentType.getInteger(ctx, "strength"), flags.trim());
                            }))))));

        // /bp tool brush deform [expression] [radius]
        brush.then(CommandManager.literal("deform")
            .executes(ctx -> BrushBindingHelpers.bindDeform(ctx, 5, DeformBrush.DEFAULT))
            .then(CommandManager.argument("expression", ExpressionArgumentType.expression())
                .executes(ctx -> BrushBindingHelpers.bindDeform(ctx, 5,
                    ExpressionArgumentType.getExpression(ctx, "expression")))
                .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                    .executes(ctx -> BrushBindingHelpers.bindDeform(ctx,
                        NumberArguments.brushRadius(ctx, "radius"),
                        ExpressionArgumentType.getExpression(ctx, "expression"))))));

        // /bp tool brush fillgaps [radius], /bp tool brush morph <radius> <erode_faces> <erode_iterations> <grow_faces> <grow_iterations>
        brush.then(CommandManager.literal("fillgaps")
            .executes(ctx -> ProceduralBrushHandler.bindSimple(ctx,
                MorphBrush.fillGaps(5)))
            .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                .executes(ctx -> ProceduralBrushHandler.bindSimple(ctx,
                    MorphBrush.fillGaps(NumberArguments.brushRadius(ctx, "radius"))))));
        brush.then(CommandManager.literal("morph")
            .executes(ctx -> ProceduralBrushHandler.bindSimple(ctx,
                new MorphBrush(5, 4, 1, 5, 1)))
            .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                .then(CommandManager.argument("erode_faces", IntegerArgumentType.integer(1, 6))
                    .then(CommandManager.argument("erode_iterations", IntegerArgumentType.integer(0, 10))
                        .then(CommandManager.argument("grow_faces", IntegerArgumentType.integer(1, 6))
                            .then(CommandManager.argument("grow_iterations", IntegerArgumentType.integer(0, 10))
                                .executes(ctx -> ProceduralBrushHandler.bindSimple(ctx,
                                    new MorphBrush(NumberArguments.brushRadius(ctx, "radius"),
                                        IntegerArgumentType.getInteger(ctx, "erode_faces"), IntegerArgumentType.getInteger(ctx, "erode_iterations"),
                                        IntegerArgumentType.getInteger(ctx, "grow_faces"), IntegerArgumentType.getInteger(ctx, "grow_iterations"))))))))));

        // /bp tool brush snowsmooth [radius] [iterations]
        brush.then(CommandManager.literal("snowsmooth")
            .executes(ctx -> ProceduralBrushHandler.bindSimple(ctx,
                new SnowSmoothBrush(5, 1, 1)))
            .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                .executes(ctx -> ProceduralBrushHandler.bindSimple(ctx,
                    new SnowSmoothBrush(NumberArguments.brushRadius(ctx, "radius"), 1, 1)))
                .then(CommandManager.argument("iterations", IntegerArgumentType.integer(1, 10))
                    .executes(ctx -> ProceduralBrushHandler.bindSimple(ctx,
                        new SnowSmoothBrush(NumberArguments.brushRadius(ctx, "radius"),
                            IntegerArgumentType.getInteger(ctx, "iterations"), 1))))));

        // /bp tool brush feature <id> [radius] [density]
        brush.then(CommandManager.literal("feature")
            .executes(ctx -> { ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.brush.feature.usage"), false); return 0; })
            .then(CommandManager.argument("id", IdentifierArgumentType.identifier())
                .suggests((ctx, builder) -> {
                    try {
                        return CommandSource.suggestIdentifiers(ctx.getSource().getRegistryManager()
                            .get(RegistryKeys.CONFIGURED_FEATURE).getIds(), builder);
                    } catch (Exception ignored) {
                        return builder.buildFuture();
                    }
                })
                .executes(ctx -> ProceduralBrushHandler.executeBrushFeature(ctx, 5, 5))
                .then(CommandManager.argument("radius", NumberArguments.brushRadius())
                    .executes(ctx -> ProceduralBrushHandler.executeBrushFeature(ctx,
                        NumberArguments.brushRadius(ctx, "radius"), 5))
                    .then(CommandManager.argument("density", RatioArgumentType.ratio())
                        .executes(ctx -> ProceduralBrushHandler.executeBrushFeature(ctx,
                            NumberArguments.brushRadius(ctx, "radius"), RatioArgumentType.getPercent(ctx, "density")))))));
    }

    private static int bindCommands(CommandContext<ServerCommandSource> ctx, int points, int spacing)
            throws CommandSyntaxException {
        CommandBrush brush;
        try {
            brush = new CommandBrush(NumberArguments.brushRadius(ctx, "radius"), StringArgumentType.getString(ctx, "commands"), points, spacing);
        } catch (InputException refused) {   // said now, not at the first click
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg(refused.getKey(), refused.getArgs()));
            return 0;
        }
        return ProceduralBrushHandler.bindSimple(ctx, brush);
    }

    /** After a {@code $} in a brush's commands: the names the brush fills. */
    private static CompletableFuture<Suggestions> suggestPlaces(CommandContext<ServerCommandSource> ctx, SuggestionsBuilder builder) {
        String typed = builder.getRemaining();
        int dollar = typed.lastIndexOf('$');
        if (dollar < 0 || dollar > 0 && typed.charAt(dollar - 1) == '$') return builder.buildFuture();
        String name = typed.substring(dollar + 1);
        SuggestionsBuilder at = builder.createOffset(builder.getStart() + dollar);
        for (String choice : BrushCommandText.NAMES) if (choice.startsWith(name)) at.suggest("$" + choice);
        if ("calc".startsWith(name)) at.suggest("$calc(");
        return at.buildFuture();
    }
}
