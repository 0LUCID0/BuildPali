package dev.buildpali.core.logic.shape;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Pyramid shape generator.
 * Generates pyramids with square base.
 */
public class PyramidShape extends AbstractShape {

    private final int baseSize;
    private final int height;
    private final boolean hollow;
    private final BlockPos3i center;

    public PyramidShape(int baseSize, int height, boolean hollow) {
        this(baseSize, height, hollow, BlockPos3i.ZERO);
    }

    public PyramidShape(int baseSize, int height, boolean hollow, BlockPos3i center) {
        if (baseSize <= 0) {
            throw new IllegalArgumentException("Base size must be positive");
        }
        if (height <= 0) {
            throw new IllegalArgumentException("Height must be positive");
        }
        this.baseSize = baseSize;
        this.height = height;
        this.hollow = hollow;
        this.center = center;
    }

    @Override
    public String getShapeType() {
        return "pyramid";
    }

    @Override
    public Stream<BlockPos3i> generatePositions() {
        List<BlockPos3i> positions = positions();

        for (int y = 0; y < height; y++) {
            double progress = 1.0 - ((double) y / height);
            int currentSize = (int) (baseSize * progress);

            if (currentSize == 0) {
                // Top point
                positions.add(center.add(0, y, 0));
                continue;
            }

            int halfSize = currentSize / 2;

            if (hollow && y > 0 && y < height - 1) {
                // Hollow - only edges
                for (int x = -halfSize; x <= halfSize; x++) {
                    positions.add(center.add(x, y, -halfSize));
                    positions.add(center.add(x, y, halfSize));
                }
                for (int z = -halfSize + 1; z < halfSize; z++) {
                    positions.add(center.add(-halfSize, y, z));
                    positions.add(center.add(halfSize, y, z));
                }
            } else {
                // Solid or base
                for (int x = -halfSize; x <= halfSize; x++) {
                    for (int z = -halfSize; z <= halfSize; z++) {
                        positions.add(center.add(x, y, z));
                    }
                }
            }
        }

        return stream();
    }

    @Override
    public Stream<BlockPos3i> generateSurface() {
        List<BlockPos3i> positions = new ArrayList<>();

        for (int y = 0; y < height; y++) {
            double progress = 1.0 - ((double) y / height);
            int currentSize = (int) (baseSize * progress);

            if (currentSize == 0) {
                positions.add(center.add(0, y, 0));
                continue;
            }

            int halfSize = currentSize / 2;

            // Only outer edges and base
            if (y == 0) {
                // Base - full square
                for (int x = -halfSize; x <= halfSize; x++) {
                    for (int z = -halfSize; z <= halfSize; z++) {
                        positions.add(center.add(x, y, z));
                    }
                }
            } else {
                // Walls - perimeter only
                for (int x = -halfSize; x <= halfSize; x++) {
                    positions.add(center.add(x, y, -halfSize));
                    positions.add(center.add(x, y, halfSize));
                }
                for (int z = -halfSize + 1; z < halfSize; z++) {
                    positions.add(center.add(-halfSize, y, z));
                    positions.add(center.add(halfSize, y, z));
                }
            }
        }

        return positions.stream();
    }

    @Override
    public long estimateBlockCount() {
        if (hollow) {
            // Base + 4 triangular faces (approximate)
            return (long) (baseSize * baseSize + 4 * (baseSize * height / 2.0));
        } else {
            // Pyramid volume: (1/3) * base * height
            return (long) (baseSize * baseSize * height / 3.0);
        }
    }

    @Override
    public boolean contains(BlockPos3i pos) {
        int dx = Math.abs(pos.getX() - center.getX());
        int dy = pos.getY() - center.getY();
        int dz = Math.abs(pos.getZ() - center.getZ());

        if (dy < 0 || dy >= height) {
            return false;
        }

        double progress = 1.0 - ((double) dy / height);
        int allowedSize = (int) (baseSize * progress) / 2;

        return dx <= allowedSize && dz <= allowedSize;
    }

    @Override
    public ShapeBounds getBounds() {
        int halfBase = baseSize / 2;
        return bounds(
            center.getX() - halfBase, center.getY(), center.getZ() - halfBase,
            center.getX() + halfBase, center.getY() + height - 1, center.getZ() + halfBase
        );
    }
}

