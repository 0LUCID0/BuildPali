package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.core.logic.edit.mask.ReadDistance;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Collections;
import java.util.Map;

/**
 * surfacelayer(depth,pattern): the pattern on the top {@code depth} blocks of every floor, a cave's too. Everything else
 * stays, the air above included. Without a world to look at, the inner pattern applies everywhere.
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
    public boolean readsCurrentBlock() { return true; }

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

        Block here = currentBlock != null ? currentBlock : ctx.getWorld().getBlock(pos);
        if (here == null || Block.isAirId(here.getId())) return currentBlock;   // air is no surface
        // Check if any of the <depth> blocks above is air
        for (int dy = 1; dy <= depth; dy++) {
            BlockPos3i above = pos.add(0, dy, 0);
            Block aboveBlock = ctx.getWorld().getBlock(above);
            String aboveId = aboveBlock != null ? aboveBlock.getId() : null;
            if (aboveId == null || Block.isAirId(aboveId)) {
                return inner.apply(ctx, pos, currentBlock);
            }
        }

        // Buried — leave unchanged
        return currentBlock;
    }

    @Override
    public String toString() {
        return "%" + depth + "%" + inner;
    }
}


