package dev.buildpali.core.logic.shape;

import dev.buildpali.api.msg.InputException;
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
            throw new InputException("msg.parse.shape.base_size_must_be_positive", "Base size must be positive");
        }
        if (height <= 0) {
            throw new InputException("msg.parse.shape.height_must_be_positive", "Height must be positive");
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
        positions.clear();
        ensureCapacity((int) Math.min(10_000_000, estimateBlockCount()));

        double invHeight = (height > 1) ? 1.0 / (height - 1) : 0.0;
        int cx = center.getX(), cy = center.getY(), cz = center.getZ();

        for (int y = 0; y < height; y++) {
            // Normalize y to 0.0 ~ 1.0 range, where 0 is base and 1.0 is top
            double normalizedY = y * invHeight;
            double progress = 1.0 - normalizedY;  // Reverse for pyramid (0 at top, 1 at base)
            int currentSize = Math.max(1, (int) Math.round(baseSize * progress));

            int halfSize = currentSize / 2;
            int py = cy + y;

            if (hollow && y > 0 && y < height - 1) {
                // Hollow - only edges
                for (int x = -halfSize; x <= halfSize; x++) {
                    int px = cx + x;
                    positions.add(BlockPos3i.of(px, py, cz - halfSize));
                    positions.add(BlockPos3i.of(px, py, cz + halfSize));
                }
                for (int z = -halfSize + 1; z < halfSize; z++) {
                    int pz = cz + z;
                    positions.add(BlockPos3i.of(cx - halfSize, py, pz));
                    positions.add(BlockPos3i.of(cx + halfSize, py, pz));
                }
            } else {
                // Solid or base
                for (int x = -halfSize; x <= halfSize; x++) {
                    int px = cx + x;
                    for (int z = -halfSize; z <= halfSize; z++) {
                        positions.add(BlockPos3i.of(px, py, cz + z));
                    }
                }
            }
        }

        return stream();
    }

    @Override
    public Stream<BlockPos3i> generateSurface() {
        List<BlockPos3i> positions = positions();
        positions.clear();
        ensureCapacity((int) Math.min(10_000_000, estimateBlockCount()));

        double invHeight = (height > 1) ? 1.0 / (height - 1) : 0.0;
        int cx = center.getX(), cy = center.getY(), cz = center.getZ();

        for (int y = 0; y < height; y++) {
            // Normalize y to 0.0 ~ 1.0 range
            double normalizedY = y * invHeight;
            double progress = 1.0 - normalizedY;
            int currentSize = Math.max(1, (int) Math.round(baseSize * progress));

            int halfSize = currentSize / 2;
            int py = cy + y;

            // Only outer edges and base
            if (y == 0) {
                // Base - full square
                for (int x = -halfSize; x <= halfSize; x++) {
                    int px = cx + x;
                    for (int z = -halfSize; z <= halfSize; z++) {
                        positions.add(BlockPos3i.of(px, py, cz + z));
                    }
                }
            } else {
                // Walls - perimeter only
                for (int x = -halfSize; x <= halfSize; x++) {
                    int px = cx + x;
                    positions.add(BlockPos3i.of(px, py, cz - halfSize));
                    positions.add(BlockPos3i.of(px, py, cz + halfSize));
                }
                for (int z = -halfSize + 1; z < halfSize; z++) {
                    int pz = cz + z;
                    positions.add(BlockPos3i.of(cx - halfSize, py, pz));
                    positions.add(BlockPos3i.of(cx + halfSize, py, pz));
                }
            }
        }

        return stream();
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

        // Normalize y to 0.0 ~ 1.0 range
        double normalizedY = (height > 1) ? (double) dy / (height - 1) : 0.0;
        double progress = 1.0 - normalizedY;
        int allowedSize = Math.max(1, (int) Math.round(baseSize * progress)) / 2;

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

