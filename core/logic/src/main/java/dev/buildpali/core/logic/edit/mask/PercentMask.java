package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.pattern.PositionRandom;
import dev.buildpali.api.math.MathUtil;

/**
 * FAWE's {@code %<n>} mask: passes a share of cells picked by a hash of the cell and the edit's seed, so the same
 * {@code seed=} picks the same cells and the result does not depend on processing order or thread.
 *
 * <p>Examples: {@code %50} passes half the cells, {@code %0.1} a sparse scatter. The seed comes from the binding
 * ({@link WorldAwareMask.WorldAccessor#seed()}); unbound, the seed is 0.</p>
 */
public class PercentMask implements WorldAwareMask {

    private final double percent; // 0.0 – 100.0
    private final double threshold; // 0.0 – 1.0
    private final long salt;
    private volatile long seed;
    private volatile boolean bound;

    /**
     * Creates a percentage mask.
     *
     * @param percent probability (0–100) that a block passes the mask
     */
    public PercentMask(double percent) {
        this.percent   = MathUtil.clamp(percent, 0.0, 100.0);
        this.threshold = this.percent * 0.01;
        this.salt = PositionRandom.salt("percent", toString());
    }

    @Override
    public void bindWorld(WorldAccessor accessor) {
        seed = accessor == null ? 0L : accessor.seed();
        bound = accessor != null;
    }

    @Override
    public boolean isWorldBound() {
        return bound;
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        long h = PositionRandom.hash(seed, salt, pos.getX(), pos.getY(), pos.getZ());
        return PositionRandom.nextDouble(h) < threshold;
    }

    @Override
    public String toString() {
        return "chance(" + MaskFunctions.formatNum(threshold) + ")";
    }
}
