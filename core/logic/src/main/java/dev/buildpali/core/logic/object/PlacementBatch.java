package dev.buildpali.core.logic.object;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Moves several objects, or takes them away, at once: all are lifted out of the world first, then set down, so none leaves a hole in another
 * or takes a neighbour's old block for ground.
 */
public final class PlacementBatch {

    private final Map<BlockPos3i, Block> writes;
    private final List<VoxelObjectPlacement> after;
    private final int left;

    private PlacementBatch(Map<BlockPos3i, Block> writes, List<VoxelObjectPlacement> after, int left) {
        this.writes = writes;
        this.after = after;
        this.left = left;
    }

    /** The cells that change, and those an object newly stands on that hold its block already. */
    public Map<BlockPos3i, Block> writes() { return writes; }

    /** Where each object then stands, in the order of the bakes given. */
    public List<VoxelObjectPlacement> after() { return after; }

    /** How many blocks {@link #removal} left standing because they are not the objects' any more. */
    public int left() { return left; }

    /**
     * @param from  what to lift; the one placed last is lifted first, as it may lie on the others
     * @param to    what to set down, in this order
     * @param world the world as it is
     */
    public static PlacementBatch of(List<VoxelObjectPlacement> from, List<VoxelObjectBaker.Bake> to, Function<BlockPos3i, Block> world) {
        Map<BlockPos3i, Block> then = new LinkedHashMap<>();
        for (int i = from.size() - 1; i >= 0; i--) then.putAll(from.get(i).removal());
        Set<BlockPos3i> lifted = new HashSet<>(then.keySet());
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
        Map<BlockPos3i, Block> writes = changes(then, world);
        // new ground that holds the object's block already is the object's too: written, so that it is remembered
        then.forEach((p, b) -> {
            if (!lifted.contains(p)) writes.put(p, b);
        });
        return new PlacementBatch(writes, after, 0);
    }

    /**
     * Takes objects away, except where the world holds another block than they put there: somebody changed that cell,
     * and it is not theirs to take. Objects may lie on each other in any order; the upper one goes first.
     */
    public static PlacementBatch removal(List<VoxelObjectPlacement> from, Function<BlockPos3i, Block> world) {
        Map<BlockPos3i, Block> then = new LinkedHashMap<>();
        List<Map<BlockPos3i, Block>> waiting = new ArrayList<>();
        for (VoxelObjectPlacement p : from) waiting.add(p.removal());
        for (boolean more = true; more; ) {
            more = false;
            for (int i = from.size() - 1; i >= 0; i--) {
                VoxelObjectPlacement p = from.get(i);
                for (Iterator<Map.Entry<BlockPos3i, Block>> it = waiting.get(i).entrySet().iterator(); it.hasNext(); ) {
                    Map.Entry<BlockPos3i, Block> e = it.next();
                    Block here = then.containsKey(e.getKey()) ? then.get(e.getKey()) : world.apply(e.getKey());
                    if (!VoxelObjectPlacement.sameKind(p.lastBake().blocks().get(e.getKey()).block(), here)) continue;
                    then.put(e.getKey(), e.getValue());
                    it.remove();
                    more = true;   // what lay beneath may be another object's, waiting for this one
                }
            }
        }
        Set<BlockPos3i> left = new HashSet<>();
        for (Map<BlockPos3i, Block> cells : waiting) {
            for (BlockPos3i p : cells.keySet()) {
                Block here = world.apply(p);
                if (!then.containsKey(p) && here != null && !Block.isAirId(here.getId())) left.add(p);
            }
        }
        return new PlacementBatch(changes(then, world), Collections.<VoxelObjectPlacement>emptyList(), left.size());
    }

    private static Map<BlockPos3i, Block> changes(Map<BlockPos3i, Block> then, Function<BlockPos3i, Block> world) {
        Map<BlockPos3i, Block> writes = new LinkedHashMap<>();
        for (Map.Entry<BlockPos3i, Block> e : then.entrySet()) {
            Block here = world.apply(e.getKey());
            if (here == null || !VoxelObjectPlacement.sameBlock(here, e.getValue())) writes.put(e.getKey(), e.getValue());
        }
        return writes;
    }
}
