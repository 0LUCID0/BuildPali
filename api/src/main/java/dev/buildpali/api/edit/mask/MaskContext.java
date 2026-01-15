package dev.buildpali.api.edit.mask;

import java.util.Map;

import dev.buildpali.api.identity.Player;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.region.Region;

/**
 * Provides contextual information required for evaluating a Mask.
 * 
 * A MaskContext is immutable and represents a single evaluation frame.
 * The context exposes read-only access to world data, region boundaries,
 * the optional player invoking the operation, and any implementation-defined
 * parameters used by the mask.
 *
 * Masks must not mutate the context or world state. They should use this
 * interface strictly for inspection.
 */
public interface MaskContext {

    /**
     * Returns the world that masks may query during evaluation.
     * This exposes block, biome, and entity information through the
     * WorldAccess API.
     *
     * @return the world access interface
     */
    WorldAccess getWorld();

    /**
     * Returns the region within which mask evaluation is valid.
     * Masks may use the region boundaries to perform fast-out checks.
     *
     * @return the region associated with this context
     */
    Region getRegion();

    /**
     * Returns the player associated with the mask evaluation, if any.
     * Some masks may depend on player position, selection, or permissions.
     *
     * @return a player instance, or null if not applicable
     */
    Player getPlayer();

    /**
     * Returns additional parameters provided to the mask at creation time.
     * These may contain algorithm-specific options, numeric thresholds,
     * or user-defined arguments.
     *
     * The returned map is immutable.
     *
     * @return a map of mask parameters
     */
    Map<String, Object> getParameters();
}