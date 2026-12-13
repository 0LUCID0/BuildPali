package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpCommands;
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
                            .then(OptionsArgument.attach(CommandManager.argument("pattern", PatternArgumentType.pattern()),
                                OptionsArgument.AT, (ctx, o) -> {
                                    int[] pos = OptionsArgument.at(ctx, o);
                                    if (pos == OptionsArgument.INVALID_POS) return 0;
                                    return MeshDeformCommandHandler.executeDeform(ctx, opName,
                                        IntegerArgumentType.getInteger(ctx, "radius"),
                                        DoubleArgumentType.getDouble(ctx, "strength"),
                                        StringArgumentType.getString(ctx, "falloff"),
                                        pos,
                                        PatternArgumentType.getPattern(ctx, "pattern"));
                                }))))));
        }

        near.then(deformNode);
    }
}