package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;

/**
 * A mask that sorts blocks by whether they are <em>exposed to air</em> — i.e.
 * a cardinal neighbour is air (or missing): {@code surface()}, {@code wall()} and {@code underground()}.
 * Air itself matches none of them, so {@code surface()} and {@code underground()} split all other blocks.
 *
 * <p>{@code surface()} is the logic equivalent of WorldEdit's {@code #surface} mask.</p>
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

    /** Which blocks the mask passes. */
    public enum Exposure {
        /** Any of the six faces open to air. */
        ANY("surface()"),
        /** One of the four sides (±X, ±Z) open to air; the top and bottom do not matter. */
        SIDE("wall()"),
        /** No face open to air. */
        NONE("underground()");

        private final String written;

        Exposure(String written) {
            this.written = written;
        }
    }

    private final Exposure exposure;

    private WorldAccessor world;

    /**
     * Creates a full-surface mask (all 6 faces checked).
     */
    public SurfaceMask() {
        this(Exposure.ANY);
    }

    public SurfaceMask(Exposure exposure) {
        this.exposure = exposure;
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
        // Air is neither exposed nor buried
        if (Mask.isAir(currentBlockId)) return false;

        // Without world access, fall back to pass-all
        if (world == null) return true;

        BlockPos3i.Mutable q = queryPos.get();
        int px = pos.getX();
        int py = pos.getY();
        int pz = pos.getZ();

        for (int[] d : FACES) {
            if (exposure == Exposure.SIDE && d[1] != 0) continue; // skip vertical faces
            q.set(px + d[0], py + d[1], pz + d[2]);
            String neighbourId = world.getBlockAt(q);
            if (Mask.isAir(neighbourId)) return exposure != Exposure.NONE;
        }
        return exposure == Exposure.NONE;
    }

    @Override
    public String toString() {
        return exposure.written;
    }
}

