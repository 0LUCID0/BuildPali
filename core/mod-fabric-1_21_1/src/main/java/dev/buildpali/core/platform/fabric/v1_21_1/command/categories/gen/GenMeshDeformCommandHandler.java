package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpCommands;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

/**
 * Command registrations for mesh deformation commands.
 */
public final class GenMeshDeformCommandHandler {
    private GenMeshDeformCommandHandler() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> gen) {
        // ========== MESH DEFORM ==========
        LiteralArgumentBuilder<ServerCommandSource> deformNode =
            CommandManager.literal("deform")
                .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "deform"));

        // all of the engine's ops (raise, lower, smooth, spike, flatten, inflate, pinch, carve, slope_paint, rock)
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
    }
}
