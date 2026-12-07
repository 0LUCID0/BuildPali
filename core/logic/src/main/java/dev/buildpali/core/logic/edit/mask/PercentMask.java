package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.math.MathUtil;


import java.util.concurrent.ThreadLocalRandom;

/**
 * A mask that randomly passes blocks with a given probability.
 *
 * <p>Equivalent to FAWE's {@code %<n>} mask (percentage mask).
 * Examples:</p>
 * <ul>
 *   <li>{@code %50} — passes 50% of blocks</li>
 *   <li>{@code %25} — passes 25% of blocks</li>
 *   <li>{@code %0.1} — passes 0.1% of blocks (sparse scatter)</li>
 * </ul>
 *
 * <p>The randomness is positionally independent — each block is decided
 * independently using {@link ThreadLocalRandom}.</p>
 *
 * @author BuildPali
 * @since 0.6.0
 */
public class PercentMask implements Mask {

    private final double percent; // 0.0 – 100.0
    private final double threshold; // 0.0 – 1.0

    /**
     * Creates a percentage mask.
     *
     * @param percent probability (0–100) that a block passes the mask
     */
    public PercentMask(double percent) {
        this.percent   = MathUtil.clamp(percent, 0.0, 100.0);
        this.threshold = this.percent * 0.01;
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        return ThreadLocalRandom.current().nextDouble() < threshold;
    }

    @Override
    public String toString() {
        return "chance(" + MaskFunctions.formatNum(threshold) + ")";
    }
}

