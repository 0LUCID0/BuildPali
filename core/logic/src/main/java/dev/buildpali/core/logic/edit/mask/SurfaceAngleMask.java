package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;

/**
 * FastAsyncWorldEdit's {@code #surfaceangle[min][max][size]}: surface blocks (not air, touching
 * air) whose face points between {@code min} and {@code max} degrees from straight up — 0 a flat
 * top, 90 a wall. The direction is where the air is, averaged over the cube of {@code size}
 * (default 1) around the block.
 */
public class SurfaceAngleMask implements WorldAwareMask {

    private final double min;
    private final double max;
    private final int size;
    private WorldAccessor world;

    public SurfaceAngleMask(double min, double max, int size) {
        this.min = min;
        this.max = max;
        this.size = Math.max(1, size);
    }

    @Override
    public void bindWorld(WorldAccessor accessor) {
        this.world = accessor;
    }

    @Override
    public boolean isWorldBound() {
        return world != null;
    }

    private boolean airAt(int x, int y, int z) {
        return Mask.isAir(world.getBlockAt(BlockPos3i.of(x, y, z)));
    }

    @Override
    public int readDistance() {
        return size;
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        if (world == null) return true;
        if (Mask.isAir(currentBlockId)) return false;
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        if (!(airAt(x + 1, y, z) || airAt(x - 1, y, z) || airAt(x, y + 1, z) || airAt(x, y - 1, z)
                || airAt(x, y, z + 1) || airAt(x, y, z - 1))) {
            return false;
        }
        double sx = 0, sy = 0, sz = 0;
        for (int dx = -size; dx <= size; dx++) {
            for (int dy = -size; dy <= size; dy++) {
                for (int dz = -size; dz <= size; dz++) {
                    if ((dx | dy | dz) == 0 || !airAt(x + dx, y + dy, z + dz)) continue;
                    sx += dx;
                    sy += dy;
                    sz += dz;
                }
            }
        }
        double len = Math.sqrt(sx * sx + sy * sy + sz * sz);
        if (len == 0) return false;   // air all round evenly: no face to measure
        double angle = 1 - sy / len;  // 0 facing up, 1 sideways, 2 down
        return angle >= min / 90.0 && angle <= max / 90.0;
    }

    @Override
    public String toString() {
        return "surfaceangle(" + MaskFunctions.formatNum(min) + ".." + MaskFunctions.formatNum(max) + "," + size + ")";
    }
}
