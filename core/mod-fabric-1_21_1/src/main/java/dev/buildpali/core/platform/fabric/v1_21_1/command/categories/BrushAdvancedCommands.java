package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.MaskArgumentType;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.buildpali.core.logic.brush.DeformBrush;
import dev.buildpali.core.logic.brush.MorphBrush;
import dev.buildpali.core.logic.brush.SnowSmoothBrush;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.ExpressionArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.CommandBrush;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.PopulateBrush;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ProceduralBrushHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.PullBrush;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.StructureBrush;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SweepBrush;
import dev.buildpali.core.platform.fabric.v1_21_1.service.brush.BrushRecipes;
import dev.buildpali.core.platform.fabric.v1_21_1.service.Heightmaps;
import dev.buildpali.core.platform.fabric.v1_21_1.service.macro.ScrollActions;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import java.util.List;
import java.util.Locale;

/**
 * Registers the less common /bp tool brush subcommands: primary/secondary binds, source mask, scroll, save/load and special brushes.
 */
final class BrushAdvancedCommands {

    private BrushAdvancedCommands() {}

    static void register(LiteralArgumentBuilder<ServerCommandSource> brush, CommandDispatcher<ServerCommandSource> dispatcher) {
        // /bp tool brush primary <brush ...> and /bp tool brush secondary <brush ...>
        brush.then(CommandManager.literal("primary")
            .then(CommandManager.argument("brush", StringArgumentType.greedyString())
                .executes(ctx -> dispatcher.execute("bp tool brush " + StringArgumentType.getString(ctx, "brush"), ctx.getSource()))));
        brush.then(CommandManager.literal("secondary")
            .then(CommandManager.argument("brush", StringArgumentType.greedyString())
                .executes(ctx -> BrushBindingHelpers.bindSecondary(ctx, dispatcher, StringArgumentType.getString(ctx, "brush")))));

        // /bp tool brush source <mask|none>
        brush.then(CommandManager.literal("source")
            .then(CommandManager.argument("mask", MaskArgumentType.mask())
                .executes(ctx -> BrushBindingHelpers.setBrushExtra(ctx, true, StringArgumentType.getString(ctx, "mask")))));

        // /bp tool brush transform <steps|none>
        brush.then(CommandManager.literal("transform")
            .then(CommandManager.argument("transform", StringArgumentType.greedyString())
                .suggests((ctx, b) -> CommandSource.suggestMatching(
                    List.of("none", "offset 0 1 0", "spread 2", "scale 2", "rotate 90"), b))
                .executes(ctx -> BrushBindingHelpers.setBrushExtra(ctx, false, StringArgumentType.getString(ctx, "transform")))));

        // /bp tool brush scroll <none|size|range|target|targetoffset>
        brush.then(CommandManager.literal("scroll")
            .then(CommandManager.argument("action", StringArgumentType.word())
                .suggests((ctx, b) -> CommandSource.suggestMatching(
                    List.of("none", "size", "range", "target", "targetoffset"), b))
                .executes(ctx -> {
                    var player = ctx.getSource().getPlayer();
                    if (player == null) return 0;
                    var held = player.getMainHandStack();
                    if (held.isEmpty()) {
                        ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.tool.no_item"));
                        return 0;
                    }
                    String name = StringArgumentType.getString(ctx, "action");
                    var action = ScrollActions.parse(name);
                    if (action == null) {
                        ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.brush.scroll.unknown", "name", name)));
                        return 0;
                    }
                    String item = Registries.ITEM.getId(held.getItem()).toString();
                    ScrollActions.set(player, item, action);
                    ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.scroll.set",
                        "action", action.name().toLowerCase(Locale.ROOT), "item", item), false);
                    return 1;
                })));

        // /bp tool brush save <name> | load <name> | list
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

        // /bp tool brush item <item> [radius] [density] [face]
        brush.then(CommandManager.literal("item")
            .then(CommandManager.argument("item", IdentifierArgumentType.identifier())
                .suggests((ctx, b) -> CommandSource.suggestIdentifiers(Registries.ITEM.getIds(), b))
                .executes(ctx -> BrushBindingHelpers.bindItem(ctx, 2, 100, "up"))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(0, 16))
                    .executes(ctx -> BrushBindingHelpers.bindItem(ctx, IntegerArgumentType.getInteger(ctx, "radius"), 100, "up"))
                    .then(CommandManager.argument("density", dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments.density())
                        .executes(ctx -> BrushBindingHelpers.bindItem(ctx, IntegerArgumentType.getInteger(ctx, "radius"),
                            (int) Math.round(dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments.density(ctx, "density")), "up"))
                        .then(OptionsArgument.slot(
                            OptionsArgument.declare(
                                "dir", CommandOptions.Kind.VALUE),
                            java.util.Map.of("dir", dev.buildpali.core.logic.type.Direction.SET.canonicalWords().toArray(new String[0])),
                            (ctx, o) -> {
                                String dir = OptionsArgument.dir(ctx, o, "up", false);
                                return dir == null ? 0 : BrushBindingHelpers.bindItem(ctx, IntegerArgumentType.getInteger(ctx, "radius"),
                                    (int) Math.round(dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments.density(ctx, "density")), dir);
                            }))))));

        // /bp tool brush shatter [pattern] [radius] [pieces]
        brush.then(CommandManager.literal("shatter")
            .executes(ctx -> BrushBindingHelpers.bindShatter(ctx, "air", 10, 10))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> BrushBindingHelpers.bindShatter(ctx, PatternArgumentType.getPattern(ctx, "pattern"), 10, 10))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                    .executes(ctx -> BrushBindingHelpers.bindShatter(ctx, PatternArgumentType.getPattern(ctx, "pattern"),
                        IntegerArgumentType.getInteger(ctx, "radius"), 10))
                    .then(CommandManager.argument("pieces", IntegerArgumentType.integer(2, 64))
                        .executes(ctx -> BrushBindingHelpers.bindShatter(ctx, PatternArgumentType.getPattern(ctx, "pattern"),
                            IntegerArgumentType.getInteger(ctx, "radius"), IntegerArgumentType.getInteger(ctx, "pieces")))))));

        // /bp tool brush image <file> [radius]
        brush.then(CommandManager.literal("image")
            .then(CommandManager.argument("file", StringArgumentType.word())
                .suggests((ctx, b) -> {
                    Heightmaps.list().forEach(b::suggest);
                    return b.buildFuture();
                })
                .executes(ctx -> BrushBindingHelpers.bindImage(ctx, 5))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                    .executes(ctx -> BrushBindingHelpers.bindImage(ctx, IntegerArgumentType.getInteger(ctx, "radius"))))));

        // /bp tool brush sweep [copies]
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
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(0, 16))
                    .executes(ctx -> BrushBindingHelpers.bindSurfaceSpline(ctx, IntegerArgumentType.getInteger(ctx, "radius"), 0.5))
                    .then(CommandManager.argument("tension", DoubleArgumentType.doubleArg(0, 1))
                        .executes(ctx -> BrushBindingHelpers.bindSurfaceSpline(ctx, IntegerArgumentType.getInteger(ctx, "radius"),
                            DoubleArgumentType.getDouble(ctx, "tension")))))));

        // /bp tool brush spline <pattern> [size]
        brush.then(CommandManager.literal("spline")
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> BrushBindingHelpers.bindSpline(ctx, 25))
                .then(CommandManager.argument("size", IntegerArgumentType.integer(0, 64))
                    .executes(ctx -> BrushBindingHelpers.bindSpline(ctx, IntegerArgumentType.getInteger(ctx, "size"))))));

        // /bp tool brush catenary <pattern> [slack] [size] [-h|-s|-hs]
        brush.then(CommandManager.literal("catenary")
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> BrushBindingHelpers.bindCatenary(ctx, 1.2, 0, ""))
                .then(CommandManager.argument("slack", DoubleArgumentType.doubleArg(1, 10))
                    .executes(ctx -> BrushBindingHelpers.bindCatenary(ctx, DoubleArgumentType.getDouble(ctx, "slack"), 0, ""))
                    .then(CommandManager.argument("radius", IntegerArgumentType.integer(0, 16))
                        .executes(ctx -> BrushBindingHelpers.bindCatenary(ctx, DoubleArgumentType.getDouble(ctx, "slack"),
                            IntegerArgumentType.getInteger(ctx, "radius"), ""))
                        // [hollow=true|-h] [style=rope|chain]
                        .then(OptionsArgument.slot(OptionsArgument.declare("hollow", CommandOptions.Kind.BOOLEAN,
                                "style", CommandOptions.Kind.VALUE),
                            (ctx, o) -> {
                                String style = OptionsArgument.choice(ctx, o, "style", "rope", "rope", "chain");
                                if (style == null) return 0;
                                String flags = (o.flag("hollow") ? "h" : "") + (style.equals("chain") ? "s" : "");
                                return BrushBindingHelpers.bindCatenary(ctx, DoubleArgumentType.getDouble(ctx, "slack"),
                                    IntegerArgumentType.getInteger(ctx, "radius"), flags.isEmpty() ? "" : "-" + flags);
                            }))))));

        // /bp tool brush stencil <pattern> <image> [radius] [-w]
        brush.then(CommandManager.literal("stencil")
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(CommandManager.argument("image", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        Heightmaps.list().forEach(builder::suggest);
                        return builder.buildFuture();
                    })
                    .executes(ctx -> BrushBindingHelpers.bindStencil(ctx, 5, false))
                    .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                        .executes(ctx -> BrushBindingHelpers.bindStencil(ctx, IntegerArgumentType.getInteger(ctx, "radius"), false))
                        .then(OptionsArgument.slot(OptionsArgument.declare("onlywhite", CommandOptions.Kind.BOOLEAN),
                            (ctx, o) -> BrushBindingHelpers.bindStencil(ctx, IntegerArgumentType.getInteger(ctx, "radius"), o.flag("onlywhite"))))))));

        // /bp tool brush pull [radius]
        brush.then(CommandManager.literal("pull")
            .executes(ctx -> ProceduralBrushHandler.bindSimple(ctx,
                new PullBrush(4)))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 16))
                .executes(ctx -> ProceduralBrushHandler.bindSimple(ctx,
                    new PullBrush(IntegerArgumentType.getInteger(ctx, "radius"))))));

        // /bp tool brush populateschematic <radius> <points> <spacing>
        brush.then(CommandManager.literal("populateschematic")
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 64))
                .then(CommandManager.argument("points", IntegerArgumentType.integer(1, 32))
                    .then(CommandManager.argument("spacing", IntegerArgumentType.integer(0, 64))
                        .executes(ctx -> ProceduralBrushHandler.bindSimple(ctx,
                            new PopulateBrush(IntegerArgumentType.getInteger(ctx, "radius"),
                                IntegerArgumentType.getInteger(ctx, "points"), IntegerArgumentType.getInteger(ctx, "spacing"))))))));

        // /bp tool brush surface <pattern> [radius]
        brush.then(CommandManager.literal("surface")
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .executes(ctx -> BrushBindingHelpers.bindSurface(ctx, 5))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                    .executes(ctx -> BrushBindingHelpers.bindSurface(ctx, IntegerArgumentType.getInteger(ctx, "radius"))))));

        // /bp tool brush command <radius> <commands;...> and /bp tool brush scattercommand <radius> <points> <spacing> <commands;...>
        brush.then(CommandManager.literal("command")
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                .then(CommandManager.argument("commands", StringArgumentType.greedyString())
                    .executes(ctx -> ProceduralBrushHandler.bindSimple(ctx,
                        new CommandBrush(IntegerArgumentType.getInteger(ctx, "radius"),
                            StringArgumentType.getString(ctx, "commands"), 0, 0))))));
        brush.then(CommandManager.literal("scattercommand")
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                .then(CommandManager.argument("points", IntegerArgumentType.integer(1, 64))
                    .then(CommandManager.argument("spacing", IntegerArgumentType.integer(0, 32))
                        .then(CommandManager.argument("commands", StringArgumentType.greedyString())
                            .executes(ctx -> ProceduralBrushHandler.bindSimple(ctx,
                                new CommandBrush(IntegerArgumentType.getInteger(ctx, "radius"),
                                    StringArgumentType.getString(ctx, "commands"), IntegerArgumentType.getInteger(ctx, "points"),
                                    IntegerArgumentType.getInteger(ctx, "spacing")))))))));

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
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 64))
                    .executes(ctx -> BrushBindingHelpers.bindRecursive(ctx, IntegerArgumentType.getInteger(ctx, "radius"))))));

        // /bp tool brush heightmap <image> [radius] [strength] [flags]
        brush.then(CommandManager.literal("heightmap")
            .then(CommandManager.argument("image", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    Heightmaps.list().forEach(builder::suggest);
                    return builder.buildFuture();
                })
                .executes(ctx -> BrushBindingHelpers.bindHeightmap(ctx, 5, 5, ""))
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                    .executes(ctx -> BrushBindingHelpers.bindHeightmap(ctx, IntegerArgumentType.getInteger(ctx, "radius"), 5, ""))
                    .then(CommandManager.argument("strength", IntegerArgumentType.integer(1, 64))
                        .executes(ctx -> BrushBindingHelpers.bindHeightmap(ctx, IntegerArgumentType.getInteger(ctx, "radius"),
                            IntegerArgumentType.getInteger(ctx, "strength"), ""))
                        // [mode=raise|erase|flatten] [randomrotation=true]
                        .then(OptionsArgument.slot(OptionsArgument.declare("mode", CommandOptions.Kind.VALUE,
                                "randomrotation", CommandOptions.Kind.BOOLEAN),
                            (ctx, o) -> {
                                String mode = OptionsArgument.choice(ctx, o, "mode", "raise", "raise", "erase", "flatten");
                                if (mode == null) return 0;
                                String flags = (mode.equals("erase") ? "-e " : mode.equals("flatten") ? "-f " : "")
                                    + (o.flag("randomrotation") ? "-r" : "");
                                return BrushBindingHelpers.bindHeightmap(ctx, IntegerArgumentType.getInteger(ctx, "radius"),
                                    IntegerArgumentType.getInteger(ctx, "strength"), flags.trim());
                            }))))));

        // /bp tool brush deform [radius] [expression]
        brush.then(CommandManager.literal("deform")
            .executes(ctx -> BrushBindingHelpers.bindDeform(ctx, 5, DeformBrush.DEFAULT))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                .executes(ctx -> BrushBindingHelpers.bindDeform(ctx, IntegerArgumentType.getInteger(ctx, "radius"), DeformBrush.DEFAULT))
                .then(CommandManager.argument("expression", ExpressionArgumentType.expression())
                    .executes(ctx -> BrushBindingHelpers.bindDeform(ctx, IntegerArgumentType.getInteger(ctx, "radius"),
                        ExpressionArgumentType.getExpression(ctx, "expression"))))));

        // /bp tool brush dilate [radius], /bp tool brush morph <radius> <erodeFaces> <erodePasses> <dilateFaces> <dilatePasses>
        brush.then(CommandManager.literal("dilate")
            .executes(ctx -> ProceduralBrushHandler.bindSimple(ctx,
                MorphBrush.dilate(5)))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                .executes(ctx -> ProceduralBrushHandler.bindSimple(ctx,
                    MorphBrush.dilate(IntegerArgumentType.getInteger(ctx, "radius"))))));
        brush.then(CommandManager.literal("morph")
            .executes(ctx -> ProceduralBrushHandler.bindSimple(ctx,
                new MorphBrush(5, 4, 1, 5, 1)))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                .then(CommandManager.argument("erodeFaces", IntegerArgumentType.integer(1, 6))
                    .then(CommandManager.argument("erodePasses", IntegerArgumentType.integer(0, 10))
                        .then(CommandManager.argument("dilateFaces", IntegerArgumentType.integer(1, 6))
                            .then(CommandManager.argument("dilatePasses", IntegerArgumentType.integer(0, 10))
                                .executes(ctx -> ProceduralBrushHandler.bindSimple(ctx,
                                    new MorphBrush(IntegerArgumentType.getInteger(ctx, "radius"),
                                        IntegerArgumentType.getInteger(ctx, "erodeFaces"), IntegerArgumentType.getInteger(ctx, "erodePasses"),
                                        IntegerArgumentType.getInteger(ctx, "dilateFaces"), IntegerArgumentType.getInteger(ctx, "dilatePasses"))))))))));

        // /bp tool brush snowsmooth [radius] [iterations]
        brush.then(CommandManager.literal("snowsmooth")
            .executes(ctx -> ProceduralBrushHandler.bindSimple(ctx,
                new SnowSmoothBrush(5, 1, 1)))
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                .executes(ctx -> ProceduralBrushHandler.bindSimple(ctx,
                    new SnowSmoothBrush(IntegerArgumentType.getInteger(ctx, "radius"), 1, 1)))
                .then(CommandManager.argument("iterations", IntegerArgumentType.integer(1, 10))
                    .executes(ctx -> ProceduralBrushHandler.bindSimple(ctx,
                        new SnowSmoothBrush(IntegerArgumentType.getInteger(ctx, "radius"),
                            IntegerArgumentType.getInteger(ctx, "iterations"), 1))))));

        // /bp tool brush feature <id> [radius] [density%]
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
                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, 32))
                    .executes(ctx -> ProceduralBrushHandler.executeBrushFeature(ctx,
                        IntegerArgumentType.getInteger(ctx, "radius"), 5))
                    .then(CommandManager.argument("density", dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments.density())
                        .executes(ctx -> ProceduralBrushHandler.executeBrushFeature(ctx,
                            IntegerArgumentType.getInteger(ctx, "radius"), (int) Math.round(dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments.density(ctx, "density"))))))));
    }
}
