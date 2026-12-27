package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.core.logic.edit.mask.ReadDistance;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.NoiseField;

/**
 * {@code noise(kind,pattern,...)}: a weighted list picked by noise instead of at random, so the picks come in smooth
 * patches (cells for voronoi) about {@code size} blocks across.
 */
public class NoisePickPattern implements Pattern {

    private final NoiseField noise;
    private final Pattern[] entries;
    private final double[] cumulative;

    public NoisePickPattern(NoiseField noise, Pattern[] entries, double[] weights) {
        if (entries == null || entries.length == 0) throw new InputException("msg.parse.pattern.noise_pattern_needs_list", "A noise pattern needs a list");
        this.noise = noise;
        this.entries = entries.clone();
        this.cumulative = new double[entries.length];
        double sum = 0;
        for (int i = 0; i < entries.length; i++) {
            sum += weights == null ? 1 : weights[i];
            cumulative[i] = sum;
        }
    }

    @Override
    public String getId() {
        return "noise-" + noise.kind().word();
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
        double target = noise.at(pos) * cumulative[cumulative.length - 1];
        for (int i = 0; i < cumulative.length; i++) {
            if (target <= cumulative[i]) return entries[i].apply(ctx, pos, currentBlock);
        }
        return entries[entries.length - 1].apply(ctx, pos, currentBlock);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("noise(").append(noise.kind().word());
        for (int i = 0; i < entries.length; i++) {
            sb.append(',');
            double w = cumulative[i] - (i == 0 ? 0.0 : cumulative[i - 1]);
            if (Math.abs(w - 1.0) > 1e-9) {
                sb.append("weight(")
                        .append(dev.buildpali.core.logic.edit.mask.MaskFunctions.formatNum(w))
                        .append(',')
                        .append(entries[i])
                        .append(')');
            } else {
                sb.append(entries[i]);
            }
        }
        sb.append(noise.arguments()).append(')');
        return sb.toString();
    }
}
