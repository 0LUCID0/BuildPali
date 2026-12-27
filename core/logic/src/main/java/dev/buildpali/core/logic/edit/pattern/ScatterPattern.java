package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.core.logic.edit.mask.ReadDistance;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.math.MathUtil;

/**
 * A pattern that applies an inner pattern with a given probability per block, rolled from the position and the seed.
 *
 * <p>Equivalent to FAWE's {@code #scatter[density](pattern)} pattern.
 * Each block position independently rolls a number from its position and the command's seed; only positions
 * that "win" the roll receive the inner pattern.  Positions that lose the
 * roll retain their existing block (keep-existing behaviour).</p>
 *
 * <h3>Syntax (PatternParser)</h3>
 * <pre>
 * #scatter[0.3](stone)         — place stone at ~30% of positions
 * #scatter[0.1](grass_block)   — sparse scatter at ~10%
 * #scatter[0.5](stone,dirt)    — random stone/dirt at ~50% of positions
 * </pre>
 *
 * <p>Density is a value in [0.0, 1.0].
 * {@code 1.0} = always apply (identical to the inner pattern alone).
 * {@code 0.0} = never apply (nothing placed).</p>
 *
 * @author BuildPali
 * @since 0.7.0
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
        return "#scatter[" + density + "](" + inner + ")";
    }
}

