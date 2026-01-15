package dev.buildpali.core.logic.shape;

import dev.buildpali.api.world.BlockPos3i;

import java.util.List;
import java.util.stream.Stream;

/**
 * Dome (half sphere) shape generator.
 * Generates half of a sphere in any direction.
 * Directions: up (default), down, north, south, east, west
 */
public class DomeShape extends AbstractShape {

    private final double radius;
    private final boolean hollow;
    private final String direction; // "up", "down", "north", "south", "east", "west"
    private final BlockPos3i center;

    public DomeShape(double radius, boolean hollow) {
        this(radius, hollow, "up", BlockPos3i.ZERO);
    }

    public DomeShape(double radius, boolean hollow, String direction) {
        this(radius, hollow, direction, BlockPos3i.ZERO);
    }

    public DomeShape(double radius, boolean hollow, BlockPos3i center) {
        this(radius, hollow, "up", center);
    }

    public DomeShape(double radius, boolean hollow, String direction, BlockPos3i center) {
        if (radius <= 0) {
            throw new IllegalArgumentException("Radius must be positive");
        }
        this.radius = radius;
        this.hollow = hollow;
        this.direction = direction != null ? direction.toLowerCase() : "up";
        this.center = center;
    }

    @Override
    public String getShapeType() {
        return "dome";
    }

    @Override
    public Stream<BlockPos3i> generatePositions() {
        List<BlockPos3i> positions = positions();
        int r = (int) Math.ceil(radius);
        double radiusSquared = radius * radius;
        double innerRadiusSquared = hollow ? (radius - 1) * (radius - 1) : 0;

        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    // Check if in correct half based on direction
                    if (!isInHalf(x, y, z)) continue;

                    double distSquared = x * x + y * y + z * z;
                    if (distSquared <= radiusSquared) {
                        if (!hollow || distSquared >= innerRadiusSquared) {
                            positions.add(center.add(x, y, z));
                        }
                    }
                }
            }
        }

        return stream();
    }

    private boolean isInHalf(int x, int y, int z) {
        switch (direction) {
            case "down": return y <= 0;
            case "north": return z <= 0;
            case "south": return z >= 0;
            case "east": return x >= 0;
            case "west": return x <= 0;
            default: return y >= 0; // "up"
        }
    }

    public double getRadius() {
        return radius;
    }

    public boolean isHollow() {
        return hollow;
    }

    public String getDirection() {
        return direction;
    }

    @Override
    public Stream<BlockPos3i> generateSurface() {
        return new DomeShape(radius, true, direction, center).generatePositions();
    }

    @Override
    public long estimateBlockCount() {
        if (hollow) {
            return (long) (2 * Math.PI * radius * radius);
        } else {
            return (long) (2.0 / 3.0 * Math.PI * radius * radius * radius);
        }
    }

    @Override
    public boolean contains(BlockPos3i pos) {
        int dx = pos.getX() - center.getX();
        int dy = pos.getY() - center.getY();
        int dz = pos.getZ() - center.getZ();
        if (!isInHalf(dx, dy, dz)) return false;
        double distSquared = dx * dx + dy * dy + dz * dz;
        return distSquared <= radius * radius;
    }

    @Override
    public ShapeBounds getBounds() {
        int r = (int) Math.ceil(radius);
        switch (direction) {
            case "down":
                return bounds(
                    center.getX() - r, center.getY() - r, center.getZ() - r,
                    center.getX() + r, center.getY(), center.getZ() + r
                );
            case "north":
                return bounds(
                    center.getX() - r, center.getY() - r, center.getZ() - r,
                    center.getX() + r, center.getY() + r, center.getZ()
                );
            case "south":
                return bounds(
                    center.getX() - r, center.getY() - r, center.getZ(),
                    center.getX() + r, center.getY() + r, center.getZ() + r
                );
            case "east":
                return bounds(
                    center.getX(), center.getY() - r, center.getZ() - r,
                    center.getX() + r, center.getY() + r, center.getZ() + r
                );
            case "west":
                return bounds(
                    center.getX() - r, center.getY() - r, center.getZ() - r,
                    center.getX(), center.getY() + r, center.getZ() + r
                );
            default: // "up"
                return bounds(
                    center.getX() - r, center.getY(), center.getZ() - r,
                    center.getX() + r, center.getY() + r, center.getZ() + r
                );
        }
    }

}

