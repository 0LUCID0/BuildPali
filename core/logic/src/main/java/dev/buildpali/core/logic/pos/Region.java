package dev.buildpali.core.logic.pos;

import dev.buildpali.api.world.BlockPos3i;

/**
 * Represents an axis-aligned bounding box (AABB) region.
 * Immutable - all operations return new Region instances.
 *
 * @author BuildPali
 */
public final class Region {

    private final BlockPos3i min;
    private final BlockPos3i max;

    /**
     * Creates a region from two corner positions.
     * Automatically normalizes to ensure min <= max.
     *
     * @param pos1 first corner
     * @param pos2 second corner
     */
    public Region(BlockPos3i pos1, BlockPos3i pos2) {
        this.min = BlockPos3i.of(
            Math.min(pos1.getX(), pos2.getX()),
            Math.min(pos1.getY(), pos2.getY()),
            Math.min(pos1.getZ(), pos2.getZ())
        );
        this.max = BlockPos3i.of(
            Math.max(pos1.getX(), pos2.getX()),
            Math.max(pos1.getY(), pos2.getY()),
            Math.max(pos1.getZ(), pos2.getZ())
        );
    }

    /**
     * Creates a region with explicit min and max (assumes already normalized).
     */
    private Region(BlockPos3i min, BlockPos3i max, boolean normalized) {
        this.min = min;
        this.max = max;
    }

    /**
     * Creates a normalized region directly.
     */
    public static Region of(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        return new Region(
            BlockPos3i.of(Math.min(minX, maxX), Math.min(minY, maxY), Math.min(minZ, maxZ)),
            BlockPos3i.of(Math.max(minX, maxX), Math.max(minY, maxY), Math.max(minZ, maxZ)),
            true
        );
    }

    /**
     * Creates a region from two positions.
     */
    public static Region of(BlockPos3i pos1, BlockPos3i pos2) {
        return new Region(pos1, pos2);
    }

    // ========================================================================
    // Getters
    // ========================================================================

    public BlockPos3i getMin() { return min; }
    public BlockPos3i getMax() { return max; }

    public int getMinX() { return min.getX(); }
    public int getMinY() { return min.getY(); }
    public int getMinZ() { return min.getZ(); }

    public int getMaxX() { return max.getX(); }
    public int getMaxY() { return max.getY(); }
    public int getMaxZ() { return max.getZ(); }

    /**
     * Gets the width (X-axis size).
     */
    public int getWidth() {
        return max.getX() - min.getX() + 1;
    }

    /**
     * Gets the height (Y-axis size).
     */
    public int getHeight() {
        return max.getY() - min.getY() + 1;
    }

    /**
     * Gets the length (Z-axis size).
     */
    public int getLength() {
        return max.getZ() - min.getZ() + 1;
    }

    /**
     * Gets the total volume (block count).
     */
    public long getVolume() {
        return (long) getWidth() * getHeight() * getLength();
    }

    /**
     * Gets the center position.
     */
    public BlockPos3i getCenter() {
        return BlockPos3i.of(
            (min.getX() + max.getX()) / 2,
            (min.getY() + max.getY()) / 2,
            (min.getZ() + max.getZ()) / 2
        );
    }

    // ========================================================================
    // Containment Tests
    // ========================================================================

    /**
     * Checks if a position is within this region.
     */
    public boolean contains(BlockPos3i pos) {
        return pos.getX() >= min.getX() && pos.getX() <= max.getX() &&
               pos.getY() >= min.getY() && pos.getY() <= max.getY() &&
               pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }

    /**
     * Checks if a position is within this region.
     */
    public boolean contains(int x, int y, int z) {
        return x >= min.getX() && x <= max.getX() &&
               y >= min.getY() && y <= max.getY() &&
               z >= min.getZ() && z <= max.getZ();
    }

    /**
     * Checks if this region intersects with another.
     */
    public boolean intersects(Region other) {
        return min.getX() <= other.max.getX() && max.getX() >= other.min.getX() &&
               min.getY() <= other.max.getY() && max.getY() >= other.min.getY() &&
               min.getZ() <= other.max.getZ() && max.getZ() >= other.min.getZ();
    }

    // ========================================================================
    // Iteration
    // ========================================================================

    /**
     * Iterates through all positions in this region.
     */
    public void forEach(PositionConsumer consumer) {
        for (int y = min.getY(); y <= max.getY(); y++) {
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                for (int x = min.getX(); x <= max.getX(); x++) {
                    consumer.accept(x, y, z);
                }
            }
        }
    }

    /**
     * Consumer for position iteration.
     */
    @FunctionalInterface
    public interface PositionConsumer {
        void accept(int x, int y, int z);
    }

    // ========================================================================
    // Object Methods
    // ========================================================================

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Region)) return false;
        Region region = (Region) o;
        return min.equals(region.min) && max.equals(region.max);
    }

    @Override
    public int hashCode() {
        return 31 * min.hashCode() + max.hashCode();
    }

    @Override
    public String toString() {
        return String.format("Region[(%d,%d,%d) to (%d,%d,%d), %dx%dx%d]",
            min.getX(), min.getY(), min.getZ(),
            max.getX(), max.getY(), max.getZ(),
            getWidth(), getHeight(), getLength());
    }
}

