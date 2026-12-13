package dev.buildpali.core.logic.edit.terrain;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Erodes then grows the cells: an erode pass clears solid blocks with at least {@code erodeFaces} open faces, a
 * dilate pass fills air with at least {@code dilateFaces} solid neighbours with the commonest of them. Passes read
 * the result of the pass before. The morph and dilate brushes and {@code edit morph|dilate} run this.
 */
public final class TerrainMorph {

    private TerrainMorph() {}

    /** @return the cells changed. */
    public static int apply(TerrainArea area, TerrainCells cells, int erodeFaces, int erodePasses,
                            int dilateFaces, int dilatePasses) {
        List<BlockPos3i> inside = new ArrayList<BlockPos3i>();
        area.forEachCell((x, y, z, weight) -> {
            BlockPos3i p = BlockPos3i.of(x, y, z);
            if (cells.inBounds(p)) inside.add(p);
        });
        Map<BlockPos3i, Block> before = new HashMap<BlockPos3i, Block>();
        for (BlockPos3i p : inside) {
            load(before, cells, p);
            for (int[] f : TerrainFaces.FACES) load(before, cells, BlockPos3i.of(p.getX() + f[0], p.getY() + f[1], p.getZ() + f[2]));
        }
        Map<BlockPos3i, Block> state = new HashMap<BlockPos3i, Block>(before);
        for (int i = 0; i < erodePasses; i++) {
            Map<BlockPos3i, Block> next = new HashMap<BlockPos3i, Block>(state);
            for (BlockPos3i p : inside) {
                if (TerrainFaces.solid(state.get(p)) && TerrainFaces.airFaces(state, p) >= erodeFaces) next.put(p, null);
            }
            state = next;
        }
        for (int i = 0; i < dilatePasses; i++) {
            Map<BlockPos3i, Block> next = new HashMap<BlockPos3i, Block>(state);
            for (BlockPos3i p : inside) {
                if (!TerrainFaces.isAir(state.get(p))) continue;
                if (TerrainFaces.solidFaces(state, p) >= dilateFaces) {
                    Block fill = TerrainFaces.commonestSolidNeighbour(state, p);
                    if (fill != null) next.put(p, fill);
                }
            }
            state = next;
        }
        int changed = 0;
        for (BlockPos3i p : inside) {
            Block was = before.get(p), now = state.get(p);
            if (TerrainFaces.same(was, now)) continue;
            cells.set(p, TerrainFaces.isAir(now) ? null : now);
            changed++;
        }
        return changed;
    }

    private static void load(Map<BlockPos3i, Block> map, TerrainCells cells, BlockPos3i p) {
        if (!map.containsKey(p)) map.put(p, cells.get(p));
    }
}
