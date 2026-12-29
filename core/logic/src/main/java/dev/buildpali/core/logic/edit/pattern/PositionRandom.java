package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.BlockPos3i;

import java.nio.charset.StandardCharsets;
import java.util.SplittableRandom;

/**
 * Random choices made from a cell's position and the command's seed, so a pattern gives the same block for
 * the same cell whatever thread or order the cells are processed in, and the same seed repeats a result.
 *
 * <p>A pattern hashes {@code (seed, salt, x, y, z)} once per cell and draws from that hash; {@code salt}
 * keeps two different random patterns in one command (or one nested in another) from choosing in lockstep.
 * Salts come from the pattern's own text, never from identity hashes, so a replay with {@code seed=} matches.
 */
public final class PositionRandom {

    private static final long GOLDEN = 0x9E3779B97F4A7C15L;
    private static final SplittableRandom FRESH = new SplittableRandom();

    private PositionRandom() {}

    /** Tracks whether a consumer actually needed the command seed, including reads made by parallel fills. */
    public static final class CommandSeed implements java.util.function.LongSupplier {
        private final long value;
        private final boolean generated;
        private volatile boolean used;

        public CommandSeed(Long written) {
            generated = written == null;
            value = generated ? freshSeed() : written;
        }

        public long value() { return value; }

        @Override public long getAsLong() {
            if (generated && !used) used = true;
            return value;
        }

        public Long generatedAndUsed() { return generated && used ? Long.valueOf(value) : null; }
    }

    /** A new seed for a command that did not give one. */
    public static long freshSeed() {
        synchronized (FRESH) {
            return FRESH.nextLong();
        }
    }

    /** The context's seed; 0 without a context (a pattern evaluated outside an edit). */
    public static long seedOf(PatternContext ctx) {
        return ctx == null ? 0L : ctx.getSeed();
    }

    /** A stable salt from a pattern's kind and text. */
    public static long salt(String kind, String text) {
        long h = 0xCBF29CE484222325L;
        for (byte b : (kind + '\u0000' + text).getBytes(StandardCharsets.UTF_8)) {
            h = (h ^ (b & 0xFF)) * 0x100000001B3L;
        }
        return mix(h);
    }

    /** The cell's hash for this seed and salt. */
    public static long hash(long seed, long salt, int x, int y, int z) {
        long h = mix(seed ^ mix(salt));
        h = mix(h ^ (x * 0xC2B2AE3D27D4EB4FL));
        h = mix(h ^ (y * 0x165667B19E3779F9L));
        return mix(h ^ (z * 0xD6E8FEB86659FD93L));
    }

    public static long hash(PatternContext ctx, long salt, BlockPos3i pos) {
        return hash(seedOf(ctx), salt, pos.getX(), pos.getY(), pos.getZ());
    }

    /** The {@code draw}-th further value from one cell's hash, for patterns that need several numbers per cell. */
    public static long next(long hash, int draw) {
        return mix(hash + (draw + 1L) * GOLDEN);
    }

    /** A number in {@code [0, bound)}. */
    public static int nextInt(long hash, int bound) {
        if (bound <= 0) throw new IllegalArgumentException("bound must be positive");
        return (int) (((hash >>> 33) * bound) >>> 31);
    }

    /** A number in {@code [0, 1)}. */
    public static double nextDouble(long hash) {
        return (hash >>> 11) * 0x1.0p-53;
    }

    /** SplitMix64's finaliser: every input bit reaches every output bit. */
    static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
