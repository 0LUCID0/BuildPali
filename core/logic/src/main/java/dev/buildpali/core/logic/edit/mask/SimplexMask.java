package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.SimplexNoise;

/**
 * FastAsyncWorldEdit's {@code #simplex[scale][min][max]}: blocks where simplex noise, stretched
 * over {@code scale} blocks, is between {@code min} and {@code max} percent (0 the lowest, 100 the
 * highest) — a band of the noise, so the same place always answers the same.
 */
public class SimplexMask implements Mask {

    private final double frequency;
    private final double low;
    private final double high;

    /** {@code scale} in blocks (at least 1), {@code min}/{@code max} as 0..100. */
    public SimplexMask(double scale, double min, double max) {
        this.frequency = 1.0 / Math.max(1.0, scale);
        this.low = (min - 50.0) / 50.0;
        this.high = (max - 50.0) / 50.0;
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        double v = SimplexNoise.noise(pos.getX() * frequency, pos.getY() * frequency, pos.getZ() * frequency);
        return v >= low && v <= high;
    }

    @Override
    public String toString() {
        return "noise(simplex," + MaskFunctions.formatNum((low + 1.0) * 0.5)
            + ".." + MaskFunctions.formatNum((high + 1.0) * 0.5)
            + ",size=" + MaskFunctions.formatNum(1.0 / frequency) + ")";
    }
}
