package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.core.logic.edit.mask.ReadDistance;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.*;

/**
 * Pattern that picks one of several blocks or patterns with equal probability, from the cell's position and the seed.
 * Native syntax: "stone,dirt,grass_block"
 */
public class RandomPattern implements Pattern {

    private final List<Block> blocks;
    private final List<Pattern> patterns;
    private final Pattern[] patternArray;
    private final long salt;

    public RandomPattern(List<Block> blocks) {
        if (blocks == null || blocks.isEmpty()) {
            throw new IllegalArgumentException("blocks cannot be null or empty");
        }
        this.blocks = new ArrayList<>(blocks);
        this.patterns = new ArrayList<>(blocks.size());
        for (Block b : blocks) {
            this.patterns.add(new SingleBlockPattern(b));
        }
        this.patternArray = this.patterns.toArray(new Pattern[0]);
        this.salt = PositionRandom.salt("random", toString());
    }

    private RandomPattern(List<Pattern> patterns, boolean patternList) {
        if (patterns == null || patterns.isEmpty()) {
            throw new IllegalArgumentException("patterns cannot be null or empty");
        }
        this.patterns = new ArrayList<>(patterns);
        this.patternArray = patterns.toArray(new Pattern[0]);
        this.salt = PositionRandom.salt("random", toString());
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
        return new RandomPattern(patterns, true);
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
    public boolean needsAllCells() {
        for (Pattern p : patternArray) if (p.needsAllCells()) return true;
        return false;
    }

    @Override
    public int readDistance() {
        int d = 0;
        for (Pattern p : patternArray) d = ReadDistance.max(d, ReadDistance.of(p));
        return d;
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        int choice = choiceAt(PositionRandom.seedOf(ctx), pos.getX(), pos.getY(), pos.getZ());
        return patternArray[choice].apply(ctx, pos, currentBlock);
    }

    /** Index of the choice made at a cell for a seed; the one rule {@link #apply} and bulk fills share. */
    public int choiceAt(long seed, int x, int y, int z) {
        return PositionRandom.nextInt(PositionRandom.hash(seed, salt, x, y, z), patternArray.length);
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

