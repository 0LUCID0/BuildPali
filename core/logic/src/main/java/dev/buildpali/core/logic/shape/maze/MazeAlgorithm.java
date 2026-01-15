package dev.buildpali.core.logic.shape.maze;

import dev.buildpali.api.world.BlockPos3i;
import java.util.List;
import java.util.Random;

/**
 * Interface for maze generation algorithms.
 *
 * Implementations include:
 * - RecursiveBacktrackingMaze (for fixed-size grids)
 * - PrimMaze (alternative for fixed-size)
 * - BSPDungeonMaze (for random-sized rooms)
 */
public interface MazeAlgorithm {

    /**
     * Generates a maze within the specified bounds.
     *
     * @param minX minimum X coordinate
     * @param minY minimum Y coordinate (floor level)
     * @param minZ minimum Z coordinate
     * @param maxX maximum X coordinate
     * @param maxY maximum Y coordinate (ceiling level)
     * @param maxZ maximum Z coordinate
     * @param spec room size specification
     * @param wallThickness thickness of walls in blocks
     * @param random RNG for randomization
     * @return MazeResult containing wall and floor positions
     */
    MazeResult generate(int minX, int minY, int minZ,
                        int maxX, int maxY, int maxZ,
                        RoomSizeSpec spec, int wallThickness, Random random);

    /**
     * Gets the algorithm identifier.
     */
    String getAlgorithmId();

    /**
     * Result of maze generation containing block positions.
     */
    class MazeResult {
        private final List<BlockPos3i> wallPositions;
        private final List<BlockPos3i> floorPositions;
        private final List<BlockPos3i> corridorPositions;
        private final List<Room> rooms;
        private final int roomCount;
        private final int corridorCount;

        // 실제 사용된 크기 정보 (랜덤 → 고정 변환 시 표시용)
        private int actualRoomWidth = -1;
        private int actualRoomDepth = -1;
        private boolean sizeWasAdjusted = false;
        private String originalSizeSpec = "";

        // 실제 사용된 복도 폭 정보
        private int actualCorridorWidthH = -1; // 수평 복도
        private int actualCorridorWidthV = -1; // 수직 복도

        public MazeResult(List<BlockPos3i> wallPositions,
                         List<BlockPos3i> floorPositions,
                         List<BlockPos3i> corridorPositions,
                         List<Room> rooms) {
            this.wallPositions = wallPositions;
            this.floorPositions = floorPositions;
            this.corridorPositions = corridorPositions;
            this.rooms = rooms;
            this.roomCount = rooms != null ? rooms.size() : 0;
            this.corridorCount = corridorPositions != null ? corridorPositions.size() : 0;
        }

        /**
         * Sets the actual room size used (for algorithms that convert random to fixed).
         */
        public MazeResult withActualSize(int width, int depth, String originalSpec, boolean wasAdjusted) {
            this.actualRoomWidth = width;
            this.actualRoomDepth = depth;
            this.originalSizeSpec = originalSpec;
            this.sizeWasAdjusted = wasAdjusted;
            return this;
        }

        /**
         * Sets the actual corridor widths used.
         * @param horizontal horizontal corridor width
         * @param vertical vertical corridor width
         */
        public MazeResult withActualCorridorWidth(int horizontal, int vertical) {
            this.actualCorridorWidthH = horizontal;
            this.actualCorridorWidthV = vertical;
            return this;
        }

        public List<BlockPos3i> getWallPositions() { return wallPositions; }
        public List<BlockPos3i> getFloorPositions() { return floorPositions; }
        public List<BlockPos3i> getCorridorPositions() { return corridorPositions; }
        public List<Room> getRooms() { return rooms; }
        public int getRoomCount() { return roomCount; }
        public int getCorridorCount() { return corridorCount; }
        public int getTotalWalls() { return wallPositions != null ? wallPositions.size() : 0; }

        public int getActualRoomWidth() { return actualRoomWidth; }
        public int getActualRoomDepth() { return actualRoomDepth; }
        public boolean wasSizeAdjusted() { return sizeWasAdjusted; }
        public String getOriginalSizeSpec() { return originalSizeSpec; }

        public int getActualCorridorWidthH() { return actualCorridorWidthH; }
        public int getActualCorridorWidthV() { return actualCorridorWidthV; }

        /**
         * Gets the actual corridor width as a display string.
         */
        public String getActualCorridorWidthString() {
            if (actualCorridorWidthH <= 0 && actualCorridorWidthV <= 0) return "auto";
            if (actualCorridorWidthH == actualCorridorWidthV) return String.valueOf(actualCorridorWidthH);
            return actualCorridorWidthH + "/" + actualCorridorWidthV;
        }

        /**
         * Gets the actual size as a display string.
         * Example: "5x3" or "5" (if square)
         */
        public String getActualSizeString() {
            if (actualRoomWidth <= 0) return "auto";
            if (actualRoomWidth == actualRoomDepth) return String.valueOf(actualRoomWidth);
            return actualRoomWidth + "x" + actualRoomDepth;
        }
    }

    /**
     * Represents a room in the maze/dungeon.
     */
    class Room {
        public final int x, z;           // Top-left corner
        public final int width, depth;   // Size
        public final int centerX, centerZ;

        public Room(int x, int z, int width, int depth) {
            this.x = x;
            this.z = z;
            this.width = width;
            this.depth = depth;
            this.centerX = x + width / 2;
            this.centerZ = z + depth / 2;
        }

        public boolean intersects(Room other, int padding) {
            return !(x + width + padding <= other.x ||
                    other.x + other.width + padding <= x ||
                    z + depth + padding <= other.z ||
                    other.z + other.depth + padding <= z);
        }

        @Override
        public String toString() {
            return String.format("Room[%d,%d %dx%d]", x, z, width, depth);
        }
    }
}

