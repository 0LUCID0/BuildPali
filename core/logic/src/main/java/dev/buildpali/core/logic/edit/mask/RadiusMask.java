package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;

/**
 * FastAsyncWorldEdit's radius mask {@code {[min][max]}}: blocks between {@code min} and
 * {@code max} blocks from where the edit starts — a brush's clicked block, so a sphere brush with
 * {@code {[3][5]}} paints a shell. Unbound, FAWE's rule: from the first block tested.
 */
public class RadiusMask implements WorldAwareMask {

    private final long minSq;
    private final long maxSq;
    private volatile BlockPos3i centre;
    private boolean bound;

    public RadiusMask(int min, int max) {
        this.minSq = (long) min * min;
        this.maxSq = (long) max * max;
    }

    @Override
    public void bindWorld(WorldAccessor accessor) {
        bound = true;
        centre = accessor == null ? null : accessor.origin();
    }

    @Override
    public boolean isWorldBound() {
        return bound;
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        BlockPos3i c = centre;
        if (c == null) {
            synchronized (this) {
                if (centre == null) centre = pos;
                c = centre;
            }
        }
        long dx = pos.getX() - c.getX(), dy = pos.getY() - c.getY(), dz = pos.getZ() - c.getZ();
        long d = dx * dx + dy * dy + dz * dz;
        return d >= minSq && d <= maxSq;
    }

    @Override
    public String toString() {
        return "radius(" + (int) Math.sqrt(minSq) + ".." + (int) Math.sqrt(maxSq) + ")";
    }
}
