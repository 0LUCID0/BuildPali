package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;

/**
 * A mask that passes only for blocks that are <em>exposed to air</em> — i.e.
 * at least one of the six cardinal neighbours is air (or missing).
 *
 * <p>This is the logic equivalent of WorldEdit's {@code #surface} mask.</p>
 *
 * <p>Before use, the caller must inject a {@link WorldAwareMask.WorldAccessor}
 * via {@link #bindWorld}.  Without a bound world, the mask defaults to
 * {@code true} (pass-all) as a safe fallback.</p>
 *
 * @author BuildPali
 * @since 0.5.0
 */
public class SurfaceMask implements WorldAwareMask {

    // Cardinal neighbour offsets: ±X, ±Y, ±Z
    private static final int[][] FACES = {
        { 1, 0, 0}, {-1, 0, 0},
        { 0, 1, 0}, { 0,-1, 0},
        { 0, 0, 1}, { 0, 0,-1}
    };

    /** When true, only horizontal faces (±X, ±Z) are checked — "wall surface". */
    private final boolean horizontalOnly;

    private WorldAccessor world;

    /**
     * Creates a full-surface mask (all 6 faces checked).
     */
    public SurfaceMask() {
        this(false);
    }

    /**
     * Creates a surface mask.
     *
     * @param horizontalOnly if {@code true}, only ±X/±Z neighbours are checked
     *                        (useful for the {@code #wall} mask variant)
     */
    public SurfaceMask(boolean horizontalOnly) {
        this.horizontalOnly = horizontalOnly;
    }

    @Override
    public void bindWorld(WorldAccessor accessor) {
        this.world = accessor;
    }

    @Override
    public boolean isWorldBound() {
        return world != null;
    }

    private final ThreadLocal<BlockPos3i.Mutable> queryPos =
        ThreadLocal.withInitial(BlockPos3i.Mutable::new);

    @Override
    public int readDistance() {
        return 1;
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        // If the current block is air, it is never a "surface" block
        if (Mask.isAir(currentBlockId)) return false;

        // Without world access, fall back to pass-all
        if (world == null) return true;

        BlockPos3i.Mutable q = queryPos.get();
        int px = pos.getX();
        int py = pos.getY();
        int pz = pos.getZ();

        for (int[] d : FACES) {
            if (horizontalOnly && d[1] != 0) continue; // skip vertical faces
            q.set(px + d[0], py + d[1], pz + d[2]);
            String neighbourId = world.getBlockAt(q);
            if (Mask.isAir(neighbourId)) return true;
        }
        return false;
    }

    @Override
    public String toString() {
        return horizontalOnly ? "wall()" : "surface()";
    }
}

