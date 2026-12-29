package dev.buildpali.core.logic.object;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Moves several objects at once: all are lifted out of the world first, then set down, so none leaves a hole in another
 * or takes a neighbour's old block for ground.
 */
public final class PlacementBatch {

    private final Map<BlockPos3i, Block> writes;
    private final List<VoxelObjectPlacement> after;

    private PlacementBatch(Map<BlockPos3i, Block> writes, List<VoxelObjectPlacement> after) {
        this.writes = writes;
        this.after = after;
    }

    /** The cells that change. */
    public Map<BlockPos3i, Block> writes() { return writes; }

    /** Where each object then stands, in the order of the bakes given. */
    public List<VoxelObjectPlacement> after() { return after; }

    /**
     * @param from  what to lift; the one placed last is lifted first, as it may lie on the others
     * @param to    what to set down, in this order; empty to take the lifted objects away
     * @param world the world as it is
     */
    public static PlacementBatch of(List<VoxelObjectPlacement> from, List<VoxelObjectBaker.Bake> to, Function<BlockPos3i, Block> world) {
        Map<BlockPos3i, Block> then = new LinkedHashMap<>();
        for (int i = from.size() - 1; i >= 0; i--) then.putAll(from.get(i).removal());
        Function<BlockPos3i, Block> view = p -> {
            Block b = then.get(p);
            return b != null ? b : world.apply(p);
        };
        List<VoxelObjectPlacement> after = new ArrayList<>();
        for (VoxelObjectBaker.Bake bake : to) {
            VoxelObjectPlacement.Plan plan = VoxelObjectPlacement.empty().replan(bake, view);
            then.putAll(plan.writes());
            after.add(plan.after());
        }
        Map<BlockPos3i, Block> writes = new LinkedHashMap<>();
        for (Map.Entry<BlockPos3i, Block> e : then.entrySet()) {
            Block here = world.apply(e.getKey());
            if (here == null || !VoxelObjectPlacement.sameBlock(here, e.getValue())) writes.put(e.getKey(), e.getValue());
        }
        return new PlacementBatch(writes, after);
    }
}
