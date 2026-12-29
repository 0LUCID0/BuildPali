package dev.buildpali.core.logic.brush;

import dev.buildpali.api.world.BlockPos3i;

import java.util.function.Predicate;

/**
 * Server-side ray tracing utilities for brush operations.
 *
 * <p>Performs custom ray tracing without relying on client-side hit results,
 * ensuring consistent behavior for server-side brush tools.</p>
 *
 * <h2>Algorithm</h2>
 * <p>Uses a DDA (Digital Differential Analyzer) algorithm variant for efficient
 * voxel traversal along the ray path.</p>
 *
 * @author BuildPali
 */
public final class RayTraceUtils {

    /** Default max ray distance in blocks */
    public static final double DEFAULT_MAX_DISTANCE = 256.0;


    private RayTraceUtils() {}

    /**
     * Performs a ray trace from an origin point in a given direction.
     *
     * @param originX starting X coordinate (eye position)
     * @param originY starting Y coordinate (eye position)
     * @param originZ starting Z coordinate (eye position)
     * @param dirX normalized direction X component
     * @param dirY normalized direction Y component
     * @param dirZ normalized direction Z component
     * @param maxDistance maximum distance to trace
     * @param blockChecker predicate to check if a block position is solid
     * @return the ray trace result
     */
    public static RayTraceResult rayTrace(
            double originX, double originY, double originZ,
            double dirX, double dirY, double dirZ,
            double maxDistance,
            Predicate<BlockPos3i> blockChecker) {

        // Normalize direction
        double length = Math.sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ);
        if (length < 0.0001) {
            return RayTraceResult.miss();
        }
        dirX /= length;
        dirY /= length;
        dirZ /= length;

        // Use DDA algorithm for efficient voxel traversal
        return rayTraceDDA(originX, originY, originZ, dirX, dirY, dirZ, maxDistance, blockChecker);
    }

    /**
     * Ray trace using DDA (Digital Differential Analyzer) algorithm.
     * More efficient than simple ray marching for voxel grids.
     */
    private static RayTraceResult rayTraceDDA(
            double originX, double originY, double originZ,
            double dirX, double dirY, double dirZ,
            double maxDistance,
            Predicate<BlockPos3i> blockChecker) {

        // Current voxel coordinates
        int x = floor(originX);
        int y = floor(originY);
        int z = floor(originZ);

        // Direction signs
        int stepX = dirX >= 0 ? 1 : -1;
        int stepY = dirY >= 0 ? 1 : -1;
        int stepZ = dirZ >= 0 ? 1 : -1;

        // How far along the ray we must move for each axis to cross a voxel boundary
        double tDeltaX = (dirX == 0) ? Double.MAX_VALUE : Math.abs(1.0 / dirX);
        double tDeltaY = (dirY == 0) ? Double.MAX_VALUE : Math.abs(1.0 / dirY);
        double tDeltaZ = (dirZ == 0) ? Double.MAX_VALUE : Math.abs(1.0 / dirZ);

        // Distance to next voxel boundary
        double tMaxX = tDeltaX * ((dirX >= 0) ? (1.0 - frac(originX)) : frac(originX));
        double tMaxY = tDeltaY * ((dirY >= 0) ? (1.0 - frac(originY)) : frac(originY));
        double tMaxZ = tDeltaZ * ((dirZ >= 0) ? (1.0 - frac(originZ)) : frac(originZ));

        double t = 0;
        RayTraceResult.Direction lastFace = null;

        // Skip the starting block if we're inside it
        BlockPos3i startPos = BlockPos3i.of(x, y, z);
        boolean startInSolid = blockChecker.test(startPos);

        while (t < maxDistance) {
            // Check current voxel (unless it's the starting position and we're inside a solid)
            if (!(t == 0 && startInSolid)) {
                BlockPos3i currentPos = BlockPos3i.of(x, y, z);

                // World bounds check
                if (y < -64 || y > 320) {
                    return RayTraceResult.outOfBounds();
                }

                if (blockChecker.test(currentPos)) {
                    // Determine which face was hit based on last axis crossed
                    RayTraceResult.Direction hitFace = lastFace;
                    if (hitFace == null) {
                        hitFace = RayTraceResult.Direction.UP; // default
                    }
                    return RayTraceResult.block(currentPos, hitFace, t);
                }
            }

            // Move to next voxel
            if (tMaxX < tMaxY && tMaxX < tMaxZ) {
                t = tMaxX;
                tMaxX += tDeltaX;
                x += stepX;
                lastFace = (stepX > 0) ? RayTraceResult.Direction.WEST : RayTraceResult.Direction.EAST;
            } else if (tMaxY < tMaxZ) {
                t = tMaxY;
                tMaxY += tDeltaY;
                y += stepY;
                lastFace = (stepY > 0) ? RayTraceResult.Direction.DOWN : RayTraceResult.Direction.UP;
            } else {
                t = tMaxZ;
                tMaxZ += tDeltaZ;
                z += stepZ;
                lastFace = (stepZ > 0) ? RayTraceResult.Direction.NORTH : RayTraceResult.Direction.SOUTH;
            }
        }

        return RayTraceResult.miss();
    }

    /**
     * Calculates the look direction from pitch and yaw angles.
     *
     * @param pitch rotation around X axis (up/down), in degrees
     * @param yaw rotation around Y axis (left/right), in degrees
     * @return normalized direction vector as [x, y, z]
     */
    public static double[] getLookDirection(float pitch, float yaw) {
        double pitchRad = Math.toRadians(pitch);
        double yawRad = Math.toRadians(yaw);

        double cosPitch = Math.cos(pitchRad);
        double x = -Math.sin(yawRad) * cosPitch;
        double y = -Math.sin(pitchRad);
        double z = Math.cos(yawRad) * cosPitch;

        return new double[] { x, y, z };
    }

    /**
     * Fast floor function.
     */
    private static int floor(double value) {
        int i = (int) value;
        return value < i ? i - 1 : i;
    }

    /**
     * Gets fractional part of a double.
     */
    private static double frac(double value) {
        return value - floor(value);
    }
}

