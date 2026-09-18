package dev.buildpali.core.logic.pos;

/**
 * Utilities to pack/unpack block positions into a single long (x,y,z).
 * Layout: [x:26][z:26][y:12] = 64 bits
 * X/Z are signed 26-bit (-2^25..2^25-1), Y is signed 12-bit (-2^11..2^11-1).
 */
public final class PackedPos {
    private static final long X_MASK = (1L << 26) - 1L; // 26 bits
    private static final long Z_MASK = (1L << 26) - 1L;
    private static final long Y_MASK = (1L << 12) - 1L; // 12 bits

    private PackedPos() {}

    public static long pack(int x, int y, int z) {
        long lx = ((long) x) & X_MASK;
        long lz = ((long) z) & Z_MASK;
        long ly = ((long) y) & Y_MASK;
        return (lx << 38) | (lz << 12) | ly;
    }

    public static int unpackX(long packed) {
        int raw = (int) ((packed >>> 38) & X_MASK);
        return signExtend(raw, 26);
    }

    public static int unpackY(long packed) {
        int raw = (int) (packed & Y_MASK);
        return signExtend(raw, 12);
    }

    public static int unpackZ(long packed) {
        int raw = (int) ((packed >>> 12) & Z_MASK);
        return signExtend(raw, 26);
    }

    /** Clears each coordinate's low 4 bits: positions in one 16x16x16 section have the same {@code packed & SECTION_MASK}. */
    public static final long SECTION_MASK = ~((0xFL << 38) | (0xFL << 12) | 0xFL);

    /**
     * Where a run of {@code positions} from {@code from} ends: at most {@code max} long, not past {@code to}, and where
     * one section's positions give way to the next's. A batch keeps each section's blocks together (see
     * ChunkBatcher#packByChunk), so cut this way a section reaches a bulk writer in one run, and a whole one can be
     * written at once. A section with more than {@code max} positions is cut.
     */
    public static int runEnd(long[] positions, int from, int to, int max) {
        if (to - from <= max) return to;
        int end = from + max;
        long section = positions[end] & SECTION_MASK;
        int e = end;
        while (e > from && (positions[e - 1] & SECTION_MASK) == section) e--;
        return e > from ? e : end;
    }

    /** As {@link #runEnd}, backwards (an undo's runs, newest first): where a run ending before {@code to} starts. */
    public static int runStart(long[] positions, int from, int to, int max) {
        if (to - from <= max) return from;
        int start = to - max;
        long section = positions[start - 1] & SECTION_MASK;
        int b = start;
        while (b < to && (positions[b] & SECTION_MASK) == section) b++;
        return b < to ? b : start;
    }

    /** Receives positions (see {@link #forEachBySection}). */
    public interface Visitor {
        void accept(int x, int y, int z);
    }

    /**
     * The box's positions a 16x16x16 section at a time: chunk by chunk, each chunk's sections from the bottom up, and in a
     * section x, then y, then z (so each column still goes bottom up). FastAsyncWorldEdit walks a cuboid so: an edit's
     * blocks for a section come together, and a whole section can be written in one go.
     */
    public static void forEachBySection(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, Visitor visitor) {
        for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
            int x0 = Math.max(minX, cx << 4), x1 = Math.min(maxX, (cx << 4) + 15);
            for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
                int z0 = Math.max(minZ, cz << 4), z1 = Math.min(maxZ, (cz << 4) + 15);
                for (int sy = minY >> 4; sy <= maxY >> 4; sy++) {
                    int y0 = Math.max(minY, sy << 4), y1 = Math.min(maxY, (sy << 4) + 15);
                    for (int x = x0; x <= x1; x++) {
                        for (int y = y0; y <= y1; y++) {
                            for (int z = z0; z <= z1; z++) visitor.accept(x, y, z);
                        }
                    }
                }
            }
        }
    }

    private static int signExtend(int value, int bits) {
        int shift = 32 - bits;
        return (value << shift) >> shift;
    }
}
