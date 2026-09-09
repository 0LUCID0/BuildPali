package dev.buildpali.api.world;

import java.util.Objects;

/**
 * Represents a 3D block position with integer coordinates.
 */
public class BlockPos3i {
    public static final BlockPos3i ORIGIN = new BlockPos3i(0, 0, 0);
    public static final BlockPos3i ZERO = ORIGIN;

    protected int x;
    protected int y;
    protected int z;

    public BlockPos3i(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public static BlockPos3i of(int x, int y, int z) {
        return new BlockPos3i(x, y, z);
    }

    /**
     * Packs 3D block coordinates into a single primitive 64-bit long (zero GC allocation).
     * Format: X (26 bits, [-33.5M, 33.5M]), Z (26 bits, [-33.5M, 33.5M]), Y (12 bits, [-2048, 2047]).
     */
    public static long pack(int x, int y, int z) {
        return (((long) x & 0x3FFFFFFL) << 38) | (((long) z & 0x3FFFFFFL) << 12) | ((long) y & 0xFFFL);
    }

    public static int unpackX(long packed) {
        return (int) (packed >> 38);
    }

    public static int unpackY(long packed) {
        return (int) (packed << 52 >> 52);
    }

    public static int unpackZ(long packed) {
        return (int) (packed << 26 >> 38);
    }

    public static BlockPos3i ofPacked(long packed) {
        return new BlockPos3i(unpackX(packed), unpackY(packed), unpackZ(packed));
    }

    public long toPacked() {
        return pack(this.x, this.y, this.z);
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getZ() {
        return z;
    }

    public BlockPos3i add(int dx, int dy, int dz) {
        return new BlockPos3i(x + dx, y + dy, z + dz);
    }

    public BlockPos3i add(BlockPos3i other) {
        return new BlockPos3i(x + other.x, y + other.y, z + other.z);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof BlockPos3i)) return false;
        BlockPos3i that = (BlockPos3i) o;
        return x == that.x && y == that.y && z == that.z;
    }

    @Override
    public int hashCode() {
        return (y + z * 31) * 31 + x;
    }

    @Override
    public String toString() {
        return "(" + x + ", " + y + ", " + z + ")";
    }

    /**
     * Mutable 3D block position to eliminate object allocations in high-frequency queries and loops.
     */
    public static class Mutable extends BlockPos3i {
        public Mutable() {
            super(0, 0, 0);
        }

        public Mutable(int x, int y, int z) {
            super(x, y, z);
        }

        public Mutable set(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
            return this;
        }

        public Mutable set(BlockPos3i other) {
            this.x = other.getX();
            this.y = other.getY();
            this.z = other.getZ();
            return this;
        }

        public BlockPos3i toImmutable() {
            return new BlockPos3i(x, y, z);
        }
    }
}

