package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpCommands;
import dev.buildpali.core.platform.fabric.v1_21_1.service.Heightmaps;
import dev.buildpali.core.platform.fabric.v1_21_1.service.ImageBlocks;
import dev.buildpali.core.platform.fabric.v1_21_1.service.Placement;
import dev.buildpali.core.platform.fabric.v1_21_1.service.VanillaGeneration;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.util.math.BlockPos;

/**
 * Command registrations and handlers for vanilla structure/feature generation and image placement.
 */
public final class GenVanillaStructureCommandHandler {
    private GenVanillaStructureCommandHandler() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> gen) {
        // /bp gen image <file> [width] [flat|wall]
        gen.then(CommandManager.literal("image")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "image"))
            .then(CommandManager.argument("file", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    Heightmaps.list().forEach(builder::suggest);
                    return builder.buildFuture();
                })
                .executes(ctx -> placeImage(ctx, 0, false))
                .then(CommandManager.argument("width", IntegerArgumentType.integer(1, 256))
                    .executes(ctx -> placeImage(ctx, IntegerArgumentType.getInteger(ctx, "width"), false))
                    // wall=true stands the image up; it lies flat otherwise
                    .then(OptionsArgument.slot(OptionsArgument.declare("wall", CommandOptions.Kind.BOOLEAN),
                        (ctx, o) -> placeImage(ctx, IntegerArgumentType.getInteger(ctx, "width"), o.flag("wall")))))));

        // /bp gen feature <id> [x y z], /bp gen structure <id> [x y z]
        for (String kind : new String[]{"feature", "structure"}) {
            boolean isFeature = kind.equals("feature");
            gen.then(CommandManager.literal(kind)
                .executes(ctx -> { ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.gen." + kind + ".usage"), false); return 0; })
                .then(CommandManager.argument("id", IdentifierArgumentType.identifier())
                    .suggests((ctx, builder) -> {
                        try {
                            var registry = ctx.getSource().getRegistryManager().get(isFeature ? RegistryKeys.CONFIGURED_FEATURE : RegistryKeys.STRUCTURE);
                            return CommandSource.suggestIdentifiers(registry.getIds(), builder);
                        } catch (Exception ignored) {
                            return builder.buildFuture();
                        }
                    })
                    .executes(ctx -> placeVanilla(ctx, isFeature, null))
                    .then(CommandManager.argument("x", IntegerArgumentType.integer())
                        .then(CommandManager.argument("y", IntegerArgumentType.integer())
                            .then(CommandManager.argument("z", IntegerArgumentType.integer())
                                .executes(ctx -> placeVanilla(ctx, isFeature, GenExecutionHelper.getCoords(ctx))))))));
        }
    }

    public static int placeImage(CommandContext<ServerCommandSource> ctx, int width, boolean wall) {
        var player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        return ImageBlocks.place(player,
            StringArgumentType.getString(ctx, "file"), width, wall) > 0 ? 1 : 0;
    }

    public static int placeVanilla(CommandContext<ServerCommandSource> ctx, boolean feature, int[] coords) {
        var player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        var id = IdentifierArgumentType.getIdentifier(ctx, "id");
        var placed = Placement.resolve(player);
        var at = coords != null ? new BlockPos(coords[0], coords[1], coords[2])
            : new BlockPos(placed.getX(), placed.getY(), placed.getZ());
        return feature
            ? VanillaGeneration.placeFeature(player, id, at)
            : VanillaGeneration.placeStructure(player, id, at);
    }
}
