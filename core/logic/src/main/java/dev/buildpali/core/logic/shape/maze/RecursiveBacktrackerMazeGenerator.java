package dev.buildpali.core.logic.shape.maze;

import dev.buildpali.api.maze.MazeConfig;
import dev.buildpali.api.maze.MazeGenerator;
import dev.buildpali.api.maze.MazeLayout;
import dev.buildpali.api.math.MathUtil;


import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Maze generator using the Recursive Backtracker (Depth-First Search) algorithm.
 *
 * <p>This implementation integrates with {@link SmartEntryDetector} to automatically
 * detect and handle multiple entry/exit points from the surrounding terrain.</p>
 *
 * <h2>Algorithm Overview</h2>
 * <ol>
 *   <li>Start from a chosen cell (typically near detected entrance)</li>
 *   <li>Mark current cell as visited</li>
 *   <li>While there are unvisited neighbors:
 *     <ul>
 *       <li>Choose a random unvisited neighbor</li>
 *       <li>Remove wall between current and neighbor</li>
 *       <li>Move to neighbor and repeat</li>
 *     </ul>
 *   </li>
 *   <li>If no unvisited neighbors, backtrack</li>
 *   <li>Continue until all cells visited</li>
 * </ol>
 *
 * <h2>Properties</h2>
 * <ul>
 *   <li>Generates a <b>perfect maze</b> (spanning tree - exactly one path between any two points)</li>
 *   <li>All cells are connected (no isolated areas)</li>
 *   <li>Creates long, winding corridors with few dead-ends at the start</li>
 * </ul>
 *
 * @author BuildPali
 */
public class RecursiveBacktrackerMazeGenerator implements MazeGenerator {

    // Direction offsets for grid navigation (N, S, E, W)
    private static final int[][] DIRECTIONS = {
        {0, -2},  // North (skip wall cell)
        {0, 2},   // South
        {2, 0},   // East
        {-2, 0}   // West
    };

    @Override
    public MazeLayout generate(MazeConfig config) {
        // Default to 10x10 cells if no dimensions provided
        return generate(10, 10, config.getSeed());
    }

    /**
     * Generates a maze with specified dimensions.
     *
     * @param cellsX number of cells in X direction
     * @param cellsZ number of cells in Z direction
     * @param seed RNG seed
     * @return the generated maze layout
     */
    public MazeLayout generate(int cellsX, int cellsZ, long seed) {
        // Create internal grid (odd dimensions for wall/passage pattern)
        int gridW = cellsX * 2 + 1;
        int gridH = cellsZ * 2 + 1;

        boolean[][] walls = new boolean[gridW][gridH];

        // Initialize all as walls
        for (int x = 0; x < gridW; x++) {
            for (int z = 0; z < gridH; z++) {
                walls[x][z] = true;
            }
        }

        // Generate maze using recursive backtracker
        Random random = seed != 0 ? new Random(seed) : ThreadLocalRandom.current();
        generateMaze(walls, gridW, gridH, 1, 1, random);

        return new ArrayMazeLayout(walls, gridW, gridH);
    }

    /**
     * Generates a maze with custom start position (for SmartEntryDetector integration).
     *
     * @param cellsX number of cells in X direction
     * @param cellsZ number of cells in Z direction
     * @param startX start X in passage coordinates (0 to cellsX-1)
     * @param startZ start Z in passage coordinates (0 to cellsZ-1)
     * @param seed RNG seed
     * @return the generated maze layout
     */
    public MazeLayout generate(int cellsX, int cellsZ, int startX, int startZ, long seed) {
        int gridW = cellsX * 2 + 1;
        int gridH = cellsZ * 2 + 1;

        boolean[][] walls = new boolean[gridW][gridH];

        for (int x = 0; x < gridW; x++) {
            for (int z = 0; z < gridH; z++) {
                walls[x][z] = true;
            }
        }

        // Convert passage coordinates to grid coordinates
        int gridStartX = startX * 2 + 1;
        int gridStartZ = startZ * 2 + 1;

        // Clamp to valid range
        gridStartX = MathUtil.clamp(gridStartX, 1, gridW - 2);
        gridStartZ = MathUtil.clamp(gridStartZ, 1, gridH - 2);

        // Ensure odd coordinates (passage cells)
        if (gridStartX % 2 == 0) gridStartX++;
        if (gridStartZ % 2 == 0) gridStartZ++;

        Random random = seed != 0 ? new Random(seed) : ThreadLocalRandom.current();
        generateMaze(walls, gridW, gridH, gridStartX, gridStartZ, random);

        return new ArrayMazeLayout(walls, gridW, gridH);
    }

    /**
     * Core maze generation using iterative DFS (avoids stack overflow for large mazes).
     */
    private void generateMaze(boolean[][] walls, int gridW, int gridH,
                               int startX, int startZ, Random random) {
        int[] stack = new int[gridW * gridH];
        int stackSize = 0;

        // Mark start as passage
        walls[startX][startZ] = false;
        stack[stackSize++] = (startX << 16) | (startZ & 0xFFFF);

        while (stackSize > 0) {
            int current = stack[stackSize - 1];
            int cx = (current >> 16) & 0xFFFF;
            int cz = current & 0xFFFF;

            // Find unvisited neighbors
            int neighborCount = 0;
            int c0 = -1, c1 = -1, c2 = -1, c3 = -1;

            for (int i = 0; i < 4; i++) {
                int[] dir = DIRECTIONS[i];
                int nx = cx + dir[0];
                int nz = cz + dir[1];

                // Check bounds and if neighbor is still a wall (unvisited)
                if (nx > 0 && nx < gridW - 1 && nz > 0 && nz < gridH - 1
                    && walls[nx][nz]) {
                    if (neighborCount == 0) c0 = i;
                    else if (neighborCount == 1) c1 = i;
                    else if (neighborCount == 2) c2 = i;
                    else c3 = i;
                    neighborCount++;
                }
            }

            if (neighborCount > 0) {
                // Choose random neighbor
                int choice = random.nextInt(neighborCount);
                int dirIdx = (choice == 0) ? c0 : (choice == 1) ? c1 : (choice == 2) ? c2 : c3;
                int[] dir = DIRECTIONS[dirIdx];
                int nx = cx + dir[0];
                int nz = cz + dir[1];
                int wallDx = dir[0] / 2;
                int wallDz = dir[1] / 2;

                // Remove wall between current and neighbor
                walls[cx + wallDx][cz + wallDz] = false;

                // Mark neighbor as passage
                walls[nx][nz] = false;

                // Push neighbor to stack
                stack[stackSize++] = (nx << 16) | (nz & 0xFFFF);
            } else {
                // Backtrack
                stackSize--;
            }
        }
    }

    /**
     * Simple array-based MazeLayout implementation.
     */
    private static class ArrayMazeLayout implements MazeLayout {
        private final boolean[][] walls;
        private final int width;
        private final int height;

        ArrayMazeLayout(boolean[][] walls, int width, int height) {
            this.walls = walls;
            this.width = width;
            this.height = height;
        }

        @Override
        public int getWidth() {
            return width;
        }

        @Override
        public int getHeight() {
            return height;
        }

        @Override
        public boolean isWall(int x, int z) {
            if (x < 0 || x >= width || z < 0 || z >= height) {
                return true; // Out of bounds = wall
            }
            return walls[x][z];
        }
    }
}

