package dev.buildpali.core.logic.shape.maze;

import java.util.*;

/**
 * Growing Tree Maze Strategy.
 *
 * Flexible algorithm that can mimic DFS, Prim's, or hybrid behavior
 * based on cell selection method.
 * - Configurable: newest (like DFS), random (like Prim's), oldest, or mixed
 * - Creates varied maze structures
 *
 * Best for: Customizable maze characteristics
 */
public class GrowingTreeStrategy implements MazeStrategy {

    private static final int[] DX = {1, 0, -1, 0};
    private static final int[] DZ = {0, 1, 0, -1};

    // Selection mode: 0=newest (DFS), 1=random (Prim), 2=oldest, 3=mixed
    private final int selectionMode;

    public GrowingTreeStrategy() {
        this(3); // Default: mixed mode
    }

    public GrowingTreeStrategy(int selectionMode) {
        this.selectionMode = selectionMode;
    }

    @Override
    public String getId() {
        return "grow";
    }

    @Override
    public String getName() {
        return "Growing Tree";
    }

    @Override
    public boolean supportsRandomSize() {
        return true; // Can work with varied room sizes
    }

    @Override
    public MazeGrid generate(int gridWidth, int gridHeight, Random random) {
        MazeGrid grid = new MazeGrid(gridWidth, gridHeight);
        grid.fillAllWalls();

        int totalCells = gridWidth * gridHeight;
        boolean[] visited = new boolean[totalCells];

        // Active cells list with packed coordinates (cx << 16 | cz)
        List<Integer> activeCells = new ArrayList<>();

        // Start at random cell
        int startX = random.nextInt(gridWidth);
        int startZ = random.nextInt(gridHeight);
        visited[grid.index(startX, startZ)] = true;
        activeCells.add((startX << 16) | (startZ & 0xFFFF));

        // Direction shuffle array
        int[] dirs = {0, 1, 2, 3};

        while (!activeCells.isEmpty()) {
            // Select cell based on mode
            int cellIdx = selectCell(activeCells, random);
            int packed = activeCells.get(cellIdx);
            int cx = (packed >> 16) & 0xFFFF;
            int cz = packed & 0xFFFF;

            // Shuffle directions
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
                        // Remove wall
                        removeWall(grid, cx, cz, d);

                        visited[nIdx] = true;
                        activeCells.add((nx << 16) | (nz & 0xFFFF));
                        found = true;
                        break;
                    }
                }
            }

            if (!found) {
                // No unvisited neighbors, remove from active list
                activeCells.remove(cellIdx);
            }
        }

        return grid;
    }

    private int selectCell(List<Integer> cells, Random random) {
        int size = cells.size();
        switch (selectionMode) {
            case 0: // Newest (like DFS)
                return size - 1;
            case 1: // Random (like Prim's)
                return random.nextInt(size);
            case 2: // Oldest
                return 0;
            case 3: // Mixed: 50% newest, 50% random
            default:
                return random.nextBoolean() ? size - 1 : random.nextInt(size);
        }
    }

    private void removeWall(MazeGrid grid, int x, int z, int direction) {
        switch (direction) {
            case 0: grid.setRightWall(x, z, false); break;
            case 1: grid.setBottomWall(x, z, false); break;
            case 2: if (x > 0) grid.setRightWall(x - 1, z, false); break;
            case 3: if (z > 0) grid.setBottomWall(x, z - 1, false); break;
        }
    }
}

