package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.core.logic.edit.mask.ReadDistance;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Collections;
import java.util.Map;

/**
 * A surface-layer pattern that places blocks only at the top-most non-air
 * position in each XZ column — up to {@code depth} layers deep.
 *
 * <p>Equivalent to WorldEdit's {@code %<n>%<pattern>} syntax.
 * Example: {@code %2%grass_block} places grass_block on the top 2 layers of
 * any surface.</p>
 *
 * <p>This pattern requires world access via {@link PatternContext#getWorld()}.
 * When world access is unavailable it falls back to returning the inner
 * pattern unconditionally (safe but less precise).</p>
 *
 * <h3>Syntax</h3>
 * <pre>
 * /bp edit set %1%grass_block     // replace only the top surface layer
 * /bp edit set %3%snow            // replace top 3 layers
 * </pre>
 *
 * @author BuildPali
 * @since 0.5.0
 */
public class SurfaceLayerPattern implements Pattern {

    private final int depth;        // number of top layers to target
    private final Pattern inner;    // pattern to apply at surface positions

    /**
     * @param depth number of layers to consider "surface" (≥ 1)
     * @param inner the pattern to apply at surface positions
     */
    public SurfaceLayerPattern(int depth, Pattern inner) {
        this.depth = Math.max(1, depth);
        this.inner = inner;
    }

    @Override
    public String getId() { return "surface-layer"; }

    @Override
    public boolean readsCurrentBlock() { return inner.readsCurrentBlock(); }

    @Override
    public boolean needsAllCells() {
        return inner.needsAllCells();
    }

    @Override
    public int readDistance() {
        return ReadDistance.max(depth, ReadDistance.of(inner));   // the cells above, then the inner pattern
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        if (ctx == null || ctx.getWorld() == null) {
            // No world — apply inner unconditionally
            return inner.apply(ctx, pos, currentBlock);
        }

        // Check if any of the <depth> blocks above is air
        for (int dy = 1; dy <= depth; dy++) {
            BlockPos3i above = pos.add(0, dy, 0);
            Block aboveBlock = ctx.getWorld().getBlock(above);
            String aboveId = aboveBlock != null ? aboveBlock.getId() : null;
            if (isAir(aboveId)) {
                return inner.apply(ctx, pos, currentBlock);
            }
        }

        // Buried — leave unchanged
        return currentBlock;
    }

    private static boolean isAir(String id) {
        return id == null || id.equals("air") || id.equals("minecraft:air")
            || id.endsWith(":air");
    }

    @Override
    public String toString() {
        return "%" + depth + "%" + inner;
    }
}


