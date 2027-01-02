package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.core.logic.edit.PlayerEditState;
import dev.buildpali.core.logic.edit.mask.ReadDistance;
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
    private volatile PatternContext boundContext;
    private volatile long boundSeed;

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
    public boolean needsAllCells() {
        return (yes != null && yes.needsAllCells()) || (no != null && no.needsAllCells());
    }

    @Override
    public int readDistance() {
        return ReadDistance.max(ReadDistance.of(mask), ReadDistance.max(ReadDistance.of(yes), ReadDistance.of(no)));
    }

    @Override
    public int horizontalReadDistance() {
        return ReadDistance.max(ReadDistance.horizontalOf(mask),
            ReadDistance.max(ReadDistance.horizontalOf(yes), ReadDistance.horizontalOf(no)));
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        WorldAccess world = ctx == null ? null : ctx.getWorld();
        // Session contexts have a fixed seed. Other implementations may change it in place.
        long seed = ctx instanceof SessionPatternContext ? 0L : PositionRandom.seedOf(ctx);
        if (world != null && (boundTo != world || boundContext != ctx || boundSeed != seed)) {
            synchronized (this) {
                if (boundTo != world || boundContext != ctx || boundSeed != seed) {
                    String playerId = ctx.getPlayer() == null ? null : ctx.getPlayer().getUniqueId().toString();
                    BlockPos3i[] box = PlayerEditState.selection(playerId);   // as it was when the edit started
                    MaskBinding.bind(mask, world, box == null ? null : box[0], box == null ? null : box[1], null, playerId,
                        () -> PositionRandom.seedOf(ctx));   // a %50 inside picks with the edit's seed
                    boundContext = ctx;
                    boundSeed = seed;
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
