package dev.buildpali.core.logic.shape.maze;

import dev.buildpali.api.world.BlockPos3i;
import java.util.*;

/**
 * Utility class for common maze generation operations.
 */
public final class MazeUtils {

    private MazeUtils() {} // Prevent instantiation

    // ==================== GEOMETRY ====================

    /**
     * Checks if two rectangles intersect with optional padding.
     */
    public static boolean intersects(int x1, int z1, int w1, int d1,
                                     int x2, int z2, int w2, int d2,
                                     int padding) {
        return !(x1 + w1 + padding <= x2 ||
                 x2 + w2 + padding <= x1 ||
                 z1 + d1 + padding <= z2 ||
                 z2 + d2 + padding <= z1);
    }

    /**
     * Calculates the center point of a rectangle.
     */
    public static int[] center(int x, int z, int width, int depth) {
        return new int[]{x + width / 2, z + depth / 2};
    }

    /**
     * Calculates Manhattan distance between two points.
     */
    public static int manhattanDistance(int x1, int z1, int x2, int z2) {
        return Math.abs(x1 - x2) + Math.abs(z1 - z2);
    }

    // ==================== GRID OPERATIONS ====================

    /**
     * Converts grid coordinates to world coordinates.
     */
    public static BlockPos3i gridToWorld(int gx, int gz, int cellWidth, int cellDepth,
                                         int minX, int minY, int minZ) {
        return BlockPos3i.of(
            minX + gx * cellWidth,
            minY,
            minZ + gz * cellDepth
        );
    }

    /**
     * Packs x/z coordinates into a single long for use as map key.
     */
    public static long packCoords(int x, int z) {
        return ((long) x << 32) | (z & 0xFFFFFFFFL);
    }

    /**
     * Unpacks x coordinate from packed long.
     */
    public static int unpackX(long packed) {
        return (int) (packed >> 32);
    }

    /**
     * Unpacks z coordinate from packed long.
     */
    public static int unpackZ(long packed) {
        return (int) packed;
    }

    // ==================== CORRIDOR CALCULATIONS ====================

    /**
     * Calculates optimal corridor width based on room dimensions.
     * Uses the smaller dimension to prevent oversized corridors.
     */
    public static int calculateCorridorWidth(int roomWidth, int roomDepth) {
        int minDim = Math.min(roomWidth, roomDepth);
        if (minDim <= 4) return 1;
        if (minDim <= 7) return 2;
        if (minDim <= 12) return 3;
        return 4;
    }

    /**
     * Calculates separate corridor widths for horizontal and vertical passages.
     * @return int[2]: {horizontalWidth, verticalWidth}
     */
    public static int[] calculateCorridorWidths(int roomWidth, int roomDepth) {
        // Horizontal corridors (X-axis movement) use room depth
        int horizontal = calculateCorridorWidth(roomDepth, roomDepth);
        // Vertical corridors (Z-axis movement) use room width
        int vertical = calculateCorridorWidth(roomWidth, roomWidth);
        return new int[]{horizontal, vertical};
    }

    /**
     * Adjusts corridor width to match room parity (odd/even).
     */
    public static int adjustCorridorParity(int roomSize, int corridorWidth) {
        boolean roomOdd = (roomSize % 2) == 1;
        boolean corridorOdd = (corridorWidth % 2) == 1;

        if (roomOdd == corridorOdd) {
            return corridorWidth;
        }

        // Adjust to match parity
        return corridorOdd ? corridorWidth + 1 : corridorWidth - 1;
    }

    // ==================== CARVING OPERATIONS ====================

    /**
     * Carves a rectangular room into a BitSet grid.
     * @param isWall BitSet where true = wall
     * @param x room top-left X
     * @param z room top-left Z
     * @param width room width
     * @param depth room depth
     * @param gridDepth total grid depth (for indexing)
     */
    public static void carveRoom(BitSet isWall, int x, int z, int width, int depth, int gridDepth) {
        for (int rx = x; rx < x + width; rx++) {
            for (int rz = z; rz < z + depth; rz++) {
                isWall.clear(rx * gridDepth + rz);
            }
        }
    }

    /**
     * Carves a corridor (passage) between two points.
     * Uses L-shaped path: horizontal first, then vertical.
     */
    public static void carveLCorridor(BitSet isWall, int x1, int z1, int x2, int z2,
                                      int hWidth, int vWidth, int gridWidth, int gridDepth) {
        // Horizontal segment
        int startX = Math.min(x1, x2);
        int endX = Math.max(x1, x2);
        int hOffset = hWidth / 2;
        for (int x = startX; x <= endX; x++) {
            for (int i = 0; i < hWidth; i++) {
                int z = z1 - hOffset + i;
                if (x >= 0 && x < gridWidth && z >= 0 && z < gridDepth) {
                    isWall.clear(x * gridDepth + z);
                }
            }
        }

        // Vertical segment
        int startZ = Math.min(z1, z2);
        int endZ = Math.max(z1, z2);
        int vOffset = vWidth / 2;
        for (int z = startZ; z <= endZ; z++) {
            for (int i = 0; i < vWidth; i++) {
                int x = x2 - vOffset + i;
                if (x >= 0 && x < gridWidth && z >= 0 && z < gridDepth) {
                    isWall.clear(x * gridDepth + z);
                }
            }
        }
    }

    // ==================== DIRECTION HELPERS ====================

    /** Direction offsets: Right, Down, Left, Up */
    public static final int[] DX = {1, 0, -1, 0};
    public static final int[] DZ = {0, 1, 0, -1};

    /**
     * Gets the opposite direction.
     */
    public static int oppositeDirection(int dir) {
        return (dir + 2) % 4;
    }

    /**
     * Shuffles a direction array in-place using Fisher-Yates.
     */
    public static void shuffleDirections(int[] dirs, Random random) {
        for (int i = 3; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int temp = dirs[i];
            dirs[i] = dirs[j];
            dirs[j] = temp;
        }
    }
}

