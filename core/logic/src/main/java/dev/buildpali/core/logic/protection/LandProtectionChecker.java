package dev.buildpali.core.logic.protection;

import dev.buildpali.api.world.BlockPos3i;

/**
 * Platform-independent block modification permission check for land protection mods
 * (e.g. Patbox Common Protection API on Fabric).
 */
public interface LandProtectionChecker {

    /** Permissive checker used when land protection is disabled, bypassed, or has no providers. */
    LandProtectionChecker ALLOW_ALL = new LandProtectionChecker() {
        @Override
        public boolean canModify(int x, int y, int z) {
            return true;
        }

        @Override
        public boolean mayProtectBox(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
            return false;
        }

        @Override
        public boolean isActive() {
            return false;
        }
    };

    /** Returns true when the edit actor is permitted to modify/break/place the block at (x, y, z). */
    boolean canModify(int x, int y, int z);

    default boolean canModify(BlockPos3i pos) {
        return pos != null && canModify(pos.getX(), pos.getY(), pos.getZ());
    }

    /**
     * Coarse bounding-box hint allowing fast section fills when no claim overlaps the box.
     */
    default boolean mayProtectBox(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        return isActive();
    }

    /** Returns false if this checker never blocks any position. */
    default boolean isActive() {
        return true;
    }
}
