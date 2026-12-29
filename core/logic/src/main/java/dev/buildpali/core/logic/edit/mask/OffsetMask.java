package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;

/**
 * A mask that tests the block at position + {@code (dx, dy, dz)} instead of
 * the current position.
 *
 * <p>Written {@code offset(dx,dy,dz,mask)}; {@code above(mask)} and {@code below(mask)} are the two one-block offsets.
 * Example: {@code offset(0,-2,0,stone)} — only places a block if the block two below is stone.</p>
 *
 * <p>Requires a {@link WorldAwareMask.WorldAccessor} bound via
 * {@link #bindWorld}.</p>
 *
 * @author BuildPali
 * @since 0.5.0
 */
public class OffsetMask implements WorldAwareMask {

    private final int dx, dy, dz;
    /** Inner mask applied to the offset position's block ID. */
    private final Mask inner;

    private WorldAccessor world;

    /**
     * @param dx    X offset
     * @param dy    Y offset
     * @param dz    Z offset
     * @param inner mask to apply at the offset position
     */
    public OffsetMask(int dx, int dy, int dz, Mask inner) {
        this.dx    = dx;
        this.dy    = dy;
        this.dz    = dz;
        this.inner = inner;
    }

    /** Convenience factory: checks if the block BELOW matches {@code inner}. */
    public static OffsetMask below(Mask inner) {
        return new OffsetMask(0, -1, 0, inner);
    }

    /** Convenience factory: checks if the block ABOVE matches {@code inner}. */
    public static OffsetMask above(Mask inner) {
        return new OffsetMask(0, 1, 0, inner);
    }

    @Override
    public void bindWorld(WorldAccessor accessor) {
        this.world = accessor;
        // Also bind world to inner mask if it is world-aware
        WorldAwareMask.bindIfAware(inner, accessor);
    }

    @Override
    public boolean isWorldBound() {
        return world != null;
    }

    private final ThreadLocal<BlockPos3i.Mutable> queryPos =
        ThreadLocal.withInitial(BlockPos3i.Mutable::new);

    @Override
    public int readDistance() {
        return ReadDistance.plus(ReadDistance.of(dx, dy, dz), inner.readDistance());
    }

    @Override
    public int horizontalReadDistance() {
        return ReadDistance.plus(ReadDistance.of(dx, 0, dz), inner.horizontalReadDistance());
    }

    @Override
    public boolean readsCurrentBlock() {
        return false;
    }

    @Override
    public boolean isPositionIndependent() {
        return inner.isPositionIndependent();
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        if (world == null) return true; // safe fallback
        BlockPos3i.Mutable offset = queryPos.get();
        offset.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
        String offsetBlock = world.getBlockAt(offset);
        return inner.test(offset, offsetBlock != null ? offsetBlock : "air");
    }

    @Override
    public String toString() {
        // as the parser takes it back: a list inside an argument needs no brackets there
        if (dx == 0 && dz == 0 && dy == -1) return "above(" + inner + ")";
        if (dx == 0 && dz == 0 && dy == 1) return "below(" + inner + ")";
        return "offset(" + dx + "," + dy + "," + dz + "," + inner + ")";
    }
}

