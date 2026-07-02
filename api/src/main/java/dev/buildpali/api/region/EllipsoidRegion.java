package dev.buildpali.api.region;

import dev.buildpali.api.world.BlockPos3i;

import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * An ellipsoidal region defined by a center point and three semi-axis radii
 * (rx, ry, rz).
 *
 * <p>A block at (x, y, z) is contained when:</p>
 * <pre>
 *   ((x - cx)/rx)² + ((y - cy)/ry)² + ((z - cz)/rz)² ≤ 1
 * </pre>
 *
 * <p>A sphere is the special case rx = ry = rz.</p>
 *
 * @author BuildPali
 * @since 0.5.0
 */
public class EllipsoidRegion implements Region {

    private final BlockPos3i center;
    private final int rx, ry, rz;

    /**
     * Creates an ellipsoid region.
     *
     * @param center center block position
     * @param rx     semi-axis along X (≥ 1)
     * @param ry     semi-axis along Y (≥ 1)
     * @param rz     semi-axis along Z (≥ 1)
     */
    public EllipsoidRegion(BlockPos3i center, int rx, int ry, int rz) {
        if (rx < 1 || ry < 1 || rz < 1)
            throw new IllegalArgumentException("All semi-axes must be ≥ 1");
        this.center = center;
        this.rx = rx; this.ry = ry; this.rz = rz;
    }

    public BlockPos3i getCenter() { return center; }
    public int getRx() { return rx; }
    public int getRy() { return ry; }
    public int getRz() { return rz; }

    @Override
    public BlockPos3i getMinimumPoint() {
        return new BlockPos3i(center.getX()-rx, center.getY()-ry, center.getZ()-rz);
    }

    @Override
    public BlockPos3i getMaximumPoint() {
        return new BlockPos3i(center.getX()+rx, center.getY()+ry, center.getZ()+rz);
    }

    @Override
    public boolean contains(BlockPos3i pos) {
        double dx = (double)(pos.getX() - center.getX()) / rx;
        double dy = (double)(pos.getY() - center.getY()) / ry;
        double dz = (double)(pos.getZ() - center.getZ()) / rz;
        return dx*dx + dy*dy + dz*dz <= 1.0;
    }

    /**
     * Exact discrete block count (O(rx*ry) time).
     */
    public long getVolume() {
        long count = 0;
        for (int dy = -ry; dy <= ry; dy++) {
            double fy = (double)dy / ry;
            double remYZ = 1.0 - fy*fy;
            if (remYZ < 0) continue;
            for (int dx = -rx; dx <= rx; dx++) {
                double fx = (double)dx / rx;
                double remXZ = remYZ - fx*fx;
                if (remXZ < 0) continue;
                // dz ranges: dz/rz ≤ sqrt(remXZ)  →  dz ≤ rz*sqrt(remXZ)
                int dzMax = (int) Math.floor(rz * Math.sqrt(remXZ));
                // guard
                while ((double)dzMax/rz*(double)dzMax/rz > remXZ && dzMax > 0) dzMax--;
                count += 2L * dzMax + 1;
            }
        }
        return count;
    }

    @Override
    public Iterable<BlockPos3i> positions() {
        return () -> new EllipsoidIterator(center, rx, ry, rz);
    }

    @Override
    public String toString() {
        return "EllipsoidRegion{center=" + center
            + ", rx=" + rx + ", ry=" + ry + ", rz=" + rz + "}";
    }

    // -------------------------------------------------------------------------

    private static class EllipsoidIterator implements Iterator<BlockPos3i> {
        private final int cx, cy, cz, rx, ry, rz;
        private int x, y, z;
        private BlockPos3i next;

        EllipsoidIterator(BlockPos3i center, int rx, int ry, int rz) {
            this.cx = center.getX(); this.cy = center.getY(); this.cz = center.getZ();
            this.rx = rx; this.ry = ry; this.rz = rz;
            this.x = cx - rx; this.y = cy - ry; this.z = cz - rz;
            advance();
        }

        private void advance() {
            next = null;
            outer:
            while (y <= cy + ry) {
                while (z <= cz + rz) {
                    while (x <= cx + rx) {
                        double fx = (double)(x-cx)/rx, fy = (double)(y-cy)/ry, fz = (double)(z-cz)/rz;
                        if (fx*fx + fy*fy + fz*fz <= 1.0) {
                            next = new BlockPos3i(x, y, z);
                            x++;
                            break outer;
                        }
                        x++;
                    }
                    x = cx - rx;
                    z++;
                }
                z = cz - rz;
                y++;
            }
        }

        @Override public boolean hasNext() { return next != null; }
        @Override public BlockPos3i next() {
            if (next == null) throw new NoSuchElementException();
            BlockPos3i r = next; advance(); return r;
        }
    }
}

