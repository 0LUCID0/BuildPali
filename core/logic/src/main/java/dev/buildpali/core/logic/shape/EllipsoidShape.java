package dev.buildpali.core.logic.shape;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Ellipsoid shape generator.
 * Generates ellipsoids with different radii for X, Y, and Z axes.
 */
public class EllipsoidShape extends AbstractShape {

    private final double radiusX;
    private final double radiusY;
    private final double radiusZ;
    private final boolean hollow;
    private final BlockPos3i center;

    public EllipsoidShape(double radiusX, double radiusY, double radiusZ, boolean hollow) {
        this(radiusX, radiusY, radiusZ, hollow, BlockPos3i.ZERO);
    }

    public EllipsoidShape(double radiusX, double radiusY, double radiusZ, boolean hollow, BlockPos3i center) {
        if (radiusX <= 0 || radiusY <= 0 || radiusZ <= 0) {
            throw new IllegalArgumentException("All radii must be positive");
        }
        this.radiusX = radiusX;
        this.radiusY = radiusY;
        this.radiusZ = radiusZ;
        this.hollow = hollow;
        this.center = center;
    }

    @Override
    public String getShapeType() {
        return "ellipsoid";
    }

    @Override
    public Stream<BlockPos3i> generatePositions() {
        List<BlockPos3i> positions = positions();
        int rx = (int) Math.ceil(radiusX);
        int ry = (int) Math.ceil(radiusY);
        int rz = (int) Math.ceil(radiusZ);

        for (int x = -rx; x <= rx; x++) {
            for (int y = -ry; y <= ry; y++) {
                for (int z = -rz; z <= rz; z++) {
                    // Ellipsoid equation: (x/rx)^2 + (y/ry)^2 + (z/rz)^2 <= 1
                    double dist = (x * x) / (radiusX * radiusX) +
                                  (y * y) / (radiusY * radiusY) +
                                  (z * z) / (radiusZ * radiusZ);

                    if (dist <= 1.0) {
                        if (!hollow) {
                            positions.add(center.add(x, y, z));
                        } else {
                            // For hollow ellipsoid, check inner boundary
                            double innerRadiusX = Math.max(0.5, radiusX - 1);
                            double innerRadiusY = Math.max(0.5, radiusY - 1);
                            double innerRadiusZ = Math.max(0.5, radiusZ - 1);

                            double innerDist = (x * x) / (innerRadiusX * innerRadiusX) +
                                               (y * y) / (innerRadiusY * innerRadiusY) +
                                               (z * z) / (innerRadiusZ * innerRadiusZ);

                            // Include if on surface (between inner and outer)
                            if (innerDist >= 1.0) {
                                positions.add(center.add(x, y, z));
                            }
                        }
                    }
                }
            }
        }

        return stream();
    }

    public double getRadiusX() { return radiusX; }
    public double getRadiusY() { return radiusY; }
    public double getRadiusZ() { return radiusZ; }
    public boolean isHollow() { return hollow; }

    @Override
    public Stream<BlockPos3i> generateSurface() {
        List<BlockPos3i> positions = new ArrayList<>();
        int rx = (int) Math.ceil(radiusX);
        int ry = (int) Math.ceil(radiusY);
        int rz = (int) Math.ceil(radiusZ);

        for (int x = -rx; x <= rx; x++) {
            for (int y = -ry; y <= ry; y++) {
                for (int z = -rz; z <= rz; z++) {
                    double dist = (x * x) / (radiusX * radiusX) +
                                  (y * y) / (radiusY * radiusY) +
                                  (z * z) / (radiusZ * radiusZ);
                    double innerDist = (x * x) / ((radiusX - 1) * (radiusX - 1)) +
                                       (y * y) / ((radiusY - 1) * (radiusY - 1)) +
                                       (z * z) / ((radiusZ - 1) * (radiusZ - 1));
                    if (dist <= 1.0 && innerDist >= 1.0) {
                        positions.add(center.add(x, y, z));
                    }
                }
            }
        }
        return positions.stream();
    }

    @Override
    public long estimateBlockCount() {
        if (hollow) {
            return (long) (4 * Math.PI * ((radiusX * radiusY + radiusY * radiusZ + radiusX * radiusZ) / 3.0));
        } else {
            return (long) (4.0 / 3.0 * Math.PI * radiusX * radiusY * radiusZ);
        }
    }

    @Override
    public boolean contains(BlockPos3i pos) {
        int dx = pos.getX() - center.getX();
        int dy = pos.getY() - center.getY();
        int dz = pos.getZ() - center.getZ();
        double dist = (dx * dx) / (radiusX * radiusX) +
                      (dy * dy) / (radiusY * radiusY) +
                      (dz * dz) / (radiusZ * radiusZ);
        return dist <= 1.0;
    }

    @Override
    public ShapeBounds getBounds() {
        int rx = (int) Math.ceil(radiusX);
        int ry = (int) Math.ceil(radiusY);
        int rz = (int) Math.ceil(radiusZ);
        return bounds(
            center.getX() - rx, center.getY() - ry, center.getZ() - rz,
            center.getX() + rx, center.getY() + ry, center.getZ() + rz
        );
    }
}

