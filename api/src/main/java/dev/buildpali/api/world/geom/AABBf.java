package dev.buildpali.api.world.geom;

import dev.buildpali.api.world.Vector3f;
import dev.buildpali.api.world.Vector3i;

/**
 * Simple axis-aligned bounding box using float precision.
 */
public final class AABBf {
    private final float minX;
    private final float minY;
    private final float minZ;
    private final float maxX;
    private final float maxY;
    private final float maxZ;

    public AABBf(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        if (minX > maxX || minY > maxY || minZ > maxZ) {
            throw new IllegalArgumentException("Invalid bounds: min must be <= max on all axes");
        }
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxY = maxY;
        this.maxZ = maxZ;
    }

    public static AABBf of(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        return new AABBf(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public static AABBf from(Vector3f min, Vector3f max) {
        return new AABBf(min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ());
    }

    public static AABBf from(Vector3i min, Vector3i max) {
        return new AABBf(min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ());
    }

    public float getMinX() {
        return minX;
    }

    public float getMinY() {
        return minY;
    }

    public float getMinZ() {
        return minZ;
    }

    public float getMaxX() {
        return maxX;
    }

    public float getMaxY() {
        return maxY;
    }

    public float getMaxZ() {
        return maxZ;
    }

    public boolean contains(Vector3f point) {
        return contains(point.getX(), point.getY(), point.getZ());
    }

    public boolean contains(Vector3i point) {
        return contains(point.getX(), point.getY(), point.getZ());
    }

    public boolean contains(float x, float y, float z) {
        return x >= minX && x <= maxX &&
               y >= minY && y <= maxY &&
               z >= minZ && z <= maxZ;
    }

    public AABBf expand(float amount) {
        return new AABBf(minX - amount, minY - amount, minZ - amount,
                         maxX + amount, maxY + amount, maxZ + amount);
    }

    public AABBf offset(float dx, float dy, float dz) {
        return new AABBf(minX + dx, minY + dy, minZ + dz,
                         maxX + dx, maxY + dy, maxZ + dz);
    }

    @Override
    public String toString() {
        return "AABBf{" +
            "min=(" + minX + ", " + minY + ", " + minZ + ")" +
            ", max=(" + maxX + ", " + maxY + ", " + maxZ + ")" +
            '}';
    }
}

