package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.BlockPos3i;
import java.util.Random;

/**
 * Scatters a material on the ground: each column, with chance {@code density} times its strength, gets the material
 * on the free cell above its top block. The scatter brush and {@code edit scatter} run this.
 */
public final class TerrainScatter {

    private TerrainScatter() {}

    /** @return the blocks placed. */
    public static int apply(TerrainArea area, TerrainCells cells, TerrainPaint paint, double density, Random random) {
        int[] placed = {0};
        area.forEachColumn((x, z, weight) -> {
            if (random.nextDouble() > density * weight) return;
            for (int y = area.topY(); y >= area.bottomY(); y--) {
                if (TerrainFaces.isAir(cells.get(BlockPos3i.of(x, y, z)))) continue;
                BlockPos3i above = BlockPos3i.of(x, y + 1, z);
                if (cells.inBounds(above) && TerrainFaces.isAir(cells.get(above))) {
                    paint.put(above);
                    placed[0]++;
                }
                return;
            }
        });
        return placed[0];
    }
}
