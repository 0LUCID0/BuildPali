package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.core.logic.edit.mask.ReadDistance;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * {@code once(pattern)} and {@code once2d(pattern)}, FAWE's {@code #buffer} and {@code #buffer2d}: each block (each
 * column, for 2d) is set once per stroke, so a brush dragged over the same spot doesn't keep
 * re-rolling it. A stroke ends when the pattern goes unused for two seconds.
 */
public class OncePattern implements Pattern {

    private static final long STROKE_GAP_MS = 2000;

    private final Pattern inner;
    private final boolean columns;
    private final Set<Long> done = ConcurrentHashMap.newKeySet();
    private volatile long last;

    public OncePattern(Pattern inner, boolean columns) {
        this.inner = inner;
        this.columns = columns;
    }

    @Override
    public String getId() {
        return "once";
    }

    @Override
    public boolean readsCurrentBlock() {
        return inner.readsCurrentBlock();
    }

    @Override
    public int readDistance() {
        return ReadDistance.of(inner);
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        long now = System.currentTimeMillis();
        if (now - last > STROKE_GAP_MS) done.clear();
        last = now;
        long key = ((long) pos.getX() & 0x3FFFFFFL) << 38 | ((long) pos.getZ() & 0x3FFFFFFL) << 12
            | (columns ? 0 : (pos.getY() & 0xFFFL));
        if (!done.add(key)) return null;   // already set this stroke: keep it
        return inner.apply(ctx, pos, currentBlock);
    }

    @Override
    public String toString() {
        return "once" + (columns ? "2d" : "") + "(" + inner + ")";
    }
}
