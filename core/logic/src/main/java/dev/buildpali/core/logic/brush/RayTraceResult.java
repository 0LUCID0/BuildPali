package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.BlockPos3i;

/**
 * Result of a ray trace operation.
 * Contains the target block position and the face that was hit.
 */
public final class RayTraceResult {

    /** The type of hit */
    public enum HitType {
        /** No block was hit within range */
        MISS,
        /** A block was hit */
        BLOCK,
        /** Hit was out of world bounds */
        OUT_OF_BOUNDS
    }

    private final HitType type;
    private final BlockPos3i blockPos;
    private final Direction hitFace;
    private final double distance;

    private RayTraceResult(HitType type, BlockPos3i blockPos, Direction hitFace, double distance) {
        this.type = type;
        this.blockPos = blockPos;
        this.hitFace = hitFace;
        this.distance = distance;
    }

    /**
     * Creates a miss result.
     */
    public static RayTraceResult miss() {
        return new RayTraceResult(HitType.MISS, null, null, -1);
    }

    /**
     * Creates a block hit result.
     */
    public static RayTraceResult block(BlockPos3i pos, Direction face, double distance) {
        return new RayTraceResult(HitType.BLOCK, pos, face, distance);
    }

    /**
     * Creates an out of bounds result.
     */
    public static RayTraceResult outOfBounds() {
        return new RayTraceResult(HitType.OUT_OF_BOUNDS, null, null, -1);
    }

    public HitType getType() { return type; }
    public BlockPos3i getBlockPos() { return blockPos; }
    public Direction getHitFace() { return hitFace; }
    public double getDistance() { return distance; }

    public boolean isHit() { return type == HitType.BLOCK; }
    public boolean isMiss() { return type == HitType.MISS; }

    /**
     * Gets the position adjacent to the hit block (on the hit face).
     * Useful for placing blocks.
     */
    public BlockPos3i getAdjacentPos() {
        if (blockPos == null || hitFace == null) return null;
        return blockPos.add(hitFace.getOffsetX(), hitFace.getOffsetY(), hitFace.getOffsetZ());
    }

    @Override
    public String toString() {
        if (type == HitType.MISS) return "RayTraceResult[MISS]";
        if (type == HitType.OUT_OF_BOUNDS) return "RayTraceResult[OUT_OF_BOUNDS]";
        return String.format("RayTraceResult[pos=%s, face=%s, dist=%.2f]", blockPos, hitFace, distance);
    }

    /**
     * Block face directions.
     */
    public enum Direction {
        DOWN(0, -1, 0),
        UP(0, 1, 0),
        NORTH(0, 0, -1),
        SOUTH(0, 0, 1),
        WEST(-1, 0, 0),
        EAST(1, 0, 0);

        private final int offsetX, offsetY, offsetZ;

        Direction(int x, int y, int z) {
            this.offsetX = x;
            this.offsetY = y;
            this.offsetZ = z;
        }

        public int getOffsetX() { return offsetX; }
        public int getOffsetY() { return offsetY; }
        public int getOffsetZ() { return offsetZ; }

        /**
         * Gets the opposite direction.
         */
        public Direction getOpposite() {
            switch (this) {
                case DOWN: return UP;
                case UP: return DOWN;
                case NORTH: return SOUTH;
                case SOUTH: return NORTH;
                case WEST: return EAST;
                case EAST: return WEST;
                default: return this;
            }
        }

        /**
         * Gets direction from offset values.
         */
        public static Direction fromOffset(int x, int y, int z) {
            if (y < 0) return DOWN;
            if (y > 0) return UP;
            if (z < 0) return NORTH;
            if (z > 0) return SOUTH;
            if (x < 0) return WEST;
            if (x > 0) return EAST;
            return DOWN; // default
        }
    }
}

