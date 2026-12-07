package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Pattern that randomly selects from multiple blocks or patterns with equal probability.
 * Native syntax: "stone,dirt,grass_block"
 */
public class RandomPattern implements Pattern {

    private final List<Block> blocks;
    private final List<Pattern> patterns;
    private final Pattern[] patternArray;
    private final Random random;

    public RandomPattern(List<Block> blocks) {
        this(blocks, ThreadLocalRandom.current());
    }

    public RandomPattern(List<Block> blocks, Random random) {
        if (blocks == null || blocks.isEmpty()) {
            throw new IllegalArgumentException("blocks cannot be null or empty");
        }
        this.blocks = new ArrayList<>(blocks);
        this.patterns = new ArrayList<>(blocks.size());
        for (Block b : blocks) {
            this.patterns.add(new SingleBlockPattern(b));
        }
        this.patternArray = this.patterns.toArray(new Pattern[0]);
        this.random = Objects.requireNonNull(random, "random");
    }

    private RandomPattern(List<Pattern> patterns, Random random, boolean patternList) {
        if (patterns == null || patterns.isEmpty()) {
            throw new IllegalArgumentException("patterns cannot be null or empty");
        }
        this.patterns = new ArrayList<>(patterns);
        this.patternArray = patterns.toArray(new Pattern[0]);
        this.random = Objects.requireNonNull(random, "random");
        List<Block> blockList = new ArrayList<>(patterns.size());
        boolean allBlocks = true;
        for (Pattern p : patterns) {
            if (p instanceof SingleBlockPattern) {
                blockList.add(((SingleBlockPattern) p).getBlock());
            } else {
                allBlocks = false;
                break;
            }
        }
        this.blocks = allBlocks ? blockList : Collections.<Block>emptyList();
    }

    public static RandomPattern ofPatterns(List<Pattern> patterns) {
        return ofPatterns(patterns, ThreadLocalRandom.current());
    }

    public static RandomPattern ofPatterns(List<Pattern> patterns, Random random) {
        return new RandomPattern(patterns, random, true);
    }

    @Override
    public String getId() {
        return "random";
    }

    @Override
    public boolean readsCurrentBlock() {
        for (Pattern p : patternArray) {
            if (p.readsCurrentBlock()) return true;
        }
        return false;
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        return patternArray[random.nextInt(patternArray.length)].apply(ctx, pos, currentBlock);
    }

    public List<Block> getBlocks() {
        return Collections.unmodifiableList(blocks);
    }

    public List<Pattern> getPatterns() {
        return Collections.unmodifiableList(patterns);
    }

    public int size() {
        return patterns.size();
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < patternArray.length; i++) {
            if (i > 0) sb.append(',');
            boolean group = patternArray[i] instanceof WeightedPattern;
            if (group) sb.append('(');
            sb.append(patternArray[i]);
            if (group) sb.append(')');
        }
        return sb.toString();
    }
}

