package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;

/**
 * A mask that passes only for blocks <em>inside</em> the player's current
 * selection region (pos1/pos2 bounding box).
 *
 * <p>Equivalent to FAWE's {@code #region} mask.  Useful in combination with
 * brushes — only blocks within the selection will be affected even when
 * painting outside its boundaries.</p>
 *
 * <p>The region bounds are supplied at construction time.  A new
 * {@code RegionMask} must be created each time the selection changes.</p>
 *
 * <h3>Usage</h3>
 * <pre>
 * /bp edit gmask #region    // global mask: only edit inside selection
 * /bp tool brush sphere stone 5  // brush won't go outside the selection
 * </pre>
 *
 * @author BuildPali
 * @since 0.7.0
 */
public class RegionMask implements Mask {

    private final int minX, minY, minZ;
    private final int maxX, maxY, maxZ;

    /**
     * Creates a region mask from explicit bounds.
     */
    public RegionMask(BlockPos3i min, BlockPos3i max) {
        this.minX = Math.min(min.getX(), max.getX());
        this.minY = Math.min(min.getY(), max.getY());
        this.minZ = Math.min(min.getZ(), max.getZ());
        this.maxX = Math.max(min.getX(), max.getX());
        this.maxY = Math.max(min.getY(), max.getY());
        this.maxZ = Math.max(min.getZ(), max.getZ());
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        return pos.getX() >= minX && pos.getX() <= maxX
            && pos.getY() >= minY && pos.getY() <= maxY
            && pos.getZ() >= minZ && pos.getZ() <= maxZ;
    }

    @Override
    public String toString() {
        return "region()";
    }
}

