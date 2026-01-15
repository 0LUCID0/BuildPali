package dev.buildpali.core.logic.shape.maze;

import java.util.Random;

/**
 * Recursive Backtracking (DFS) Maze Strategy.
 *
 * Creates perfect mazes with long, winding corridors.
 * - Guaranteed to visit every cell exactly once
 * - No loops (perfect maze)
 * - Tends to create long passages with few dead ends
 *
 * Best for: Classic labyrinth style, fixed-size rooms
 */
public class RecursiveBacktrackingStrategy implements MazeStrategy {

    // Direction offsets (right, down, left, up)
    private static final int[] DX = {1, 0, -1, 0};
    private static final int[] DZ = {0, 1, 0, -1};

    @Override
    public String getId() {
        return "dfs";
    }

    @Override
    public String getName() {
        return "Recursive Backtracking (DFS)";
    }

    @Override
    public boolean supportsRandomSize() {
        return false; // Fixed grid only
    }

    @Override
    public MazeGrid generate(int gridWidth, int gridHeight, Random random) {
        MazeGrid grid = new MazeGrid(gridWidth, gridHeight);
        grid.fillAllWalls(); // Start with all walls

        int totalCells = gridWidth * gridHeight;

        // Visited cells
        boolean[] visited = new boolean[totalCells];

        // DFS stack (explicit to avoid stack overflow)
        int[] stackX = new int[totalCells];
        int[] stackZ = new int[totalCells];
        int stackSize = 0;

        // Start at random cell
        int startX = random.nextInt(gridWidth);
        int startZ = random.nextInt(gridHeight);

        visited[grid.index(startX, startZ)] = true;
        stackX[stackSize] = startX;
        stackZ[stackSize] = startZ;
        stackSize++;

        // Reusable direction array for shuffling
        int[] dirs = {0, 1, 2, 3};

        while (stackSize > 0) {
            int cx = stackX[stackSize - 1];
            int cz = stackZ[stackSize - 1];

            // Shuffle directions (Fisher-Yates)
            for (int i = 3; i > 0; i--) {
                int j = random.nextInt(i + 1);
                int temp = dirs[i];
                dirs[i] = dirs[j];
                dirs[j] = temp;
            }

            // Find unvisited neighbor
            boolean found = false;
            for (int d : dirs) {
                int nx = cx + DX[d];
                int nz = cz + DZ[d];

                if (nx >= 0 && nx < gridWidth && nz >= 0 && nz < gridHeight) {
                    int nIdx = grid.index(nx, nz);
                    if (!visited[nIdx]) {
                        // Remove wall between current and neighbor
                        removeWall(grid, cx, cz, d);

                        visited[nIdx] = true;
                        stackX[stackSize] = nx;
                        stackZ[stackSize] = nz;
                        stackSize++;
                        found = true;
                        break;
                    }
                }
            }

            if (!found) {
                stackSize--; // Backtrack
            }
        }

        return grid;
    }

    private void removeWall(MazeGrid grid, int x, int z, int direction) {
        switch (direction) {
            case 0: // Right
                grid.setRightWall(x, z, false);
                break;
            case 1: // Down
                grid.setBottomWall(x, z, false);
                break;
            case 2: // Left
                if (x > 0) grid.setRightWall(x - 1, z, false);
                break;
            case 3: // Up
                if (z > 0) grid.setBottomWall(x, z - 1, false);
                break;
        }
    }
}

