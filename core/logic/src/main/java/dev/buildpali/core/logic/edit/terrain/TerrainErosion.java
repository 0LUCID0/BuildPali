package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import java.util.Random;

/**
 * Wears the ground away: each pass, a column's top block may be cleared, more likely the more of its faces are open
 * and the stronger the column. The erosion brush and {@code edit erosion} run this.
 */
public final class TerrainErosion {

    private TerrainErosion() {}

    /** @return the blocks cleared. */
    public static int apply(TerrainArea area, TerrainCells cells, int passes, Random random) {
        int[] changed = {0};
        for (int pass = 0; pass < passes; pass++) {
            area.forEachColumn((x, z, weight) -> {
                for (int y = area.topY(); y >= area.bottomY(); y--) {
                    BlockPos3i p = BlockPos3i.of(x, y, z);
                    if (!cells.inBounds(p)) continue;
                    if (TerrainFaces.isAir(cells.get(p))) continue;
                    int open = 0;
                    for (int[] f : TerrainFaces.FACES) {
                        if (TerrainFaces.isAir(cells.get(BlockPos3i.of(x + f[0], y + f[1], z + f[2])))) open++;
                    }
                    if (random.nextDouble() < open * 0.15 * weight) {
                        cells.set(p, null);
                        changed[0]++;
                    }
                    return;
                }
            });
        }
        return changed[0];
    }
}
