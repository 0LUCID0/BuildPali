package dev.buildpali.core.logic.shape.maze;

import dev.buildpali.api.world.BlockPos3i;

import java.util.Random;

/**
 * Ultimate Maze Generator that unifies Classic Grid Mazes and Dungeon layouts.
 *
 * Automatically selects the appropriate algorithm based on input:
 * - Fixed sizes (e.g., "5" or "5,3") -> Classic Grid Maze (Recursive Backtracking)
 * - Random sizes (e.g., "3-7" or "5-8,3-6") -> Dungeon Layout (BSP)
 *
 * Usage:
 * ```java
 * UltimateMazeGenerator generator = new UltimateMazeGenerator();
 * MazeAlgorithm.MazeResult result = generator.generate(
 *     minX, minY, minZ, maxX, maxY, maxZ,
 *     "3-7",      // size spec (triggers BSP dungeon)
 *     1,          // wall thickness
 *     null,       // algorithm override (null = auto)
 *     12345L      // seed
 * );
 * ```
 */
public class UltimateMazeGenerator {

    /**
     * Generates a maze with automatic algorithm selection.
     *
     * @param minX minimum X coordinate
     * @param minY minimum Y coordinate (floor level)
     * @param minZ minimum Z coordinate
     * @param maxX maximum X coordinate
     * @param maxY maximum Y coordinate (ceiling level)
     * @param maxZ maximum Z coordinate
     * @param sizeSpec room size specification string
     * @param wallThickness wall thickness in blocks
     * @param algorithmOverride optional algorithm name to force (null for auto)
     * @param seed RNG seed (0 for random)
     * @return MazeResult containing wall, floor, and corridor positions
     */
    public MazeAlgorithm.MazeResult generate(
            int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ,
            String sizeSpec,
            int wallThickness,
            String algorithmOverride,
            long seed) {

        // Parse size spec
        RoomSizeSpec spec = RoomSizeSpec.parse(sizeSpec);

        // Get appropriate algorithm
        MazeAlgorithm algorithm = MazeAlgorithmFactory.getAlgorithm(spec, algorithmOverride);

        // Create RNG
        Random random = (seed != 0) ? new Random(seed) : java.util.concurrent.ThreadLocalRandom.current();

        // Generate maze
        return algorithm.generate(minX, minY, minZ, maxX, maxY, maxZ, spec, wallThickness, random);
    }

    /**
     * {@link #generate(int, int, int, int, int, int, String, int, String, long)} with doorways {@code doorWidth} wide
     * between rooms (0 for the usual); a dungeon layout (bsp) keeps its own.
     */
    public MazeAlgorithm.MazeResult generate(
            int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ,
            String sizeSpec,
            int wallThickness,
            String algorithmOverride,
            long seed,
            int doorWidth) {
        RoomSizeSpec spec = RoomSizeSpec.parse(sizeSpec);
        MazeAlgorithm algorithm = MazeAlgorithmFactory.getAlgorithm(spec, algorithmOverride);
        if (algorithm instanceof RecursiveBacktrackingMaze) ((RecursiveBacktrackingMaze) algorithm).setDoorWidth(doorWidth);
        Random random = (seed != 0) ? new Random(seed) : java.util.concurrent.ThreadLocalRandom.current();
        return algorithm.generate(minX, minY, minZ, maxX, maxY, maxZ, spec, wallThickness, random);
    }

    /**
     * Generates a maze with a pre-parsed RoomSizeSpec.
     */
    public MazeAlgorithm.MazeResult generate(
            int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ,
            RoomSizeSpec spec,
            int wallThickness,
            String algorithmOverride,
            long seed) {

        MazeAlgorithm algorithm = MazeAlgorithmFactory.getAlgorithm(spec, algorithmOverride);
        Random random = (seed != 0) ? new Random(seed) : java.util.concurrent.ThreadLocalRandom.current();

        return algorithm.generate(minX, minY, minZ, maxX, maxY, maxZ, spec, wallThickness, random);
    }

    /**
     * Generates a maze with simplified parameters using region bounds.
     */
    public MazeAlgorithm.MazeResult generate(
            BlockPos3i pos1, BlockPos3i pos2,
            String sizeSpec,
            int wallThickness,
            String algorithmOverride,
            long seed) {

        int minX = Math.min(pos1.getX(), pos2.getX());
        int minY = Math.min(pos1.getY(), pos2.getY());
        int minZ = Math.min(pos1.getZ(), pos2.getZ());
        int maxX = Math.max(pos1.getX(), pos2.getX());
        int maxY = Math.max(pos1.getY(), pos2.getY());
        int maxZ = Math.max(pos1.getZ(), pos2.getZ());

        return generate(minX, minY, minZ, maxX, maxY, maxZ, sizeSpec, wallThickness, algorithmOverride, seed);
    }

    /**
     * Quick generation with default wall thickness and auto algorithm.
     */
    public MazeAlgorithm.MazeResult generate(
            int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ,
            String sizeSpec) {

        return generate(minX, minY, minZ, maxX, maxY, maxZ, sizeSpec, 1, null, 0);
    }

    /**
     * Gets information about what algorithm would be used for a given spec.
     */
    public static String getAlgorithmInfo(String sizeSpec) {
        try {
            RoomSizeSpec spec = RoomSizeSpec.parse(sizeSpec);
            MazeAlgorithm algo = MazeAlgorithmFactory.getAlgorithm(spec, null);

            String type = spec.isRandom() ? "Dungeon (Random Rooms)" : "Classic Grid (Fixed Rooms)";
            return String.format("Spec: %s | Type: %s | Algorithm: %s",
                spec, type, algo.getAlgorithmId());
        } catch (IllegalArgumentException e) {
            return "Invalid spec: " + e.getMessage();
        }
    }
}

