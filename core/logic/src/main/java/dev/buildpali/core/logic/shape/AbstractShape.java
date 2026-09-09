package dev.buildpali.core.logic.shape;

import dev.buildpali.api.shape.Shape;
import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Base helper for shapes that accumulate positions into a list
 * and expose a stream. Subclasses call {@link #positions()} to
 * add points and override {@link #generatePositions()} to fill them.
 */
public abstract class AbstractShape implements Shape {
    private final ArrayList<BlockPos3i> positions = new ArrayList<>();

    protected List<BlockPos3i> positions() {
        return positions;
    }

    protected void ensureCapacity(int minCapacity) {
        positions.ensureCapacity(minCapacity);
    }

    protected Stream<BlockPos3i> stream() {
        return positions.stream();
    }

    /**
     * Shared bounds factory to avoid per-shape duplicates.
     */
    protected ShapeBounds bounds(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        return new SimpleBounds(minX, minY, minZ, maxX, maxY, maxZ);
    }

    private static final class SimpleBounds implements ShapeBounds {
        private final int minX, minY, minZ, maxX, maxY, maxZ;

        private SimpleBounds(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
            this.minX = minX;
            this.minY = minY;
            this.minZ = minZ;
            this.maxX = maxX;
            this.maxY = maxY;
            this.maxZ = maxZ;
        }

        @Override
        public int getMinX() { return minX; }
        @Override
        public int getMinY() { return minY; }
        @Override
        public int getMinZ() { return minZ; }
        @Override
        public int getMaxX() { return maxX; }
        @Override
        public int getMaxY() { return maxY; }
        @Override
        public int getMaxZ() { return maxZ; }
    }
}
