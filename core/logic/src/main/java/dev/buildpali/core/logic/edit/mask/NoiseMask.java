package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.NoiseField;

/** {@code noise(kind,min..max)}: the cells whose noise lies in a band of 0..1, so the same place always answers the same. */
public class NoiseMask implements Mask {

    private final NoiseField noise;
    private final double min;
    private final double max;

    /** Passes noise values from {@code min} to {@code max}, both included. */
    public NoiseMask(NoiseField noise, double min, double max) {
        this.noise = noise;
        this.min = min;
        this.max = max;
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        double v = noise.at(pos);
        return v >= min && v <= max;
    }

    @Override
    public String toString() {
        return "noise(" + noise.kind().word() + "," + MaskFunctions.formatNum(min) + ".." + MaskFunctions.formatNum(max)
            + noise.arguments() + ")";
    }
}
