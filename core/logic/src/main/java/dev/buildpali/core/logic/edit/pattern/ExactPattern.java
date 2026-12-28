package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.mask.ReadDistance;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code exact(stone,weight(3,dirt))}: a list whose entries get exactly their share of the edit's cells, at random places.
 * A plain list ({@code stone,dirt}) draws each cell on its own, so its counts only come close.
 */
public final class ExactPattern implements Pattern {

    private final List<WeightedPattern.WeightedEntry> entries;
    private final long salt;

    public ExactPattern(List<WeightedPattern.WeightedEntry> entries) {
        if (entries.isEmpty()) throw new IllegalArgumentException("entries cannot be empty");
        this.entries = new ArrayList<>(entries);
        this.salt = PositionRandom.salt("exact", toString());
    }

    @Override
    public String getId() {
        return "exact";
    }

    double[] weights() {
        double[] out = new double[entries.size()];
        for (int i = 0; i < out.length; i++) out[i] = entries.get(i).getWeight();
        return out;
    }

    long hash(PatternContext ctx, BlockPos3i pos) {
        return PositionRandom.hash(ctx, salt, pos);
    }

    /** Null while the edit still collects its cells ({@link ExactCells}). */
    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        ExactCells cells = ExactCells.of(ctx);
        if (cells == null) throw refusedPerCell();
        int entry = cells.entryAt(this, ctx, pos);
        return entry < 0 ? null : entries.get(entry).getPattern().apply(ctx, pos, currentBlock);
    }

    @Override
    public boolean needsAllCells() {
        return true;
    }

    @Override
    public boolean readsCurrentBlock() {
        for (WeightedPattern.WeightedEntry e : entries) {
            if (e.getPattern().readsCurrentBlock()) return true;
        }
        return false;
    }

    @Override
    public int readDistance() {
        int d = 0;
        for (WeightedPattern.WeightedEntry e : entries) d = ReadDistance.max(d, ReadDistance.of(e.getPattern()));
        return d;
    }

    @Override
    public String toString() {
        return "exact(" + WeightedPattern.listText(entries) + ")";
    }

    /** The refusal where cells are decided one at a time (a brush). */
    static InputException refusedPerCell() {
        return new InputException("msg.parse.pattern.exact_per_cell",
            "exact(...) counts the cells of a whole edit; a brush decides each cell on its own, so use a plain list there");
    }
}
