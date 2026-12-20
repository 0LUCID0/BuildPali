package dev.buildpali.api.object;

import dev.buildpali.api.world.BlockPos3i;

/**
 * A point on the half-block grid, in block-centre coordinates, so an object's pivot can sit on a block corner exactly.
 *
 * <p>Block {@code (x, y, z)} has its centre at {@code (x, y, z)}; {@code x + 0.5} is the corner between two blocks.
 * Coordinates are stored doubled as integers, so sums and comparisons are exact. An object whose width along an axis
 * is even has its centre on a corner along that axis ({@link #centreOf}).
 *
 * @since 0.5.0
 */
public final class HalfBlockPos {

    public static final HalfBlockPos ZERO = new HalfBlockPos(0, 0, 0);

    private final int x2;
    private final int y2;
    private final int z2;

    private HalfBlockPos(int x2, int y2, int z2) {
        this.x2 = x2;
        this.y2 = y2;
        this.z2 = z2;
    }

    /** The point from doubled coordinates: {@code (3, 0, 0)} is {@code (1.5, 0, 0)}. */
    public static HalfBlockPos ofDoubled(int x2, int y2, int z2) {
        return new HalfBlockPos(x2, y2, z2);
    }

    /** The centre of block {@code pos}. */
    public static HalfBlockPos of(BlockPos3i pos) {
        return new HalfBlockPos(pos.getX() * 2, pos.getY() * 2, pos.getZ() * 2);
    }

    /** The exact centre of the box of blocks from {@code min} to {@code max} (inclusive). */
    public static HalfBlockPos centreOf(BlockPos3i min, BlockPos3i max) {
        return new HalfBlockPos(min.getX() + max.getX(), min.getY() + max.getY(), min.getZ() + max.getZ());
    }

    public int x2() { return x2; }
    public int y2() { return y2; }
    public int z2() { return z2; }

    public double x() { return x2 / 2.0; }
    public double y() { return y2 / 2.0; }
    public double z() { return z2 / 2.0; }

    /** The block whose centre is this point or, on a corner, the block half a step toward -X/-Y/-Z. */
    public BlockPos3i floorBlock() {
        return new BlockPos3i(Math.floorDiv(x2, 2), Math.floorDiv(y2, 2), Math.floorDiv(z2, 2));
    }

    /** This point moved by whole blocks. */
    public HalfBlockPos plus(int dx, int dy, int dz) {
        return new HalfBlockPos(x2 + 2 * dx, y2 + 2 * dy, z2 + 2 * dz);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof HalfBlockPos)) return false;
        HalfBlockPos p = (HalfBlockPos) o;
        return x2 == p.x2 && y2 == p.y2 && z2 == p.z2;
    }

    @Override
    public int hashCode() {
        return (x2 * 31 + y2) * 31 + z2;
    }

    @Override
    public String toString() {
        return fmt(x2) + ", " + fmt(y2) + ", " + fmt(z2);
    }

    private static String fmt(int v2) {
        return (v2 & 1) == 0 ? Integer.toString(v2 / 2) : (v2 / 2.0) + "";
    }
}
