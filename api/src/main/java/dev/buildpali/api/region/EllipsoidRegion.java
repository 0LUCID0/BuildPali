package dev.buildpali.api.region;

import dev.buildpali.api.msg.InputException;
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
            throw new InputException("msg.parse.region.all_semi_axes_must_be", "All semi-axes must be ≥ 1");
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
        long totalCount = 0;
        for (int dy = 0; dy <= ry; dy++) {
            double fy = (double) dy / ry;
            double remYZ = 1.0 - fy * fy;
            if (remYZ < 0) continue;
            int maxDx = (int) Math.floor(rx * Math.sqrt(remYZ));
            while ((double) maxDx / rx * (double) maxDx / rx > remYZ && maxDx > 0) maxDx--;

            long sliceCount = 0;
            for (int dx = 0; dx <= maxDx; dx++) {
                double fx = (double) dx / rx;
                double remXZ = remYZ - fx * fx;
                if (remXZ < 0) continue;
                int dzMax = (int) Math.floor(rz * Math.sqrt(remXZ));
                while ((double) dzMax / rz * (double) dzMax / rz > remXZ && dzMax > 0) dzMax--;
                long lineCount = 2L * dzMax + 1;
                sliceCount += (dx == 0) ? lineCount : 2L * lineCount;
            }
            totalCount += (dy == 0) ? sliceCount : 2L * sliceCount;
        }
        return totalCount;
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
            while (y <= cy + ry) {
                double fy = (double) (y - cy) / ry;
                double remY = 1.0 - fy * fy;
                if (remY < 0) {
                    y++;
                    z = cz - rz;
                    x = cx - rx;
                    continue;
                }
                while (z <= cz + rz) {
                    double fz = (double) (z - cz) / rz;
                    double remYZ = remY - fz * fz;
                    if (remYZ < 0) {
                        if (z > cz) {
                            z = cz + rz + 1;
                            break;
                        }
                        z++;
                        x = cx - rx;
                        continue;
                    }
                    while (x <= cx + rx) {
                        double fx = (double) (x - cx) / rx;
                        if (fx * fx <= remYZ) {
                            next = new BlockPos3i(x, y, z);
                            x++;
                            return;
                        } else if (x > cx) {
                            break;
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

