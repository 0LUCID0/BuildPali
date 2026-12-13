package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.BlockPos3i;
import java.util.Random;

/**
 * Splatters a material through the cells: each cell gets it with chance {@code intensity} times its strength, jittered
 * by half either way. The splatter brush and {@code edit splatter} run this.
 */
public final class TerrainSplatter {

    private TerrainSplatter() {}

    /** @return the blocks placed. */
    public static int apply(TerrainArea area, TerrainCells cells, TerrainPaint paint, double intensity, Random random) {
        int[] placed = {0};
        area.forEachCell((x, y, z, weight) -> {
            BlockPos3i p = BlockPos3i.of(x, y, z);
            if (!cells.inBounds(p)) return;
            double chance = intensity * weight;
            chance *= (0.5 + random.nextDouble());
            if (random.nextDouble() < chance) {
                paint.put(p);
                placed[0]++;
            }
        });
        return placed[0];
    }
}
