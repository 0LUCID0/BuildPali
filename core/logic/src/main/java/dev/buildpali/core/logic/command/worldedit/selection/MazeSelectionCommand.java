package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.shape.maze.MazeOptionNames;
import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;
import dev.buildpali.core.logic.shape.maze.MazeAlgorithm.MazeResult;
import dev.buildpali.core.logic.shape.maze.MazeBuilder;
import dev.buildpali.core.logic.shape.maze.MazeEntrances;
import dev.buildpali.core.logic.shape.maze.MazeLevels;
import dev.buildpali.core.logic.shape.maze.PolarMaze;
import dev.buildpali.core.logic.shape.maze.RegionMaze;


import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.core.logic.edit.PlatformBlockInfo;
import dev.buildpali.core.logic.edit.mask.Mask;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Builds a maze of walls in the selection, with options for algorithm, shape, levels, doors, goal and difficulty.
 * Usage: maze <pattern> <room> [thickness] [algo=] [shape=rect|circle|half|quarter] [entrances=] [levels=] [up=0..1]
 * [width=] [seed=] [loops=0..1] [goal=block] [climb=scaffolding|ladder] [difficulty=easy|normal|hard] [path=block]
 * [materials=level1/level2/...] [height=wallHeight] [x y z]
 * (the options in any order, named as {@link MazeOptionNames} lists them; {@code entrances}: see {@link MazeEntrances})
 *
 * <p>The box maze fills the selection; a round one is centred in it, a half one stands its flat side on the selection
 * side nearest {@code x y z} (the crosshair the GUI sends, else the player) and a quarter one its corner on the nearest
 * corner. A box maze in a selection that is not a plain box (a cylinder, polygon, ...) takes the selection's shape
 * ({@link RegionMaze}); a round one leaves out the rooms the selection's shape or a mask cuts. Walls are the
 * selection's full height, or {@code -h} blocks a level up from its floor ({@link MazeBuilder#top}).</p>
 */
public class MazeSelectionCommand implements SelectionCommand {

    /** The most a path block may stand on the floor and still be walked over in a 2-high corridor (people are 1.8). */
    static final double WALKABLE_PATH_HEIGHT = 0.2;

    @Override
    public String getId() {
        return "maze";
    }

