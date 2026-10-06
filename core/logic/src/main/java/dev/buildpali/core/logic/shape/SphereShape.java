package dev.buildpali.core.logic.shape;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.BlockPos3i;

import java.util.List;
import java.util.stream.Stream;

/**
 * Sphere shape generator.
 * Generates filled or hollow spheres.
 */
public class SphereShape extends AbstractShape {

    private final double radius;
    private final boolean hollow;
    private final BlockPos3i center;

    public SphereShape(double radius, boolean hollow) {
        this(radius, hollow, BlockPos3i.ZERO);
    }

    public SphereShape(double radius, boolean hollow, BlockPos3i center) {
        if (radius <= 0) {
            throw new InputException("msg.parse.shape.radius_must_be_positive", "Radius must be positive");
        }
        this.radius = radius;
        this.hollow = hollow;
        this.center = center;
    }

    @Override
    public String getShapeType() {
        return "sphere";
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

        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                double xzSq = (double) x * x + (double) z * z;
                if (xzSq > radiusSquared) continue; // Column pruning: 21.5% skip

                int maxY = (int) Math.sqrt(radiusSquared - xzSq);
                for (int y = -maxY; y <= maxY; y++) {
                    positions.add(center.add(x, y, z));
                }
            }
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

        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                double xzSq = (double) x * x + (double) z * z;
                if (xzSq > radiusSquared) continue;

                for (int y = -r; y <= r; y++) {
                    double distSquared = xzSq + (double) y * y;
                    if (distSquared <= radiusSquared && distSquared > innerRadiusSquared) {
                        positions.add(center.add(x, y, z));
                    }
                }
            }
        }

        return stream();
    }

    @Override
    public long estimateBlockCount() {
        if (hollow) {
            // Surface area: 4πr²
            return (long) (4 * Math.PI * radius * radius);
        } else {
            // Volume: 4/3πr³
            return (long) (4.0 / 3.0 * Math.PI * radius * radius * radius);
        }
    }

    @Override
    public boolean contains(BlockPos3i pos) {
        int dx = pos.getX() - center.getX();
        int dy = pos.getY() - center.getY();
        int dz = pos.getZ() - center.getZ();
        double distSquared = dx * dx + dy * dy + dz * dz;
        return distSquared <= radius * radius;
    }

    @Override
    public ShapeBounds getBounds() {
        int r = (int) Math.ceil(radius);
        return bounds(
            center.getX() - r, center.getY() - r, center.getZ() - r,
            center.getX() + r, center.getY() + r, center.getZ() + r
        );
    }

}

