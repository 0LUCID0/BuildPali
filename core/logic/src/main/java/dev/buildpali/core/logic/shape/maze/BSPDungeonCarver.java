package dev.buildpali.core.logic.shape.maze;

import dev.buildpali.core.logic.shape.maze.MazeAlgorithm.Room;

import java.util.BitSet;

/**
 * Room and corridor carving helper for BSPDungeonMaze.
 */
final class BSPDungeonCarver {

    private BSPDungeonCarver() {}

    /**
     * Carves room interior (excluding 1-block wall border).
     */
    static void carveRoomInterior(Room room, int regionWidth, int regionDepth,
                                 BitSet isFloor, BitSet isRoomInterior) {
        for (int x = room.x + 1; x < room.x + room.width - 1; x++) {
            for (int z = room.z + 1; z < room.z + room.depth - 1; z++) {
                if (x >= 0 && x < regionWidth && z >= 0 && z < regionDepth) {
                    int idx = x * regionDepth + z;
                    isFloor.set(idx);
                    isRoomInterior.set(idx);
                }
            }
        }
    }

    /**
     * Calculates corridor widths for both horizontal and vertical segments.
     * Returns int[2]: [horizontalWidth, verticalWidth]
     */
    static int[] calculateCorridorWidths(Room a, Room b) {
        int hDepthA = Math.max(1, a.depth - 2);
        int hDepthB = Math.max(1, b.depth - 2);
        int hMinDim = Math.min(hDepthA, hDepthB);
        int horizontalWidth = calculateWidthFromDimension(hMinDim);

        int vWidthA = Math.max(1, a.width - 2);
        int vWidthB = Math.max(1, b.width - 2);
        int vMinDim = Math.min(vWidthA, vWidthB);
        int verticalWidth = calculateWidthFromDimension(vMinDim);

        return new int[]{horizontalWidth, verticalWidth};
    }

    /**
     * Calculates corridor width from a single dimension.
     */
    static int calculateWidthFromDimension(int dimension) {
        if (dimension <= 4) {
            return 1;
        } else if (dimension <= 7) {
            return 2;
        } else if (dimension <= 12) {
            return 3;
        } else {
            return 4;
        }
    }

    /**
     * Carves an L-shaped corridor between two rooms.
     */
    static void carveCorridor(Room from, Room to, int horizontalWidth, int verticalWidth,
                             int regionWidth, int regionDepth,
                             BitSet isFloor, BitSet isRoomInterior) {
        int x1 = from.centerX;
        int z1 = from.centerZ;
        int x2 = to.centerX;
        int z2 = to.centerZ;

        int startX = Math.min(x1, x2);
        int endX = Math.max(x1, x2);
        int hOffset = horizontalWidth / 2;
        for (int x = startX; x <= endX; x++) {
            for (int i = 0; i < horizontalWidth; i++) {
                int z = z1 - hOffset + i;
                if (x >= 0 && x < regionWidth && z >= 0 && z < regionDepth) {
                    int idx = x * regionDepth + z;
                    if (!isRoomInterior.get(idx)) {
                        isFloor.set(idx);
                    }
                }
            }
        }

        int startZ = Math.min(z1, z2);
        int endZ = Math.max(z1, z2);
        int vOffset = verticalWidth / 2;
        for (int z = startZ; z <= endZ; z++) {
            for (int i = 0; i < verticalWidth; i++) {
                int x = x2 - vOffset + i;
                if (x >= 0 && x < regionWidth && z >= 0 && z < regionDepth) {
                    int idx = x * regionDepth + z;
                    if (!isRoomInterior.get(idx)) {
                        isFloor.set(idx);
                    }
                }
            }
        }
    }

    /**
     * Creates doorways where corridors meet room walls.
     */
    static void createDoorways(Room room, int regionWidth, int regionDepth, BitSet isFloor) {
        // North wall
        for (int x = room.x + 1; x < room.x + room.width - 1; x++) {
            int z = room.z;
            if (isValidPos(x, z - 1, regionWidth, regionDepth) &&
                isFloor.get(x * regionDepth + (z - 1))) {
                isFloor.set(x * regionDepth + z);
            }
        }

        // South wall
        for (int x = room.x + 1; x < room.x + room.width - 1; x++) {
            int z = room.z + room.depth - 1;
            if (isValidPos(x, z + 1, regionWidth, regionDepth) &&
                isFloor.get(x * regionDepth + (z + 1))) {
                isFloor.set(x * regionDepth + z);
            }
        }

        // West wall
        for (int z = room.z + 1; z < room.z + room.depth - 1; z++) {
            int x = room.x;
            if (isValidPos(x - 1, z, regionWidth, regionDepth) &&
                isFloor.get((x - 1) * regionDepth + z)) {
                isFloor.set(x * regionDepth + z);
            }
        }

        // East wall
        for (int z = room.z + 1; z < room.z + room.depth - 1; z++) {
            int x = room.x + room.width - 1;
            if (isValidPos(x + 1, z, regionWidth, regionDepth) &&
                isFloor.get((x + 1) * regionDepth + z)) {
                isFloor.set(x * regionDepth + z);
            }
        }
    }

    static boolean isValidPos(int x, int z, int width, int depth) {
        return x >= 0 && x < width && z >= 0 && z < depth;
    }

    static boolean isAdjacentToFloor(int x, int z, int width, int depth, BitSet isFloor) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int nx = x + dx;
                int nz = z + dz;
                if (nx >= 0 && nx < width && nz >= 0 && nz < depth) {
                    if (isFloor.get(nx * depth + nz)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    static long createCorridorKey(Room a, Room b) {
        int idA = a.x * 10000 + a.z;
        int idB = b.x * 10000 + b.z;
        return Math.min(idA, idB) * 100000000L + Math.max(idA, idB);
    }
}
