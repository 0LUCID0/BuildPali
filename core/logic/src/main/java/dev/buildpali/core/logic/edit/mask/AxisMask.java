package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;

/**
 * FastAsyncWorldEdit's {@code #xaxis}, {@code #yaxis}, {@code #zaxis}: only the one layer through
 * where the edit starts — for a brush, the plane through the clicked block, so a sphere brush paints
 * a disc; for a region edit, its first corner. With nothing bound, FAWE's rule: the first block tested.
 */
public class AxisMask implements WorldAwareMask {

    private final int axis;   // 0 x, 1 y, 2 z
    private volatile Integer layer;
    private boolean bound;

    public AxisMask(int axis) {
        this.axis = axis;
    }

    private int coord(BlockPos3i p) {
        return axis == 0 ? p.getX() : axis == 1 ? p.getY() : p.getZ();
    }

    @Override
    public void bindWorld(WorldAccessor accessor) {
        bound = true;
        BlockPos3i origin = accessor == null ? null : accessor.origin();
        layer = origin == null ? null : coord(origin);
    }

    @Override
    public boolean isWorldBound() {
        return bound;
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        Integer l = layer;
        if (l == null) {
            synchronized (this) {
                if (layer == null) layer = coord(pos);
                l = layer;
            }
        }
        return coord(pos) == l;
    }

    @Override
    public String toString() {
        return "axis(" + "xyz".charAt(axis) + ")";
    }
}
