package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.core.logic.edit.mask.ReadDistance;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/**
 * A list's patterns in turn by position instead of at random.
 * {@code cycle(a,b)} goes by x + y + z (the next one at each step along any axis, whatever order cells are set in);
 * {@code cycle2d(a,b,x=xs,z=zs)} by x/xs + z/zs, {@code cycle3d(a,b,x=xs,y=ys,z=zs)} by x/xs + y/ys + z/zs.
 * FastAsyncWorldEdit writes them {@code #linear[a,b]}, {@code #linear2d} and {@code #linear3d}.
 */
public class CyclePattern implements Pattern {

    public enum Mode { SEQUENCE, PLANE, SPACE }

    private final Pattern[] entries;
    private final Mode mode;
    private final int xs;
    private final int ys;
    private final int zs;

    public CyclePattern(Pattern[] entries, Mode mode, int xs, int ys, int zs) {
        if (entries == null || entries.length == 0) throw new InputException("msg.parse.pattern.cycle_needs_list", "cycle() needs a list");
        this.entries = entries.clone();
        this.mode = mode;
        this.xs = Math.max(1, xs);
        this.ys = Math.max(1, ys);
        this.zs = Math.max(1, zs);
    }

    @Override
    public String getId() {
        return "cycle";
    }

    @Override
    public boolean readsCurrentBlock() {
        for (Pattern p : entries) if (p.readsCurrentBlock()) return true;
        return false;
    }

    @Override
    public boolean needsAllCells() {
        for (Pattern p : entries) if (p.needsAllCells()) return true;
        return false;
    }

    @Override
    public int readDistance() {
        int d = 0;
        for (Pattern p : entries) d = ReadDistance.max(d, ReadDistance.of(p));
        return d;
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        int i;
        switch (mode) {
            case PLANE:
                i = Math.floorDiv(pos.getX(), xs) + Math.floorDiv(pos.getZ(), zs);
                break;
            case SPACE:
                i = Math.floorDiv(pos.getX(), xs) + Math.floorDiv(pos.getY(), ys) + Math.floorDiv(pos.getZ(), zs);
                break;
            default:
                i = pos.getX() + pos.getY() + pos.getZ();
        }
        return entries[Math.floorMod(i, entries.length)].apply(ctx, pos, currentBlock);
    }

    @Override
    public String toString() {
        return "cycle" + (mode == Mode.PLANE ? "2d" : mode == Mode.SPACE ? "3d" : "") + "(" + entries.length + ")";
    }
}
