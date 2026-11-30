package dev.buildpali.api.region;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.List;

/**
 * A selection's shape (sphere, cylinder, polygon, a set of blocks...) fitted into a new box: moved with it, and
 * stretched or squeezed with it (a sphere's box made longer is an ellipsoid). Expand, contract and shift - a face or
 * the whole box dragged in the viewport - set new corners, and new corners made the selection a plain box: the shape
 * was gone after the first step of a drag.
 *
 * <p>A cell of the new box is in it when the cell it maps to in the shape's own box is (by the cells' centres). It
 * always maps from the original shape, so steps of a drag do not round the shape away a little at a time.</p>
 */
public final class FittedRegion implements Region {

    private final Region shape;
    private final BlockPos3i shapeMin;
    private final int[] shapeSize;
    private final BlockPos3i min, max;
    private final int[] size;

    private FittedRegion(Region shape, BlockPos3i min, BlockPos3i max) {
        this.shape = shape;
        this.shapeMin = shape.getMinimumPoint();
        BlockPos3i sMax = shape.getMaximumPoint();
        this.shapeSize = new int[]{ sMax.getX() - shapeMin.getX() + 1, sMax.getY() - shapeMin.getY() + 1, sMax.getZ() - shapeMin.getZ() + 1 };
        this.min = min;
        this.max = max;
        this.size = new int[]{ max.getX() - min.getX() + 1, max.getY() - min.getY() + 1, max.getZ() - min.getZ() + 1 };
    }

    /** {@code region} (or the shape a fitted one came from) fitted into the box {@code a}..{@code b}; null stays null. */
    public static Region fit(Region region, BlockPos3i a, BlockPos3i b) {
        if (region == null) return null;
        Region shape = region instanceof FittedRegion ? ((FittedRegion) region).shape : region;
        BlockPos3i lo = BlockPos3i.of(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()));
        BlockPos3i hi = BlockPos3i.of(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
        BlockPos3i sMin = shape.getMinimumPoint(), sMax = shape.getMaximumPoint();
        if (lo.equals(sMin) && hi.equals(sMax)) return shape;   // back in its own box: the shape itself
        return new FittedRegion(shape, lo, hi);
    }

    /** The shape it fits (never itself a fitted one). */
    public Region shape() {
        return shape;
    }

    private static int map(int p, int min, int size, int shapeMin, int shapeSize) {
        if (size == shapeSize) return shapeMin + (p - min);
        int c = (int) Math.floor(((p - min) + 0.5) * shapeSize / (double) size);
        return shapeMin + Math.max(0, Math.min(shapeSize - 1, c));
    }

    @Override
    public BlockPos3i getMinimumPoint() {
        return min;
    }

    @Override
    public BlockPos3i getMaximumPoint() {
        return max;
    }

    @Override
    public boolean contains(BlockPos3i pos) {
        if (pos.getX() < min.getX() || pos.getY() < min.getY() || pos.getZ() < min.getZ()
                || pos.getX() > max.getX() || pos.getY() > max.getY() || pos.getZ() > max.getZ()) return false;
        return shape.contains(BlockPos3i.of(
            map(pos.getX(), min.getX(), size[0], shapeMin.getX(), shapeSize[0]),
            map(pos.getY(), min.getY(), size[1], shapeMin.getY(), shapeSize[1]),
            map(pos.getZ(), min.getZ(), size[2], shapeMin.getZ(), shapeSize[2])));
    }

    @Override
    public Iterable<BlockPos3i> positions() {
        List<BlockPos3i> out = new ArrayList<>();
        for (int x = min.getX(); x <= max.getX(); x++)
            for (int y = min.getY(); y <= max.getY(); y++)
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    BlockPos3i p = BlockPos3i.of(x, y, z);
                    if (contains(p)) out.add(p);
                }
        return out;
    }
}
