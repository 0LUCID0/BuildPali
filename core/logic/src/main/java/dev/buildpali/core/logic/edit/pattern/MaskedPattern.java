package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskBinding;

/**
 * FastAsyncWorldEdit's {@code #mask[mask][pattern][else]}: where the block matches the mask, the
 * first pattern; elsewhere the second (left out: the block stays as it is).
 */
public class MaskedPattern implements Pattern {

    private final Mask mask;
    private final Pattern yes;
    private final Pattern no;
    private volatile WorldAccess boundTo;

    public MaskedPattern(Mask mask, Pattern yes, Pattern no) {
        this.mask = mask;
        this.yes = yes;
        this.no = no;
    }

    @Override
    public String getId() {
        return "mask";
    }

    @Override
    public boolean readsCurrentBlock() {
        return true;   // the mask tests what is there
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        WorldAccess world = ctx == null ? null : ctx.getWorld();
        if (world != null && boundTo != world) {
            synchronized (this) {
                if (boundTo != world) {
                    MaskBinding.bind(mask, world, null, null);
                    boundTo = world;
                }
            }
        }
        Block here = currentBlock != null ? currentBlock : world != null ? world.getBlock(pos) : null;
        boolean hit = mask.test(pos, here != null ? here.getId() : "minecraft:air");
        Pattern p = hit ? yes : no;
        return p == null ? null : p.apply(ctx, pos, here);
    }

    @Override
    public String toString() {
        return "#mask[" + mask + "][" + yes + "][" + no + "]";
    }
}
