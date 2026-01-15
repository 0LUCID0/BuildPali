package dev.buildpali.core.logic.shape;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Cube/Cuboid shape generator.
 */
public class CuboidShape extends AbstractShape {

    private final int width;
    private final int height;
    private final int depth;
    private final boolean hollow;
    private final BlockPos3i center;

    public CuboidShape(int size, boolean hollow) {
        this(size, size, size, hollow, BlockPos3i.ZERO);
    }

    public CuboidShape(int width, int height, int depth, boolean hollow) {
        this(width, height, depth, hollow, BlockPos3i.ZERO);
    }

    public CuboidShape(int width, int height, int depth, boolean hollow, BlockPos3i center) {
        if (width <= 0 || height <= 0 || depth <= 0) {
            throw new IllegalArgumentException("Dimensions must be positive");
        }
        this.width = width;
        this.height = height;
        this.depth = depth;
        this.hollow = hollow;
        this.center = center;
    }

    @Override
    public String getShapeType() {
        return "cuboid";
    }

    @Override
    public Stream<BlockPos3i> generatePositions() {
        if (hollow) {
            return generateSurface();
        }

        List<BlockPos3i> positions = positions();
        int halfWidth = width / 2;
        int halfDepth = depth / 2;

        for (int x = -halfWidth; x < width - halfWidth; x++) {
            for (int y = 0; y < height; y++) {
                for (int z = -halfDepth; z < depth - halfDepth; z++) {
                    positions.add(center.add(x, y, z));
                }
            }
        }

        return stream();
    }

    @Override
    public Stream<BlockPos3i> generateSurface() {
        List<BlockPos3i> positions = new ArrayList<>();
        int halfWidth = width / 2;
        int halfDepth = depth / 2;

        for (int x = -halfWidth; x < width - halfWidth; x++) {
            for (int y = 0; y < height; y++) {
                for (int z = -halfDepth; z < depth - halfDepth; z++) {
                    // Check if on surface (any coordinate at boundary)
                    boolean onSurface =
                        x == -halfWidth || x == width - halfWidth - 1 ||
                        y == 0 || y == height - 1 ||
                        z == -halfDepth || z == depth - halfDepth - 1;

                    if (onSurface) {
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
            // Surface area
            long total = width * height * depth;
            long inner = Math.max(0, (width - 2)) * Math.max(0, (height - 2)) * Math.max(0, (depth - 2));
            return total - inner;
        } else {
            return (long) width * height * depth;
        }
    }

    @Override
    public boolean contains(BlockPos3i pos) {
        int dx = pos.getX() - center.getX();
        int dy = pos.getY() - center.getY();
        int dz = pos.getZ() - center.getZ();

        int halfWidth = width / 2;
        int halfDepth = depth / 2;

        return dx >= -halfWidth && dx < width - halfWidth &&
               dy >= 0 && dy < height &&
               dz >= -halfDepth && dz < depth - halfDepth;
    }

    @Override
    public ShapeBounds getBounds() {
        int halfWidth = width / 2;
        int halfDepth = depth / 2;
        return bounds(
            center.getX() - halfWidth, center.getY(), center.getZ() - halfDepth,
            center.getX() + width - halfWidth - 1, center.getY() + height - 1,
            center.getZ() + depth - halfDepth - 1
        );
    }
}

