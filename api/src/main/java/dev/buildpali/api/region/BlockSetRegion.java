package dev.buildpali.api.region;

import dev.buildpali.api.world.BlockPos3i;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * A region of exactly the given blocks, of any shape — what a fuzzy ("magic") selection
 * picks: the blocks connected to the clicked one. Edits limited to it touch those blocks
 * only, not their bounding box.
 */
public final class BlockSetRegion implements Region {

    private final Set<BlockPos3i> blocks;
    private final BlockPos3i min;
    private final BlockPos3i max;

    public BlockSetRegion(Collection<BlockPos3i> positions) {
        if (positions == null || positions.isEmpty()) {
            throw new IllegalArgumentException("A block set region needs at least one block");
        }
        this.blocks = Collections.unmodifiableSet(new HashSet<BlockPos3i>(positions));
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos3i p : blocks) {
            minX = Math.min(minX, p.getX()); maxX = Math.max(maxX, p.getX());
            minY = Math.min(minY, p.getY()); maxY = Math.max(maxY, p.getY());
            minZ = Math.min(minZ, p.getZ()); maxZ = Math.max(maxZ, p.getZ());
        }
        this.min = BlockPos3i.of(minX, minY, minZ);
        this.max = BlockPos3i.of(maxX, maxY, maxZ);
    }

    @Override public BlockPos3i getMinimumPoint() { return min; }
    @Override public BlockPos3i getMaximumPoint() { return max; }

    @Override
    public boolean contains(BlockPos3i pos) {
        return pos != null && blocks.contains(pos);
    }

    @Override
    public Iterable<BlockPos3i> positions() {
        return blocks;
    }

    public int size() {
        return blocks.size();
    }

    @Override
    public String toString() {
        return "BlockSetRegion(" + blocks.size() + " blocks)";
    }
}
