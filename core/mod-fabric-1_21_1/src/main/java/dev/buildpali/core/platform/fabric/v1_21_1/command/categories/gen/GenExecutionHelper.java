package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import net.minecraft.server.command.ServerCommandSource;
import dev.buildpali.core.platform.fabric.v1_21_1.service.Heightmaps;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.util.Identifier;
import java.util.Locale;

/**
 * Helper for delegating procedural generation commands to ShapeCommand execution.
 */
public final class GenExecutionHelper {
    private GenExecutionHelper() {}

    public static int[] getCoords(CommandContext<ServerCommandSource> ctx) {
        try {
            int x = IntegerArgumentType.getInteger(ctx, "x");
            int y = IntegerArgumentType.getInteger(ctx, "y");
            int z = IntegerArgumentType.getInteger(ctx, "z");
            return new int[]{x, y, z};
        } catch (Exception e) {
            return null;
        }
    }

    public static int executeMaze(CommandContext<ServerCommandSource> ctx, int roomSize, int wallThickness, String algorithm, int[] coords) {
        return executeMaze(ctx, roomSize, wallThickness, algorithm, null, coords);
    }

    /**
     * {@code options}: "-a dfs -s circle -e n,s" in any order, optionally ending in "x y z" (which way a half or quarter
     * faces); the engine reads and checks them.
     */
    public static int executeMazeOptions(CommandContext<ServerCommandSource> ctx, int roomSize, int wallThickness, String options) {
        String wallBlock = PatternArgumentType.getPattern(ctx, "wallBlock");
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx,
            "maze " + wallBlock + " " + roomSize + " " + wallThickness + " " + options.trim());
    }

    /** {@code shape}: rect (null), circle, half or quarter; {@code coords} also say which way a half or quarter faces. */
    public static int executeMaze(CommandContext<ServerCommandSource> ctx, int roomSize, int wallThickness, String algorithm,
                                  String shape, int[] coords) {
        String wallBlock = PatternArgumentType.getPattern(ctx, "wallBlock");
        String cmd = "maze " + wallBlock + " " + roomSize + " " + wallThickness + " -a " + algorithm;
        if (shape != null) cmd += " -s " + shape;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    /**
     * /bp gen heightmap — went to a "heightmap" shape command that no module implements, so it
     * answered nothing and did nothing; now {@link dev.buildpali.core.platform.fabric.v1_21_1.service.Heightmaps}.
     */
    public static int executeHeightmap(CommandContext<ServerCommandSource> ctx, int maxHeight, int[] coords) {
        String file = StringArgumentType.getString(ctx, "file");
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        var player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        return Heightmaps.generate(player, file, pattern, maxHeight, coords);
    }

    public static int executeLayers(CommandContext<ServerCommandSource> ctx, int[] coords) {
        String layers = StringArgumentType.getString(ctx, "layers");
        String cmd = "layers " + layers;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    public static int executeGenerate(CommandContext<ServerCommandSource> ctx, int[] coords) {
        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        String expression = StringArgumentType.getString(ctx, "expression");
        String cmd = "generate " + pattern + " " + expression;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    /** The biome argument as the generator takes it: vanilla biomes bare ("plains"), others "ns:path". */
    public static String biomeArg(CommandContext<ServerCommandSource> ctx) {
        Identifier id = IdentifierArgumentType.getIdentifier(ctx, "biome");
        return "minecraft".equals(id.getNamespace()) ? id.getPath() : id.toString();
    }

    public static int executeGenerateBiome(CommandContext<ServerCommandSource> ctx, int[] coords) {
        return executeGenerateBiome(ctx, coords, -1);
    }

    public static int executeGenerateBiome(CommandContext<ServerCommandSource> ctx, int[] coords, int radius) {
        String biome = biomeArg(ctx);
        String cmd = "generatebiome " + biome;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
            if (radius >= 0) cmd += " " + radius;
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    public static int executeTree(CommandContext<ServerCommandSource> ctx, int[] coords, long salt) {
        String type = StringArgumentType.getString(ctx, "type");
        String cmd = "tree " + type;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
            if (salt != 0L) cmd += " " + salt;
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    public static int executeOre(CommandContext<ServerCommandSource> ctx, int size, int count, int[] coords) {
        String block = PatternArgumentType.getPattern(ctx, "block");
        String cmd = "ore " + block + " " + size + " " + count;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    public static int executeNoise(CommandContext<ServerCommandSource> ctx, double scale, int[] coords) {
        String type = StringArgumentType.getString(ctx, "type");
        String cmd = String.format(Locale.ROOT, "noise %s %.2f", type, scale);
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    public static int executeCaves(CommandContext<ServerCommandSource> ctx, double density, int[] coords) {
        String cmd = String.format(Locale.ROOT, "caves %.2f", density);
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }
}