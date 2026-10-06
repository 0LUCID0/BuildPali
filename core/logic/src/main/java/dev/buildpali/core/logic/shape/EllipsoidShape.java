package dev.buildpali.core.logic.shape;

import dev.buildpali.api.msg.InputException;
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
            throw new InputException("msg.parse.shape.all_radii_must_be_positive", "All radii must be positive");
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
        positions.clear();
        int rx = (int) Math.ceil(radiusX);
        int ry = (int) Math.ceil(radiusY);
        int rz = (int) Math.ceil(radiusZ);

        double invRx2 = 1.0 / (radiusX * radiusX);
        double invRy2 = 1.0 / (radiusY * radiusY);
        double invRz2 = 1.0 / (radiusZ * radiusZ);

        double innerRadiusX = Math.max(0.5, radiusX - 1);
        double innerRadiusY = Math.max(0.5, radiusY - 1);
        double innerRadiusZ = Math.max(0.5, radiusZ - 1);
        double innerInvRx2 = 1.0 / (innerRadiusX * innerRadiusX);
        double innerInvRy2 = 1.0 / (innerRadiusY * innerRadiusY);
        double innerInvRz2 = 1.0 / (innerRadiusZ * innerRadiusZ);

        for (int x = -rx; x <= rx; x++) {
            double dx2 = (double) (x * x) * invRx2;
            double inDx2 = (double) (x * x) * innerInvRx2;

            for (int z = -rz; z <= rz; z++) {
                double dz2 = (double) (z * z) * invRz2;
                double horiz = dx2 + dz2;
                if (horiz > 1.0) continue; // Column pruning: skip entire Y column

                if (!hollow) {
                    int maxY = (int) Math.sqrt((1.0 - horiz) / invRy2);
                    for (int y = -maxY; y <= maxY; y++) {
                        positions.add(center.add(x, y, z));
                    }
                } else {
                    double inDz2 = (double) (z * z) * innerInvRz2;
                    double inHoriz = inDx2 + inDz2;

                    for (int y = -ry; y <= ry; y++) {
                        double dist = horiz + (double) (y * y) * invRy2;
                        if (dist <= 1.0) {
                            double innerDist = inHoriz + (double) (y * y) * innerInvRy2;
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

        double invRx2 = 1.0 / (radiusX * radiusX);
        double invRy2 = 1.0 / (radiusY * radiusY);
        double invRz2 = 1.0 / (radiusZ * radiusZ);

        double innerRadiusX = Math.max(0.5, radiusX - 1);
        double innerRadiusY = Math.max(0.5, radiusY - 1);
        double innerRadiusZ = Math.max(0.5, radiusZ - 1);
        double innerInvRx2 = 1.0 / (innerRadiusX * innerRadiusX);
        double innerInvRy2 = 1.0 / (innerRadiusY * innerRadiusY);
        double innerInvRz2 = 1.0 / (innerRadiusZ * innerRadiusZ);

        for (int x = -rx; x <= rx; x++) {
            double dx2 = (double) (x * x) * invRx2;
            double inDx2 = (double) (x * x) * innerInvRx2;

            for (int z = -rz; z <= rz; z++) {
                double dz2 = (double) (z * z) * invRz2;
                double horiz = dx2 + dz2;
                if (horiz > 1.0) continue;

                double inDz2 = (double) (z * z) * innerInvRz2;
                double inHoriz = inDx2 + inDz2;

                for (int y = -ry; y <= ry; y++) {
                    double dist = horiz + (double) (y * y) * invRy2;
                    if (dist <= 1.0) {
                        double innerDist = inHoriz + (double) (y * y) * innerInvRy2;
                        if (innerDist >= 1.0) {
                            positions.add(center.add(x, y, z));
                        }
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

