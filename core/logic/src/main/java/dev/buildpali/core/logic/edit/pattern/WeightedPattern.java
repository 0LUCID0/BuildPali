package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.core.logic.edit.mask.ReadDistance;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.*;

/**
 * Pattern that picks one of several blocks or patterns by weight, from the cell's position and the seed.
 * Native syntax: {@code weight(3,stone),dirt}
 */
public class WeightedPattern implements Pattern {

    private final List<WeightedBlock> weightedBlocks;
    private final List<WeightedEntry> entries;
    private final Pattern[] patterns;
    private final double[] cumulativeWeights;
    private final int count;
    private final double totalWeight;
    private final long salt;

    public WeightedPattern(List<WeightedBlock> weightedBlocks) {
        if (weightedBlocks == null || weightedBlocks.isEmpty()) {
            throw new IllegalArgumentException("weightedBlocks cannot be null or empty");
        }
        this.weightedBlocks = new ArrayList<>(weightedBlocks);
        this.entries = new ArrayList<>(weightedBlocks.size());
        for (WeightedBlock wb : weightedBlocks) {
            this.entries.add(new WeightedEntry(new SingleBlockPattern(wb.block), wb.weight));
        }

        this.count = weightedBlocks.size();
        this.patterns = new Pattern[count];
        this.cumulativeWeights = new double[count];
        double sum = 0;
        for (int i = 0; i < count; i++) {
            WeightedBlock wb = weightedBlocks.get(i);
            sum += wb.weight;
            this.patterns[i] = this.entries.get(i).pattern;
            this.cumulativeWeights[i] = sum;
        }
        this.totalWeight = sum;
        this.salt = PositionRandom.salt("weighted", toString());
    }

    private WeightedPattern(List<WeightedEntry> entries, boolean patternEntries) {
        if (entries == null || entries.isEmpty()) {
            throw new IllegalArgumentException("entries cannot be null or empty");
        }
        this.entries = new ArrayList<>(entries);
        this.count = entries.size();
        this.patterns = new Pattern[count];
        this.cumulativeWeights = new double[count];
        List<WeightedBlock> blockList = new ArrayList<>(count);
        boolean allBlocks = true;
        double sum = 0;
        for (int i = 0; i < count; i++) {
            WeightedEntry entry = entries.get(i);
            sum += entry.weight;
            this.patterns[i] = entry.pattern;
            this.cumulativeWeights[i] = sum;
            if (allBlocks && entry.pattern instanceof SingleBlockPattern) {
                blockList.add(new WeightedBlock(((SingleBlockPattern) entry.pattern).getBlock(), entry.weight));
            } else {
                allBlocks = false;
            }
        }
        this.weightedBlocks = allBlocks ? blockList : Collections.<WeightedBlock>emptyList();
        this.totalWeight = sum;
        this.salt = PositionRandom.salt("weighted", toString());
    }

    public static WeightedPattern ofPatterns(List<WeightedEntry> entries) {
        return new WeightedPattern(entries, true);
    }

    @Override
    public String getId() {
        return "weighted";
    }

    @Override
    public boolean readsCurrentBlock() {
        for (Pattern p : patterns) {
            if (p.readsCurrentBlock()) return true;
        }
        return false;
    }

    @Override
    public boolean needsAllCells() {
        for (Pattern p : patterns) if (p.needsAllCells()) return true;
        return false;
    }

    @Override
    public int readDistance() {
        int d = 0;
        for (Pattern p : patterns) d = ReadDistance.max(d, ReadDistance.of(p));
        return d;
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        double value = PositionRandom.nextDouble(PositionRandom.hash(ctx, salt, pos)) * totalWeight;

        for (int i = 0; i < count; i++) {
            if (value <= cumulativeWeights[i]) {
                return patterns[i].apply(ctx, pos, currentBlock);
            }
        }

        // Fallback (should not happen)
        return patterns[count - 1].apply(ctx, pos, currentBlock);
    }

    public List<WeightedBlock> getWeightedBlocks() {
        return Collections.unmodifiableList(weightedBlocks);
    }

    public List<WeightedEntry> getEntries() {
        return Collections.unmodifiableList(entries);
    }

    public double getTotalWeight() {
        return totalWeight;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < entries.size(); i++) {
            if (i > 0) sb.append(',');
            WeightedEntry e = entries.get(i);
            if (e.weight == 1.0) {
                boolean group = e.pattern instanceof WeightedPattern;
                if (group) sb.append('(');
                sb.append(e.pattern);
                if (group) sb.append(')');
            } else {
                boolean group = e.pattern instanceof RandomPattern || e.pattern instanceof WeightedPattern;
                sb.append("weight(")
                    .append(dev.buildpali.core.logic.edit.mask.MaskFunctions.formatNum(e.weight))
                    .append(',');
                if (group) sb.append('(');
                sb.append(e.pattern);
                if (group) sb.append(')');
                sb.append(')');
            }
        }
        return sb.toString();
    }

    /** The entries as the arguments of a function, a list in brackets: {@code stone,weight(3,dirt),(glass,clay)}. */
    static String listText(List<WeightedEntry> entries) {
        StringBuilder sb = new StringBuilder();
        for (WeightedEntry e : entries) {
            boolean list = e.pattern instanceof RandomPattern || e.pattern instanceof WeightedPattern;
            if (sb.length() > 0) sb.append(',');
            if (e.weight != 1.0) {
                sb.append("weight(").append(dev.buildpali.core.logic.edit.mask.MaskFunctions.formatNum(e.weight)).append(',');
            }
            sb.append(list ? "(" + e.pattern + ")" : e.pattern.toString());
            if (e.weight != 1.0) sb.append(')');
        }
        return sb.toString();
    }

    /**
     * Represents a pattern with its relative weight.
     */
    public static class WeightedEntry {
        private final Pattern pattern;
        private final double weight;

        public WeightedEntry(Pattern pattern, double weight) {
            this.pattern = Objects.requireNonNull(pattern, "pattern");
            if (weight <= 0 || Double.isNaN(weight) || Double.isInfinite(weight)) {
                throw new IllegalArgumentException("weight must be positive");
            }
            this.weight = weight;
        }

        public Pattern getPattern() {
            return pattern;
        }

        public double getWeight() {
            return weight;
        }
    }

    /**
     * Represents a block with its weight.
     */
    public static class WeightedBlock {
        private final Block block;
        private final double weight;

        public WeightedBlock(Block block, double weight) {
            this.block = Objects.requireNonNull(block, "block");
            if (weight <= 0) {
                throw new IllegalArgumentException("weight must be positive");
            }
            this.weight = weight;
        }

        public Block getBlock() {
            return block;
        }

        public double getWeight() {
            return weight;
        }
    }
}

