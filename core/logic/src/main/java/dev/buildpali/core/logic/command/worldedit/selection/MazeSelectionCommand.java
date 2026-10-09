package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;
import dev.buildpali.core.logic.shape.maze.MazeAlgorithm.MazeResult;
import dev.buildpali.core.logic.shape.maze.MazeEntrances;
import dev.buildpali.core.logic.shape.maze.MazeLevels;
import dev.buildpali.core.logic.shape.maze.MazeStyle;
import dev.buildpali.core.logic.shape.maze.PolarMaze;
import dev.buildpali.core.logic.shape.maze.RegionMaze;
import dev.buildpali.core.logic.shape.maze.UltimateMazeGenerator;


import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Maze selection command.
 * Usage: maze <block> <roomSize> [wallThick] [-a algo] [-s rect|circle|half|quarter] [-e ways] [-l levels] [-v up%]
 * [-w doorway] [-r seed] [x y z]
 * (the options in any order; {@code -e}: see {@link MazeEntrances})
 *
 * <p>The box maze fills the selection; a round one is centred in it, a half one stands its flat side on the selection
 * side nearest {@code x y z} (the crosshair the GUI sends, else the player) and a quarter one its corner on the nearest
 * corner. A box maze in a selection that is not a plain box (a cylinder, polygon, ...) takes the selection's shape
 * ({@link RegionMaze}). Walls are the selection's full height.</p>
 */
