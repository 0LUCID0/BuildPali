package dev.buildpali.api.region;

import dev.buildpali.api.world.BlockPos3i;

import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * A cuboidal (box-shaped) region defined by two corner points.
 * This is the most common region type for selection-based operations.
 */
public class CuboidRegion implements Region {

    private final BlockPos3i min;
    private final BlockPos3i max;

    /**
     * Creates a cuboid region from two corner points.
     * The points do not need to be in any particular order.
     *
     * @param pos1 First corner
     * @param pos2 Second corner
     */
    public CuboidRegion(BlockPos3i pos1, BlockPos3i pos2) {
        this.min = new BlockPos3i(
            Math.min(pos1.getX(), pos2.getX()),
            Math.min(pos1.getY(), pos2.getY()),
            Math.min(pos1.getZ(), pos2.getZ())
        );
        this.max = new BlockPos3i(
            Math.max(pos1.getX(), pos2.getX()),
            Math.max(pos1.getY(), pos2.getY()),
            Math.max(pos1.getZ(), pos2.getZ())
        );
    }

    /**
     * Creates a cuboid region from explicit min/max coordinates.
     */
    public CuboidRegion(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        this.min = new BlockPos3i(minX, minY, minZ);
        this.max = new BlockPos3i(maxX, maxY, maxZ);
    }

    @Override
    public BlockPos3i getMinimumPoint() {
        return min;
    }

    @Override
    public BlockPos3i getMaximumPoint() {
        return max;
    }

    /**
     * Gets the width (X dimension) of this region.
     */
    public int getWidth() {
        return max.getX() - min.getX() + 1;
    }

    /**
     * Gets the height (Y dimension) of this region.
     */
    public int getHeight() {
        return max.getY() - min.getY() + 1;
    }

    /**
     * Gets the length/depth (Z dimension) of this region.
     */
    public int getLength() {
        return max.getZ() - min.getZ() + 1;
    }

    /**
     * Gets the total number of blocks in this region.
     */
    public long getVolume() {
        return (long) getWidth() * getHeight() * getLength();
    }

    @Override
    public boolean contains(BlockPos3i pos) {
        return pos.getX() >= min.getX() && pos.getX() <= max.getX()
            && pos.getY() >= min.getY() && pos.getY() <= max.getY()
            && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }

    @Override
    public Iterable<BlockPos3i> positions() {
        return () -> new CuboidIterator(min, max);
    }

    /**
     * Returns a new region expanded by the given amount in all directions.
     */
    public CuboidRegion expand(int amount) {
        return new CuboidRegion(
            min.getX() - amount, min.getY() - amount, min.getZ() - amount,
            max.getX() + amount, max.getY() + amount, max.getZ() + amount
        );
    }

    /**
     * Returns a new region contracted by the given amount in all directions.
     */
    public CuboidRegion contract(int amount) {
        return expand(-amount);
    }

    /**
     * Returns a new region shifted by the given offset.
     */
    public CuboidRegion shift(int dx, int dy, int dz) {
        return new CuboidRegion(
            min.getX() + dx, min.getY() + dy, min.getZ() + dz,
            max.getX() + dx, max.getY() + dy, max.getZ() + dz
        );
    }

    @Override
    public String toString() {
        return "CuboidRegion{min=" + min + ", max=" + max + ", volume=" + getVolume() + "}";
    }

    /**
     * Iterator over all positions in a cuboid region.
     */
    private static class CuboidIterator implements Iterator<BlockPos3i> {
        private final int minX, minY, minZ;
        private final int maxX, maxY, maxZ;
        private int x, y, z;
        private boolean hasNext;

        CuboidIterator(BlockPos3i min, BlockPos3i max) {
            this.minX = min.getX();
            this.minY = min.getY();
            this.minZ = min.getZ();
            this.maxX = max.getX();
            this.maxY = max.getY();
            this.maxZ = max.getZ();
            this.x = minX;
            this.y = minY;
            this.z = minZ;
            this.hasNext = minX <= maxX && minY <= maxY && minZ <= maxZ;
        }

        @Override
        public boolean hasNext() {
            return hasNext;
        }

        @Override
        public BlockPos3i next() {
            if (!hasNext) {
                throw new NoSuchElementException();
            }

            BlockPos3i result = new BlockPos3i(x, y, z);

            // Advance to next position
            x++;
            if (x > maxX) {
                x = minX;
                z++;
                if (z > maxZ) {
                    z = minZ;
                    y++;
                    if (y > maxY) {
                        hasNext = false;
                    }
                }
            }

            return result;
        }
    }
}

