package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.ExpressionArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpCommands;
import dev.buildpali.core.platform.fabric.v1_21_1.service.Heightmaps;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

/**
 * Command registrations and handlers for heightmap, layers, and mathematical/biome terrain generation.
 */
public final class GenTerrainCommandHandler {
    private GenTerrainCommandHandler() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> gen) {
        // /bp gen heightmap <file> <pattern> [maxHeight] [at=x,y,z]
        gen.then(CommandManager.literal("heightmap")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "heightmap"))
            .then(CommandManager.argument("file", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    Heightmaps.list().forEach(builder::suggest);
                    return builder.buildFuture();
                })
                .then(OptionsArgument.attach(
                    CommandManager.argument("pattern", PatternArgumentType.pattern())
                        .then(OptionsArgument.attach(CommandManager.argument("maxHeight", IntegerArgumentType.integer(1, 256)),
                            OptionsArgument.AT, (ctx, o) -> {
                                int[] pos = OptionsArgument.at(ctx, o);
                                return pos == OptionsArgument.INVALID_POS ? 0
                                    : GenExecutionHelper.executeHeightmap(ctx, IntegerArgumentType.getInteger(ctx, "maxHeight"), pos);
                            })),
                    OptionsArgument.AT, (ctx, o) -> {
                        int[] pos = OptionsArgument.at(ctx, o);
                        return pos == OptionsArgument.INVALID_POS ? 0 : GenExecutionHelper.executeHeightmap(ctx, 255, pos);
                    }))));

        // /bp gen layers <layers> [mask=...] [box=...]
        gen.then(CommandManager.literal("layers")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "layers"))
            .then(OptionsArgument.attach(
                CommandManager.argument("layers", ExpressionArgumentType.expression()),
                OptionsArgument.EDIT, GenExecutionHelper::executeLayers)));

        // /bp gen generate <pattern> <expression> [mask=...] [box=...]
        gen.then(CommandManager.literal("generate")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "generate"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(OptionsArgument.attach(
                    CommandManager.argument("expression", ExpressionArgumentType.expression()),
                    OptionsArgument.EDIT, GenExecutionHelper::executeGenerate))));

        // /bp gen generatebiome <biome> [at=x,y,z] [radius=<0..64>]
        gen.then(CommandManager.literal("generatebiome")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "generatebiome"))
            .then(OptionsArgument.attach(
                CommandManager.argument("biome", IdentifierArgumentType.identifier())
                    .suggests((ctx, builder) -> {
                        try {
                            var world = ctx.getSource().getWorld();
                            var biomeRegistry = world.getRegistryManager().get(RegistryKeys.BIOME);
                            biomeRegistry.getIds().forEach(id -> builder.suggest(id.toString()));
                        } catch (Exception ignored) {}
                        return builder.buildFuture();
                    }),
                OptionsArgument.declare("at", CommandOptions.Kind.VALUE, "radius", CommandOptions.Kind.VALUE),
                (ctx, o) -> {
                    int[] pos = OptionsArgument.at(ctx, o);
                    if (pos == OptionsArgument.INVALID_POS) return 0;
                    int radius = -1;
                    if (o.has("radius")) {
                        String raw = o.value("radius", "");
                        try {
                            radius = Integer.parseInt(raw);
                            if (radius < 0 || radius > 64) {
                                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value",
                                    "word", "radius=" + raw, "allowed", "0..64"));
                                return 0;
                            }
                        } catch (NumberFormatException e) {
                            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value",
                                "word", "radius=" + raw, "allowed", "0..64"));
                            return 0;
                        }
                    }
                    return GenExecutionHelper.executeGenerateBiome(ctx, pos, radius);
                })));
    }
}