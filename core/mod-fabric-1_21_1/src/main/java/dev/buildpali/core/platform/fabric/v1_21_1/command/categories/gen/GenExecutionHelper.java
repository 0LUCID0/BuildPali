package dev.buildpali.core.platform.fabric.v1_21_1.command.categories.gen;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.syntax.CommandOptions;
import dev.buildpali.core.logic.shape.maze.MazeLevels;
import dev.buildpali.core.logic.type.Direction;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.CommandExecutionHelper;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.OptionsArgument;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.PatternArgumentType;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeCommandExecutor;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import dev.buildpali.core.platform.fabric.v1_21_1.service.Heightmaps;
import dev.buildpali.core.platform.fabric.v1_21_1.service.Placement;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.util.Identifier;

/**
 * Helper for delegating procedural generation commands to ShapeCommand execution.
 */
public final class GenExecutionHelper {
    /** Wall height per level when {@code generate maze} omits {@code height=}. */
    public static final int DEFAULT_MAZE_HEIGHT = 4;

    private GenExecutionHelper() {}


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
        String cmd = "maze " + wallBlock + " " + roomSize + " " + wallThickness + " algo=" + algorithm;
        if (shape != null) cmd += " shape=" + shape;
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    /** Computes the point-based maze box centred horizontally on {@code anchor} and standing from {@code anchor.y} upward. */
    public static BlockPos3i[] mazeBox(BlockPos3i anchor, int width, int depth, int perLevelHeight, int levels,
                                       int minWorldY, int maxWorldY) {
        int minX = anchor.getX() - width / 2;
        int maxX = minX + width - 1;
        int minZ = anchor.getZ() - depth / 2;
        int maxZ = minZ + depth - 1;
        long totalHeight = (long) Math.max(1, perLevelHeight) * Math.max(1, levels);
        int minY = Math.max(minWorldY, Math.min(maxWorldY, anchor.getY()));
        int maxY = (int) Math.min(maxWorldY, (long) minY + totalHeight - 1);
        return new BlockPos3i[]{BlockPos3i.of(minX, minY, minZ), BlockPos3i.of(maxX, maxY, maxZ)};
    }

    /** Computes the aim coordinates on the maze box boundary for half/quarter orientation. */
    public static int[] mazeAimCoords(BlockPos3i min, BlockPos3i max, Direction explicitDir, float playerYaw) {
        double ux, uz;
        if (explicitDir != null && explicitDir != Direction.ME) {
            ux = explicitDir.dx();
            uz = explicitDir.dz();
        } else {
            double rad = Math.toRadians(playerYaw);
            ux = -Math.sin(rad);
            uz = Math.cos(rad);
        }
        int midX = Math.floorDiv(min.getX() + max.getX(), 2);
        int midZ = Math.floorDiv(min.getZ() + max.getZ(), 2);
        int aimX, aimZ;
        if (Math.abs(ux) >= Math.abs(uz)) {
            aimX = ux >= 0 ? max.getX() : min.getX();
            int dzStep = Math.abs(uz) < 1e-6 ? 0 : (uz > 0 ? 1 : -1);
            aimZ = Math.max(min.getZ(), Math.min(max.getZ(), midZ + dzStep));
        } else {
            aimZ = uz >= 0 ? max.getZ() : min.getZ();
            int dxStep = Math.abs(ux) < 1e-6 ? 0 : (ux > 0 ? 1 : -1);
            aimX = Math.max(min.getX(), Math.min(max.getX(), midX + dxStep));
        }
        return new int[]{aimX, min.getY(), aimZ};
    }

    /** Runs {@code /bp generate maze} inside a box centred on {@code at=} (or {@link Placement#resolve}) without a selection. */
    public static int executeGeneratedMaze(CommandContext<ServerCommandSource> ctx, int width, int depth,
                                           int roomSize, int wallThickness, CommandOptions options, String engineOptions) {
        var player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return 0;
        }
        int[] at = OptionsArgument.at(ctx, options);
        if (at == OptionsArgument.INVALID_POS) return 0;
        BlockPos3i anchor = at != null ? BlockPos3i.of(at[0], at[1], at[2]) : Placement.resolve(player);

