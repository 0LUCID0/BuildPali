package dev.buildpali.core.logic.edit;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.mask.MaskFunctions;
import dev.buildpali.core.logic.edit.pattern.PositionRandom;

import java.util.Locale;

/**
 * The 3D noise behind {@code noise(...)}: one kind, size and seed, read by the mask and the pattern alike, so a mask picks
 * out exactly the patches a pattern with the same arguments makes.
 *
 * <p>The seed is part of the text, not the command's: {@code 0} (the default) is always the same noise, and two places
 * of one command agree without naming a seed.</p>
 */
public final class NoiseField {

    /** The noise functions, by the word they are written with. */
    public enum Kind {
        SIMPLEX, PERLIN, RIDGED, VORONOI;

        /** The kind written as {@code word} in any case; null when there is none. */
        public static Kind of(String word) {
            for (Kind k : values()) if (k.word().equalsIgnoreCase(word.trim())) return k;
            return null;
        }

        public String word() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private static final long SALT = PositionRandom.salt("noise", "");

    private final Kind kind;
    private final double size;
    private final long seed;
    private final double dx;
    private final double dy;
    private final double dz;

    /** {@code size}: blocks across one blob, at least 1. */
    public NoiseField(Kind kind, double size, long seed) {
        this.kind = kind;
        this.size = Math.max(1.0, size);
        this.seed = seed;
        // another seed reads the same endless noise somewhere else
        this.dx = shift(0);
        this.dy = shift(1);
        this.dz = shift(2);
    }

    private double shift(int axis) {
        return seed == 0 ? 0 : 256 * PositionRandom.nextDouble(PositionRandom.hash(seed, SALT, axis, 0, 0));
    }

    /** The noise at a cell, 0..1. */
    public double at(BlockPos3i pos) {
        double x = pos.getX() / size + dx, y = pos.getY() / size + dy, z = pos.getZ() / size + dz;
        switch (kind) {
            case PERLIN: return NoiseFunctions.perlin01(x, y, z);
            case RIDGED: return NoiseFunctions.ridged01(x, y, z);
            case VORONOI: return NoiseFunctions.voronoi01(x, y, z);
            default: return NoiseFunctions.simplex01(x, y, z);
        }
    }

    public Kind kind() {
        return kind;
    }

    /** The named arguments as written: {@code ,size=20} and, when it is not 0, {@code ,seed=3}. */
    public String arguments() {
        return ",size=" + MaskFunctions.formatNum(size) + (seed == 0 ? "" : ",seed=" + seed);
    }
}
