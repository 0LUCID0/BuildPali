package dev.buildpali.core.logic.shape.maze;

import dev.buildpali.api.maze.MazeLayout;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Converts a maze layout to block positions for world placement.
 *
 * Handles:
 * - Scaling maze cells to actual block dimensions
 * - Wall height
 * - Inner/outer wall thickness
 * - Corridor width
 * - Floor and ceiling options
 */
public class MazeBlockPlacer {

    private final MazeConfigImpl config;
    private final MazeLayout layout;
    private final BlockPos3i origin;

    public MazeBlockPlacer(MazeConfigImpl config, MazeLayout layout, BlockPos3i origin) {
        this.config = config;
        this.layout = layout;
        this.origin = origin;
    }

    /**
     * Result containing wall and floor block positions.
     */
    public static class PlacementResult {
        public final List<BlockPos3i> wallPositions;
        public final List<BlockPos3i> floorPositions;
        public final int totalBlocks;

        public PlacementResult(List<BlockPos3i> walls, List<BlockPos3i> floors) {
            this.wallPositions = walls;
            this.floorPositions = floors;
            this.totalBlocks = walls.size() + floors.size();
        }
    }

    /**
     * Generates all block positions for the maze.
     *
     * @param includeFloor whether to include floor blocks
     * @param includeCeiling whether to include ceiling blocks
     * @return PlacementResult with wall and floor positions
     */
    public PlacementResult generatePositions(boolean includeFloor, boolean includeCeiling) {
        List<BlockPos3i> wallPositions = new ArrayList<>();
        List<BlockPos3i> floorPositions = new ArrayList<>();

        int gridW = layout.getWidth();
        int gridH = layout.getHeight();

        // Calculate block scale factors
        int cellBlockSize = config.getCellWidth();  // Size of each cell in blocks
        int wallHeight = config.getWallHeight();

        // For each grid cell, determine if it's a wall or passage
        for (int gx = 0; gx < gridW; gx++) {
            for (int gz = 0; gz < gridH; gz++) {
                boolean isWall = layout.isWall(gx, gz);

                // Calculate world block range for this grid cell
                int blockX = origin.getX() + gx * cellBlockSize;
                int blockZ = origin.getZ() + gz * cellBlockSize;

                if (isWall) {
                    // Place wall blocks
                    for (int dx = 0; dx < cellBlockSize; dx++) {
                        for (int dz = 0; dz < cellBlockSize; dz++) {
                            for (int dy = 0; dy < wallHeight; dy++) {
                                wallPositions.add(BlockPos3i.of(
                                    blockX + dx,
                                    origin.getY() + dy,
                                    blockZ + dz
                                ));
                            }
                        }
                    }
                } else {
                    // Passage - optionally place floor
                    if (includeFloor) {
                        for (int dx = 0; dx < cellBlockSize; dx++) {
                            for (int dz = 0; dz < cellBlockSize; dz++) {
                                floorPositions.add(BlockPos3i.of(
                                    blockX + dx,
                                    origin.getY() - 1,  // Floor is below origin
                                    blockZ + dz
                                ));
                            }
                        }
                    }

                    // Optionally place ceiling
                    if (includeCeiling) {
                        for (int dx = 0; dx < cellBlockSize; dx++) {
                            for (int dz = 0; dz < cellBlockSize; dz++) {
                                wallPositions.add(BlockPos3i.of(
                                    blockX + dx,
                                    origin.getY() + wallHeight,
                                    blockZ + dz
                                ));
                            }
                        }
                    }
                }
            }
        }

        return new PlacementResult(wallPositions, floorPositions);
    }

    /**
     * Streams block positions to a consumer for direct placement.
     * More memory efficient for large mazes.
     *
     * @param wallBlock block to use for walls
     * @param floorBlock block to use for floor (can be null to skip floor)
     * @param consumer receives (position, block) pairs
     */
    public void streamBlocks(Block wallBlock, Block floorBlock, BiConsumer<BlockPos3i, Block> consumer) {
        int gridW = layout.getWidth();
        int gridH = layout.getHeight();
        int cellBlockSize = config.getCellWidth();
        int wallHeight = config.getWallHeight();

        for (int gx = 0; gx < gridW; gx++) {
            for (int gz = 0; gz < gridH; gz++) {
                boolean isWall = layout.isWall(gx, gz);

                int blockX = origin.getX() + gx * cellBlockSize;
                int blockZ = origin.getZ() + gz * cellBlockSize;

                if (isWall) {
                    for (int dx = 0; dx < cellBlockSize; dx++) {
                        for (int dz = 0; dz < cellBlockSize; dz++) {
                            for (int dy = 0; dy < wallHeight; dy++) {
                                consumer.accept(
                                    BlockPos3i.of(blockX + dx, origin.getY() + dy, blockZ + dz),
                                    wallBlock
                                );
                            }
                        }
                    }
                } else if (floorBlock != null) {
                    for (int dx = 0; dx < cellBlockSize; dx++) {
                        for (int dz = 0; dz < cellBlockSize; dz++) {
                            consumer.accept(
                                BlockPos3i.of(blockX + dx, origin.getY() - 1, blockZ + dz),
                                floorBlock
                            );
                        }
                    }
                }
            }
        }
    }

    /**
     * Calculate the total size of the maze in blocks.
     */
    public BlockPos3i getMazeSize() {
        int cellBlockSize = config.getCellWidth();
        return BlockPos3i.of(
            layout.getWidth() * cellBlockSize,
            config.getWallHeight(),
            layout.getHeight() * cellBlockSize
        );
    }
}

