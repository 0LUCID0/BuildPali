package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.BlockPos3i;

/**
 * Repaints the ground from its top down: the top block, then {@code midDepth} blocks of the middle material, then the
 * base material, to {@code depth} blocks in all; air in between is left alone. The layer brush and {@code edit layer}
 * run this.
 */
public final class TerrainLayer {

    private TerrainLayer() {}

    /**
     * @param fallbackTop the top used for a column with no ground in the searched range (null skips the column)
     * @return the blocks painted
     */
    public static int apply(TerrainArea area, TerrainCells cells, TerrainPaint top, TerrainPaint mid, TerrainPaint base,
                            int midDepth, int depth, Integer fallbackTop) {
        int[] painted = {0};
        area.forEachColumn((x, z, weight) -> {
            Integer topY = fallbackTop;
            for (int y = area.topY(); y >= area.bottomY(); y--) {
                if (!TerrainFaces.isAir(cells.get(BlockPos3i.of(x, y, z)))) { topY = y; break; }
            }
            if (topY == null) return;
            for (int d = 0; d < depth; d++) {
                BlockPos3i p = BlockPos3i.of(x, topY - d, z);
                if (!cells.inBounds(p)) continue;
                if (TerrainFaces.isAir(cells.get(p))) continue;
                TerrainPaint place = d == 0 ? top : d <= midDepth ? mid : base;
                if (place != null) { place.put(p); painted[0]++; }
            }
        });
        return painted[0];
    }
}