public class MazeSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "maze";
    }

    @Override
    public String getPatternString() {
        return "^maze\\s+(\\S+)\\s+(\\d+)(?:\\s+(\\d+))?((?:\\s+-[aselwvr]\\s+[\\w,./-]+)*)"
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
        java.util.Map<Character, String> options = options(context.getGroup(4));
        String algo = options.getOrDefault('a', "dfs");
        String shapeName = options.getOrDefault('s', "rect").toLowerCase(Locale.ROOT);
        boolean box = shapeName.equals("rect") || shapeName.equals("box") || shapeName.equals("square");
        PolarMaze.Shape shape = box ? null : PolarMaze.Shape.parse(shapeName);
        if (!box && shape == null) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.maze_shape", "shape", shapeName));
        }
        MazeEntrances ways;
        try {
            ways = MazeEntrances.parse(options.get('e'));
        } catch (IllegalArgumentException bad) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.maze_entrance", "item", bad.getMessage()));
        }
        if (ways.inner() && (box || shape == PolarMaze.Shape.CIRCLE)) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.maze_entrance_in", "shape", shapeName));
        }
        String levelText = options.getOrDefault('l', "1");
        int levelCount = levelText.matches("\\d{1,3}") ? Integer.parseInt(levelText) : -1;
        if (levelCount < 1 || levelCount > MazeLevels.MAX_LEVELS) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.maze_levels",
                "levels", levelText, "max", MazeLevels.MAX_LEVELS));
        }
        // -w doorway width, -v share of rooms with a way up (percent), -r seed
        int door = MazeStyle.DEFAULT_DOOR;
        double upShare = MazeStyle.DEFAULT_UP_SHARE;
        long seed;
        try {
            if (options.containsKey('w')) {
                door = Integer.parseInt(options.get('w'));
                if (door < 1 || door > 50) throw new NumberFormatException();
            }
            if (options.containsKey('v')) {
                double pct = Double.parseDouble(options.get('v'));
                if (pct < 0 || pct > 100) throw new NumberFormatException();
                upShare = pct / 100;
            }
            seed = options.containsKey('r') ? Long.parseLong(options.get('r')) : ThreadLocalRandom.current().nextLong();
        } catch (NumberFormatException bad) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.maze_number",
                "w", options.getOrDefault('w', "-"), "v", options.getOrDefault('v', "-"), "r", options.getOrDefault('r', "-")));
        }
        MazeStyle style = new MazeStyle(door, upShare);
        Random random = new Random(seed);
        SelectionBounds box0 = context.getBounds();
        MazeLevels levels = MazeLevels.of(levelCount, box0.minY(), box0.maxY());
        if (levels == null) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.maze_levels_height",
                "levels", levelCount, "height", levelCount * MazeLevels.MIN_LEVEL_HEIGHT,
                "have", box0.maxY() - box0.minY() + 1));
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
        List<BlockPos3i> walls;
        String used = algo;
        int doorCount;
        List<BlockPos3i> climbs = new ArrayList<>();
        // a box maze in a selection that is not a plain box (cylinder, polygon, ...) takes the selection's shape; one
        // in levels is built the same way (the box generator is one floor only)
        boolean cutToShape = box && !RegionMaze.fillsBox(context.getRegion(), bounds.minX(), bounds.minY(), bounds.minZ(),
            bounds.maxX(), bounds.maxY(), bounds.maxZ());
        boolean shaped = box && (cutToShape || levelCount > 1);
        if (shaped) {
            RegionMaze.Result cut = RegionMaze.generate(bounds.minX(), bounds.minY(), bounds.minZ(),
                bounds.maxX(), bounds.maxY(), bounds.maxZ(), context.getRegion(), roomSize, wallThick, algo, ways,
                levels, style, random);
            if (cut == null) {
                return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.maze_too_small",
                    "shape", "selection", "size", 2 * (roomSize + wallThick) + wallThick));
            }
            result = cut.blocks();
            walls = result.getWallPositions();
            used = cut.algorithm();
            doorCount = cut.doors().size();
            climbs = cut.climbs();
        } else if (box) {
            result = new UltimateMazeGenerator().generate(bounds.minX(), bounds.minY(), bounds.minZ(),
                bounds.maxX(), bounds.maxY(), bounds.maxZ(), String.valueOf(roomSize), wallThick, algo,
                seed == 0 ? 1L : seed, door);
            List<BlockPos3i> doors = new ArrayList<>();
            walls = ways.openBox(result.getWallPositions() != null ? result.getWallPositions() : new ArrayList<BlockPos3i>(),
                result.getRooms(), bounds.minX(), bounds.minZ(), bounds.maxX(), bounds.maxZ(), random, doors, door);
            doorCount = doors.size();
        } else {
            double towardX = Double.NaN, towardZ = Double.NaN;
            if (context.getGroup(5) != null) {
                towardX = Integer.parseInt(context.getGroup(5)) + 0.5;
                towardZ = Integer.parseInt(context.getGroup(7)) + 0.5;
            } else if (context.getPlacement() != null) {
                towardX = context.getPlacement().getX() + 0.5;
                towardZ = context.getPlacement().getZ() + 0.5;
            }
            PolarMaze.Result polar;
            try {
                polar = PolarMaze.generate(bounds.minX(), bounds.minY(), bounds.minZ(),
                    bounds.maxX(), bounds.maxY(), bounds.maxZ(), shape, roomSize, wallThick, algo,
                    towardX, towardZ, ways, levels, style, random);
            } catch (MazeEntrances.Outside outside) {
                return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.maze_entrance_outside",
                    "place", outside.place.label(), "shape", shape.id()));
            }
            if (polar == null) {
                return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.maze_too_small",
                    "shape", shape.id(), "size", minimumSide(shape, roomSize, wallThick)));
            }
            result = polar.blocks();
            walls = result.getWallPositions();
            used = polar.algorithm();
            doorCount = polar.entrances().size() + (polar.inner() ? 1 : 0);
            climbs = polar.climbs();
        }

        // 1. Clear with air: the whole box for a box maze, only the maze's own columns for a round or shaped one
        if (air != null) {
            if (box && !shaped) {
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
        if (walls != null) {
            for (BlockPos3i pos : walls) {
                WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                    context.getActiveMask(), context.getGlobalMask(), pos, wBlock);
                placed++;
            }
        }
        // 3. Scaffolding up through the holes between levels (no facing to get wrong, and it does not block a corridor)
        if (!climbs.isEmpty()) {
            Block scaffold = context.getBlockProvider().getBlock("minecraft:scaffolding[distance=0,bottom=false]");
            for (BlockPos3i pos : climbs) {
                WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                    context.getActiveMask(), context.getGlobalMask(), pos, scaffold);
            }
        }

        final int wallCount = placed;
        final int roomCount = result.getRoomCount();
        final String algoUsed = used;
        final int ways1 = doorCount;
        final String shapeUsed = cutToShape ? "selection" : box ? "rect" : shape.id();
        StringBuilder notes = new StringBuilder();
        if (levelCount > 1) {
            notes.append(", levels=").append(levelCount)
                .append(", ways up=").append(climbs.size() / Math.max(1, levels.slab(0) - levels.floor(0) + 1));
        }
        notes.append(", seed=").append(seed);
        if (!box && roomSize < PolarMaze.MIN_ROOM) notes.append("; corridors widened to ").append(PolarMaze.MIN_ROOM).append(" (curves need 2)");
        if (context.getActiveMask() != null || context.getGlobalMask() != null) {
            notes.append("; a mask is on: walls it leaves out stay open");
        }
        final String levelNote = notes.toString();
        return context.getSession().commit().thenApply(r -> box && !shaped
            ? new CommandResult(true, String.format("Maze generated: %d wall blocks, %d rooms (algo=%s, ways in=%d%s)", wallCount, roomCount, algoUsed, ways1, levelNote))
            : new CommandResult(true, String.format("Maze generated: %d wall blocks (shape=%s, algo=%s, ways in=%d%s)", wallCount, shapeUsed, algoUsed, ways1, levelNote))
        );
    }

    /** {@code -a dfs -s circle -e n,s} as option letter to value (a later repeat wins). */
    static java.util.Map<Character, String> options(String group) {
        java.util.Map<Character, String> out = new java.util.HashMap<>();
        if (group == null) return out;
        String[] t = group.trim().split("\\s+");
        for (int i = 0; i + 1 < t.length; i += 2) {
            if (t[i].length() == 2 && t[i].charAt(0) == '-') out.put(t[i].charAt(1), t[i + 1]);
        }
        return out;
    }

    /** The smallest selection side (blocks) that holds two rings of {@code shape}. */
    static int minimumSide(PolarMaze.Shape shape, int room, int wall) {
        int cell = Math.max(PolarMaze.MIN_ROOM, room) + wall;
        double radius = PolarMaze.core(shape, cell, wall) + cell + wall;
        return (int) Math.ceil(shape == PolarMaze.Shape.QUARTER ? radius : 2 * radius);
    }

    @Override
    public String getUsageMessage() {
        return "Usage: maze <block> <roomSize> [wallThick] [-a algo] [-s rect|circle|half|quarter] [-e ways]\nExample: maze stone 3 1 -s circle -e n,s";
    }
}