    @Override
    public String getPatternString() {
        return "^maze\\s+(\\S+)\\s+(\\d+)(?:\\s+(\\d+))?((?:\\s+(?:" + MazeOptionNames.engineNames() + ")=[\\w,./:%-]+)*)"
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
        Map<Character, String> options = options(context.getGroup(4));

        // the walls are a pattern, as every tool's material is ("stone", "60%stone,40%andesite", "oak_leaves[persistent=true]")
        WorldEditCommandsHelper.SelectionParseResult parsed = WorldEditCommandsHelper.parseSelectionPattern(blockId, context.getBlockProvider());
        if (parsed.pattern() == null) return parsed.error();
        final Pattern wallPattern = parsed.pattern();
        // -m stone_bricks/mossy_stone_bricks/50%deepslate,50%tuff: each level's walls (and the slab over it) its own,
        // round again past the last; the material given first stands where -m is not used
        List<Pattern> levelPatterns = new ArrayList<>();
        if (options.containsKey('m')) {
            for (String part : options.get('m').split("/")) {
                if (part.isEmpty()) continue;
                WorldEditCommandsHelper.SelectionParseResult lp = WorldEditCommandsHelper.parseSelectionPattern(part, context.getBlockProvider());
                if (lp.pattern() == null) return lp.error();
                levelPatterns.add(lp.pattern());
            }
        }
        Block air = context.getBlockProvider().getBlock("minecraft:air");
        SelectionBounds bounds = context.getBounds();
        // -h: the walls this tall (a level each), not the selection's whole height
        final int top = MazeBuilder.top(bounds.minY(), bounds.maxY(), options);

        // where it may build: the selection's shape and what the masks allow (the block there now must pass them)
        Predicate<BlockPos3i> masked = maskAllows(context);
        Predicate<BlockPos3i> region = context.getRegion();
        if (masked != null) region = region == null ? masked : region.and(masked);
        // where a half or quarter faces: the point given (the GUI's crosshair), else the player
        double towardX = Double.NaN, towardZ = Double.NaN;
        if (context.getGroup(5) != null) {
            towardX = Integer.parseInt(context.getGroup(5)) + 0.5;
            towardZ = Integer.parseInt(context.getGroup(7)) + 0.5;
        } else if (context.getPlacement() != null) {
            towardX = context.getPlacement().getX() + 0.5;
            towardZ = context.getPlacement().getZ() + 0.5;
        }
        // the same builder as the GUI's preview: with the same options, seed, selection and aim, the same maze
        MazeBuilder.Built built = MazeBuilder.build(bounds.minX(), bounds.minY(), bounds.minZ(),
            bounds.maxX(), top, bounds.maxZ(), roomSize, wallThick, options, region, towardX, towardZ,
            ThreadLocalRandom.current().nextLong());
        if (built.refused()) {
            return CompletableFuture.completedFuture(CommandResult.refused(built.refusal, built.refusalArgs));
        }

        // 1. Clear with air: the whole box for the box generator's maze, only the maze's own columns for the others
        if (air != null) {
            if (built.clearsBox) {
                for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
                    for (int y = bounds.minY(); y <= top; y++) {
                        for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                            context.getSession().setBlock(BlockPos3i.of(x, y, z), air);
                        }
                    }
                }
            } else {
                for (BlockPos3i floor : built.floors) {
                    for (int y = bounds.minY(); y <= top; y++) {
                        WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                            context.getActiveMask(), context.getGlobalMask(), BlockPos3i.of(floor.getX(), y, floor.getZ()), air);
                    }
                }
            }
        }

        // 2. Place wall blocks
        int placed = 0;
        MazeLevels wallLevels = levelPatterns.isEmpty() ? null : MazeLevels.of(built.levels, bounds.minY(), top);
        for (BlockPos3i pos : built.walls) {
            if (masked != null && !masked.test(pos)) continue;
            context.getSession().setBlockWithPattern(pos, wallLevels == null ? wallPattern
                : levelPatterns.get(wallLevels.levelOf(pos.getY()) % levelPatterns.size()));
            placed++;
        }
        // 3. Scaffolding up through the holes between levels (no facing to get wrong, and it does not block a corridor),
        //    or ladders against the wall west of them
        if (!built.climbs.isEmpty()) {
            Block scaffold = context.getBlockProvider().getBlock("minecraft:scaffolding[distance=0,bottom=false]");
            for (BlockPos3i pos : built.climbs) {
                WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                    context.getActiveMask(), context.getGlobalMask(), pos, scaffold);
            }
        }
        if (!built.ladders.isEmpty()) {
            Block ladder = context.getBlockProvider().getBlock("minecraft:ladder[facing=east]");
            for (BlockPos3i pos : built.ladders) {
                WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                    context.getActiveMask(), context.getGlobalMask(), pos, ladder);
            }
        }
        // 4. The solution: a block along the shortest way from the goal room out (on the walking layer)
        String pathNote = "";
        if (!built.path.isEmpty()) {
            Block mark = block(context, built.pathBlock);
            if (mark == null) {
                return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.unknown_block", "block", built.pathBlock));
            }
            for (BlockPos3i pos : built.path) {
                WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                    context.getActiveMask(), context.getGlobalMask(), pos, mark);
            }
            // a corridor is two blocks high and people 1.8: anything over 0.2 on the floor stops them
            double high = PlatformBlockInfo.get().collisionHeight(mark.getId());
            if (high > WALKABLE_PATH_HEIGHT) {
                pathNote = String.format(Locale.ROOT, "; %s stands %.2f high, so the path cannot be walked in"
                    + " 2-high corridors (a carpet can)", built.pathBlock, high);
            }
        }
        // 5. The goal: a block in the room farthest from the way in
        String goalNote = "";
        if (built.goal != null) {
            String g = built.goalBlock;
            Block goal = block(context, g);
            if (goal == null) {
                return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.unknown_block", "block", g));
            }
            WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                context.getActiveMask(), context.getGlobalMask(), built.goal, goal);
            goalNote = "; goal at " + built.goal.getX() + " " + built.goal.getY() + " " + built.goal.getZ();
        }

        StringBuilder notes = new StringBuilder();
        if (built.levels > 1) {
            notes.append(", levels=").append(built.levels).append(", ways up=").append(built.waysUp);
        }
        notes.append(", seed=").append(built.seed);
        if (built.widened) notes.append("; corridors widened to ").append(PolarMaze.MIN_ROOM).append(" (curves need 2)");
        if (built.fitted) {
            notes.append("; fitted to the ").append(masked != null ? "mask" : "selection").append(" (")
                .append(built.roomCount).append(built.levels > 1 ? " rooms a level left)" : " rooms left)");
        }
        if (built.fellBackFrom != null) {
            notes.append("; ").append(built.fellBackFrom).append(" needs a full box, built with ").append(built.algorithm);
        }
        if (built.scaffoldingForLadders) notes.append("; scaffolding instead of ladders (a round maze's walls curve)");
        if (built.pathBlock != null) {
            notes.append(built.path.isEmpty() ? "; no way in, so no path"
                : "; path " + built.path.size() + " blocks to the " + (built.pathToFirst ? "first way in" : "nearest way out"));
            notes.append(pathNote);
        }
        notes.append(goalNote);
        final int wallCount = placed;
        final String text = built.clearsBox
            ? String.format("Maze generated: %d wall blocks, %d rooms (algo=%s, ways in=%d%s)", wallCount, built.roomCount,
                built.algorithm, built.waysIn, notes)
            : String.format("Maze generated: %d wall blocks (shape=%s, algo=%s, ways in=%d%s)", wallCount, built.shape,
                built.algorithm, built.waysIn, notes);
        return context.getSession().commit().thenApply(r -> new CommandResult(true, text));
    }

    /** The block a name gives ("gold_block", "minecraft:red_carpet", "ladder[facing=east]"), null when unknown. */
    private static Block block(SelectionCommandContext context, String name) {
        int at = name.indexOf('[');
        boolean named = (at < 0 ? name : name.substring(0, at)).contains(":");
        try {
            return context.getBlockProvider().getBlock(named ? name : "minecraft:" + name);
        } catch (IllegalArgumentException unknown) {
            return null;
        }
    }

    /** The active and global masks as one test on a spot (with the block there now); null when neither is set. */
    static Predicate<BlockPos3i> maskAllows(SelectionCommandContext context) {
        final Mask active = context.getActiveMask(), global = context.getGlobalMask();
        if (active == null && global == null) return null;
        return pos -> {
            Block cur = context.getWorldAccess().getBlock(pos);
            String id = cur != null ? cur.getId() : "minecraft:air";
            return (active == null || active.test(pos, id)) && (global == null || global.test(pos, id));
        };
    }

    /** Columns of a maze a mask leaves out (see {@link MazeBuilder#cutColumns}). */
    static int maskedColumns(MazeResult result, MazeLevels levels, Predicate<BlockPos3i> allows) {
        return MazeBuilder.cutColumns(result, levels, allows);
    }

    /**
     * {@code algo=dfs shape=circle entrances=n,s} as the engine's option key to value (a later repeat wins). The line
     * carries names, never letters, so no letter here can mean something else than a player's flag.
     */
    static Map<Character, String> options(String group) {
        Map<Character, String> out = new HashMap<>();
        if (group == null || group.trim().isEmpty()) return out;
        for (String t : group.trim().split("\\s+")) {
            int eq = t.indexOf('=');
            Character key = eq > 0 ? MazeOptionNames.key(t.substring(0, eq)) : null;
            if (key != null) out.put(key, t.substring(eq + 1));
        }
        return out;
    }

    @Override
    public String getUsageMessage() {
        return "Usage: maze <pattern> <room> [thickness] [algo=] [shape=rect|circle|half|quarter] [entrances=]\nExample: maze stone 3 1 shape=circle entrances=n,s";
    }
}
