package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpCommands;
import dev.buildpali.core.platform.fabric.v1_21_1.service.EditLimits;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

/**
 * Registers /bp near sculpt: the mesh deform engine's ops (raise, pinch, carve ...) on the ground around a point.
 */
public final class NearSculptCommandHandler {
    private NearSculptCommandHandler() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> near) {
        // ========== MESH DEFORM ==========
        LiteralArgumentBuilder<ServerCommandSource> deformNode =
            CommandManager.literal("sculpt")
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "near", "sculpt"));

        // all of the engine's ops (raise, lower, smooth, spike, flatten, inflate, pinch, carve, slopepaint, rock)
        for (String opName : new String[]{"raise","lower","smooth","spike","flatten","inflate","pinch","carve","slopepaint","rock"}) {
            var patternNode = OptionsArgument.attach(
                CommandManager.argument("pattern", PatternArgumentType.pattern()),
                OptionsArgument.AT_MASK,
                (ctx, o) -> runDeform(ctx, o, opName, NumberArguments.brushRadius(ctx, "radius"),
                    DoubleArgumentType.getDouble(ctx, "strength"),
                    StringArgumentType.getString(ctx, "falloff"),
                    PatternArgumentType.getPattern(ctx, "pattern")));

            var falloffNode = OptionsArgument.attach(
                CommandManager.argument("falloff", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        for (String f : new String[]{"cosine","gaussian","linear","sharp"})
                            builder.suggest(f);
                        return builder.buildFuture();
                    })
                    .then(patternNode),
                OptionsArgument.AT_MASK,
                (ctx, o) -> runDeform(ctx, o, opName, NumberArguments.brushRadius(ctx, "radius"),
                    DoubleArgumentType.getDouble(ctx, "strength"),
                    StringArgumentType.getString(ctx, "falloff"), null));

            var strengthNode = OptionsArgument.attach(
                CommandManager.argument("strength", DoubleArgumentType.doubleArg(0.1, 50.0))
                    .then(falloffNode),
                OptionsArgument.AT_MASK,
                (ctx, o) -> runDeform(ctx, o, opName, NumberArguments.brushRadius(ctx, "radius"),
                    DoubleArgumentType.getDouble(ctx, "strength"), "cosine", null));

            var radiusNode = OptionsArgument.attach(
                CommandManager.argument("radius", NumberArguments.brushRadius())
                    .then(strengthNode),
                OptionsArgument.AT_MASK,
                (ctx, o) -> runDeform(ctx, o, opName, NumberArguments.brushRadius(ctx, "radius"),
                    5.0, "cosine", null));

            deformNode.then(OptionsArgument.attach(
                CommandManager.literal(opName).then(radiusNode),
                OptionsArgument.AT_MASK,
                (ctx, o) -> runDeform(ctx, o, opName, Math.min(10, EditLimits.of(ctx.getSource()).maxBrushRadius()),
                    5.0, "cosine", null)));
        }

        near.then(deformNode);
    }

    private static int runDeform(CommandContext<ServerCommandSource> ctx, CommandOptions options, String opName,
                                 int radius, double strength, String falloff, String material)
            throws CommandSyntaxException {
        int[] pos = OptionsArgument.at(ctx, options);
        if (pos == OptionsArgument.INVALID_POS) return 0;
        return MeshDeformCommandHandler.executeDeform(ctx, opName, radius, strength, falloff, pos, material,
            options.value("mask", null));
    }
}