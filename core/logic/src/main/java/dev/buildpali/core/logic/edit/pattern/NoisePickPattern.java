package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.core.logic.edit.mask.ReadDistance;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.NoiseFunctions;
import java.util.Locale;

/**
 * FastAsyncWorldEdit's noise patterns — {@code #simplex[scale][list]}, {@code #perlin[scale][list]},
 * {@code #rmf[scale][list]} (ridged multifractal), {@code #voronoi[scale][list]}: a weighted list
 * picked by noise instead of at random, so the picks come in smooth patches (cells for voronoi)
 * about {@code scale} blocks across.
 */
public class NoisePickPattern implements Pattern {

    public enum Kind { SIMPLEX, PERLIN, RIDGED, VORONOI }

    private final Kind kind;
    private final double frequency;
    private final Pattern[] entries;
    private final double[] cumulative;

    public NoisePickPattern(Kind kind, double scale, Pattern[] entries, double[] weights) {
        if (entries == null || entries.length == 0) throw new InputException("msg.parse.pattern.noise_pattern_needs_list", "A noise pattern needs a list");
        this.kind = kind;
        this.frequency = 1.0 / Math.max(1.0, scale);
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
        return "noise-" + kind.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public boolean readsCurrentBlock() {
        for (Pattern p : entries) if (p.readsCurrentBlock()) return true;
        return false;
    }

    double value(BlockPos3i pos) {
        double x = pos.getX() * frequency, y = pos.getY() * frequency, z = pos.getZ() * frequency;
        switch (kind) {
            case PERLIN: return NoiseFunctions.perlin01(x, y, z);
            case RIDGED: return NoiseFunctions.ridged01(x, y, z);
            case VORONOI: return NoiseFunctions.voronoi01(x, y, z);
            default: return NoiseFunctions.simplex01(x, y, z);
        }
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
        double target = value(pos) * cumulative[cumulative.length - 1];
        for (int i = 0; i < cumulative.length; i++) {
            if (target <= cumulative[i]) return entries[i].apply(ctx, pos, currentBlock);
        }
        return entries[entries.length - 1].apply(ctx, pos, currentBlock);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("noise(").append(kind.name().toLowerCase(Locale.ROOT));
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
        double size = 1.0 / frequency;
        sb.append(",size=")
                .append(dev.buildpali.core.logic.edit.mask.MaskFunctions.formatNum(size))
                .append(')');
        return sb.toString();
    }
}
