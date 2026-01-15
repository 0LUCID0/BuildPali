package dev.buildpali.core.logic.pos;

/**
 * Utilities to pack/unpack block positions into a single long (x,y,z).
 * Layout: [x:26][z:26][y:12] = 64 bits (supports y range 0..4095)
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
        return (int) ((packed >>> 38) & X_MASK);
    }

    public static int unpackY(long packed) {
        return (int) (packed & Y_MASK);
    }

    public static int unpackZ(long packed) {
        return (int) ((packed >>> 12) & Z_MASK);
    }
}

