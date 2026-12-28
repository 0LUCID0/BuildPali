package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import dev.buildpali.core.logic.edit.ImagePalette;
import dev.buildpali.core.logic.edit.paint.BlockPicture;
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

import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Command registrations and handlers for vanilla structure/feature generation and image placement.
 */
public final class GenVanillaStructureCommandHandler {
    private GenVanillaStructureCommandHandler() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> gen) {
        // /bp generate image <file> [width] [wall=true] [dither=] [palette=<mask>] [map=flat|steps] [at=x,y,z]; it lies flat without wall=true
        var imageOptions = OptionsArgument.declare("wall", CommandOptions.Kind.BOOLEAN, "dither", CommandOptions.Kind.VALUE,
            "palette", CommandOptions.Kind.VALUE, "map", CommandOptions.Kind.VALUE, "at", CommandOptions.Kind.WHOLE);
        var imageValues = Map.of("dither", BlockPicture.Mixing.words(), "map", new String[]{"flat", "steps"});
        gen.then(CommandManager.literal("image")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "generate", "image"))
            .then(CommandManager.argument("file", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    Heightmaps.list().forEach(builder::suggest);
                    return builder.buildFuture();
                })
                .executes(ctx -> placeImage(ctx, 0, CommandOptions.none()))
                .then(OptionsArgument.attach(CommandManager.argument("width", IntegerArgumentType.integer(1, 256)), imageOptions, imageValues,
                    (ctx, o) -> placeImage(ctx, IntegerArgumentType.getInteger(ctx, "width"), o)))
                .then(OptionsArgument.slot(imageOptions, imageValues, (ctx, o) -> placeImage(ctx, 0, o)))));

        // /bp generate feature <id> [at=x,y,z], /bp generate structure <id> [at=x,y,z]
        for (String kind : new String[]{"feature", "structure"}) {
            boolean isFeature = kind.equals("feature");
            gen.then(CommandManager.literal(kind)
                .executes(ctx -> { ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.gen." + kind + ".usage"), false); return 0; })
                .then(OptionsArgument.attach(CommandManager.argument("id", IdentifierArgumentType.identifier())
                    .suggests((ctx, builder) -> {
                        try {
                            var registry = ctx.getSource().getRegistryManager().get(isFeature ? RegistryKeys.CONFIGURED_FEATURE : RegistryKeys.STRUCTURE);
                            return CommandSource.suggestIdentifiers(registry.getIds(), builder);
                        } catch (Exception ignored) {
                            return builder.buildFuture();
                        }
                    }),
                    OptionsArgument.AT, (ctx, o) -> {
                        int[] pos = OptionsArgument.at(ctx, o);
                        return pos == OptionsArgument.INVALID_POS ? 0 : placeVanilla(ctx, isFeature, pos);
                    })));
        }
    }

    public static int placeImage(CommandContext<ServerCommandSource> ctx, int width, CommandOptions options) {
        var player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        String dither = OptionsArgument.choice(ctx, options, "dither", "none", BlockPicture.Mixing.words());
        if (dither == null) return 0;
        String map = options.has("map") ? OptionsArgument.choice(ctx, options, "map", "flat", "flat", "steps") : "no";
        int[] at = OptionsArgument.at(ctx, options);
        if (map == null || at == OptionsArgument.INVALID_POS) return 0;
        if (options.has("map") && options.flag("wall")) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.not_together", "word", "map, wall"));
            return 0;
        }
        Predicate<String> named;
        try {
            named = ImagePalette.named(options.value("palette", null));
        } catch (RuntimeException e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
        return ImageBlocks.place(player, new ImageBlocks.Picture(StringArgumentType.getString(ctx, "file"), width, options.flag("wall"),
            BlockPicture.Mixing.of(dither), named, ImageBlocks.ForMap.valueOf(map.toUpperCase(Locale.ROOT)), at)) > 0 ? 1 : 0;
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
