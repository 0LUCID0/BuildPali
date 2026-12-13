package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import java.util.ArrayList;
import java.util.List;

/**
 * Lets blocks fall: in each column, every block that isn't air drops to the lowest free cell, keeping its order.
 * The gravity brush and {@code edit fall} run this.
 */
public final class TerrainGravity {

    private TerrainGravity() {}

    /** @return the cells changed. */
    public static int apply(TerrainArea area, TerrainCells cells) {
        int[] changed = {0};
        int bottom = area.bottomY(), top = area.topY();
        area.forEachColumn((x, z, weight) -> {
            List<Block> column = new ArrayList<Block>();
            List<Block> before = new ArrayList<Block>();
            for (int y = bottom; y <= top; y++) {
                BlockPos3i p = BlockPos3i.of(x, y, z);
                Block b = cells.inBounds(p) ? cells.get(p) : null;
                before.add(b);
                if (!TerrainFaces.isAir(b)) column.add(b);
            }
            for (int i = 0; i < before.size(); i++) {
                Block now = i < column.size() ? column.get(i) : null;
                if (TerrainFaces.same(before.get(i), now)) continue;
                BlockPos3i p = BlockPos3i.of(x, bottom + i, z);
                if (!cells.inBounds(p)) continue;
                cells.set(p, now);
                changed[0]++;
            }
        });
        return changed[0];
    }
}
