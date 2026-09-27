package dev.buildpali.core.platform.fabric.v1_21_1.command.categories;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen.GenCurveCommandHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen.GenMazeAndShapeCommandHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen.GenMeshDeformCommandHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen.GenTerrainCommandHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen.GenVanillaStructureCommandHandler;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen.RecipeCommandHandler;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

/**
 * Advanced generation commands grouped under /bp gen (maze, heightmap, layers, generate, generatebiome, etc.).
 * Coordinates modular subcommand registration across dedicated generation command handlers.
 */
public final class GenCommands {
    private GenCommands() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> bp, CommandDispatcher<ServerCommandSource> dispatcher) {
        LiteralArgumentBuilder<ServerCommandSource> gen = CommandManager.literal("gen")
            .requires(source -> BuildPaliCoreFabricMod.hasPermission(source, "buildpali.gen", 2))
            .executes(ctx -> HelpCommands.showCategoryPage(ctx.getSource(), "gen"));

        GenMazeAndShapeCommandHandler.register(gen);
        GenVanillaStructureCommandHandler.register(gen);
        GenTerrainCommandHandler.register(gen);
        RecipeCommandHandler.register(gen);
        GenCurveCommandHandler.register(gen);
        GenMeshDeformCommandHandler.register(gen);

        bp.then(gen);
    }
}