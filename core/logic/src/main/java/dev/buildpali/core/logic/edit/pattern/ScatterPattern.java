package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.core.logic.edit.mask.ReadDistance;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.math.MathUtil;

/**
 * {@code scatter(chance,pattern)}: each cell gets the inner pattern with the given chance, rolled from its position and the
 * command's seed; the others keep their block. {@link SpacedPattern} keeps the cells apart.
 */
public class ScatterPattern implements Pattern {

    private final double density;  // probability to apply (0.0 – 1.0)
    private final Pattern inner;
    private final long salt;

    /**
     * @param density probability per block (0.0–1.0)
     * @param inner   pattern applied when the roll succeeds
     */
    public ScatterPattern(double density, Pattern inner) {
        this.density = MathUtil.clamp(density, 0.0, 1.0);
        this.inner   = inner;
        this.salt    = PositionRandom.salt("scatter", toString());
    }

    @Override
    public String getId() { return "scatter"; }

    @Override
    public boolean readsCurrentBlock() { return inner.readsCurrentBlock(); }

    @Override
    public boolean needsAllCells() {
        return inner.needsAllCells();
    }

    @Override
    public int readDistance() {
        return ReadDistance.of(inner);
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        if (PositionRandom.nextDouble(PositionRandom.hash(ctx, salt, pos)) < density) {
            return inner.apply(ctx, pos, currentBlock);
        }
        // Roll failed — keep existing block
        return currentBlock;
    }

    @Override
    public String toString() {
        return "scatter(" + dev.buildpali.core.logic.edit.mask.MaskFunctions.formatNum(density) + "," + inner + ")";
    }
}

