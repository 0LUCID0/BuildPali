package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;
import dev.buildpali.core.logic.shape.maze.MazeAlgorithm.MazeResult;
import dev.buildpali.core.logic.shape.maze.PolarMaze;
import dev.buildpali.core.logic.shape.maze.UltimateMazeGenerator;


import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Maze selection command.
 * Usage: maze <block> <roomSize> [wallThick] [-a algo] [-s rect|circle|half|quarter] [x y z]
 *
 * <p>The box maze fills the selection; a round one is centred in it, a half one stands its flat side on the selection
 * side nearest {@code x y z} (the crosshair the GUI sends, else the player) and a quarter one its corner on the nearest
 * corner. Walls are the selection's full height.</p>
 */
public class MazeSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "maze";
    }

    @Override
    public String getPatternString() {
        return "^maze\\s+(\\S+)\\s+(\\d+)(?:\\s+(\\d+))?(?:\\s+-a\\s+(\\w+))?(?:\\s+-s\\s+(\\w+))?"
            + "(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }

        String blockId = context.getGroup(1);
        int roomSize = Integer.parseInt(context.getGroup(2));
        int wallThick = context.getGroup(3) != null ? Integer.parseInt(context.getGroup(3)) : 1;
        String algo = context.getGroup(4) != null ? context.getGroup(4) : "dfs";
        String shapeName = context.getGroup(5) != null ? context.getGroup(5).toLowerCase(Locale.ROOT) : "rect";
        boolean box = shapeName.equals("rect") || shapeName.equals("box") || shapeName.equals("square");
        PolarMaze.Shape shape = box ? null : PolarMaze.Shape.parse(shapeName);
        if (!box && shape == null) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.maze_shape", "shape", shapeName));
        }

        int stateAt = blockId.indexOf('[');
        boolean named = (stateAt < 0 ? blockId : blockId.substring(0, stateAt)).contains(":");
        Block wallBlock;
        try {
            wallBlock = context.getBlockProvider().getBlock(named ? blockId : "minecraft:" + blockId);
        } catch (IllegalArgumentException unknown) {
            wallBlock = null;
        }
        if (wallBlock == null) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.unknown_block", "block", blockId));
        }

        final Block wBlock = wallBlock;
        Block air = context.getBlockProvider().getBlock("minecraft:air");
        SelectionBounds bounds = context.getBounds();

        MazeResult result;
        String used = algo;
        if (box) {
            result = new UltimateMazeGenerator().generate(bounds.minX(), bounds.minY(), bounds.minZ(),
                bounds.maxX(), bounds.maxY(), bounds.maxZ(), String.valueOf(roomSize), wallThick, algo, 0L);
        } else {
            double towardX = Double.NaN, towardZ = Double.NaN;
            if (context.getGroup(6) != null) {
                towardX = Integer.parseInt(context.getGroup(6)) + 0.5;
                towardZ = Integer.parseInt(context.getGroup(8)) + 0.5;
            } else if (context.getPlacement() != null) {
                towardX = context.getPlacement().getX() + 0.5;
                towardZ = context.getPlacement().getZ() + 0.5;
            }
            PolarMaze.Result polar = PolarMaze.generate(bounds.minX(), bounds.minY(), bounds.minZ(),
                bounds.maxX(), bounds.maxY(), bounds.maxZ(), shape, roomSize, wallThick, algo,
                towardX, towardZ, ThreadLocalRandom.current());
            if (polar == null) {
                return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.maze_too_small",
                    "shape", shape.id(), "size", minimumSide(shape, roomSize, wallThick)));
            }
            result = polar.blocks();
            used = polar.algorithm();
        }

        // 1. Clear with air: the whole box for a box maze, only the maze's own columns for a round one
        if (air != null) {
            if (box) {
                for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
                    for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                        for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                            context.getSession().setBlock(BlockPos3i.of(x, y, z), air);
                        }
                    }
                }
            } else {
                for (BlockPos3i floor : result.getFloorPositions()) {
                    for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                        BlockPos3i pos = BlockPos3i.of(floor.getX(), y, floor.getZ());
                        WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                            context.getActiveMask(), context.getGlobalMask(), pos, air);
                    }
                }
            }
        }

        // 2. Place wall blocks
        int placed = 0;
        if (result.getWallPositions() != null) {
            for (BlockPos3i pos : result.getWallPositions()) {
                WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                    context.getActiveMask(), context.getGlobalMask(), pos, wBlock);
                placed++;
            }
        }

        final int wallCount = placed;
        final int roomCount = result.getRoomCount();
        final String algoUsed = used;
        final String shapeUsed = box ? "rect" : shape.id();
        return context.getSession().commit().thenApply(r -> box
            ? new CommandResult(true, String.format("Maze generated: %d wall blocks, %d rooms (algo=%s)", wallCount, roomCount, algoUsed))
            : new CommandResult(true, String.format("Maze generated: %d wall blocks (shape=%s, algo=%s)", wallCount, shapeUsed, algoUsed))
        );
    }

    /** The smallest selection side (blocks) that holds two rings of {@code shape}. */
    static int minimumSide(PolarMaze.Shape shape, int room, int wall) {
        int cell = Math.max(PolarMaze.MIN_ROOM, room) + wall;
        double radius = PolarMaze.core(shape, cell, wall) + cell + wall;
        return (int) Math.ceil(shape == PolarMaze.Shape.QUARTER ? radius : 2 * radius);
    }

    @Override
    public String getUsageMessage() {
        return "Usage: maze <block> <roomSize> [wallThick] [-a algo] [-s rect|circle|half|quarter]\nExample: maze stone 3 1 -a dfs -s circle";
    }
}
