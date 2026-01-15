package dev.buildpali.core.logic.shape;

import dev.buildpali.api.world.BlockPos3i;

import java.util.List;
import java.util.stream.Stream;

/**
 * Circle shape generator with axis support.
 * Can generate circles in XY, XZ (horizontal), or YZ planes.
 */
public class CircleShape extends AbstractShape {

    private final double radius;
    private final boolean hollow;
    private final String axis; // "x", "y", or "z" - perpendicular axis
    private final BlockPos3i center;

    public CircleShape(double radius, String axis, boolean hollow) {
        this(radius, axis, hollow, BlockPos3i.ZERO);
    }

    public CircleShape(double radius, String axis, boolean hollow, BlockPos3i center) {
        if (radius <= 0) {
            throw new IllegalArgumentException("Radius must be positive");
        }
        this.radius = radius;
        this.axis = axis != null ? axis.toLowerCase() : "y";
        this.hollow = hollow;
        this.center = center;
    }

    @Override
    public String getShapeType() {
        return "circle";
    }

    @Override
    public Stream<BlockPos3i> generatePositions() {
        List<BlockPos3i> positions = positions();
        int r = (int) Math.ceil(radius);
        double radiusSquared = radius * radius;
        double innerRadiusSquared = hollow ? (radius - 1) * (radius - 1) : -1;

        switch (axis) {
            case "x":
                // Circle in YZ plane (perpendicular to X axis)
                for (int y = -r; y <= r; y++) {
                    for (int z = -r; z <= r; z++) {
                        double distSquared = y * y + z * z;
                        if (shouldPlace(distSquared, radiusSquared, innerRadiusSquared)) {
                            positions.add(center.add(0, y, z));
                        }
                    }
                }
                break;
            case "z":
                // Circle in XY plane (perpendicular to Z axis)
                for (int x = -r; x <= r; x++) {
                    for (int y = -r; y <= r; y++) {
                        double distSquared = x * x + y * y;
                        if (shouldPlace(distSquared, radiusSquared, innerRadiusSquared)) {
                            positions.add(center.add(x, y, 0));
                        }
                    }
                }
                break;
            default: // "y" - default horizontal circle
                // Circle in XZ plane (perpendicular to Y axis)
                for (int x = -r; x <= r; x++) {
                    for (int z = -r; z <= r; z++) {
                        double distSquared = x * x + z * z;
                        if (shouldPlace(distSquared, radiusSquared, innerRadiusSquared)) {
                            positions.add(center.add(x, 0, z));
                        }
                    }
                }
                break;
        }

        return stream();
    }

    private boolean shouldPlace(double distSquared, double radiusSquared, double innerRadiusSquared) {
        if (distSquared > radiusSquared) return false;
        if (hollow && distSquared < innerRadiusSquared) return false;
        return true;
    }

    @Override
    public Stream<BlockPos3i> generateSurface() {
        // For circle, surface is the outline (ring)
        return new CircleShape(radius, axis, true, center).generatePositions();
    }

    @Override
    public long estimateBlockCount() {
        if (hollow) {
            return (long) (2 * Math.PI * radius);
        } else {
            return (long) (Math.PI * radius * radius);
        }
    }

    @Override
    public boolean contains(BlockPos3i pos) {
        int dx = pos.getX() - center.getX();
        int dy = pos.getY() - center.getY();
        int dz = pos.getZ() - center.getZ();

        double distSquared;
        switch (axis) {
            case "x":
                if (dx != 0) return false;
                distSquared = dy * dy + dz * dz;
                break;
            case "z":
                if (dz != 0) return false;
                distSquared = dx * dx + dy * dy;
                break;
            default: // "y"
                if (dy != 0) return false;
                distSquared = dx * dx + dz * dz;
                break;
        }
        return distSquared <= radius * radius;
    }

    @Override
    public ShapeBounds getBounds() {
        int r = (int) Math.ceil(radius);
        switch (axis) {
            case "x":
                return bounds(
                    center.getX(), center.getY() - r, center.getZ() - r,
                    center.getX(), center.getY() + r, center.getZ() + r
                );
            case "z":
                return bounds(
                    center.getX() - r, center.getY() - r, center.getZ(),
                    center.getX() + r, center.getY() + r, center.getZ()
                );
            default: // "y"
                return bounds(
                    center.getX() - r, center.getY(), center.getZ() - r,
                    center.getX() + r, center.getY(), center.getZ() + r
                );
        }
    }

    public double getRadius() { return radius; }
    public String getAxis() { return axis; }
    public boolean isHollow() { return hollow; }
}

