package dev.buildpali.core.logic.edit.mask;
import java.util.function.BiFunction;


import dev.buildpali.api.world.BlockPos3i;

/**
 * Collection of common mask implementations.
 *
 * @author BuildPali
 */
public final class Masks {

    private Masks() {}

    // ========================================================================
    // Composite Masks
    // ========================================================================

    /**
     * Creates a mask that passes only if ALL provided masks pass (AND).
     */
    public static Mask intersection(Mask... masks) {
        if (masks.length == 0) return Mask.ALLOW_ALL;
        if (masks.length == 1) return masks[0];

        return (pos, blockId) -> {
            for (Mask mask : masks) {
                if (!mask.test(pos, blockId)) {
                    return false;
                }
            }
            return true;
        };
    }

    /**
     * Creates a mask that passes if ANY provided mask passes (OR).
     */
    public static Mask union(Mask... masks) {
        if (masks.length == 0) return Mask.DENY_ALL;
        if (masks.length == 1) return masks[0];

        return (pos, blockId) -> {
            for (Mask mask : masks) {
                if (mask.test(pos, blockId)) {
                    return true;
                }
            }
            return false;
        };
    }

    /**
     * Creates a mask that inverts the result of another mask (NOT).
     */
    public static Mask negate(Mask mask) {
        return mask.negate();
    }

    // ========================================================================
    // Height Masks
    // ========================================================================

    /**
     * Creates a mask that only passes for blocks between minY and maxY (inclusive).
     */
    public static Mask heightRange(int minY, int maxY) {
        return new BoundedHeightMask(minY, maxY);
    }

    /**
     * Creates a mask that only passes for blocks above the specified Y level.
     */
    public static Mask aboveY(int y) {
        return (pos, blockId) -> pos.getY() > y;
    }

    /**
     * Creates a mask that only passes for blocks below the specified Y level.
     */
    public static Mask belowY(int y) {
        return (pos, blockId) -> pos.getY() < y;
    }

    // ========================================================================
    // Region Masks
    // ========================================================================

    /**
     * Creates a mask that only passes for blocks within the specified bounds.
     */
    public static Mask boundingBox(BlockPos3i min, BlockPos3i max) {
        return (pos, blockId) ->
            pos.getX() >= min.getX() && pos.getX() <= max.getX() &&
            pos.getY() >= min.getY() && pos.getY() <= max.getY() &&
            pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }

    /**
     * Creates a mask that only passes for blocks within a spherical radius.
     */
    public static Mask sphere(BlockPos3i center, double radius) {
        double radiusSq = radius * radius;
        return (pos, blockId) -> {
            double dx = pos.getX() - center.getX();
            double dy = pos.getY() - center.getY();
            double dz = pos.getZ() - center.getZ();
            return dx * dx + dy * dy + dz * dz <= radiusSq;
        };
    }

    /**
     * Creates a mask that only passes for blocks within a cylindrical radius.
     */
    public static Mask cylinder(BlockPos3i center, double radius, int minY, int maxY) {
        double radiusSq = radius * radius;
        return (pos, blockId) -> {
            if (pos.getY() < minY || pos.getY() > maxY) return false;
            double dx = pos.getX() - center.getX();
            double dz = pos.getZ() - center.getZ();
            return dx * dx + dz * dz <= radiusSq;
        };
    }

    // ========================================================================
    // Block Type Masks
    // ========================================================================

    /**
     * Creates a mask that matches specific block types.
     */
    public static Mask blocks(String... blockIds) {
        return new BlockMask(blockIds);
    }

    /**
     * Creates a mask that matches all solid (non-air) blocks.
     */
    public static Mask solid() {
        return Mask.NON_AIR;
    }

    /**
     * Creates a mask that matches only air blocks.
     */
    public static Mask air() {
        return Mask.AIR_ONLY;
    }

    // ========================================================================
    // Special Masks
    // ========================================================================

    /**
     * Creates a mask that matches blocks with specific properties.
     *
     * @param propertyKey the property name (e.g., "waterlogged")
     * @param propertyValue the expected value (e.g., "true")
     */
    public static Mask withProperty(String propertyKey, String propertyValue) {
        // This would need BlockState property access in real implementation
        // For now, return allow all as placeholder
        return Mask.ALLOW_ALL;
    }

    /**
     * A mask that matches blocks exposed to air (has at least one air neighbor).
     * Note: This requires world access to check neighbors.
     */
    public interface ExposedMask extends Mask {
        /**
         * Sets the block checker for neighbor checks.
         */
        void setBlockChecker(BiFunction<BlockPos3i, String, Boolean> checker);
    }

    /**
     * Bounded height mask implementation.
     */
    public static class BoundedHeightMask implements Mask {
        private final int minY;
        private final int maxY;

        public BoundedHeightMask(int minY, int maxY) {
            this.minY = Math.min(minY, maxY);
            this.maxY = Math.max(minY, maxY);
        }

        @Override
        public boolean test(BlockPos3i pos, String currentBlockId) {
            return pos.getY() >= minY && pos.getY() <= maxY;
        }

        public int getMinY() { return minY; }
        public int getMaxY() { return maxY; }

        @Override
        public String toString() {
            return String.format("HeightMask[%d..%d]", minY, maxY);
        }
    }
}

