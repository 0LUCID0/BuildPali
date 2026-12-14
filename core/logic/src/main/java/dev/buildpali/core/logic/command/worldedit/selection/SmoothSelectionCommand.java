package dev.buildpali.core.logic.command.worldedit.selection;

import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.command.worldedit.WorldEditCommandsHelper;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext.SelectionBounds;
import dev.buildpali.api.math.MathUtil;


import java.util.concurrent.CompletableFuture;

/**
 * Evens out bumps in the terrain surface of the selection over a number of passes.
 * Smoothes heights of the terrain surface in selection.
 * Usage: /bp smooth [iterations]
 */
public class SmoothSelectionCommand implements SelectionCommand {

    @Override
    public String getId() {
        return "smooth";
    }

    @Override
    public String getPatternString() {
        return "^(?://|/?bp\\s+)?smooth(?:\\s+(\\d+))?$";
    }

    @Override
    public CompletableFuture<CommandResult> execute(SelectionCommandContext context) {
        if (!context.hasSelection()) {
            return CompletableFuture.completedFuture(CommandResult.refused("msg.engine.no_selection"));
        }

        String iterStr = context.getGroup(1);
        int iterations = iterStr != null ? Integer.parseInt(iterStr) : 1;
        iterations = MathUtil.clamp(iterations, 1, 5);

        SelectionBounds bounds = context.getBounds();
        if (context.getWorldAccess() != null) {
            context.getWorldAccess().flush();
            context.getWorldAccess().prefetch(
                bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX(), bounds.maxY(), bounds.maxZ());
        }
        int widthX = bounds.maxX() - bounds.minX() + 1;
        int widthZ = bounds.maxZ() - bounds.minZ() + 1;
        int[][] originalHeights = new int[widthX][widthZ];
        int[][] heights = new int[widthX][widthZ];
        Block[][] topBlocks = new Block[widthX][widthZ];

        // Initial height map in chunk-column order
        int minCx = bounds.minX() >> 4;
        int maxCx = bounds.maxX() >> 4;
        int minCz = bounds.minZ() >> 4;
        int maxCz = bounds.maxZ() >> 4;
        for (int cx = minCx; cx <= maxCx; cx++) {
            int sx0 = Math.max(bounds.minX(), cx << 4);
            int sx1 = Math.min(bounds.maxX(), (cx << 4) + 15);
            for (int cz = minCz; cz <= maxCz; cz++) {
                int sz0 = Math.max(bounds.minZ(), cz << 4);
                int sz1 = Math.min(bounds.maxZ(), (cz << 4) + 15);
                for (int x = sx0; x <= sx1; x++) {
                    int ix = x - bounds.minX();
                    for (int z = sz0; z <= sz1; z++) {
                        int iz = z - bounds.minZ();
                        int topY = WorldEditCommandsHelper.findTopSolidY(
                            context.getWorldAccess(), x, z, bounds.minY(), bounds.maxY());
                        originalHeights[ix][iz] = topY;
                        heights[ix][iz] = topY;
                        if (topY >= bounds.minY()) {
                            topBlocks[ix][iz] = context.getWorldAccess().getBlockSnapshot(x, topY, z);
                        }
                    }
                }
            }
        }

        // Smooth iterations
        for (int iter = 0; iter < iterations; iter++) {
            int[][] next = new int[widthX][widthZ];
            for (int ix = 0; ix < widthX; ix++) {
                for (int iz = 0; iz < widthZ; iz++) {
                    int sum = 0;
                    int count = 0;
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            int nx = ix + dx;
                            int nz = iz + dz;
                            if (nx < 0 || nz < 0 || nx >= widthX || nz >= widthZ) continue;
                            sum += heights[nx][nz];
                            count++;
                        }
                    }
                    next[ix][iz] = count > 0 ? Math.round((float) sum / count) : heights[ix][iz];
                }
            }
            heights = next;
        }

        Block air = context.getBlockProvider().getBlock("minecraft:air");
        if (air == null) air = context.getBlockProvider().getBlock("air");

        // Apply smoothed heights in chunk-column order reusing originalHeights
        for (int cx = minCx; cx <= maxCx; cx++) {
            int sx0 = Math.max(bounds.minX(), cx << 4);
            int sx1 = Math.min(bounds.maxX(), (cx << 4) + 15);
            for (int cz = minCz; cz <= maxCz; cz++) {
                int sz0 = Math.max(bounds.minZ(), cz << 4);
                int sz1 = Math.min(bounds.maxZ(), (cz << 4) + 15);
                for (int x = sx0; x <= sx1; x++) {
                    int ix = x - bounds.minX();
                    for (int z = sz0; z <= sz1; z++) {
                        int iz = z - bounds.minZ();
                        int targetY = heights[ix][iz];
                        int originalTop = originalHeights[ix][iz];
                        Block topBlock = topBlocks[ix][iz];
                        if (topBlock == null) topBlock = context.getBlockProvider().getBlock("minecraft:dirt");
                        if (topBlock == null) continue;

                        if (targetY > bounds.maxY()) targetY = bounds.maxY();
                        if (targetY < bounds.minY()) targetY = bounds.minY();

                        // Clear above target
                        for (int y = targetY + 1; y <= Math.max(originalTop, targetY); y++) {
                            if (air != null) {
                                WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                                    context.getActiveMask(), context.getGlobalMask(), BlockPos3i.of(x, y, z), air);
                            }
                        }
                        // Fill up to target with topBlock
                        for (int y = bounds.minY(); y <= targetY; y++) {
                            WorldEditCommandsHelper.setBlockIfWithin(context.getSession(), context.getWorldAccess(),
                                context.getActiveMask(), context.getGlobalMask(), BlockPos3i.of(x, y, z), topBlock);
                        }
                    }
                }
            }
        }

        final int appliedIterations = iterations;
        return context.getSession().commit().thenApply(result ->
            new CommandResult(true, String.format("Smoothed terrain (%d iterations), %d blocks updated", appliedIterations, result.getSuccessCount()))
        );
    }

    @Override
    public String getUsageMessage() {
        return "Usage: /bp smooth [iterations]\nExample: /bp smooth 3";
    }
}
