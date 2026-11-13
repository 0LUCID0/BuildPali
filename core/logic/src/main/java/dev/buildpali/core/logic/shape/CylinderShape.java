package dev.buildpali.core.logic.shape;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.BlockPos3i;

import java.util.List;
import java.util.stream.Stream;
import java.util.Locale;

/**
 * Cylinder shape generator.
 * Generates cylinders along X, Y, or Z axis.
 */
public class CylinderShape extends AbstractShape {

    private final double radius;
    private final int height;
    private final boolean hollow;
    private final String axis; // "x", "y", or "z" - cylinder direction
    private final BlockPos3i center;

    public CylinderShape(double radius, int height, boolean hollow) {
        this(radius, height, hollow, "y", BlockPos3i.ZERO);
    }

    public CylinderShape(double radius, int height, boolean hollow, String axis) {
        this(radius, height, hollow, axis, BlockPos3i.ZERO);
    }

    public CylinderShape(double radius, int height, boolean hollow, BlockPos3i center) {
        this(radius, height, hollow, "y", center);
    }

    public CylinderShape(double radius, int height, boolean hollow, String axis, BlockPos3i center) {
        if (radius <= 0) {
            throw new InputException("msg.parse.shape.radius_must_be_positive", "Radius must be positive");
        }
        if (height <= 0) {
            throw new InputException("msg.parse.shape.height_must_be_positive", "Height must be positive");
        }
        this.radius = radius;
        this.height = height;
        this.hollow = hollow;
        this.axis = axis != null ? axis.toLowerCase(Locale.ROOT) : "y";
        this.center = center;
    }

    @Override
    public String getShapeType() {
        return "cylinder";
    }

    @Override
    public Stream<BlockPos3i> generatePositions() {
        if (hollow) {
            return generateSurface();
        }

        List<BlockPos3i> positions = positions();
        positions.clear();
        int r = (int) Math.ceil(radius);
        double radiusSquared = radius * radius;

        switch (axis) {
            case "x": // Cylinder along X axis
                for (int y = -r; y <= r; y++) {
                    for (int z = -r; z <= r; z++) {
                        double distSquared = (double) y * y + (double) z * z;
                        if (distSquared <= radiusSquared) {
                            for (int x = 0; x < height; x++) {
                                positions.add(center.add(x, y, z));
                            }
                        }
                    }
                }
                break;
            case "z": // Cylinder along Z axis
                for (int x = -r; x <= r; x++) {
                    for (int y = -r; y <= r; y++) {
                        double distSquared = (double) x * x + (double) y * y;
                        if (distSquared <= radiusSquared) {
                            for (int z = 0; z < height; z++) {
                                positions.add(center.add(x, y, z));
                            }
                        }
                    }
                }
                break;
            default: // "y" - Cylinder along Y axis (default)
                for (int x = -r; x <= r; x++) {
                    for (int z = -r; z <= r; z++) {
                        double distSquared = (double) x * x + (double) z * z;
                        if (distSquared <= radiusSquared) {
                            for (int y = 0; y < height; y++) {
                                positions.add(center.add(x, y, z));
                            }
                        }
                    }
                }
                break;
        }

        return stream();
    }

    @Override
    public Stream<BlockPos3i> generateSurface() {
        List<BlockPos3i> positions = positions();
        positions.clear();
        int r = (int) Math.ceil(radius);
        double radiusSquared = radius * radius;
        double innerRadiusSquared = (radius - 1) * (radius - 1);

        switch (axis) {
            case "x":
                for (int x = 0; x < height; x++) {
                    boolean isEnd = (x == 0 || x == height - 1);
                    for (int y = -r; y <= r; y++) {
                        for (int z = -r; z <= r; z++) {
                            double distSquared = y * y + z * z;
                            if (isEnd) {
                                if (distSquared <= radiusSquared) {
                                    positions.add(center.add(x, y, z));
                                }
                            } else {
                                if (distSquared <= radiusSquared && distSquared > innerRadiusSquared) {
                                    positions.add(center.add(x, y, z));
                                }
                            }
                        }
                    }
                }
                break;
            case "z":
                for (int z = 0; z < height; z++) {
                    boolean isEnd = (z == 0 || z == height - 1);
                    for (int x = -r; x <= r; x++) {
                        for (int y = -r; y <= r; y++) {
                            double distSquared = x * x + y * y;
                            if (isEnd) {
                                if (distSquared <= radiusSquared) {
                                    positions.add(center.add(x, y, z));
                                }
                            } else {
                                if (distSquared <= radiusSquared && distSquared > innerRadiusSquared) {
                                    positions.add(center.add(x, y, z));
                                }
                            }
                        }
                    }
                }
                break;
            default: // "y"
                for (int y = 0; y < height; y++) {
                    boolean isEnd = (y == 0 || y == height - 1);
                    for (int x = -r; x <= r; x++) {
                        for (int z = -r; z <= r; z++) {
                            double distSquared = x * x + z * z;
                            if (isEnd) {
                                if (distSquared <= radiusSquared) {
                                    positions.add(center.add(x, y, z));
                                }
                            } else {
                                if (distSquared <= radiusSquared && distSquared > innerRadiusSquared) {
                                    positions.add(center.add(x, y, z));
                                }
                            }
                        }
                    }
                }
                break;
        }

        return stream();
    }

    @Override
    public long estimateBlockCount() {
        if (hollow) {
            long topBottom = (long) (2 * Math.PI * radius * radius);
            long wall = (long) (2 * Math.PI * radius * height);
            return topBottom + wall;
        } else {
            return (long) (Math.PI * radius * radius * height);
        }
    }

    @Override
    public boolean contains(BlockPos3i pos) {
        int dx = pos.getX() - center.getX();
        int dy = pos.getY() - center.getY();
        int dz = pos.getZ() - center.getZ();

        double distSquared;
        int lengthPos;
        switch (axis) {
            case "x":
                lengthPos = dx;
                distSquared = dy * dy + dz * dz;
                break;
            case "z":
                lengthPos = dz;
                distSquared = dx * dx + dy * dy;
                break;
            default: // "y"
                lengthPos = dy;
                distSquared = dx * dx + dz * dz;
                break;
        }

        if (lengthPos < 0 || lengthPos >= height) {
            return false;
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
                    center.getX() + height - 1, center.getY() + r, center.getZ() + r
                );
            case "z":
                return bounds(
                    center.getX() - r, center.getY() - r, center.getZ(),
                    center.getX() + r, center.getY() + r, center.getZ() + height - 1
                );
            default: // "y"
                return bounds(
                    center.getX() - r, center.getY(), center.getZ() - r,
                    center.getX() + r, center.getY() + height - 1, center.getZ() + r
                );
        }
    }

    public String getAxis() { return axis; }

}

