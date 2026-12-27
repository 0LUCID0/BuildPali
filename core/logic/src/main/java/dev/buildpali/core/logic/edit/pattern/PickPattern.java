package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.mask.MaskFunctions;
import dev.buildpali.core.logic.edit.mask.ReadDistance;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code pick(stone,weight(3,dirt))}: one entry of the list for the whole edit, chosen by weight from the command's seed.
 * A plain list ({@code stone,dirt}) chooses again in every cell.
 */
public final class PickPattern implements Pattern {

    private final List<WeightedPattern.WeightedEntry> entries;
    private final double totalWeight;
    private final long salt;

    public PickPattern(List<WeightedPattern.WeightedEntry> entries) {
        if (entries.isEmpty()) throw new IllegalArgumentException("entries cannot be empty");
        this.entries = new ArrayList<>(entries);
        double sum = 0;
        for (WeightedPattern.WeightedEntry e : entries) sum += e.getWeight();
        this.totalWeight = sum;
        this.salt = PositionRandom.salt("pick", toString());
    }

    @Override
    public String getId() {
        return "pick";
    }

    /** The entry a seed chooses, the same in every cell. */
    Pattern chosen(long seed) {
        double value = PositionRandom.nextDouble(PositionRandom.hash(seed, salt, 0, 0, 0)) * totalWeight;
        for (WeightedPattern.WeightedEntry e : entries) {
            value -= e.getWeight();
            if (value < 0) return e.getPattern();
        }
        return entries.get(entries.size() - 1).getPattern();
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        return chosen(PositionRandom.seedOf(ctx)).apply(ctx, pos, currentBlock);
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
        StringBuilder sb = new StringBuilder("pick(");
        for (int i = 0; i < entries.size(); i++) {
            Pattern p = entries.get(i).getPattern();
            double weight = entries.get(i).getWeight();
            boolean list = p instanceof RandomPattern || p instanceof WeightedPattern;
            if (i > 0) sb.append(',');
            if (weight != 1.0) sb.append("weight(").append(MaskFunctions.formatNum(weight)).append(',');
            sb.append(list ? "(" + p + ")" : p.toString());
            if (weight != 1.0) sb.append(')');
        }
        return sb.append(')').toString();
    }
}
