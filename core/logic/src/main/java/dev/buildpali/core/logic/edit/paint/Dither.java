package dev.buildpali.core.logic.edit.paint;

import java.util.Locale;

/**
 * The ways to mix two blocks where one gives way to the other: a threshold for each cell, from its position alone, so
 * chunks, threads and a repeated edit agree and changing one cell never moves its neighbours.
 */
public enum Dither {
    /** No mixing: a hard edge. */
    NONE,
    /** Blue noise: scattered evenly, no pattern to see. */
    BLUE,
    /** An 8x8 Bayer matrix: a regular weave, the look of pixel art. */
    BAYER;

    private static final int BAYER_BITS = 3;

    /** The type written as {@code word} in any case; null when there is none. */
    public static Dither of(String word) {
        for (Dither d : values()) if (d.word().equalsIgnoreCase(word.trim())) return d;
        return null;
    }

    public String word() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * The cell's threshold in (0, 1), 0.5 without mixing. The flat table is laid on (x + z, y + z): one step along any
     * axis is another place of the table, and a floor or a wall facing any way shows each threshold equally often.
     */
    public double at(int x, int y, int z) {
        switch (this) {
            case BLUE: return BlueNoise.at(x + z, y + z);
            case BAYER: return (bayer(x + z, y + z) + 0.5) / (1 << 2 * BAYER_BITS);
            default: return 0.5;
        }
    }

    /** The rank 0..63 of a cell in the Bayer matrix: the bits of (u xor v, v) interleaved, lowest first. */
    private static int bayer(int u, int v) {
        int rank = 0;
        for (int bit = 0; bit < BAYER_BITS; bit++) {
            int a = u >> bit & 1, b = v >> bit & 1;
            rank = rank << 2 | (a ^ b) << 1 | b;
        }
        return rank;
    }
}
