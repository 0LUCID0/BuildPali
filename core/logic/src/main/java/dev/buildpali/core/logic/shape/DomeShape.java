package dev.buildpali.core.logic.shape;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.BlockPos3i;

import java.util.List;
import java.util.stream.Stream;
import java.util.Locale;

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
            throw new InputException("msg.parse.shape.radius_must_be_positive", "Radius must be positive");
        }
        this.radius = radius;
        this.hollow = hollow;
        this.direction = direction != null ? direction.toLowerCase(Locale.ROOT) : "up";
        this.center = center;
    }

    @Override
    public String getShapeType() {
        return "dome";
    }

    @Override
    public Stream<BlockPos3i> generatePositions() {
        List<BlockPos3i> positions = positions();
        positions.clear();
        int r = (int) Math.ceil(radius);
        double radiusSquared = radius * radius;
        double innerRadiusSquared = hollow ? (radius - 1) * (radius - 1) : 0;

        int minX = -r, maxX = r;
        int minY = -r, maxY = r;
        int minZ = -r, maxZ = r;

        switch (direction) {
            case "down":  maxY = 0; break;
            case "north": maxZ = 0; break;
            case "south": minZ = 0; break;
            case "east":  minX = 0; break;
            case "west":  maxX = 0; break;
            default:      minY = 0; break; // "up"
        }

        for (int x = minX; x <= maxX; x++) {
            double x2 = (double) x * x;
            for (int z = minZ; z <= maxZ; z++) {
                double xzSq = x2 + (double) z * z;
                if (xzSq > radiusSquared) continue; // Column pruning

                if (!hollow && (minY >= 0 || maxY <= 0)) {
                    int boundY = (int) Math.sqrt(radiusSquared - xzSq);
                    int curMinY = Math.max(minY, -boundY);
                    int curMaxY = Math.min(maxY, boundY);
                    for (int y = curMinY; y <= curMaxY; y++) {
                        positions.add(center.add(x, y, z));
                    }
                } else {
                    for (int y = minY; y <= maxY; y++) {
                        double distSquared = xzSq + (double) y * y;
                        if (distSquared <= radiusSquared) {
                            if (!hollow || distSquared >= innerRadiusSquared) {
                                positions.add(center.add(x, y, z));
                            }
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

