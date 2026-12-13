package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Raises or lowers the ground: each column's top block is copied {@code amount} blocks upward, or that many blocks
 * are cleared from the top, scaled by the column's strength. The raise and lower brushes and {@code edit raise|lower}
 * all run this.
 */
public final class TerrainRaise {

    private TerrainRaise() {}

    /** @return the blocks set or cleared. Positive {@code amount} raises, negative lowers. */
    public static int apply(TerrainArea area, TerrainCells cells, int amount) {
        int[] changed = {0};
        int size = Math.abs(amount);
        area.forEachColumn((x, z, weight) -> {
            int n = (int) Math.round(size * weight);
            if (n == 0) return;
            int topY = Integer.MIN_VALUE;
            Block top = null;
            for (int y = area.topY(); y >= area.bottomY(); y--) {
                BlockPos3i p = BlockPos3i.of(x, y, z);
                if (!cells.inBounds(p)) continue;
                Block b = cells.get(p);
                if (b != null && !Block.isAirId(b.getId())) {
                    topY = y;
                    top = b;
                    break;
                }
            }
            if (top == null) return;
            for (int i = 0; i < n; i++) {
                BlockPos3i p = BlockPos3i.of(x, amount > 0 ? topY + 1 + i : topY - i, z);
                if (!cells.inBounds(p)) continue;
                cells.set(p, amount > 0 ? top : null);
                changed[0]++;
            }
        });
        return changed[0];
    }
}
