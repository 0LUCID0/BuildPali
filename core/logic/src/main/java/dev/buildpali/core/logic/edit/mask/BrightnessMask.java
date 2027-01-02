package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.math.MathUtil;


/**
 * brightness(): blocks whose block light, or sky light, was within a range before the edit.
 * A cell whose light the world cannot tell is never taken: this mask may decide what an edit removes.
 */
public class BrightnessMask implements WorldAwareMask {

    private final int minLevel;
    private final int maxLevel;
    /** When true, uses sky light; when false, uses block light. */
    private final boolean useSkyLight;

    private WorldAccessor world;

    /**
     * @param minLevel    minimum light level (0–15, inclusive)
     * @param maxLevel    maximum light level (0–15, inclusive)
     * @param useSkyLight {@code true} = sky light, {@code false} = block light
     */
    public BrightnessMask(int minLevel, int maxLevel, boolean useSkyLight) {
        this.minLevel    = MathUtil.clamp(minLevel, 0, 15);
        this.maxLevel    = MathUtil.clamp(maxLevel, 0, 15);
        this.useSkyLight = useSkyLight;
    }

    /** Creates a block-light brightness mask. */
    public BrightnessMask(int minLevel, int maxLevel) {
        this(minLevel, maxLevel, false);
    }

    // ─── WorldAwareMask ────────────────────────────────────────────────────────

    @Override public void bindWorld(WorldAccessor accessor) { this.world = accessor; }
    @Override public boolean isWorldBound() { return world != null; }

    @Override
    public int readDistance() {
        return ReadDistance.UNBOUNDED;   // light at a cell changes as writes elsewhere land: the edit decides every cell first
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        if (world == null) return false;
        int level = useSkyLight ? world.getSkyLight(pos) : world.getBlockLight(pos);
        return level >= minLevel && level <= maxLevel;
    }

    @Override
    public String toString() {
        return "brightness(" + minLevel + ".." + maxLevel + (useSkyLight ? ",sky" : "") + ")";
    }
}
