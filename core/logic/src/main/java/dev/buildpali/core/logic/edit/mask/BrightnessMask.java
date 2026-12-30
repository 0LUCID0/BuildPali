package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.math.MathUtil;


/**
 * A mask that passes blocks whose light level (block light or sky light)
 * falls within [minBrightness, maxBrightness].
 *
 * <p>Equivalent to FAWE's {@code #brightness[min][max]} mask.
 * Requires a {@link WorldAwareMask.WorldAccessor} to query the light level;
 * without a world the mask falls back to pass-all.</p>
 *
 * <h3>Usage</h3>
 * <pre>
 * /bp edit gmask "#brightness[0][4]"    // only dark areas (mob spawn spots)
 * /bp edit gmask "#brightness[12][15]"  // only well-lit areas
 * </pre>
 *
 * @author BuildPali
 * @since 0.7.0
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
        return ReadDistance.UNBOUNDED;   // light at a cell changes as writes elsewhere land
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        if (world == null) return true; // safe fallback: pass-all

        // Retrieve the light level via a special sentinel convention:
        // World accessors normally return block IDs, so we use a side-channel
        // via the LightAccessor sub-interface if the world supports it.
        // Otherwise fall back to pass-all.
        if (!(world instanceof LightAccessor)) return true;

        int level = useSkyLight
            ? ((LightAccessor) world).getSkyLight(pos)
            : ((LightAccessor) world).getBlockLight(pos);
        return level >= minLevel && level <= maxLevel;
    }

    @Override
    public String toString() {
        return "brightness(" + minLevel + ".." + maxLevel + (useSkyLight ? ",sky" : "") + ")";
    }

    // ─── Extended world accessor with light queries ──────────────────────────

    /**
     * Extended world accessor interface that also exposes light levels.
     * Platform adapters (Fabric) implement this alongside {@link WorldAccessor}.
     */
    public interface LightAccessor extends WorldAccessor {
        /** Returns the block-light level at {@code pos} (0–15). */
        int getBlockLight(BlockPos3i pos);
        /** Returns the sky-light level at {@code pos} (0–15). */
        int getSkyLight(BlockPos3i pos);
    }
}

