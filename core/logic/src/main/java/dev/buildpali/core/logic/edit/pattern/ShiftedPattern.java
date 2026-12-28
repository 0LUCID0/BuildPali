package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.core.logic.edit.mask.ReadDistance;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import java.util.Locale;

/**
 * FastAsyncWorldEdit's patterns that evaluate another pattern somewhere else:
 * <ul>
 *   <li>{@code #offset[pattern][dx][dy][dz]}: what the pattern gives that far away
 *       ({@code #offset[#existing][0][-1][0]} copies the block below up);</li>
 *   <li>{@code #!x[pattern]} (also #nx, #nox), {@code #!y}, {@code #!z}: as if x (y, z) were 0, so
 *       the pattern stays the same along that axis;</li>
 *   <li>{@code #relative[pattern]} (#~, #r, #rel): measured from the first block set, so a
 *       clipboard lines up with the edit instead of the world grid.</li>
 * </ul>
 * A pattern that reads what is there reads it at the shifted place (the edit's own block for
 * #relative).
 */
public class ShiftedPattern implements Pattern {

    public enum Mode { OFFSET, NO_X, NO_Y, NO_Z, RELATIVE }

    private final Pattern inner;
    private final Mode mode;
    private final int dx;
    private final int dy;
    private final int dz;
    private volatile BlockPos3i origin;

    public ShiftedPattern(Pattern inner, Mode mode, int dx, int dy, int dz) {
        this.inner = inner;
        this.mode = mode;
        this.dx = dx;
        this.dy = dy;
        this.dz = dz;
    }

    @Override
    public String getId() {
        return "shifted";
    }

    private BlockPos3i where(BlockPos3i pos) {
        switch (mode) {
            case OFFSET:
                return BlockPos3i.of(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
            case NO_X:
                return BlockPos3i.of(0, pos.getY(), pos.getZ());
            case NO_Y:
                return BlockPos3i.of(pos.getX(), 0, pos.getZ());
            case NO_Z:
                return BlockPos3i.of(pos.getX(), pos.getY(), 0);
            default: {
                BlockPos3i o = origin;
                if (o == null) {
                    synchronized (this) {
                        if (origin == null) origin = pos;
                        o = origin;
                    }
                }
                return BlockPos3i.of(pos.getX() - o.getX(), pos.getY() - o.getY(), pos.getZ() - o.getZ());
            }
        }
    }

    @Override
    public boolean needsAllCells() {
        return inner.needsAllCells();
    }

    @Override
    public int readDistance() {
        int innerReach = ReadDistance.of(inner);
        if (mode == Mode.OFFSET) {
            boolean innerReadsWorld = inner.readsCurrentBlock() || innerReach > 0;
            return innerReadsWorld ? ReadDistance.plus(ReadDistance.of(dx, dy, dz), innerReach) : 0;
        }
        // the inner pattern runs at a cell with no fixed distance from this one
        if (innerReach > 0) return ReadDistance.UNBOUNDED;
        return mode != Mode.RELATIVE && inner.readsCurrentBlock() ? ReadDistance.UNBOUNDED : 0;
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        BlockPos3i at = where(pos);
        Block seen = currentBlock;
        if (inner.readsCurrentBlock() && ctx != null && ctx.getWorld() != null) {
            seen = ctx.getWorld().getBlock(mode == Mode.RELATIVE ? pos : at);
        }
        return inner.apply(ctx, at, seen);
    }

    @Override
    public String toString() {
        return "#" + mode.name().toLowerCase(Locale.ROOT) + "[" + inner + "]";
    }
}
