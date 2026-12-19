package dev.buildpali.api.region;

import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * A spherical region defined by a center point and radius.
 *
 * <p>Contains the blocks {@link BlockSampling} gives a sphere of this radius, {@code 2r + 1} blocks across: those
 * whose centre lies within {@code r + 0.5} of the centre. Iteration visits them inside the bounding box.</p>
 *
 * @author BuildPali
 * @since 0.4.0
 */
public class SphereRegion implements Region {

    private final BlockPos3i center;
    private final int radius;

    /**
     * Creates a sphere region.
     *
     * @param center center block position
     * @param radius radius in blocks (≥ 0)
     */
    public SphereRegion(BlockPos3i center, int radius) {
        if (radius < 0) throw new IllegalArgumentException("radius must be >= 0");
        this.center = center;
        this.radius = radius;
    }

    /** Returns the center of the sphere. */
    public BlockPos3i getCenter() {
        return center;
    }

    /** Returns the radius of the sphere. */
    public int getRadius() {
        return radius;
    }

    @Override
    public BlockPos3i getMinimumPoint() {
        return new BlockPos3i(center.getX() - radius, center.getY() - radius, center.getZ() - radius);
    }

    @Override
    public BlockPos3i getMaximumPoint() {
        return new BlockPos3i(center.getX() + radius, center.getY() + radius, center.getZ() + radius);
    }

    @Override
    public boolean contains(BlockPos3i pos) {
        long dx = pos.getX() - center.getX();
        long dy = pos.getY() - center.getY();
        long dz = pos.getZ() - center.getZ();
        return dx * dx + dy * dy + dz * dz <= BlockSampling.reachSquared(radius);
    }

    /**
     * Returns the exact number of discrete block positions contained in this sphere.
     *
     * <p>Unlike the continuous formula {@code 4/3 * π * r³}, this counts every integer
     * coordinate (dx, dy, dz) that satisfies {@code dx² + dy² + dz² ≤ r² + r}, which is
     * the same test used by {@link #contains}. The result matches the iterator count
     * exactly — no floating-point approximation error.</p>
     *
     * <p>Time complexity: O(r²) — iterates over all (dy, dx) pairs and computes
     * the valid dz range analytically, avoiding an O(r³) brute-force scan.</p>
     *
     * @return exact discrete block count
     */
    public long getVolume() {
        long totalCount = 0;
        long r2 = BlockSampling.reachSquared(radius);
        for (int dy = 0; dy <= radius; dy++) {
            long remaining_y = r2 - (long) dy * dy;
            if (remaining_y < 0) continue;
            int maxDx = (int) Math.sqrt((double) remaining_y);
            while ((long) maxDx * maxDx > remaining_y) maxDx--;
            while ((long) (maxDx + 1) * (maxDx + 1) <= remaining_y) maxDx++;

            long sliceCount = 0;
            for (int dx = 0; dx <= maxDx; dx++) {
                long remaining_xz = remaining_y - (long) dx * dx;
                if (remaining_xz < 0) continue;
                int dzMax = (int) Math.sqrt((double) remaining_xz);
                while ((long) dzMax * dzMax > remaining_xz) dzMax--;
                while ((long) (dzMax + 1) * (dzMax + 1) <= remaining_xz) dzMax++;
                long lineCount = 2L * dzMax + 1;
                sliceCount += (dx == 0) ? lineCount : 2L * lineCount;
            }
            totalCount += (dy == 0) ? sliceCount : 2L * sliceCount;
        }
        return totalCount;
    }

    @Override
    public Iterable<BlockPos3i> positions() {
        return () -> new SphereIterator(center, radius);
    }

    @Override
    public String toString() {
        return "SphereRegion{center=" + center + ", radius=" + radius + "}";
    }

    // ──────────────────────────────────────────────────────────────────────────
    // Iterator — scans bounding box, yields only positions inside the sphere
    // ──────────────────────────────────────────────────────────────────────────

    private static class SphereIterator implements Iterator<BlockPos3i> {

        private final int cx, cy, cz;
        private final int r;
        private final long r2;

        private int x, y, z;
        private BlockPos3i next;

        SphereIterator(BlockPos3i center, int radius) {
            this.cx = center.getX();
            this.cy = center.getY();
            this.cz = center.getZ();
            this.r  = radius;
            this.r2 = BlockSampling.reachSquared(radius);
            this.x  = cx - r;
            this.y  = cy - r;
            this.z  = cz - r;
            advance();
        }

        private void advance() {
            next = null;
            while (y <= cy + r) {
                long dy = y - cy;
                long remY = r2 - dy * dy;
                if (remY < 0) {
                    y++;
                    z = cz - r;
                    x = cx - r;
                    continue;
                }
                while (z <= cz + r) {
                    long dz = z - cz;
                    long remYZ = remY - dz * dz;
                    if (remYZ < 0) {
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
                        if (dx * dx <= remYZ) {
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



