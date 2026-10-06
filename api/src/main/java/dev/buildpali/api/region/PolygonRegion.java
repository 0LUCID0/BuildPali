package dev.buildpali.api.region;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * A lasso selection: a polygon on the X/Z plane through the given block columns, extruded
 * from {@code minY} to {@code maxY}. A block is inside when its centre is inside the polygon
 * or within half a block of its outline — so the clicked corner blocks themselves count.
 */
public final class PolygonRegion implements Region {

    private final int[] xs;
    private final int[] zs;
    private final int minY;
    private final int maxY;
    private final BlockPos3i min;
    private final BlockPos3i max;

    /** @param points at least three {x, z} block columns, in drawing order */
    public PolygonRegion(List<int[]> points, int minY, int maxY) {
        if (points == null || points.size() < 3) {
            throw new InputException("msg.parse.region.lasso_needs_at_least_three_points", "A lasso needs at least three points");
        }
        int n = points.size();
        this.xs = new int[n];
        this.zs = new int[n];
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (int i = 0; i < n; i++) {
            xs[i] = points.get(i)[0];
            zs[i] = points.get(i)[1];
            minX = Math.min(minX, xs[i]); maxX = Math.max(maxX, xs[i]);
            minZ = Math.min(minZ, zs[i]); maxZ = Math.max(maxZ, zs[i]);
        }
        this.minY = Math.min(minY, maxY);
        this.maxY = Math.max(minY, maxY);
        this.min = BlockPos3i.of(minX, this.minY, minZ);
        this.max = BlockPos3i.of(maxX, this.maxY, maxZ);
    }

    @Override public BlockPos3i getMinimumPoint() { return min; }
    @Override public BlockPos3i getMaximumPoint() { return max; }

    @Override
    public boolean contains(BlockPos3i pos) {
        if (pos == null || pos.getY() < minY || pos.getY() > maxY) return false;
        if (pos.getX() < min.getX() || pos.getX() > max.getX() || pos.getZ() < min.getZ() || pos.getZ() > max.getZ()) {
            return false;
        }
        return columnInside(pos.getX(), pos.getZ());
    }

    /** Whether the column's centre is inside the polygon, or on its outline. */
    boolean columnInside(int x, int z) {
        int n = xs.length;
        boolean inside = false;
        for (int i = 0, j = n - 1; i < n; j = i++) {
            if (nearSegment(x, z, xs[j], zs[j], xs[i], zs[i])) return true;
            // ray casting with every coordinate at the block centre (the +0.5s cancel out)
            if ((zs[i] > z) != (zs[j] > z)) {
                double cross = (xs[j] - xs[i]) * (double) (z - zs[i]) / (zs[j] - zs[i]) + xs[i];
                if (x < cross) inside = !inside;
            }
        }
        return inside;
    }

    /** Within half a block of the segment a-b (blocks the outline passes through). */
    private static boolean nearSegment(int px, int pz, int ax, int az, int bx, int bz) {
        double dx = bx - ax, dz = bz - az;
        double len2 = dx * dx + dz * dz;
        double t = len2 == 0 ? 0 : Math.max(0, Math.min(1, ((px - ax) * dx + (pz - az) * dz) / len2));
        double cx = ax + t * dx - px, cz = az + t * dz - pz;
        return cx * cx + cz * cz <= 0.25 + 1e-9;
    }

    @Override
    public Iterable<BlockPos3i> positions() {
        return new Iterable<BlockPos3i>() {
            @Override
            public Iterator<BlockPos3i> iterator() {
                return new Iterator<BlockPos3i>() {
                    private final List<BlockPos3i> columns = columns();
                    private int column = 0;
                    private int y = minY;

                    @Override
                    public boolean hasNext() {
                        return column < columns.size() && y <= maxY;
                    }

                    @Override
                    public BlockPos3i next() {
                        if (!hasNext()) throw new NoSuchElementException();
                        BlockPos3i c = columns.get(column);
                        BlockPos3i out = BlockPos3i.of(c.getX(), y, c.getZ());
                        if (++y > maxY) { y = minY; column++; }
                        return out;
                    }
                };
            }
        };
    }

    /** The columns inside, as {x, 0, z}. */
    private List<BlockPos3i> columns() {
        List<BlockPos3i> out = new ArrayList<BlockPos3i>();
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int z = min.getZ(); z <= max.getZ(); z++) {
                if (columnInside(x, z)) out.add(BlockPos3i.of(x, 0, z));
            }
        }
        return out;
    }

    @Override
    public String toString() {
        return "PolygonRegion(" + xs.length + " points, y " + minY + ".." + maxY + ")";
    }
}
