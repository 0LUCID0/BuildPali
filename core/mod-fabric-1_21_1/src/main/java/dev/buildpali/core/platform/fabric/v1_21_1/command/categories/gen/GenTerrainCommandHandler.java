package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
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
        // /bp gen heightmap <file> <pattern> [maxHeight] [x y z]
        gen.then(CommandManager.literal("heightmap")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "heightmap"))
            .then(CommandManager.argument("file", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    Heightmaps.list().forEach(builder::suggest);
                    return builder.buildFuture();
                })
                .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                    .executes(ctx -> GenExecutionHelper.executeHeightmap(ctx, 255, null))
                    .then(CommandManager.argument("maxHeight", IntegerArgumentType.integer(1, 256))
                        .executes(ctx -> GenExecutionHelper.executeHeightmap(ctx, IntegerArgumentType.getInteger(ctx, "maxHeight"), null))
                        .then(CommandManager.argument("x", IntegerArgumentType.integer())
                            .then(CommandManager.argument("y", IntegerArgumentType.integer())
                                .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                    .executes(ctx -> GenExecutionHelper.executeHeightmap(ctx, IntegerArgumentType.getInteger(ctx, "maxHeight"), GenExecutionHelper.getCoords(ctx)))))))
                    .then(CommandManager.argument("x", IntegerArgumentType.integer())
                        .then(CommandManager.argument("y", IntegerArgumentType.integer())
                            .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                .executes(ctx -> GenExecutionHelper.executeHeightmap(ctx, 255, GenExecutionHelper.getCoords(ctx)))))))));

        // /bp gen layers <layers> [x y z]
        gen.then(CommandManager.literal("layers")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "layers"))
            .then(CommandManager.argument("layers", StringArgumentType.greedyString())
                .executes(ctx -> GenExecutionHelper.executeLayers(ctx, null))));

        // /bp gen generate <pattern> <expression> [x y z]
        gen.then(CommandManager.literal("generate")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "generate"))
            .then(CommandManager.argument("pattern", PatternArgumentType.pattern())
                .then(CommandManager.argument("expression", StringArgumentType.greedyString())
                    .executes(ctx -> GenExecutionHelper.executeGenerate(ctx, null)))));

        // /bp gen generatebiome <biome> [x y z]
        gen.then(CommandManager.literal("generatebiome")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "generatebiome"))
            .then(CommandManager.argument("biome", IdentifierArgumentType.identifier())
                .suggests((ctx, builder) -> {
                    try {
                        var world = ctx.getSource().getWorld();
                        var biomeRegistry = world.getRegistryManager().get(RegistryKeys.BIOME);
                        biomeRegistry.getIds().forEach(id -> builder.suggest(id.toString()));
                    } catch (Exception ignored) {}
                    return builder.buildFuture();
                })
                .executes(ctx -> GenExecutionHelper.executeGenerateBiome(ctx, null))
                .then(CommandManager.argument("x", IntegerArgumentType.integer())
                    .then(CommandManager.argument("y", IntegerArgumentType.integer())
                        .then(CommandManager.argument("z", IntegerArgumentType.integer())
                            .executes(ctx -> GenExecutionHelper.executeGenerateBiome(ctx, GenExecutionHelper.getCoords(ctx)))
                            .then(CommandManager.argument("radius", IntegerArgumentType.integer(0, 64))
                                .executes(ctx -> GenExecutionHelper.executeGenerateBiome(ctx,
                                    GenExecutionHelper.getCoords(ctx), IntegerArgumentType.getInteger(ctx, "radius")))))))));
    }
}
