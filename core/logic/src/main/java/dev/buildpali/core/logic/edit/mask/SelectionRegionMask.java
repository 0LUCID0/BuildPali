package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.msg.InputException;
import dev.buildpali.api.world.BlockPos3i;

/**
 * region(): inside the selection's box, which comes with the world binding. Binding it for a player without a selection
 * refuses the edit, so {@code !region()} cannot turn into "everywhere"; with no player behind it, it matches nothing.
 */
public final class SelectionRegionMask implements WorldAwareMask {

    private BlockPos3i min;
    private BlockPos3i max;
    private boolean bound;

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        if (min == null || max == null) return false;
        return pos.getX() >= min.getX() && pos.getX() <= max.getX()
            && pos.getY() >= min.getY() && pos.getY() <= max.getY()
            && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }

    /** Until a selection is bound the edit holds its writes, so a refusal at the first cell tested finds nothing written. */
    @Override
    public int readDistance() {
        return min == null ? 1 : 0;
    }

    @Override
    public void bindWorld(WorldAccessor accessor) {
        bound = accessor != null;
        BlockPos3i a = accessor == null ? null : accessor.selectionMin();
        BlockPos3i b = accessor == null ? null : accessor.selectionMax();
        if (a == null || b == null) {
            min = max = null;
            if (accessor != null && accessor.playerId() != null) {
                throw new InputException("msg.engine.no_selection", "No selection: set pos1 and pos2 first");
            }
            return;
        }
        min = BlockPos3i.of(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()));
        max = BlockPos3i.of(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
    }

    @Override
    public boolean isWorldBound() {
        return bound;
    }

    @Override
    public String toString() {
        return "region()";
    }
}