        Direction explicitDir = null;
        if (options.has("dir")) {
            String dirWord = OptionsArgument.dir(ctx, options, "me", true);
            if (dirWord == null) return 0;
            String rawDir = options.value("dir", "");
            if (!Direction.SET.accepts(rawDir) || Direction.SET.parse(rawDir) != Direction.ME) {
                explicitDir = Direction.block(dirWord);
            }
        }

        ServerWorld world = ctx.getSource().getWorld();
        int worldHeight = world.getHeight();
        int perLevelHeight = DEFAULT_MAZE_HEIGHT;
        if (options.has("height")) {
            String rawHeight = options.value("height", "");
            try {
                perLevelHeight = Integer.parseInt(rawHeight.trim());
                if (perLevelHeight < 1 || perLevelHeight > worldHeight) {
                    throw new NumberFormatException();
                }
            } catch (NumberFormatException e) {
                ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("msg.option.bad_value",
                    "word", "height=" + rawHeight, "allowed", "1.." + worldHeight));
                return 0;
            }
        }
        int levels = 1;
        if (options.has("levels")) {
            try {
                int parsed = Integer.parseInt(options.value("levels", "").trim());
                if (parsed >= 1 && parsed <= MazeLevels.MAX_LEVELS) {
                    levels = parsed;
                }
            } catch (NumberFormatException ignored) {
                // Leave levels=1 so MazeBuilder reports its own option error
            }
        }
        long totalHeight = (long) perLevelHeight * levels;
        if (totalHeight > worldHeight) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("arg.number.height_over_world",
                "height", String.valueOf(totalHeight), "max", String.valueOf(worldHeight)));
            return 0;
        }

        BlockPos3i[] box = mazeBox(anchor, width, depth, perLevelHeight, levels, world.getBottomY(), world.getTopY() - 1);
        int[] aim = mazeAimCoords(box[0], box[1], explicitDir, player.getYaw());
        String rawMask = options.value("mask", null);
        String preparedMask = null;
        if (rawMask != null && !rawMask.trim().isEmpty()) {
            preparedMask = CommandExecutionHelper.prepareMask(ctx.getSource(), rawMask);
            if (preparedMask == null) return 0;
        }

        String pattern = PatternArgumentType.getPattern(ctx, "pattern");
        String cmd = "maze " + pattern + " " + roomSize + " " + wallThickness
            + (engineOptions == null || engineOptions.isEmpty() ? "" : " " + engineOptions);
        return ShapeCommandExecutor.executePrepared(ctx, cmd, aim, box, preparedMask, null);
    }

    /**
     * /bp generate heightmap — went to a "heightmap" shape command that no module implements, so it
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
        if (coords == null && radius >= 0) {
            coords = resolvePlacementCoords(ctx);
            if (coords == null) return 0;
        }
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
            if (radius >= 0) cmd += " " + radius;
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    public static int executeTree(CommandContext<ServerCommandSource> ctx, int[] coords, long salt) {
        String type = StringArgumentType.getString(ctx, "type");
        String cmd = "tree " + type;
        if (coords == null && salt != 0L) {
            coords = resolvePlacementCoords(ctx);
            if (coords == null) return 0;
        }
        if (coords != null) {
            cmd += " " + coords[0] + " " + coords[1] + " " + coords[2];
            if (salt != 0L) cmd += " " + salt;
        }
        return BuildPaliCoreFabricMod.executeShapeCommand(ctx, cmd);
    }

    private static int[] resolvePlacementCoords(CommandContext<ServerCommandSource> ctx) {
        var player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendError(BuildPaliCoreFabricMod.msg("error.player_only"));
            return null;
        }
        var p = Placement.resolve(player);
        return new int[]{p.getX(), p.getY(), p.getZ()};
    }
}