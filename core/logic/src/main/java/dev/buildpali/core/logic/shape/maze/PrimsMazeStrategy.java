package dev.buildpali.core.logic.shape.maze;

import java.util.*;

/**
 * Prim's Algorithm Maze Strategy.
 *
 * Creates mazes with many short dead ends and complex branching.
 * - Starts from random cell, expands to random frontier
 * - More uniform distribution than DFS
 * - Good for puzzle mazes where player can see options
 *
 * Best for: Puzzle mazes, complex branching paths
 */
public class PrimsMazeStrategy implements MazeStrategy {

    private static final int[] DX = {1, 0, -1, 0};
    private static final int[] DZ = {0, 1, 0, -1};

    @Override
    public String getId() {
        return "prim";
    }

    @Override
    public String getName() {
        return "Prim's Algorithm";
    }

    @Override
    public boolean supportsRandomSize() {
        return false;
    }

    @Override
    public MazeGrid generate(int gridWidth, int gridHeight, Random random) {
        MazeGrid grid = new MazeGrid(gridWidth, gridHeight);
        grid.fillAllWalls();

        int totalCells = gridWidth * gridHeight;
        boolean[] inMaze = new boolean[totalCells];

        // Frontier: cells adjacent to maze but not yet in it
        // Store as packed int: (x << 16) | z
        List<Integer> frontier = new ArrayList<>();

        // Start at random cell
        int startX = random.nextInt(gridWidth);
        int startZ = random.nextInt(gridHeight);
        inMaze[grid.index(startX, startZ)] = true;

        // Add neighbors to frontier
        addToFrontier(startX, startZ, gridWidth, gridHeight, inMaze, frontier);

        while (!frontier.isEmpty()) {
            // Pick random frontier cell
            int idx = random.nextInt(frontier.size());
            int packed = frontier.get(idx);
            frontier.set(idx, frontier.get(frontier.size() - 1));
            frontier.remove(frontier.size() - 1);

            int fx = (packed >> 16) & 0xFFFF;
            int fz = packed & 0xFFFF;

            // Skip if already in maze
            if (inMaze[grid.index(fx, fz)]) continue;

            // Find neighbors that are in maze
            List<int[]> inMazeNeighbors = new ArrayList<>();
            for (int d = 0; d < 4; d++) {
                int nx = fx + DX[d];
                int nz = fz + DZ[d];
                if (nx >= 0 && nx < gridWidth && nz >= 0 && nz < gridHeight) {
                    if (inMaze[grid.index(nx, nz)]) {
                        inMazeNeighbors.add(new int[]{nx, nz, d});
                    }
                }
            }

            if (!inMazeNeighbors.isEmpty()) {
                // Connect to random in-maze neighbor
                int[] neighbor = inMazeNeighbors.get(random.nextInt(inMazeNeighbors.size()));
                int d = neighbor[2];

                // Remove wall between frontier cell and neighbor
                removeWall(grid, fx, fz, d);

                // Add frontier cell to maze
                inMaze[grid.index(fx, fz)] = true;

                // Add new frontier cells
                addToFrontier(fx, fz, gridWidth, gridHeight, inMaze, frontier);
            }
        }

        return grid;
    }

    private void addToFrontier(int x, int z, int width, int height,
                               boolean[] inMaze, List<Integer> frontier) {
        for (int d = 0; d < 4; d++) {
            int nx = x + DX[d];
            int nz = z + DZ[d];
            if (nx >= 0 && nx < width && nz >= 0 && nz < height) {
                int idx = nx * height + nz;
                if (!inMaze[idx]) {
                    frontier.add((nx << 16) | nz);
                }
            }
        }
    }

    private void removeWall(MazeGrid grid, int x, int z, int direction) {
        // Remove wall in opposite direction (from neighbor to this cell)
        switch (direction) {
            case 0: // Neighbor is to the right, remove our right wall
                grid.setRightWall(x, z, false);
                break;
            case 1: // Neighbor is below, remove our bottom wall
                grid.setBottomWall(x, z, false);
                break;
            case 2: // Neighbor is to the left, remove their right wall
                if (x > 0) grid.setRightWall(x - 1, z, false);
                break;
            case 3: // Neighbor is above, remove their bottom wall
                if (z > 0) grid.setBottomWall(x, z - 1, false);
                break;
        }
    }
}

