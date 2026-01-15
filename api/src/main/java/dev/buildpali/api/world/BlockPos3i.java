package dev.buildpali.api.world;

import java.util.Objects;

/**
 * Represents a 3D block position with integer coordinates.
 */
public final class BlockPos3i {
    public static final BlockPos3i ORIGIN = new BlockPos3i(0, 0, 0);
    public static final BlockPos3i ZERO = ORIGIN;

    private final int x;
    private final int y;
    private final int z;

    public BlockPos3i(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public static BlockPos3i of(int x, int y, int z) {
        return new BlockPos3i(x, y, z);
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
        return Objects.hash(x, y, z);
    }

    @Override
    public String toString() {
        return "(" + x + ", " + y + ", " + z + ")";
    }
}

