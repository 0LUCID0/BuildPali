package dev.buildpali.core.logic.shape.maze;

import java.util.Random;

/**
 * Recursive Division Maze Strategy.
 *
 * Creates mazes with long straight corridors and perpendicular paths.
 * - Starts with empty space, recursively divides with walls
 * - Each wall has exactly one passage
 * - Creates "Office" or "Building" style layouts
 *
 * Best for: Building interiors, structured layouts
 */
public class RecursiveDivisionStrategy implements MazeStrategy {

    @Override
    public String getId() {
        return "division";
    }

    @Override
    public String getName() {
        return "Recursive Division";
    }

    @Override
    public boolean supportsRandomSize() {
        return false;
    }

    @Override
    public MazeGrid generate(int gridWidth, int gridHeight, Random random) {
        MazeGrid grid = new MazeGrid(gridWidth, gridHeight);
        grid.clearAllWalls(); // Start with NO walls (open space)

        // Add border walls
        addBorderWalls(grid, gridWidth, gridHeight);

        // Recursively divide
        divide(grid, 0, 0, gridWidth, gridHeight, random);

        return grid;
    }

    private void addBorderWalls(MazeGrid grid, int width, int height) {
        // Right edge walls
        for (int z = 0; z < height; z++) {
            grid.setRightWall(width - 1, z, true);
        }
        // Bottom edge walls
        for (int x = 0; x < width; x++) {
            grid.setBottomWall(x, height - 1, true);
        }
    }

    /**
     * Recursively divides a region with a wall and passage.
     */
    private void divide(MazeGrid grid, int x, int z, int width, int height, Random random) {
        // Base case: region too small to divide
        if (width < 2 || height < 2) return;

        // Choose division orientation based on shape
        boolean horizontal;
        if (width < height) {
            horizontal = true;  // Divide horizontally (wall runs left-right)
        } else if (height < width) {
            horizontal = false; // Divide vertically (wall runs up-down)
        } else {
            horizontal = random.nextBoolean();
        }

        if (horizontal && height >= 2) {
            // Horizontal wall: pick row to place wall below
            int wallZ = z + random.nextInt(height - 1);
            // Place wall along entire width
            for (int wx = x; wx < x + width; wx++) {
                grid.setBottomWall(wx, wallZ, true);
            }
            // Create passage at random position
            int passageX = x + random.nextInt(width);
            grid.setBottomWall(passageX, wallZ, false);

            // Recurse on both sides
            int topHeight = wallZ - z + 1;
            int bottomHeight = height - topHeight;
            divide(grid, x, z, width, topHeight, random);
            divide(grid, x, wallZ + 1, width, bottomHeight, random);

        } else if (!horizontal && width >= 2) {
            // Vertical wall: pick column to place wall to the right of
            int wallX = x + random.nextInt(width - 1);
            // Place wall along entire height
            for (int wz = z; wz < z + height; wz++) {
                grid.setRightWall(wallX, wz, true);
            }
            // Create passage at random position
            int passageZ = z + random.nextInt(height);
            grid.setRightWall(wallX, passageZ, false);

            // Recurse on both sides
            int leftWidth = wallX - x + 1;
            int rightWidth = width - leftWidth;
            divide(grid, x, z, leftWidth, height, random);
            divide(grid, wallX + 1, z, rightWidth, height, random);
        }
    }
}

