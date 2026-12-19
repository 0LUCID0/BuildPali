package dev.buildpali.api.region;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * A cylindrical region aligned to the Y-axis, defined by a bottom-center position,
 * radius, and height.
 *
 * <p>A block at (x, y, z) is contained when:
 * <pre>
 *   (x - cx)² + (z - cz)² ≤ radius² + radius   (BlockSampling: within radius + 0.5)
 *   bottomCenter.y ≤ y ≤ bottomCenter.y + height - 1
 * </pre>
 *
 * @author BuildPali
 * @since 0.4.0
 */
public class CylinderRegion implements Region {

    private final BlockPos3i bottomCenter;
    private final int radius;
    private final int height;

    /**
     * Creates a Y-axis-aligned cylinder.
     *
     * @param bottomCenter center of the bottom face
     * @param radius       horizontal radius in blocks (≥ 0)
     * @param height       number of block layers (≥ 1)
     */
    public CylinderRegion(BlockPos3i bottomCenter, int radius, int height) {
        if (radius < 0) throw new IllegalArgumentException("radius must be >= 0");
        if (height < 1) throw new IllegalArgumentException("height must be >= 1");
        this.bottomCenter = bottomCenter;
        this.radius = radius;
        this.height = height;
    }

    /** Returns the center of the bottom face. */
    public BlockPos3i getBottomCenter() {
        return bottomCenter;
    }

    /** Returns the horizontal radius. */
    public int getRadius() {
        return radius;
    }

    /** Returns the height (number of Y layers). */
    public int getHeight() {
        return height;
    }

    @Override
    public BlockPos3i getMinimumPoint() {
        return new BlockPos3i(
                bottomCenter.getX() - radius,
                bottomCenter.getY(),
                bottomCenter.getZ() - radius
        );
    }

    @Override
    public BlockPos3i getMaximumPoint() {
        return new BlockPos3i(
                bottomCenter.getX() + radius,
                bottomCenter.getY() + height - 1,
                bottomCenter.getZ() + radius
        );
    }

    @Override
    public boolean contains(BlockPos3i pos) {
        int minY = bottomCenter.getY();
        int maxY = bottomCenter.getY() + height - 1;
        if (pos.getY() < minY || pos.getY() > maxY) return false;
        long dx = pos.getX() - bottomCenter.getX();
        long dz = pos.getZ() - bottomCenter.getZ();
        return dx * dx + dz * dz <= BlockSampling.reachSquared(radius);
    }

    /**
     * Returns the exact number of discrete block positions contained in this cylinder.
     *
     * <p>Unlike the continuous formula {@code π * r² * h}, this counts every integer
     * coordinate (dx, dz) satisfying {@code dx² + dz² ≤ r² + r} per Y layer, then
     * multiplies by {@link #height}. This exactly matches {@link #contains} and the
     * iterator — no floating-point approximation error.</p>
     *
     * <p>Time complexity: O(r) — one pass over dx values with an analytic dz range.</p>
     *
     * @return exact discrete block count
     */
    public long getVolume() {
        long circleCount = 0;
        long r2 = BlockSampling.reachSquared(radius);
        for (int dx = 0; dx <= radius; dx++) {
            long remaining = r2 - (long) dx * dx;
            if (remaining < 0) continue;
            int dzMax = (int) Math.sqrt((double) remaining);
            while ((long) dzMax * dzMax > remaining) dzMax--;
            while ((long) (dzMax + 1) * (dzMax + 1) <= remaining) dzMax++;
            long lineCount = 2L * dzMax + 1;
            circleCount += (dx == 0) ? lineCount : 2L * lineCount;
        }
        return circleCount * height;
    }

    @Override
    public Iterable<BlockPos3i> positions() {
        return () -> new CylinderIterator(bottomCenter, radius, height);
    }

    @Override
    public String toString() {
        return "CylinderRegion{bottomCenter=" + bottomCenter
                + ", radius=" + radius + ", height=" + height + "}";
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Iterator — scans bounding box, yields only positions inside the cylinder
    // ──────────────────────────────────────────────────────────────────────────

    private static class CylinderIterator implements Iterator<BlockPos3i> {

        private final int cx, baseY, cz;
        private final int r;
        private final long r2;
        private final int maxY;

        private int x, y, z;
        private BlockPos3i next;

        CylinderIterator(BlockPos3i bottomCenter, int radius, int height) {
            this.cx    = bottomCenter.getX();
            this.baseY = bottomCenter.getY();
            this.cz    = bottomCenter.getZ();
            this.r     = radius;
            this.r2    = BlockSampling.reachSquared(radius);
            this.maxY  = baseY + height - 1;
            this.x     = cx - radius;
            this.y     = baseY;
            this.z     = cz - radius;
            advance();
        }

        private void advance() {
            next = null;
            while (y <= maxY) {
                while (z <= cz + r) {
                    long dz = z - cz;
                    long remX = r2 - dz * dz;
                    if (remX < 0) {
                        if (z > cz) {
                            z = cz + r + 1;
                            break;
                        }
                        z++;
                        x = cx - r;
                        continue;
                    }
                    while (x <= cx + r) {
                        long dx = x - cx;
                        if (dx * dx <= remX) {
                            next = new BlockPos3i(x, y, z);
                            x++;
                            return;
                        } else if (dx > 0) {
                            break;
                        }
                        x++;
                    }
                    x = cx - r;
                    z++;
                }
                z = cz - r;
                y++;
            }
        }

        @Override
        public boolean hasNext() {
            return next != null;
        }

        @Override
        public BlockPos3i next() {
            if (next == null) throw new NoSuchElementException();
            BlockPos3i result = next;
            advance();
            return result;
        }
    }
}


