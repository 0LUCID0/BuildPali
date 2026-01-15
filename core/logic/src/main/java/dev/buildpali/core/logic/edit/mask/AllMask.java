package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.edit.mask.Mask;
import dev.buildpali.api.edit.mask.MaskContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Mask that accepts all blocks.
 */
public class AllMask implements Mask {

    @Override
    public String getId() {
        return "all";
    }

    @Override
    public boolean test(MaskContext ctx, BlockPos3i pos, Block block) {
        return true;
    }
}

