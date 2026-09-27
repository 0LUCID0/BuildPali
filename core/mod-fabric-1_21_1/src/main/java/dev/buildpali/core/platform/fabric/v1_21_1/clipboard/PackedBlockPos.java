package dev.buildpali.core.platform.fabric.v1_21_1.clipboard;

/**
 * Position packing utility for clipboard coordinates.
 * Packs 3 ints into 1 long: X (21 bits) + Y (21 bits) + Z (21 bits) = 63 bits.
 */
public final class PackedBlockPos {

    private PackedBlockPos() {}

    public static long pack(int x, int y, int z) {
        return ((long)(x & 0x1FFFFF) << 42) | ((long)(y & 0x1FFFFF) << 21) | (z & 0x1FFFFF);
    }

    public static int unpackX(long packed) {
        int val = (int)((packed >> 42) & 0x1FFFFF);
        return (val & 0x100000) != 0 ? val | 0xFFE00000 : val; // Sign extend
    }

    public static int unpackY(long packed) {
        int val = (int)((packed >> 21) & 0x1FFFFF);
        return (val & 0x100000) != 0 ? val | 0xFFE00000 : val;
    }

    public static int unpackZ(long packed) {
        int val = (int)(packed & 0x1FFFFF);
        return (val & 0x100000) != 0 ? val | 0xFFE00000 : val;
    }
}
