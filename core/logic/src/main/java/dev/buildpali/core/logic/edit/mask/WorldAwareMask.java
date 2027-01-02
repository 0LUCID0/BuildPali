package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;
import java.util.Map;

/**
 * Extension of {@link Mask} that requires access to the surrounding world blocks
 * to evaluate its condition.
 *
 * <p>World-aware masks (e.g. <em>#surface</em>, <em>#offset</em>) cannot be
 * evaluated from a single block's own ID — they need to query adjacent blocks.
 * Before an edit operation begins, the executor must call
 * {@link #bindWorld(WorldAccessor)} to provide the accessor.  If {@code bindWorld}
 * is never called, implementations should fall back to a safe default (typically
 * {@code true}, pass-all).</p>
 *
 * <h3>Integration contract</h3>
 * <ol>
 *   <li>Parse the mask via {@link MaskParser} — may return a {@code WorldAwareMask}.</li>
 *   <li>Before starting block iteration, cast-check and call
 *       {@code ((WorldAwareMask) mask).bindWorld(worldAccessor)}.</li>
 *   <li>Proceed with normal {@code mask.test(pos, blockId)} calls.</li>
 * </ol>
 *
 * @author BuildPali
 * @since 0.5.0
 */
public interface WorldAwareMask extends Mask {

    /**
     * Provides the world accessor to this mask.
     *
     * @param accessor function that returns the block-ID string at any position
     */
    void bindWorld(WorldAccessor accessor);

    /**
     * Returns {@code true} if a world accessor has been bound.
     */
    boolean isWorldBound();

    // -------------------------------------------------------------------------
    // Functional interface for world block access
    // -------------------------------------------------------------------------

    /**
     * Minimal world-access interface — returns the block-ID (e.g. {@code "stone"})
     * at a given position, or {@code "air"} / {@code null} for out-of-bounds.
     */
    @FunctionalInterface
    interface WorldAccessor {
        /**
         * Returns the block-ID at {@code pos}.
         *
         * @param pos block position
         * @return block ID string, never null (use "air" for missing)
         */
        String getBlockAt(BlockPos3i pos);

        /** The block's state properties at {@code pos}, or null when this accessor can't tell. */
        default Map<String, String> getStateAt(BlockPos3i pos) {
            return null;
        }

        /** The biome id at {@code pos} ("minecraft:plains"), or null when this accessor can't tell. */
        default String getBiomeAt(BlockPos3i pos) {
            return null;
        }

        /** The block light at {@code pos} (0-15) as it was before the edit, or -1 when this accessor can't tell. */
        default int getBlockLight(BlockPos3i pos) {
            return -1;
        }

        /** The sky light at {@code pos} (0-15) as it was before the edit, or -1 when this accessor can't tell. */
        default int getSkyLight(BlockPos3i pos) {
            return -1;
        }

        /** The selection's min corner, or null when there is no selection (for #region). */
        default BlockPos3i selectionMin() {
            return null;
        }

        /** The selection's max corner, or null when there is no selection. */
        default BlockPos3i selectionMax() {
            return null;
        }

        /**
         * Where the edit starts, for FAWE's #xaxis / #yaxis / #zaxis: a brush's clicked block, a
         * region edit's first corner. Null when unknown (those masks then take the first block tested).
         */
        default BlockPos3i origin() {
            return null;
        }

        /** Whose edit this is (for FAWE's #hotbar mask), or null when unknown. */
        default String playerId() {
            return null;
        }

        /** The edit's seed (its seed= or the one drawn for it), for masks that pick cells by chance (%50). */
        default long seed() {
            return 0L;
        }
    }

    // -------------------------------------------------------------------------
    // Utility: bind a mask only if it is world-aware
    // -------------------------------------------------------------------------

    /**
     * Convenience helper — calls {@link #bindWorld} only when {@code mask} is
     * an instance of {@code WorldAwareMask}, then returns the (potentially updated)
     * mask.
     *
     * @param mask     any mask (may or may not be world-aware)
     * @param accessor world accessor to bind
     * @return the same {@code mask} reference, for chaining
     */
    static Mask bindIfAware(Mask mask, WorldAccessor accessor) {
        if (mask instanceof WorldAwareMask) {
            ((WorldAwareMask) mask).bindWorld(accessor);
        }
        return mask;
    }
}

