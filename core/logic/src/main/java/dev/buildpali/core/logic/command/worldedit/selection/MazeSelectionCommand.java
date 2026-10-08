package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;
import dev.buildpali.core.logic.shape.maze.MazeAlgorithm.MazeResult;
import dev.buildpali.core.logic.shape.maze.UltimateMazeGenerator;


import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;

import java.util.concurrent.CompletableFuture;

/**
 * Maze selection command.
 * Usage: maze <block> <roomSize> [wallThick] [-a algo]
 */
public class MazeSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "maze";
    }

    @Override
    public String getPatternString() {
        return "^maze\\s+(\\S+)\\s+(\\d+)(?:\\s+(\\d+))?(?:\\s+-a\\s+(\\w+))?$";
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

        Block wallBlock = context.getBlockProvider().getBlock("minecraft:" + blockId);
        if (wallBlock == null) wallBlock = context.getBlockProvider().getBlock(blockId);
        if (wallBlock == null) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.unknown_block", "block", blockId));
        }

        final Block wBlock = wallBlock;
        Block air = context.getBlockProvider().getBlock("minecraft:air");
        SelectionBounds bounds = context.getBounds();

        // 1. Clear with air
        if (air != null) {
            for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
                for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                    for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                        context.getSession().setBlock(BlockPos3i.of(x, y, z), air);
                    }
                }
            }
        }

        // 2. Generate maze
        UltimateMazeGenerator gen =
                new UltimateMazeGenerator();
        MazeResult result =
                gen.generate(bounds.minX(), bounds.minY(), bounds.minZ(),
                        bounds.maxX(), bounds.maxY(), bounds.maxZ(),
                        String.valueOf(roomSize), wallThick, algo, 0L);

        // 3. Place wall blocks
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
        return context.getSession().commit().thenApply(r ->
            new CommandResult(true, String.format("Maze generated: %d wall blocks, %d rooms (algo=%s)", wallCount, roomCount, algo))
        );
    }

    @Override
    public String getUsageMessage() {
        return "Usage: maze <block> <roomSize> [wallThick] [-a algo]\nExample: maze stone 3 1 -a dfs";
    }
}
