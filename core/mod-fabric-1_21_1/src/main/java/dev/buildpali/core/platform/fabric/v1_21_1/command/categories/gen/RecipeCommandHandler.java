package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.shape.StructureRecipes;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.categories.HelpCommands;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.List;
import dev.buildpali.api.edit.pattern.Pattern;
import java.util.Locale;

/**
 * /bp gen recipe pillar|arch|spiral|wall: the ready-made structures of {@link StructureRecipes} in
 * a material. Blocks take the pattern; a spiral's steps take the material's stairs when it has
 * them (oak_planks -> oak_stairs, stone_bricks -> stone_brick_stairs), else the material. At
 * x y z (the editor's aimed block) or where the player stands; toward the given facing or the way
 * they look. One undoable edit.
 */
public final class RecipeCommandHandler {

    private RecipeCommandHandler() {}

    public static void register(LiteralArgumentBuilder<ServerCommandSource> gen) {
        // /bp gen recipe pillar <height> <pattern> [x y z], arch <span> <pattern> [x y z [facing]],
        //     spiral <radius> <height> <pattern> [x y z], wall <length> <pattern> [x y z [facing]]
        LiteralArgumentBuilder<ServerCommandSource> recipe = CommandManager.literal("recipe")
            .executes(ctx -> HelpCommands.showIncompleteSubCommandHelp(ctx.getSource(), "gen", "recipe"));
        recipe.then(CommandManager.literal("pillar")
            .then(CommandManager.argument("height", IntegerArgumentType.integer(3, 64))
                .then(recipeTail("pillar", "height", null, false))));
        recipe.then(CommandManager.literal("arch")
            .then(CommandManager.argument("span", IntegerArgumentType.integer(3, 63))
                .then(recipeTail("arch", "span", null, true))));
        recipe.then(CommandManager.literal("spiral")
            .then(CommandManager.argument("radius", IntegerArgumentType.integer(2, 16))
                .then(CommandManager.argument("height", IntegerArgumentType.integer(2, 128))
                    .then(recipeTail("spiral", "radius", "height", false)))));
        recipe.then(CommandManager.literal("wall")
            .then(CommandManager.argument("length", IntegerArgumentType.integer(2, 256))
                .then(recipeTail("wall", "length", null, true))));
        gen.then(recipe);
    }

    /** {@code <pattern> [x y z [facing]]} after a recipe's sizes {@code a} (and {@code b}). */
    public static RequiredArgumentBuilder<ServerCommandSource, String> recipeTail(
            String kind, String a, String b, boolean faces) {
        var tail = CommandManager.argument("pattern", PatternArgumentType.pattern())
            .executes(ctx -> placeRecipe(ctx, kind, a, b, null, null));
        var z = CommandManager.argument("z", IntegerArgumentType.integer())
            .executes(ctx -> placeRecipe(ctx, kind, a, b, GenExecutionHelper.getCoords(ctx), null));
        if (faces) {
            z.then(CommandManager.argument("facing", StringArgumentType.word())
                .suggests((ctx, builder) -> {
                    for (String f : new String[]{"north", "south", "east", "west"}) builder.suggest(f);
                    return builder.buildFuture();
                })
                .executes(ctx -> placeRecipe(ctx, kind, a, b, GenExecutionHelper.getCoords(ctx),
                    StringArgumentType.getString(ctx, "facing"))));
        }
        return tail.then(CommandManager.argument("x", IntegerArgumentType.integer())
            .then(CommandManager.argument("y", IntegerArgumentType.integer()).then(z)));
    }

    public static int placeRecipe(CommandContext<ServerCommandSource> ctx, String kind, String a, String b,
                                  int[] coords, String facing) {
        if (facing != null && !List.of("north", "south", "east", "west").contains(facing)) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.gen.recipe.facing", "facing", facing));
            return 0;
        }
        return place(ctx, kind, IntegerArgumentType.getInteger(ctx, a),
            b == null ? 0 : IntegerArgumentType.getInteger(ctx, b), PatternArgumentType.getPattern(ctx, "pattern"),
            coords == null ? null : new BlockPos(coords[0], coords[1], coords[2]), facing);
    }

    public static int place(CommandContext<ServerCommandSource> ctx, String kind, int a, int b, String patternText,
                            BlockPos at, String facing) {
        ServerPlayerEntity player = ctx.getSource().getPlayer();
        if (player == null) return 0;
        final Pattern pattern;
        try {
            pattern = PatternParser.parse(patternText, ShapeBlockResolver::resolveBlock);
        } catch (Exception e) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", e));
            return 0;
        }
        BlockPos p = at != null ? at : player.getBlockPos();
        BlockPos3i base = BlockPos3i.of(p.getX(), p.getY(), p.getZ());
        String way = facing != null ? facing : player.getHorizontalFacing().asString();
        List<StructureRecipes.Part> parts;
        switch (kind) {
            case "pillar" -> parts = StructureRecipes.pillar(base, a);
            case "arch" -> parts = StructureRecipes.arch(base, a, way);
            case "spiral" -> parts = StructureRecipes.spiral(base, a, b);
            case "wall" -> parts = StructureRecipes.wall(base, a, way);
            default -> {
                return 0;
            }
        }
        String stairs = stairsOf(patternText);
        SessionEditRunner.apply(player, session -> {
            for (StructureRecipes.Part part : parts) {
                if (part.role == StructureRecipes.Role.STAIR && stairs != null) {
                    session.setBlock(part.pos, ShapeBlockResolver.resolveBlock(stairs + "[facing=" + part.facing + ",half=bottom]"));
                } else {
                    session.setBlockWithPattern(part.pos, pattern);
                }
            }
        });
        String name = BuildPaliCoreFabricMod.getLocalizedString("msg.gen.recipe." + kind);
        ctx.getSource().sendFeedback(() -> BuildPaliCoreFabricMod.msg("msg.gen.recipe.done",
            "kind", name, "count", String.valueOf(parts.size())), false);
        return 1;
    }

    /** The stairs of a plain block material, or null (a pattern, or a block without stairs). */
    static String stairsOf(String patternText) {
        String t = patternText == null ? "" : patternText.trim().toLowerCase(Locale.ROOT);
        if (!t.matches("[a-z0-9_.:-]+")) return null;
        String ns = t.contains(":") ? t.substring(0, t.indexOf(':') + 1) : "minecraft:";
        String id = t.contains(":") ? t.substring(t.indexOf(':') + 1) : t;
        String[] tries = {
            id + "_stairs",
            id.endsWith("_planks") ? id.substring(0, id.length() - 7) + "_stairs" : null,
            id.endsWith("_block") ? id.substring(0, id.length() - 6) + "_stairs" : null,
            id.endsWith("s") ? id.substring(0, id.length() - 1) + "_stairs" : null,
        };
        for (String c : tries) {
            if (c == null) continue;
            Identifier key = Identifier.tryParse(ns + c);
            if (key != null && Registries.BLOCK.containsId(key)) return key.toString();
        }
        return null;
    }
}
