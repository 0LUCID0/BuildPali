package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.mask.ReadDistance;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Picks a pattern by height: {@code height(-64..-1,deepslate,0..10,stone)} puts each band's pattern at the Y it
 * covers (ends included, the first listed band wins) and leaves blocks outside every band alone.
 */
public final class HeightPattern implements Pattern {

    /** One inclusive Y range and the pattern placed in it. */
    public static final class Band {
        public final int low;
        public final int high;
        public final Pattern pattern;

        public Band(int low, int high, Pattern pattern) {
            if (high < low) throw new IllegalArgumentException(low + ".." + high);
            this.low = low;
            this.high = high;
            this.pattern = pattern;
        }
    }

    private final List<Band> bands;

    public HeightPattern(List<Band> bands) {
        if (bands.isEmpty()) throw new IllegalArgumentException("no bands");
        this.bands = Collections.unmodifiableList(new ArrayList<Band>(bands));
    }

    public List<Band> bands() {
        return bands;
    }

    @Override
    public String getId() {
        return "height";
    }

    @Override
    public boolean readsCurrentBlock() {
        for (Band b : bands) if (b.pattern.readsCurrentBlock()) return true;
        return false;
    }

    @Override
    public boolean needsAllCells() {
        for (Band b : bands) if (b.pattern.needsAllCells()) return true;
        return false;
    }

    @Override
    public int readDistance() {
        int d = 0;
        for (Band b : bands) d = ReadDistance.max(d, ReadDistance.of(b.pattern));
        return d;
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        int y = pos.getY();
        for (Band b : bands) {
            if (y >= b.low && y <= b.high) return b.pattern.apply(ctx, pos, currentBlock);
        }
        return null;   // outside every band: the block stays
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("height(");
        for (int i = 0; i < bands.size(); i++) {
            Band b = bands.get(i);
            if (i > 0) sb.append(',');
            sb.append(b.low).append("..").append(b.high).append(',').append(b.pattern);
        }
        return sb.append(')').toString();
    }
}
