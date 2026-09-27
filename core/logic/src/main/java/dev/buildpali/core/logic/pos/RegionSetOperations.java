package dev.buildpali.core.logic.pos;


/**
 * Set operations (union, intersection, boundary clamping) between regions.
 */
public final class RegionSetOperations {

    private RegionSetOperations() {}

    public static Region union(Region a, Region b) {
        return Region.of(
            Math.min(a.getMinX(), b.getMinX()),
            Math.min(a.getMinY(), b.getMinY()),
            Math.min(a.getMinZ(), b.getMinZ()),
            Math.max(a.getMaxX(), b.getMaxX()),
            Math.max(a.getMaxY(), b.getMaxY()),
            Math.max(a.getMaxZ(), b.getMaxZ())
        );
    }

    public static Region intersection(Region a, Region b) {
        int minX = Math.max(a.getMinX(), b.getMinX());
        int minY = Math.max(a.getMinY(), b.getMinY());
        int minZ = Math.max(a.getMinZ(), b.getMinZ());
        int maxX = Math.min(a.getMaxX(), b.getMaxX());
        int maxY = Math.min(a.getMaxY(), b.getMaxY());
        int maxZ = Math.min(a.getMaxZ(), b.getMaxZ());

        if (minX > maxX || minY > maxY || minZ > maxZ) {
            return null;
        }

        return Region.of(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public static Region clampToWorld(Region region, int minY, int maxY) {
        return Region.of(
            region.getMinX(),
            Math.max(minY, region.getMinY()),
            region.getMinZ(),
            region.getMaxX(),
            Math.min(maxY, region.getMaxY()),
            region.getMaxZ()
        );
    }
}
