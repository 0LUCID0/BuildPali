package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.NumberArguments;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PointArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpCommands;
import dev.buildpali.core.platform.fabric.v1_21_1.service.Heightmaps;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

/**
 * Command registrations for gen heightmap and near biome: terrain made at a point rather than in the selection.
 */
public final class GenTerrainCommandHandler {
    private GenTerrainCommandHandler() {}

    /**
     * Registers {@code near biome <biome> <radius> [at=]}: paints a biome in the round around a point (the player, or
     * {@code at=}); the selection form is {@code edit biome set}.
     */
    public static void registerNearBiome(LiteralArgumentBuilder<ServerCommandSource> near) {
        near.then(CommandManager.literal("biome")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "near", "biome"))
            .then(CommandManager.argument("biome", IdentifierArgumentType.identifier())
                .suggests((ctx, builder) -> {
                    try {
                        var world = ctx.getSource().getWorld();
                        world.getRegistryManager().get(RegistryKeys.BIOME).getIds().forEach(id -> builder.suggest(id.toString()));
                    } catch (Exception ignored) {}
                    return builder.buildFuture();
                })
                .then(OptionsArgument.attach(CommandManager.argument("radius", NumberArguments.brushRadiusZeroable()),
                    OptionsArgument.AT, (ctx, o) -> {
                        int radius = NumberArguments.brushRadiusZeroable(ctx, "radius");
                        int[] pos = OptionsArgument.at(ctx, o);
                        if (pos == OptionsArgument.INVALID_POS) return 0;
                        if (pos == null) {
                            var p = PointArgumentType.resolve(ctx.getSource(), PointArgumentType.me());
                            if (p == null) return 0;
                            pos = new int[]{p.getX(), p.getY(), p.getZ()};
                        }
                        return GenExecutionHelper.executeGenerateBiome(ctx, pos, radius);
                    }))));
    }

    public static void register(LiteralArgumentBuilder<ServerCommandSource> gen) {
        // /bp generate heightmap <file> <pattern> [maxHeight] [at=x,y,z]
        gen.then(CommandManager.literal("heightmap")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "generate", "heightmap"))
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
    }
}