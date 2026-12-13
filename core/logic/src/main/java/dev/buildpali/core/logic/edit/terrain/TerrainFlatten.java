package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Brings each column's ground to one height: above it is cleared, below it is filled with the column's top block.
 * At part strength a column moves that share of the way. The flatten brush and {@code edit flatten} run this.
 */
public final class TerrainFlatten {

    private TerrainFlatten() {}

    /** @return the blocks set or cleared. */
    public static int apply(TerrainArea area, TerrainCells cells, int targetY) {
        int[] changed = {0};
        area.forEachColumn((x, z, weight) -> {
            int topY = Integer.MIN_VALUE;
            Block top = null;
            for (int y = area.topY(); y >= area.bottomY(); y--) {
                BlockPos3i p = BlockPos3i.of(x, y, z);
                if (!cells.inBounds(p)) continue;
                Block b = cells.get(p);
                if (!TerrainFaces.isAir(b)) { topY = y; top = b; break; }
            }
            if (top == null) return;
            int goal = weight >= 1.0 ? targetY : topY + (int) Math.round((targetY - topY) * weight);
            if (topY > goal) {
                for (int y = topY; y > goal; y--) {
                    BlockPos3i p = BlockPos3i.of(x, y, z);
                    if (cells.inBounds(p)) { cells.set(p, null); changed[0]++; }
                }
            } else {
                for (int y = topY + 1; y <= goal; y++) {
                    BlockPos3i p = BlockPos3i.of(x, y, z);
                    if (cells.inBounds(p)) { cells.set(p, top); changed[0]++; }
                }
            }
        });
        return changed[0];
    }
}
