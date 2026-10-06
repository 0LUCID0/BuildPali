package dev.buildpali.core.logic.shape;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Torus (donut) shape generator.
 */
public class TorusShape extends AbstractShape {

    private final double majorRadius;
    private final double minorRadius;
    private final boolean hollow;
    private final BlockPos3i center;

    public TorusShape(double majorRadius, double minorRadius, boolean hollow) {
        this(majorRadius, minorRadius, hollow, BlockPos3i.ZERO);
    }

    public TorusShape(double majorRadius, double minorRadius, boolean hollow, BlockPos3i center) {
        if (majorRadius <= 0) {
            throw new InputException("msg.parse.shape.major_radius_must_be_positive", "Major radius must be positive");
        }
        if (minorRadius <= 0) {
            throw new InputException("msg.parse.shape.minor_radius_must_be_positive", "Minor radius must be positive");
        }
        if (minorRadius >= majorRadius) {
            throw new InputException("msg.parse.shape.minor_radius_must_be_less_than_major_rad", "Minor radius must be less than major radius");
        }
        this.majorRadius = majorRadius;
        this.minorRadius = minorRadius;
        this.hollow = hollow;
        this.center = center;
    }

    @Override
    public String getShapeType() {
        return "torus";
    }

    @Override
    public Stream<BlockPos3i> generatePositions() {
        if (hollow) {
            return generateSurface();
        }

        List<BlockPos3i> positions = positions();
        positions.clear();
        int maxR = (int) Math.ceil(majorRadius + minorRadius);
        double minorRadiusSq = minorRadius * minorRadius;

        for (int x = -maxR; x <= maxR; x++) {
            for (int z = -maxR; z <= maxR; z++) {
                double distToAxis = Math.sqrt((double) x * x + (double) z * z);
                double distFromTubeCenter = distToAxis - majorRadius;
                double distFromCenterSq = distFromTubeCenter * distFromTubeCenter;
                if (distFromCenterSq > minorRadiusSq) continue; // Prune columns outside the torus tube

                int maxY = (int) Math.sqrt(minorRadiusSq - distFromCenterSq);
                for (int y = -maxY; y <= maxY; y++) {
                    positions.add(center.add(x, y, z));
                }
            }
        }

        return stream();
    }

    @Override
    public Stream<BlockPos3i> generateSurface() {
        List<BlockPos3i> positions = new ArrayList<>();
        int maxR = (int) Math.ceil(majorRadius + minorRadius);
        int maxY = (int) Math.ceil(minorRadius);
        double minorRadiusSq = minorRadius * minorRadius;
        double innerMinorRadiusSquared = (minorRadius - 1) * (minorRadius - 1);

        for (int x = -maxR; x <= maxR; x++) {
            for (int z = -maxR; z <= maxR; z++) {
                double distToAxis = Math.sqrt((double) x * x + (double) z * z);
                double distFromTubeCenter = distToAxis - majorRadius;
                double distFromCenterSq = distFromTubeCenter * distFromTubeCenter;
                if (distFromCenterSq > minorRadiusSq) continue;

                for (int y = -maxY; y <= maxY; y++) {
                    double tubeDistSquared = distFromCenterSq + (double) y * y;
                    if (tubeDistSquared <= minorRadiusSq && tubeDistSquared > innerMinorRadiusSquared) {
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
            return (long) (4 * Math.PI * Math.PI * majorRadius * minorRadius);
        } else {
            return (long) (2 * Math.PI * Math.PI * majorRadius * minorRadius * minorRadius);
        }
    }

    @Override
    public boolean contains(BlockPos3i pos) {
        int dx = pos.getX() - center.getX();
        int dy = pos.getY() - center.getY();
        int dz = pos.getZ() - center.getZ();

        double distToAxis = Math.sqrt(dx * dx + dz * dz);
        double distFromTubeCenter = distToAxis - majorRadius;
        double tubeDistSquared = distFromTubeCenter * distFromTubeCenter + dy * dy;
        return tubeDistSquared <= minorRadius * minorRadius;
    }

    @Override
    public ShapeBounds getBounds() {
        int maxR = (int) Math.ceil(majorRadius + minorRadius);
        int maxY = (int) Math.ceil(minorRadius);
        return bounds(
            center.getX() - maxR, center.getY() - maxY, center.getZ() - maxR,
            center.getX() + maxR, center.getY() + maxY, center.getZ() + maxR
        );
    }
}
