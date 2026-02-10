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

        List<BlockPos3i> positions = new ArrayList<>();

        // Center the cuboid properly around the origin
        // For odd dimensions: symmetric around 0 (e.g., -2, -1, 0, 1, 2 for width=5)
        // For even dimensions: symmetric with offset (e.g., -2, -1, 0, 1 for width=4)
        int startX = -(width / 2);
        int endX = startX + width;

        int startZ = -(depth / 2);
        int endZ = startZ + depth;

        for (int x = startX; x < endX; x++) {
            for (int y = 0; y < height; y++) {
                for (int z = startZ; z < endZ; z++) {
                    positions.add(center.add(x, y, z));
                }
            }
        }

        return positions.stream();
    }

    @Override
    public Stream<BlockPos3i> generateSurface() {
        List<BlockPos3i> positions = new ArrayList<>();

        // Center the cuboid properly around the origin
        int startX = -(width / 2);
        int endX = startX + width;

        int startZ = -(depth / 2);
        int endZ = startZ + depth;

        int topY = height - 1;

        for (int x = startX; x < endX; x++) {
            for (int y = 0; y < height; y++) {
                for (int z = startZ; z < endZ; z++) {
                    // Check if on surface (any coordinate at boundary)
                    boolean onSurface =
                        x == startX || x == endX - 1 ||       // Left or right face
                        y == 0 || y == topY ||                 // Bottom or top face
                        z == startZ || z == endZ - 1;          // Front or back face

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

        int startX = -(width / 2);
        int endX = startX + width;

        int startZ = -(depth / 2);
        int endZ = startZ + depth;

        return dx >= startX && dx < endX &&
               dy >= 0 && dy < height &&
               dz >= startZ && dz < endZ;
    }

    @Override
    public ShapeBounds getBounds() {
        int startX = -(width / 2);
        int endX = startX + width;

        int startZ = -(depth / 2);
        int endZ = startZ + depth;

        return bounds(
            center.getX() + startX, center.getY(), center.getZ() + startZ,
            center.getX() + endX - 1, center.getY() + height - 1, center.getZ() + endZ - 1
        );
    }
}

